package fx.component;

import entity.events.EventMbtPosition;
import javafx.application.Platform;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.util.StringConverter;

public class MbtSpinner extends Spinner<Long> {
    public enum Segment {
        MEASURE, BEAT, TICK
    }

    private final int beatsPerMeasure;
    private final int ticksPerBeat;
    private final String mbtFormat;

    private Segment activeSegment = Segment.TICK;
    private boolean updatingSelection = false;
    private boolean hadSelectionBeforeButton = false;

    public MbtSpinner(int beatsPerMeasure, int ticksPerBeat, Runnable updateHandler) {
        if (beatsPerMeasure < 1) {
            throw new IllegalArgumentException("beatsPerMeasure must be >= 1");
        }
        if (ticksPerBeat < 1) {
            throw new IllegalArgumentException("ticksPerBeat must be >= 1");
        }

        this.beatsPerMeasure = beatsPerMeasure;
        this.ticksPerBeat = ticksPerBeat;

        int beatDigits = Math.max(2, String.valueOf(beatsPerMeasure).length());
        int tickDigits = String.valueOf(ticksPerBeat).length(); // 1920 -> 4 digits (0000)
        this.mbtFormat = "%02d:%0" + beatDigits + "d:%0" + tickDigits + "d";

        setEditable(true);
        setPrefWidth(135 + Math.max(0, tickDigits - 3) * 12);

        TextField editor = getEditor();
        editor.setStyle("-fx-font-family: monospace; -fx-font-size: 14px;");

        SpinnerValueFactory<Long> factory = new SpinnerValueFactory<>() {
            {
                setConverter(new MbtStringConverter());
                setValue(0L);
            }

            @Override
            public void decrement(int steps) {
                stepBy(-steps);
            }

            @Override
            public void increment(int steps) {
                stepBy(steps);
            }

            private void stepBy(int steps) {
                int start = editor.getSelection().getStart();
                int end = editor.getSelection().getEnd();
                boolean hasSelection = (start != end) || hadSelectionBeforeButton;
                hadSelectionBeforeButton = false;

                Segment target = hasSelection ? activeSegment : Segment.TICK;
                if (hasSelection) {
                    activeSegment = target;
                }

                long current = getValue() == null ? 0L : getValue();
                long delta = switch (target) {
                    case MEASURE -> (long) steps * MbtSpinner.this.beatsPerMeasure
                            * MbtSpinner.this.ticksPerBeat;
                    case BEAT -> (long) steps * MbtSpinner.this.ticksPerBeat;
                    case TICK -> steps;
                };

                setValue(Math.max(0L, current + delta));

                if (hasSelection) {
                    reselectActiveSegment();
                }

                if (updateHandler != null) {
                    updateHandler.run();
                }
            }
        };

        setValueFactory(factory);

        // Remember if a segment was highlighted right before pressing the spinner buttons
        addEventFilter(MouseEvent.MOUSE_PRESSED, e -> {
            if (e.getTarget() != editor) {
                hadSelectionBeforeButton = editor.getSelection().getLength() > 0;
            }
        });

        // Update segment only when the user actually highlights text by dragging
        editor.selectionProperty().addListener((obs, oldRange, newRange) -> {
            if (updatingSelection) {
                return;
            }
            int start = newRange.getStart();
            int end = newRange.getEnd();
            if (start != end) {
                activeSegment = detectSegment(editor.getText(), start, end);
            }
        });

        // Clicking inside 01, 02, or 0000 selects that segment; dragging keeps the dragged segment
        editor.setOnMouseClicked(e -> {
            int start = editor.getSelection().getStart();
            int end = editor.getSelection().getEnd();
            int pos = (start == end) ? editor.getCaretPosition() : (start + end) / 2;
            activeSegment = detectSegment(editor.getText(), pos, pos);
            reselectActiveSegment();
        });

        editor.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.LEFT) {
                activeSegment = switch (activeSegment) {
                    case TICK -> Segment.BEAT;
                    case BEAT, MEASURE -> Segment.MEASURE;
                };
                reselectActiveSegment();
                e.consume();
            } else if (e.getCode() == KeyCode.RIGHT) {
                activeSegment = switch (activeSegment) {
                    case MEASURE -> Segment.BEAT;
                    case BEAT, TICK -> Segment.TICK;
                };
                reselectActiveSegment();
                e.consume();
            }
        });
    }

    private Segment detectSegment(String text, int start, int end) {
        if (text == null) return Segment.TICK;
        int firstColon = text.indexOf(':');
        int secondColon = text.indexOf(':', firstColon + 1);
        if (firstColon < 0 || secondColon < 0) return Segment.TICK;

        int pos = (start + end) / 2;
        if (pos <= firstColon) return Segment.MEASURE;
        if (pos <= secondColon) return Segment.BEAT;
        return Segment.TICK;
    }

    private void reselectActiveSegment() {
        Platform.runLater(() -> {
            TextField editor = getEditor();
            String text = editor.getText();
            if (text == null) return;

            int firstColon = text.indexOf(':');
            int secondColon = text.indexOf(':', firstColon + 1);
            if (firstColon < 0 || secondColon < 0) return;

            int start;
            int end;
            switch (activeSegment) {
                case MEASURE -> {
                    start = 0;
                    end = firstColon;
                }
                case BEAT -> {
                    start = firstColon + 1;
                    end = secondColon;
                }
                case TICK -> {
                    start = secondColon + 1;
                    end = text.length();
                }
                default -> {
                    return;
                }
            }

            updatingSelection = true;
            try {
                editor.requestFocus();
                editor.selectRange(start, end);
            } finally {
                updatingSelection = false;
            }
        });
    }

    private final class MbtStringConverter extends StringConverter<Long> {
        @Override
        public String toString(Long totalTicks) {
            long clamped = totalTicks == null ? 0L : Math.max(0L, totalTicks);
            long totalBeats = clamped / ticksPerBeat;
            long tick = clamped % ticksPerBeat;
            long measure = (totalBeats / beatsPerMeasure) + 1;
            long beat = (totalBeats % beatsPerMeasure) + 1;
            return String.format(mbtFormat, measure, beat, tick);
        }

        @Override
        public Long fromString(String text) {
            if (text == null || text.isBlank()) {
                return getValue() == null ? 0L : getValue();
            }
            String[] parts = text.trim().split(":");
            if (parts.length != 3) {
                return getValue() == null ? 0L : getValue();
            }
            try {
                long m = Math.max(1L, Long.parseLong(parts[0].trim())) - 1L;
                long b = Math.max(1L, Long.parseLong(parts[1].trim())) - 1L;
                long t = Math.max(0L, Long.parseLong(parts[2].trim()));
                return (m * beatsPerMeasure + b) * ticksPerBeat + t;
            } catch (NumberFormatException ex) {
                return getValue() == null ? 0L : getValue();
            }
        }
    }

    public String getMbtValue() {
        return getValueFactory().getConverter().toString(getValue());
    }

    public void setMbtValue(String mbt) {
        Long ticks = getValueFactory().getConverter().fromString(mbt);
        getValueFactory().setValue(ticks);
    }

    public EventMbtPosition getEventMbtPosition() {
        Long ticks = getValueFactory().getConverter().fromString(getEditor().getText());
        getValueFactory().setValue(ticks);

        long clamped = ticks == null ? 0L : Math.max(0L, ticks);
        long totalBeats = clamped / ticksPerBeat;
        int tick = (int) (clamped % ticksPerBeat);
        int measure = (int) (totalBeats / beatsPerMeasure) + 1;
        int beat = (int) (totalBeats % beatsPerMeasure) + 1;

        return new EventMbtPosition(measure, beat, tick);
    }

}