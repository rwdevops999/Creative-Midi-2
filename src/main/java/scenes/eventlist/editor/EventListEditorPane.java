package scenes.eventlist.editor;

import entity.midi.MidiFileInfo;
import javafx.scene.layout.*;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.eventlist.EventListPane;
import util.keyboards.yamaha.KbUtil;
import util.midi.*;

import javax.sound.midi.*;
import java.io.File;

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

    @Getter
    private FileHandlerPane fileHandlerPane;
    @Getter
    private FileInfoPane fileInfoPane;
    @Getter
    private FileEditorPane fileEditorPane;

    private void buildPane() {
        logger.debug("Building {}", getId());

        getChildren().clear();
        getRowConstraints().clear();
        getColumnConstraints().clear();

        fileHandlerPane = new FileHandlerPane(this);
        fileInfoPane = new FileInfoPane(this);
        fileEditorPane = new FileEditorPane(this);

        RowConstraints rowFileHandler = new RowConstraints();
        rowFileHandler.setVgrow(Priority.NEVER);

        RowConstraints rowFileInfo = new RowConstraints();
        rowFileInfo.setVgrow(Priority.NEVER);

        RowConstraints rowFileEditor = new RowConstraints();
        rowFileEditor.setVgrow(Priority.ALWAYS);

        this.getRowConstraints().addAll(rowFileHandler, rowFileInfo, rowFileEditor);

        ColumnConstraints col = new ColumnConstraints();
        col.setPercentWidth(100);
        this.getColumnConstraints().add(col);

        this.add(fileHandlerPane, 0, 0);
        this.add(fileInfoPane, 0, 1);
        this.add(fileEditorPane, 0, 2);

        GridPane.setVgrow(fileHandlerPane, Priority.ALWAYS);
        GridPane.setVgrow(fileInfoPane, Priority.ALWAYS);
        GridPane.setVgrow(fileEditorPane, Priority.ALWAYS);

        logger.debug("Built {}", getId());
    }

    public void processFile (File midiFile, int octaveOffset) {

        MidiFileInfo midiFileInfo = MidiUtil.processMidiFile(midiFile, octaveOffset);
        assert midiFileInfo != null;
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

}
