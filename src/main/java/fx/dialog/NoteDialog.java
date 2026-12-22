package fx.dialog;

import entity.events.EventMbtPosition;
import entity.events.EventResult;
import entity.events.NoteEventResult;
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
import util.properties.AppProperties;

import java.util.stream.IntStream;

import static util.properties.PropertyKeys.BASE_OCTAVE;
import static util.ui.UIUtil.makeSearchable;

public class NoteDialog extends Dialog<NoteEventResult> {
    private MbtSpinner mbtSpinner;

    private static final String[] NOTE_NAMES = {
            "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    private final EventMbtPosition fixedPosition;
    private final int fixedChannel; // 0-based (0..15)
    private final int fixedVelocity;

    private final ComboBox<Integer> noteComboBox;
    private final Label previewLabel = new Label();
    private final Label hexPreviewLabel = new Label();

    public NoteDialog(
            EventMbtPosition initialPos,
            int initialChannel,
            int initialNote,
            int initialVelocity,
            int beatsPerBar,
            int targetPpq
    ) {
        this.fixedPosition = (initialPos != null) ? initialPos : new EventMbtPosition(1, 1, 0);
        this.fixedChannel = Math.max(0, Math.min(15, initialChannel));
        this.fixedVelocity = Math.max(0, Math.min(127, initialVelocity));

        setTitle("Edit Note Event");
        setHeaderText("Change Note Pitch (Velocity remains " + this.fixedVelocity + ")");

        mbtSpinner = new MbtSpinner(beatsPerBar, targetPpq, this::updatePreviews);

        ButtonType okButton = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(okButton, ButtonType.CANCEL);

        ObservableList<Integer> midiNotes = FXCollections.observableArrayList(
                IntStream.rangeClosed(0, 127).boxed().toList()
        );

        EventMbtPosition pos = (initialPos != null) ? initialPos : new EventMbtPosition(1, 1, 0);
        mbtSpinner.setMbtValue(pos.toString());

        noteComboBox = new ComboBox<>();
        noteComboBox.setEditable(true);
        noteComboBox.setMaxWidth(Double.MAX_VALUE);
        noteComboBox.setPromptText("Select a note...");
        noteComboBox.setItems(midiNotes);

        makeSearchable(
                noteComboBox,
                midiNotes,
                NoteDialog::formatMidiNoteWithNumber
        );
        configureNoteComboRendering();

        int safeInitialNote = Math.max(0, Math.min(127, initialNote));
        noteComboBox.setValue(safeInitialNote);

        Button okBtnNode = (Button) getDialogPane().lookupButton(okButton);
        okBtnNode.disableProperty().bind(noteComboBox.valueProperty().isNull());

        noteComboBox.valueProperty().addListener((obs, o, n) -> updatePreviews());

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

        grid.add(new Label("Position (M:B:T):"), 0, 0);
        grid.add(mbtSpinner, 1, 0, 2, 1);

        grid.add(new Separator(), 0, 1, 3, 1);

        grid.add(new Label("Channel (1-16):"), 0, 2);
        Label chValueLabel = new Label(String.valueOf(fixedChannel + 1));
        chValueLabel.setStyle("-fx-opacity: 0.75;");
        grid.add(chValueLabel, 1, 2);

        grid.add(new Label("Velocity:"), 0, 3);
        Label velValueLabel = new Label(fixedVelocity + " (unchanged)");
        velValueLabel.setStyle("-fx-opacity: 0.75;");
        grid.add(velValueLabel, 1, 3, 2, 1);

        grid.add(new Label("Note:"), 0, 4);
        grid.add(noteComboBox, 1, 4, 2, 1);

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
                Integer selectedNote = noteComboBox.getValue();
                if (selectedNote == null) return null;
                String hex = buildNoteHex(fixedChannel, selectedNote, fixedVelocity);
                return new NoteEventResult(finalPos, fixedChannel, selectedNote, fixedVelocity, hex);
            }
            return null;
        });
    }

    private EventMbtPosition getEffectivePosition() {
        return mbtSpinner.getEventMbtPosition();
    }

    /**
     * Note name only (e.g., "C#3") - matches your TableView Comment column.
     * Note: Yamaha convention is (note / 12) - 2 (60 = C3). Change - 2 to - 1 if your app uses 60 = C4.
     */
    public static String formatNoteNameOnly(int note) {
        int baseOctave = AppProperties.getInstance().getPropertyAsInteger(BASE_OCTAVE, 0);
        String name = NOTE_NAMES[note % 12];
        int octave = (note / 12) - 2 + baseOctave;
        return name + octave;
    }

    /**
     * Note name + MIDI number (e.g., "C#3 (49)") for the ComboBox dropdown.
     */
    public static String formatMidiNoteWithNumber(int note) {
        return String.format("%s (%d)", formatNoteNameOnly(note), note);
    }

    private void configureNoteComboRendering() {
        noteComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer note) {
                return (note == null) ? "" : formatMidiNoteWithNumber(note);
            }

            @Override
            public Integer fromString(String string) {
                if (string == null || string.isBlank()) return null;
                return noteComboBox.getItems().stream()
                        .filter(n -> formatMidiNoteWithNumber(n).equalsIgnoreCase(string.trim())
                                || formatNoteNameOnly(n).equalsIgnoreCase(string.trim()))
                        .findFirst()
                        .orElse(null);
            }
        });

        noteComboBox.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatMidiNoteWithNumber(item));
            }
        });
    }

    private String buildNoteHex(int midiChannel, int note, int velocity) {
        int ch = midiChannel & 0x0F;
        return String.format("%02X %02X %02X", 0x90 | ch, note & 0x7F, velocity & 0x7F);
    }

    private void updatePreviews() {
        int displayChannel = fixedChannel + 1;
        Integer note = noteComboBox.getValue();

        if (note == null) {
            previewLabel.setText(String.format("%s  →  Ch %d  |  No note", fixedPosition, displayChannel));
            hexPreviewLabel.setText("--");
            return;
        }

        previewLabel.setText(String.format(
                "%s  →  Ch %d  |  %s  |  Vel %d",
                fixedPosition,
                displayChannel,
                formatMidiNoteWithNumber(note),
                fixedVelocity
        ));
        hexPreviewLabel.setText(buildNoteHex(fixedChannel, note, fixedVelocity));
    }

    public ComboBox<Integer> getNoteComboBox() {
        return noteComboBox;
    }
}
