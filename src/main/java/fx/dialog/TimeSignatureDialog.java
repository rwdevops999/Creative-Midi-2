package fx.dialog;

import entity.events.EventMbtPosition;
import entity.events.EventResult;
import fx.component.MbtSpinner;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;
import util.convertors.SysexToHexStringConvertor;

public class TimeSignatureDialog extends Dialog<EventResult> {

    private static final int DEFAULT_NUMERATOR = 4;
    private static final int DEFAULT_DENOMINATOR_POWER = 2; // 2^2 = 4 (quarter note)
    private static final int DEFAULT_CLOCKS_PER_CLICK = 24; // 0x18
    private static final int DEFAULT_32NDS_PER_QUARTER = 8; // 0x08

    private final MbtSpinner mbtSpinner;

    private final Spinner<Integer> numeratorSpinner = new Spinner<>(1, 32, DEFAULT_NUMERATOR);
    private final ComboBox<Integer> denominatorBox = new ComboBox<>();
    private final Spinner<Integer> clocksSpinner = new Spinner<>(1, 255, DEFAULT_CLOCKS_PER_CLICK);
    private final Spinner<Integer> thirtySecondsSpinner = new Spinner<>(1, 64, DEFAULT_32NDS_PER_QUARTER);

    private final Label signaturePreviewLabel = new Label();
    private final Label hexPreviewLabel = new Label();

    /**
     * Creates a new dialog at 1:1:000 with 4/4 time (480 PPQ defaults).
     */
    public TimeSignatureDialog() {
        this(new EventMbtPosition(1, 1, 0), null, 4, 480);
    }

    /**
     * Creates a dialog initialized with an MBT position and optional existing time signature bytes.
     *
     * @param initialPos    Initial Measure:Beat:Tick position
     * @param existingBytes Optional 7-byte meta-event (FF 58 04 nn dd cc bb) or 4-byte payload
     * @param beatsPerBar   Current numerator of time signature at this position
     * @param ticksPerBeat  MIDI resolution / PPQ (e.g., 480 or 960)
     */
    public TimeSignatureDialog(EventMbtPosition initialPos, byte[] existingBytes, int beatsPerBar, int ticksPerBeat) {
        setTitle("MIDI Time Signature Event");
        setHeaderText("Configure Time Signature Position & Meter");

        mbtSpinner = new MbtSpinner(beatsPerBar, ticksPerBeat, this::updatePreviews);

        ButtonType okButton = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(okButton, ButtonType.CANCEL);

        EventMbtPosition pos = (initialPos != null) ? initialPos : new EventMbtPosition(1, 1, 0);
        mbtSpinner.setMbtValue(pos.toString());

        setupDenominatorComboBox(denominatorBox);
        numeratorSpinner.setEditable(true);
        clocksSpinner.setEditable(true);
        thirtySecondsSpinner.setEditable(true);

        // Default values: 4/4, 24 MIDI clocks, 8 32nd-notes
        numeratorSpinner.getValueFactory().setValue(DEFAULT_NUMERATOR);
        denominatorBox.setValue(DEFAULT_DENOMINATOR_POWER);
        clocksSpinner.getValueFactory().setValue(DEFAULT_CLOCKS_PER_CLICK);
        thirtySecondsSpinner.getValueFactory().setValue(DEFAULT_32NDS_PER_QUARTER);

        if (existingBytes != null) {
            loadFromBytes(existingBytes);
        }

        // Event listeners
        numeratorSpinner.valueProperty().addListener((obs, oldVal, newVal) -> updatePreviews());
        denominatorBox.setOnAction(e -> {
            updateDefaultClocksForDenominator();
            updatePreviews();
        });
        clocksSpinner.valueProperty().addListener((obs, oldVal, newVal) -> updatePreviews());
        thirtySecondsSpinner.valueProperty().addListener((obs, oldVal, newVal) -> updatePreviews());

        // Layout matching ChordMappingDialog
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
        grid.setMaxWidth(Double.MAX_VALUE);

        hexPreviewLabel.setMinWidth(Region.USE_PREF_SIZE);

        grid.add(new Label("Position (M:B:T):"), 0, 0);
        grid.add(mbtSpinner, 1, 0, 2, 1);

        grid.add(new Separator(), 0, 1, 3, 1);

        grid.add(new Label("Time Signature:"), 0, 2);
        grid.add(numeratorSpinner, 1, 2);
        grid.add(denominatorBox, 2, 2);

        grid.add(new Label("Clocks / Click:"), 0, 3);
        grid.add(clocksSpinner, 1, 3, 2, 1);

        grid.add(new Label("32nds / Quarter:"), 0, 4);
        grid.add(thirtySecondsSpinner, 1, 4, 2, 1);

        grid.add(new Separator(), 0, 5, 3, 1);

        grid.add(new Label("Preview:"), 0, 6);
        signaturePreviewLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        grid.add(signaturePreviewLabel, 1, 6, 2, 1);

        grid.add(new Label("MIDI Hex:"), 0, 7);
        hexPreviewLabel.setStyle("-fx-font-family: 'Monospaced'; -fx-font-weight: bold;");
        grid.add(hexPreviewLabel, 1, 7, 2, 1);

        getDialogPane().setContent(grid);

        updatePreviews();

        setResultConverter(button -> {
            if (button == okButton) {
                EventMbtPosition resultPos = mbtSpinner.getEventMbtPosition();
                byte[] bytes = buildMetaEventBytes();
                int num = bytes[3] & 0xFF;
                int den = 1 << (bytes[4] & 0xFF);
                String label = num + "/" + den;
                String hexString = SysexToHexStringConvertor.convertToHexString(bytes);
                return new EventResult(
                        resultPos,
                        bytes,
                        label,
                        hexString
                );
            }
            return null;
        });
    }

    /**
     * Populates denominator powers of 2: 0->1, 1->2, 2->4, 3->8, 4->16, 5->32.
     */
    private void setupDenominatorComboBox(ComboBox<Integer> box) {
        for (int power = 0; power <= 5; power++) {
            box.getItems().add(power);
        }
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer power) {
                if (power == null || power < 0 || power > 5) return "";
                return String.valueOf(1 << power);
            }

            @Override
            public Integer fromString(String string) {
                try {
                    int val = Integer.parseInt(string.trim());
                    return Integer.numberOfTrailingZeros(val);
                } catch (NumberFormatException e) {
                    return DEFAULT_DENOMINATOR_POWER;
                }
            }
        });
    }

    /**
     * Keeps MIDI clocks per metronome click aligned with the chosen beat unit
     * (e.g., 24 clocks for quarter note, 12 for eighth note, 48 for half note).
     */
    private void updateDefaultClocksForDenominator() {
        Integer power = denominatorBox.getValue();
        if (power == null) return;
        int clocks = switch (power) {
            case 0 -> 96; // whole note
            case 1 -> 48; // half note
            case 2 -> 24; // quarter note
            case 3 -> 12; // eighth note
            case 4 -> 6;  // sixteenth note
            case 5 -> 3;  // thirty-second note
            default -> DEFAULT_CLOCKS_PER_CLICK;
        };
        clocksSpinner.getValueFactory().setValue(clocks);
    }

    private void loadFromBytes(byte[] bytes) {
        int offset = -1;
        if (bytes.length >= 7 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0x58 && (bytes[2] & 0xFF) == 0x04) {
            offset = 3;
        } else if (bytes.length == 4) {
            offset = 0;
        }
        if (offset < 0) return;

        int num = bytes[offset] & 0xFF;
        int denPower = bytes[offset + 1] & 0xFF;
        int clocks = bytes[offset + 2] & 0xFF;
        int thirtySeconds = bytes[offset + 3] & 0xFF;

        numeratorSpinner.getValueFactory().setValue(num);
        if (denPower >= 0 && denPower <= 5) {
            denominatorBox.setValue(denPower);
        }
        clocksSpinner.getValueFactory().setValue(clocks);
        thirtySecondsSpinner.getValueFactory().setValue(thirtySeconds);
    }

    private byte[] buildMetaEventBytes() {
        int num = numeratorSpinner.getValue();
        int denPower = denominatorBox.getValue() != null ? denominatorBox.getValue() : DEFAULT_DENOMINATOR_POWER;
        int clocks = clocksSpinner.getValue();
        int thirtySeconds = thirtySecondsSpinner.getValue();

        return new byte[]{
                (byte) 0xFF, 0x58, 0x04,
                (byte) num,
                (byte) denPower,
                (byte) clocks,
                (byte) thirtySeconds
        };
    }

    private void updatePreviews() {
        byte[] bytes = buildMetaEventBytes();
        StringBuilder hex = new StringBuilder();
        for (byte b : bytes) {
            hex.append(String.format("%02X ", b));
        }
        hexPreviewLabel.setText(hex.toString().trim());

        int num = numeratorSpinner.getValue();
        int denPower = denominatorBox.getValue() != null ? denominatorBox.getValue() : DEFAULT_DENOMINATOR_POWER;
        int denominator = 1 << denPower;

        signaturePreviewLabel.setText(mbtSpinner.getMbtValue() + "  →  " + num + "/" + denominator);
    }
}
