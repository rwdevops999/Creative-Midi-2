package fx.dialog;

import entity.events.ChanneledEventResult;
import entity.events.EventMbtPosition;
import entity.events.PatchEventResult;
import entity.voice.Patch;
import fx.component.MbtSpinner;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;
import util.app.AppInfo;
import util.user.UserData;
import util.voice.VoiceFinder;

import java.util.ArrayList;

import static util.ui.UIUtil.createMbtSpinner;
import static util.ui.UIUtil.makeSearchable;

public class PatchDialog extends Dialog<PatchEventResult> {
    private final MbtSpinner mbtSpinner;

    private final Spinner<Integer> channelSpinner;
    private final CheckBox favoritesCheckBox;
    private final ComboBox<Patch> patchComboBox;

    private final Label previewLabel = new Label();
    private final Label hexPreviewLabel = new Label();

    /**
     * Creates a dialog for adding or editing a Patch Event (Bank Select MSB/LSB + Program Change).
     *
     * @param initialPos     Initial MBT position (from selected row or 1:1:0)
     * @param initialChannel 0-based MIDI channel (0..15)
     * @param initialPatch   Initially selected Patch (nullable)
     * @param patches        ObservableList of patches (you can mutate/swap this list externally)
     * @param beatsPerBar    Numerator of time signature
     * @param targetPpq      Target PPQ used by your event list
     * @param isEditMode     True when editing an existing patch event
     */
    public PatchDialog(
            EventMbtPosition initialPos,
            int initialChannel,
            Patch initialPatch,
            ObservableList<Patch> patches,
            int beatsPerBar,
            int targetPpq,
            boolean isEditMode
    ) {
        setTitle(isEditMode ? "Edit Patch Event" : "Add Patch Event");
        setHeaderText("Configure Bank Select & Program Change");

        mbtSpinner = new MbtSpinner(beatsPerBar, targetPpq, this::updatePreviews);
        patchComboBox = new ComboBox<>();
        patchComboBox.setEditable(true);

        ButtonType okButton = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(okButton, ButtonType.CANCEL);

        EventMbtPosition pos = (initialPos != null) ? initialPos : new EventMbtPosition(1, 1, 0);
        mbtSpinner.setMbtValue(pos.toString());

        // UI displays 1..16; internally converted to 0..15
        int safeDisplayChannel = Math.max(1, Math.min(16, initialChannel + 1));
        channelSpinner = createMbtSpinner(1, 16, safeDisplayChannel, 80);

        // Favorites checkbox
        favoritesCheckBox = new CheckBox("Favorites only");
        favoritesCheckBox.setOnAction(event -> {
            ObservableList<Patch> patchesList;
            if (favoritesCheckBox.isSelected()) {
                patchesList = FXCollections.observableArrayList(UserData.getInstance().getFavorites());
            } else {
                patchesList = FXCollections.observableArrayList(VoiceFinder.getAllPatches());
            }
            patchComboBox.setItems(patchesList);
            patchComboBox.getSelectionModel().selectFirst();
            makeSearchable(
                    patchComboBox,
                    patchesList,
                    patch -> patch.getName() // or e.g. String.format("%s (%d/%d/%d)", patch.getName(), patch.getMsb(), patch.getLsb(), patch.getPc())
            );
        });

        // Patch ComboBox rendering only Patch#getName()
        patchComboBox.setMaxWidth(Double.MAX_VALUE);
        patchComboBox.setPromptText("Select a patch...");
        if (patches != null) {
            patchComboBox.setItems(patches);
            makeSearchable(
                    patchComboBox,
                    patches,
                    patch -> patch.getName() // or e.g. String.format("%s (%d/%d/%d)", patch.getName(), patch.getMsb(), patch.getLsb(), patch.getPc())
            );

        }
        configurePatchComboRendering();

        if (initialPatch != null) {
            patchComboBox.setValue(initialPatch);
        } else if (patches != null && !patches.isEmpty()) {
            patchComboBox.getSelectionModel().selectFirst();
        }

        // Disable OK button if no patch is selected
        Button okBtnNode = (Button) getDialogPane().lookupButton(okButton);
        okBtnNode.disableProperty().bind(patchComboBox.valueProperty().isNull());

        // Listeners for live preview
        channelSpinner.valueProperty().addListener((obs, o, n) -> updatePreviews());
        patchComboBox.valueProperty().addListener((obs, o, n) -> updatePreviews());

        // Layout matching VolumeDialog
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

        grid.add(new Label("Score Position:"), 0, 0);
        grid.add(mbtSpinner, 1, 0, 2, 1);

        grid.add(new Separator(), 0, 1, 3, 1);

        grid.add(new Label("Channel (1-16):"), 0, 2);
        grid.add(channelSpinner, 1, 2);

        grid.add(new Label("Filter:"), 0, 3);
        grid.add(favoritesCheckBox, 1, 3, 2, 1);

        grid.add(new Label("Patch:"), 0, 4);
        grid.add(patchComboBox, 1, 4, 2, 1);

        grid.add(new Separator(), 0, 5, 3, 1);

        grid.add(new Label("Preview:"), 0, 6);
        previewLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");
        grid.add(previewLabel, 1, 6, 2, 1);

        grid.add(new Label("MIDI Hex:"), 0, 7);
        hexPreviewLabel.setStyle("-fx-font-family: 'Monospaced'; -fx-font-weight: bold;");
        hexPreviewLabel.setMinWidth(Region.USE_PREF_SIZE);
        grid.add(hexPreviewLabel, 1, 7, 2, 1);

        getDialogPane().setContent(grid);
        updatePreviews();

        setResultConverter(button -> {
            if (button == okButton) {
                EventMbtPosition finalPos = getEffectivePosition();
                int midiChannel = channelSpinner.getValue() - 1;
                Patch selectedPatch = patchComboBox.getValue();
                String hex = buildPatchHex(midiChannel, selectedPatch);
                return new PatchEventResult(finalPos, midiChannel, selectedPatch, hex);
            }
            return null;
        });
    }

    private void configurePatchComboRendering() {
        patchComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Patch patch) {
                return (patch == null || patch.getName() == null) ? "" : patch.getName();
            }

            @Override
            public Patch fromString(String string) {
                return patchComboBox.getItems().stream()
                        .filter(p -> p.getName() != null && p.getName().equals(string))
                        .findFirst()
                        .orElse(null);
            }
        });

        patchComboBox.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Patch item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getName());
            }
        });
    }

    private EventMbtPosition getEffectivePosition() {
        return mbtSpinner.getEventMbtPosition();
    }

    /**
     * Builds hex for Bank Select MSB (CC 00), Bank Select LSB (CC 32 / 0x20), and Program Change (0xC0).
     */
    private String buildPatchHex(int midiChannel, Patch patch) {
        if (patch == null) {
            return "--";
        }
        int ch = midiChannel & 0x0F;
        StringBuilder sb = new StringBuilder();

        if (patch.getMsb() != null) {
            sb.append(String.format("%02X 00 %02X", 0xB0 | ch, patch.getMsb() & 0x7F));
        }
        if (patch.getLsb() != null) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append(String.format("%02X 20 %02X", 0xB0 | ch, patch.getLsb() & 0x7F));
        }
        if (patch.getPc() != null) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append(String.format("%02X %02X", 0xC0 | ch, patch.getPc() & 0x7F));
        }

        return sb.isEmpty() ? "--" : sb.toString();
    }

    private void updatePreviews() {
        EventMbtPosition effectivePos = getEffectivePosition();
        int displayChannel = channelSpinner.getValue();
        int midiChannel = displayChannel - 1;
        Patch patch = patchComboBox.getValue();

        if (patch == null) {
            previewLabel.setText(String.format("%s  →  Ch %d  |  No patch", effectivePos, displayChannel));
            hexPreviewLabel.setText("--");
            return;
        }

        previewLabel.setText(String.format(
                "%s  →  Ch %d  |  %s (MSB %s, LSB %s, PC %s)",
                effectivePos,
                displayChannel,
                patch.getName(),
                patch.getMsb() != null ? patch.getMsb() : "-",
                patch.getLsb() != null ? patch.getLsb() : "-",
                patch.getPc() != null ? patch.getPc() : "-"
        ));
        hexPreviewLabel.setText(buildPatchHex(midiChannel, patch));
    }

    // --- Accessors so you can populate/filter the ComboBox externally ---

    public CheckBox getFavoritesCheckBox() {
        return favoritesCheckBox;
    }

    public ComboBox<Patch> getPatchComboBox() {
        return patchComboBox;
    }
}
