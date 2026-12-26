package scenes.eventlist;

import entity.events.FilterBlock;
import javafx.scene.layout.*;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.eventlist.editor.EventListEditorPane;
import scenes.eventlist.filter.EventListFilterPane;
import util.user.UserData;

import javax.sound.midi.Sequence;

import static util.Util.setPaneBackground;

@Getter
public class EventListPane extends GridPane {
    private static final Logger logger = LoggerFactory.getLogger(EventListPane.class);

//    private FilterBlock filterBlock = new FilterBlock();
    private FilterBlock filterBlock = UserData.getInstance().getFilterBlock();

    public EventListPane() {
        super();

        setId("EventListPane");

        ColumnConstraints colEditor = new ColumnConstraints();
        colEditor.setPercentWidth(70);

        // 2. Define the 30% column for the filter
        ColumnConstraints colFilter = new ColumnConstraints();
        colFilter.setPercentWidth(30);

        // Add constraints to this (the parent, which now extends GridPane)
        this.getColumnConstraints().addAll(colEditor, colFilter);

        RowConstraints rowConstraints = new RowConstraints();
        rowConstraints.setPercentHeight(100); // Forces the row to fill the parent height
        this.getRowConstraints().add(rowConstraints);

        setPaneBackground(this);

        buildPane();
    }

    // ACCESSORS
    private EventListEditorPane eventListEditorPane;
    private EventListFilterPane eventListFilterPane;

    private void buildPane() {
        logger.debug("Building {}", getId());

        eventListEditorPane = new EventListEditorPane(this);
        eventListFilterPane = new EventListFilterPane(this);

        add(eventListEditorPane, 0, 0);
        add(eventListFilterPane, 1, 0);

        logger.debug("Built {}", getId());
    }

    /*
     * Functionality starts here
     */
    public void setFilterMidiOut(boolean filterOut) {
        filterBlock.setFilterMidiOut(filterOut);
        UserData.getInstance().putEventSwitch(UserData.MIDI_EVENTS, !filterOut);

        handleFiltering();
    }

    public void setFilterMetaOut(boolean filterOut) {
        filterBlock.setFilterMetaOut(filterOut);
        UserData.getInstance().putEventSwitch(UserData.META_EVENTS, !filterOut);

        handleFiltering();
    }

    public void setFilterSysexOut(boolean filterOut) {
        filterBlock.setFilterSysexOut(filterOut);
        UserData.getInstance().putEventSwitch(UserData.SYSEX_EVENTS, !filterOut);

        handleFiltering();
    }

    public void setFilterChannels(int filterChannels) {
        filterBlock.setFilterChannels(filterChannels);
        UserData.getInstance().setChannelFilter(filterChannels);

        handleFiltering();
    }

    public void setFilterBlock(FilterBlock fb) {
        filterBlock = fb;

        handleFiltering();
    }

    private void handleFiltering() {
        getEventListEditorPane().getFileEditorPane().filter(filterBlock);
    }

    public void updateSequence(Sequence sequence) {
        getEventListEditorPane().getFileHandlerPane().updateSequence(sequence);
    }

    public void fileHasChanged() {
        getEventListEditorPane().getFileHandlerPane().setFileHasChanged();
    }

    public void saveMidiFile() {
        getEventListEditorPane().getFileHandlerPane().handleSaveFile();
    }

}
