package fx.dialog;

import entity.events.ChordMbtPosition;
import entity.events.ChordResult;
import entity.events.CueResult;
import entity.midi.MbtPosition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;
import util.convertors.SysexToHexStringConvertor;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;

import static util.Constants.*;
import static util.midi.eventprocessors.MetaProcessor.decodeXfChord;

public class CueDialog extends Dialog<CueResult> {
    private final Spinner<Integer> measureSpinner;
    private final Spinner<Integer> beatSpinner;
    private final Spinner<Integer> tickSpinner;
    private final CheckBox oneMeasureEarlyCheck = new CheckBox("Place 1 measure earlier (for Next-Measure switch)");

    private final ComboBox<String> presetBox = new ComboBox<>();
    private final TextField customTextField = new TextField();

    private final Label previewLabel = new Label();
    private final Label hexPreviewLabel = new Label();

    /**
     * Creates a dialog for adding or editing a Registration Lyric Cue (FF 05).
     *
     * @param initialPos      Initial MBT position (from selected row or 1:1:0)
     * @param existingText    Existing lyric text when editing (null when adding)
     * @param beatsPerBar     Numerator of time signature
     * @param targetPpq       Target PPQ used by your event list
     * @param defaultEarly    True to check "1 measure earlier" by default (handy when reading target measure from score)
     */
    public CueDialog(
            ChordMbtPosition initialPos,
            String existingText,
            int beatsPerBar,
            int targetPpq,
            boolean defaultEarly
    ) {
        setTitle("Registration Lyric Cue");
        setHeaderText("Configure Registration Pedal Cue (Lyric FF 05)");

        ButtonType okButton = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(okButton, ButtonType.CANCEL);

        ChordMbtPosition pos = (initialPos != null) ? initialPos : new ChordMbtPosition(1, 1, 0);

        measureSpinner = createMbtSpinner(1, 9999, pos.measure(), 90);
        beatSpinner    = createMbtSpinner(1, Math.max(1, beatsPerBar), pos.beat(), 80);
        tickSpinner    = createMbtSpinner(0, Math.max(0, targetPpq - 1), pos.tick(), 95);

        oneMeasureEarlyCheck.setSelected(defaultEarly);

        // Registration presets [R1] .. [R8] + Custom
        presetBox.getItems().addAll(
                "[R1]", "[R2]", "[R3]", "[R4]",
                "[R5]", "[R6]", "[R7]", "[R8]",
                "(R1)", "(R2)", "(R3)", "(R4)",
                "(R5)", "(R6)", "(R7)", "(R8)",
                "Custom..."
        );
        presetBox.setValue("[R1]");
        customTextField.setPromptText("Enter custom cue text");
        customTextField.setDisable(true);

        if (existingText != null && !existingText.isBlank()) {
            String trimmed = existingText.trim();
            if (presetBox.getItems().contains(trimmed)) {
                presetBox.setValue(trimmed);
            } else {
                presetBox.setValue("Custom...");
                customTextField.setText(trimmed);
                customTextField.setDisable(false);
            }
        }

        // Listeners
        measureSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        beatSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        tickSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        oneMeasureEarlyCheck.selectedProperty().addListener((obs, o, n) -> updatePreviews());

        presetBox.setOnAction(e -> {
            boolean isCustom = "Custom...".equals(presetBox.getValue());
            customTextField.setDisable(!isCustom);
            if (isCustom) {
                customTextField.requestFocus();
            }
            updatePreviews();
        });
        customTextField.textProperty().addListener((obs, o, n) -> updatePreviews());

        // Layout
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 20, 10, 20));
        grid.setMaxWidth(Double.MAX_VALUE);

        ColumnConstraints col0 = new ColumnConstraints();
        ColumnConstraints col1 = new ColumnConstraints();
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setHgrow(Priority.ALWAYS);
        col2.setFillWidth(true);
        grid.getColumnConstraints().addAll(col0, col1, col2);

        HBox mbtBox = new HBox(5,
                measureSpinner, new Label(":"),
                beatSpinner, new Label(":"),
                tickSpinner
        );
        mbtBox.setAlignment(Pos.CENTER_LEFT);
        mbtBox.setMinWidth(Region.USE_PREF_SIZE);

        grid.add(new Label("Score Position:"), 0, 0);
        grid.add(mbtBox, 1, 0, 2, 1);

        grid.add(oneMeasureEarlyCheck, 1, 1, 2, 1);

        grid.add(new Separator(), 0, 2, 3, 1);

        grid.add(new Label("Registration:"), 0, 3);
        grid.add(presetBox, 1, 3);
        grid.add(customTextField, 2, 3);

        grid.add(new Separator(), 0, 4, 3, 1);

        grid.add(new Label("Preview:"), 0, 5);
        previewLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        grid.add(previewLabel, 1, 5, 2, 1);

        grid.add(new Label("MIDI Hex:"), 0, 6);
        hexPreviewLabel.setStyle("-fx-font-family: 'Monospaced'; -fx-font-weight: bold;");
        hexPreviewLabel.setMinWidth(Region.USE_PREF_SIZE);
        grid.add(hexPreviewLabel, 1, 6, 2, 1);

        getDialogPane().setContent(grid);
        updatePreviews();

        setResultConverter(button -> {
            if (button == okButton) {
                ChordMbtPosition finalPos = getEffectivePosition();
                String lyricText = getFormattedLyricText();
                byte[] payload = lyricText.getBytes(StandardCharsets.ISO_8859_1);
                String hex = buildFullMetaHex(payload);
                return new CueResult(finalPos, lyricText.trim(), payload, hex);
            }
            return null;
        });
    }

    private ChordMbtPosition getEffectivePosition() {
        int measure = measureSpinner.getValue();
        if (oneMeasureEarlyCheck.isSelected() && measure > 1) {
            measure -= 1;
        }
        return new ChordMbtPosition(measure, beatSpinner.getValue(), tickSpinner.getValue());
    }

    private String getFormattedLyricText() {
        String raw = "Custom...".equals(presetBox.getValue())
                ? customTextField.getText().trim()
                : presetBox.getValue();
        if (raw.isEmpty()) raw = "[R1]";
        // Trailing space ensures Yamaha PSR-SX600 separates consecutive cues cleanly on Score
        return raw.endsWith(" ") ? raw : raw + " ";
    }

    private String buildFullMetaHex(byte[] payload) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("FF 05 %02X ", payload.length));
        for (byte b : payload) {
            sb.append(String.format("%02X ", b));
        }
        return sb.toString().stripTrailing();
    }

    private void updatePreviews() {
        ChordMbtPosition effectivePos = getEffectivePosition();
        String lyricText = getFormattedLyricText();
        byte[] payload = lyricText.getBytes(StandardCharsets.ISO_8859_1);

        previewLabel.setText(effectivePos + "  →  " + lyricText.trim());
        hexPreviewLabel.setText(buildFullMetaHex(payload));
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
}