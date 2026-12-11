package fx.dialog;

import entity.events.ChanneledEventResult;
import entity.events.EventMbtPosition;
import entity.events.EventResult;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.nio.charset.StandardCharsets;

import static util.ui.UIUtil.createMbtSpinner;

public class VolumeDialog extends Dialog<ChanneledEventResult> {
    private final Spinner<Integer> measureSpinner;
    private final Spinner<Integer> beatSpinner;
    private final Spinner<Integer> tickSpinner;

    private final Spinner<Integer> channelSpinner;
    private final Spinner<Integer> volumeSpinner;

    private final Label previewLabel = new Label();
    private final Label hexPreviewLabel = new Label();

    /**
     * Creates a dialog for adding or editing a Volume Event (CC 7).
     *
     * @param initialPos      Initial MBT position (from selected row or 1:1:0)
     * @param initialChannel  0-based MIDI channel (0..15)
     * @param initialVolume   Volume value (0..127)
     * @param beatsPerBar     Numerator of time signature
     * @param targetPpq       Target PPQ used by your event list
     * @param isEditMode      True when editing an existing volume event
     */
    public VolumeDialog(
            EventMbtPosition initialPos,
            int initialChannel,
            int initialVolume,
            int beatsPerBar,
            int targetPpq,
            boolean isEditMode
    ) {
        setTitle(isEditMode ? "Edit Volume Event" : "Add Volume Event");
        setHeaderText("Configure Channel Volume (CC 07)");

        ButtonType okButton = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(okButton, ButtonType.CANCEL);

        EventMbtPosition pos = (initialPos != null) ? initialPos : new EventMbtPosition(1, 1, 0);

        measureSpinner = createMbtSpinner(1, 9999, pos.measure(), 90);
        beatSpinner    = createMbtSpinner(1, Math.max(1, beatsPerBar), Math.min(pos.beat(), Math.max(1, beatsPerBar)), 80);
        tickSpinner    = createMbtSpinner(0, Math.max(0, targetPpq - 1), pos.tick(), 95);

        // UI displays 1..16; internally converted to 0..15
        int safeDisplayChannel = Math.max(1, Math.min(16, initialChannel + 1));
        int safeVolume = Math.max(0, Math.min(127, initialVolume));

        channelSpinner = createMbtSpinner(1, 16, safeDisplayChannel, 80);
        volumeSpinner  = createMbtSpinner(0, 127, safeVolume, 90);

        // Listeners for live preview
        measureSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        beatSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        tickSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        channelSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        volumeSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());

        // Layout matching CueDialog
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

        grid.add(new Separator(), 0, 1, 3, 1);

        grid.add(new Label("Channel (1-16):"), 0, 2);
        grid.add(channelSpinner, 1, 2);

        grid.add(new Label("Volume (0-127):"), 0, 3);
        grid.add(volumeSpinner, 1, 3);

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
                EventMbtPosition finalPos = getEffectivePosition();
                int midiChannel = channelSpinner.getValue() - 1;
                int volume = volumeSpinner.getValue();
                String hex = buildVolumeHex(midiChannel, volume);
                return new ChanneledEventResult(finalPos, midiChannel, volume, hex);
            }
            return null;
        });
    }

    private EventMbtPosition getEffectivePosition() {
        return new EventMbtPosition(
                measureSpinner.getValue(),
                beatSpinner.getValue(),
                tickSpinner.getValue()
        );
    }

    private String buildVolumeHex(int midiChannel, int volume) {
        return String.format("%02X 07 %02X", 0xB0 | (midiChannel & 0x0F), volume & 0x7F);
    }

    private void updatePreviews() {
        EventMbtPosition effectivePos = getEffectivePosition();
        int displayChannel = channelSpinner.getValue();
        int midiChannel = displayChannel - 1;
        int volume = volumeSpinner.getValue();

        previewLabel.setText(String.format("%s  →  Ch %d  |  Vol %d", effectivePos, displayChannel, volume));
        hexPreviewLabel.setText(buildVolumeHex(midiChannel, volume));
    }

/*    private Spinner<Integer> createMbtSpinner(int min, int max, int initial, double width) {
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
    } */
}
