package fx.dialog;

import entity.events.ChordMbtPosition;
import entity.events.ChordResult;
import entity.midi.MidiEventInfo;
import entity.playlist.SongMapping;
import javafx.beans.property.ListProperty;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;
import scenes.sysex.container.SysexContainer;
import util.convertors.SysexToHexStringConvertor;

import javax.sound.midi.MetaMessage;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static util.Constants.*;
import static util.midi.eventprocessors.MetaProcessor.decodeXfChord;

public class ChordMappingDialog extends Dialog<ChordResult> {

    public record MbtPosition(int measure, int beat, int tick) {
        @Override
        public String toString() {
            return String.format("%d:%d:%03d", measure, beat, tick);
        }
    }

    public record XfChordResult(MbtPosition position, byte[] metaEventBytes) {}

    private static final int DEFAULT_ACCIDENTAL_INDEX = 3; // "" (Natural)
    private static final int DEFAULT_NOTE_INDEX = 1;       // "C"
    private static final int NO_CHORD_TYPE = 0x22;         // "N.C."
    private static final byte UNSPECIFIED = 0x7F;

    private final Spinner<Integer> measureSpinner;
    private final Spinner<Integer> beatSpinner;
    private final Spinner<Integer> tickSpinner;

    private final ComboBox<Integer> rootNoteBox = new ComboBox<>();
    private final ComboBox<Integer> rootAccBox = new ComboBox<>();
    private final ComboBox<Integer> chordTypeBox = new ComboBox<>();
    private final CheckBox slashBassCheck = new CheckBox("Slash Bass Note");
    private final ComboBox<Integer> bassNoteBox = new ComboBox<>();
    private final ComboBox<Integer> bassAccBox = new ComboBox<>();

    private final Label chordPreviewLabel = new Label();
    private final Label hexPreviewLabel = new Label();

    /**
     * Creates a new dialog at 1:1:000 with C Major (4/4 time, 480 PPQ defaults).
     */
    public ChordMappingDialog() {
        this(new ChordMbtPosition(1, 1, 0), null, 4, 480);
    }

    /**
     * Creates a dialog initialized with an MBT position and optional existing chord bytes.
     *
     * @param initialPos   Initial Measure:Beat:Tick position
     * @param existingBytes Optional 10-byte meta-event or 7-byte payload (null for new C Major)
     * @param beatsPerBar  Numerator of time signature (e.g., 4 for 4/4)
     * @param ticksPerBeat MIDI resolution / PPQ (e.g., 480 or 960)
     */
    public ChordMappingDialog(ChordMbtPosition initialPos, byte[] existingBytes, int beatsPerBar, int ticksPerBeat) {
        setTitle("Yamaha XF Chord Event");
        setHeaderText("Configure XF Chord Position & Name");

        ButtonType okButton = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(okButton, ButtonType.CANCEL);

        ChordMbtPosition pos = (initialPos != null) ? initialPos : new ChordMbtPosition(1, 1, 0);

        measureSpinner = createMbtSpinner(1, 9999, pos.measure(), 90);
        beatSpinner = createMbtSpinner(1, Math.max(1, beatsPerBar), pos.beat(), 80);
        tickSpinner = createMbtSpinner(0, Math.max(0, ticksPerBeat - 1), pos.tick(), 95);

        setupNoteComboBox(rootNoteBox);
        setupAccidentalComboBox(rootAccBox);
        setupChordTypeComboBox(chordTypeBox);
        setupNoteComboBox(bassNoteBox);
        setupAccidentalComboBox(bassAccBox);

        // Default values: C Major, no slash bass
        rootNoteBox.setValue(DEFAULT_NOTE_INDEX);
        rootAccBox.setValue(DEFAULT_ACCIDENTAL_INDEX);
        chordTypeBox.setValue(0x00);
        bassNoteBox.setValue(DEFAULT_NOTE_INDEX);
        bassAccBox.setValue(DEFAULT_ACCIDENTAL_INDEX);
        slashBassCheck.setSelected(false);

        if (existingBytes != null) {
            loadFromBytes(existingBytes);
        }

        // Event listeners
        measureSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        beatSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        tickSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());

        rootNoteBox.setOnAction(e -> updatePreviews());
        rootAccBox.setOnAction(e -> updatePreviews());
        chordTypeBox.setOnAction(e -> {
            updateControlStates();
            updatePreviews();
        });
        slashBassCheck.selectedProperty().addListener((obs, oldVal, newVal) -> {
            updateControlStates();
            updatePreviews();
        });
        bassNoteBox.setOnAction(e -> updatePreviews());
        bassAccBox.setOnAction(e -> updatePreviews());

        // Layout
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 20, 10, 20));

        ColumnConstraints col0 = new ColumnConstraints();
        ColumnConstraints col1 = new ColumnConstraints();
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setHgrow(Priority.ALWAYS);
        col2.setFillWidth(true);
        grid.getColumnConstraints().addAll(col0, col1, col2);

        // 2. Make sure grid fills the DialogPane content area
        grid.setMaxWidth(Double.MAX_VALUE);

        // 3. Prevent sysex from truncating
        hexPreviewLabel.setMinWidth(Region.USE_PREF_SIZE);

        HBox mbtBox = new HBox(5,
                measureSpinner, new Label(":"),
                beatSpinner, new Label(":"),
                tickSpinner
        );

        grid.add(new Label("Position (M:B:T):"), 0, 0);
        grid.add(mbtBox, 1, 0, 2, 1);

        grid.add(new Separator(), 0, 1, 3, 1);

        grid.add(new Label("Root Note:"), 0, 2);
        grid.add(rootNoteBox, 1, 2);
        grid.add(rootAccBox, 2, 2);

        grid.add(new Label("Chord Type:"), 0, 3);
        grid.add(chordTypeBox, 1, 3, 2, 1);

        grid.add(slashBassCheck, 0, 4, 3, 1);

        grid.add(new Label("Bass Note:"), 0, 5);
        grid.add(bassNoteBox, 1, 5);
        grid.add(bassAccBox, 2, 5);

        grid.add(new Separator(), 0, 6, 3, 1);

        grid.add(new Label("Preview:"), 0, 7);
        chordPreviewLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        grid.add(chordPreviewLabel, 1, 7, 2, 1);

        grid.add(new Label("MIDI Hex:"), 0, 8);
        hexPreviewLabel.setStyle("-fx-font-family: 'Monospaced'; -fx-font-weight: bold;");
        grid.add(hexPreviewLabel, 1, 8, 2, 1);

        getDialogPane().setContent(grid);

        updateControlStates();
        updatePreviews();

        setResultConverter(button -> {
            if (button == okButton) {
                ChordMbtPosition resultPos = new ChordMbtPosition(
                        measureSpinner.getValue(),
                        beatSpinner.getValue(),
                        tickSpinner.getValue()
                );
                byte[] bytes = buildMetaEventBytes();
                String chordName = decodeXfChord(bytes[6] & 0xFF, bytes[7] & 0xFF, bytes[8] & 0xFF, bytes[9] & 0xFF);
                String hexString = SysexToHexStringConvertor.convertToHexString(bytes);
                return new ChordResult(
                        resultPos,
                        bytes,
                        chordName,
                        hexString
                );
            }


            return null;
        });
    }

    private String formatChordName(byte[] metaBytes) {
        // metaBytes = [FF, 7F, 07, 43, 7B, 01, cr, ct, bn, bt]
        int cr = metaBytes[6] & 0xFF;
        int ct = metaBytes[7] & 0xFF;
        int bn = metaBytes[8] & 0xFF;
        int bt = metaBytes[9] & 0xFF;
        return decodeXfChord(cr, ct, bn, bt);
    }

    private Spinner<Integer> createMbtSpinner(int min, int max, int initial, double width) {
        Spinner<Integer> spinner = new Spinner<>(min, max, initial);
        spinner.setEditable(true);
        spinner.setPrefWidth(width);
        spinner.setMinWidth(width);
        spinner.setMaxWidth(width);

        spinner.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                spinner.increment(0);
            }
        });
        return spinner;
    }

    private void setupNoteComboBox(ComboBox<Integer> box) {
        for (int i = 1; i < XF_NOTES.length; i++) {
            box.getItems().add(i);
        }
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer index) {
                return (index != null && index >= 1 && index < XF_NOTES.length) ? XF_NOTES[index] : "";
            }
            @Override
            public Integer fromString(String string) {
                return DEFAULT_NOTE_INDEX;
            }
        });
    }

    private void setupAccidentalComboBox(ComboBox<Integer> box) {
        for (int i = 0; i < XF_ACCIDENTALS.length; i++) {
            box.getItems().add(i);
        }
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer index) {
                if (index == null || index < 0 || index >= XF_ACCIDENTALS.length) return "";
                return XF_ACCIDENTALS[index].isEmpty() ? "(natural)" : XF_ACCIDENTALS[index];
            }
            @Override
            public Integer fromString(String string) {
                return DEFAULT_ACCIDENTAL_INDEX;
            }
        });
    }

    private void setupChordTypeComboBox(ComboBox<Integer> box) {
        XF_CHORD_TYPES.keySet().stream()
                .sorted(Comparator.naturalOrder())
                .forEach(box.getItems()::add);

        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer key) {
                if (key == null) return "";
                String label = XF_CHORD_TYPES.getOrDefault(key, "");
                return label.isEmpty() ? "Maj" : label;
            }
            @Override
            public Integer fromString(String string) {
                return 0x00;
            }
        });
    }
    private void updateControlStates() {
        boolean isNoChord = chordTypeBox.getValue() != null && chordTypeBox.getValue() == NO_CHORD_TYPE;
        rootNoteBox.setDisable(isNoChord);
        rootAccBox.setDisable(isNoChord);
        slashBassCheck.setDisable(isNoChord);
        boolean bassEnabled = !isNoChord && slashBassCheck.isSelected();
        bassNoteBox.setDisable(!bassEnabled);
        bassAccBox.setDisable(!bassEnabled);
    }
    private void loadFromBytes(byte[] bytes) {
        int offset = -1;
        if (bytes.length >= 10 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0x7F) {
            offset = 6;
        } else if (bytes.length >= 7 && bytes[0] == 0x43 && bytes[1] == 0x7B && bytes[2] == 0x01) {
            offset = 3;
        }
        if (offset < 0) return;
        int cr = bytes[offset] & 0xFF;
        int ct = bytes[offset + 1] & 0xFF;
        int bn = bytes[offset + 2] & 0xFF;
        if (XF_CHORD_TYPES.containsKey(ct)) {
            chordTypeBox.setValue(ct);
        }
        if (cr != UNSPECIFIED) {
            int accIdx = (cr >> 4) & 0x07;
            int noteIdx = cr & 0x0F;
            if (accIdx < XF_ACCIDENTALS.length) rootAccBox.setValue(accIdx);
            if (noteIdx >= 1 && noteIdx < XF_NOTES.length) rootNoteBox.setValue(noteIdx);
        }
        if (bn != UNSPECIFIED) {
            slashBassCheck.setSelected(true);
            int accIdx = (bn >> 4) & 0x07;
            int noteIdx = bn & 0x0F;
            if (accIdx < XF_ACCIDENTALS.length) bassAccBox.setValue(accIdx);
            if (noteIdx >= 1 && noteIdx < XF_NOTES.length) bassNoteBox.setValue(noteIdx);
        } else {
            slashBassCheck.setSelected(false);
        }
    }
    private byte[] buildMetaEventBytes() {
        int ct = chordTypeBox.getValue();
        boolean isNoChord = (ct == NO_CHORD_TYPE);
        byte cr = isNoChord
                ? UNSPECIFIED
                : (byte) ((rootAccBox.getValue() << 4) | rootNoteBox.getValue());
        byte bn = (!isNoChord && slashBassCheck.isSelected())
                ? (byte) ((bassAccBox.getValue() << 4) | bassNoteBox.getValue())
                : UNSPECIFIED;
        byte bt = UNSPECIFIED;
        return new byte[]{
                (byte) 0xFF, 0x7F, 0x07,
                0x43, 0x7B, 0x01,
                cr, (byte) ct, bn, bt
        };
    }
    private void updatePreviews() {
        byte[] bytes = buildMetaEventBytes();
        StringBuilder hex = new StringBuilder();
        for (byte b : bytes) {
            hex.append(String.format("%02X ", b));
        }
        hexPreviewLabel.setText(hex.toString().trim());
        MbtPosition currentPos = new MbtPosition(
                measureSpinner.getValue(),
                beatSpinner.getValue(),
                tickSpinner.getValue()
        );
        int ct = chordTypeBox.getValue();
        if (ct == NO_CHORD_TYPE) {
            chordPreviewLabel.setText(currentPos + "  →  N.C.");
            return;
        }
        String rootStr = XF_NOTES[rootNoteBox.getValue()] + XF_ACCIDENTALS[rootAccBox.getValue()];
        String typeStr = XF_CHORD_TYPES.getOrDefault(ct, "");
        String bassStr = slashBassCheck.isSelected()
                ? "/" + XF_NOTES[bassNoteBox.getValue()] + XF_ACCIDENTALS[bassAccBox.getValue()]
                : "";
        chordPreviewLabel.setText(currentPos + "  →  " + rootStr + typeStr + bassStr);
    }
}