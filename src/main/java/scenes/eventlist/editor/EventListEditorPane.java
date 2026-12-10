package scenes.eventlist.editor;

import entity.midi.MidiFileInfo;
import entity.midi.MidiSequence;
import javafx.scene.layout.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.eventlist.EventListPane;
import util.midi.*;
import util.registry.Registry;

import javax.sound.midi.Sequence;
import java.io.File;

import static util.app.colors.ColorScheme.getColor;

public class EventListEditorPane extends GridPane {
    private static final Logger logger = LoggerFactory.getLogger(EventListEditorPane.class);

    public EventListEditorPane() {
        super();

        setId("EventListEditorPane");
    }

    private EventListPane parent;
    public  EventListEditorPane(EventListPane owner) {
        this();

        this.parent = owner;

        buildPane();
    }

    private FileHandlerPane fileHandlerPane;
    private FileInfoPane fileInfoPane;
    private FileEditorPane fileEditorPane;

    private void buildPane() {
        logger.debug("Building {}", getId());

        getChildren().clear();
        getRowConstraints().clear();
        getColumnConstraints().clear();

//        fileEditorPane = new FileEditorPane(this);
        fileHandlerPane = new FileHandlerPane(this);
        fileInfoPane = new FileInfoPane(this);
        fileEditorPane = new FileEditorPane(this);

        // Rij 0 (FileHandler): Neem de natuurlijke hoogte van de knoppen aan (COMPUTE_SIZE)
        RowConstraints rowFileHandler = new RowConstraints();
        rowFileHandler.setVgrow(Priority.NEVER);

// Rij 1 (FileInfo): Neem ook de natuurlijke hoogte aan
        RowConstraints rowFileInfo = new RowConstraints();
        rowFileInfo.setVgrow(Priority.NEVER);

// Rij 2 (FileEditor/Tabel): Eis álle resterende verticale ruimte op!
        RowConstraints rowFileEditor = new RowConstraints();
        rowFileEditor.setVgrow(Priority.ALWAYS);

        this.getRowConstraints().addAll(rowFileHandler, rowFileInfo, rowFileEditor);

        ColumnConstraints col = new ColumnConstraints();
        col.setPercentWidth(100);
        this.getColumnConstraints().add(col);

        // 5. Voeg de panes toe aan DEZE GridPane (node, columnIndex, rowIndex)
        this.add(fileHandlerPane, 0, 0);
        this.add(fileInfoPane, 0, 1);
        this.add(fileEditorPane, 0, 2);

        // 6. Optioneel: Dwing de subpanes om vertikaal mee te groeien binnen hun cel
        GridPane.setVgrow(fileHandlerPane, Priority.ALWAYS);
        GridPane.setVgrow(fileInfoPane, Priority.ALWAYS);
        GridPane.setVgrow(fileEditorPane, Priority.ALWAYS);

        logger.debug("Built {}", getId());
    }

    public void processFile (File midiFile) {
        MidiFileInfo midiFileInfo = MidiUtil.processMidiFile(midiFile);
        getFileInfoPane().setFilename(midiFileInfo.fileName());
        getFileInfoPane().setBPM(midiFileInfo.bpm());
        getFileInfoPane().setTimeSignature(midiFileInfo.timeSignature());
        getFileInfoPane().setDuration(midiFileInfo.duration());

        Sequence sequence = MidiUtil.getSequence();
        MidiFileProcessor.processMidi(sequence, midiFile.getName());

        getEventListPane().getEventListEditorPane().getFileEditorPane().setEventInfo(sequence, MidiFileProcessor.getEvents());
    }

    // ACCESSORS
    public EventListPane getEventListPane() {
        return parent;
    }

    public FileHandlerPane getFileHandlerPane() {
        return fileHandlerPane;
    }

    public FileInfoPane getFileInfoPane() {
        return fileInfoPane;
    }

    public FileEditorPane getFileEditorPane() {
        return fileEditorPane;
    }
}
