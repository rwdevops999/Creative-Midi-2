package scenes.eventlist.editor;

import entity.events.FilterBlock;
import entity.midi.MidiEventInfo;
import entity.voice.Patch;
import fx.dialog.DialogFactory;
import fx.dialog.EventDetailDialog;
import javafx.animation.AnimationTimer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.EventHandler;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.base.Base;
import scenes.base.BaseClosePane;
import util.app.AppInfo;
import util.app.colors.ColorScheme;
import util.device.DeviceScanner;
import util.midi.EventKeyType;
import util.midi.MidiWriter;

import javax.sound.midi.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.stream.Collectors;

import static util.Util.setPaneHeightAsPercentage;
import static util.Util.showSmallPaneBorder;
import static util.app.colors.ColorScheme.getColor;
import static util.midi.EventKeyType.META_CHORD_NAME;

public class FileEditorPane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(FileEditorPane.class);

    public FileEditorPane() {
        super();

        setId("EditorPane");
    }

    private EventListEditorPane parent;
    public FileEditorPane(EventListEditorPane owner) {
        this();

        showSmallPaneBorder(this, getColor("border", "green"));

        this.parent = owner;

        buildPane();
    }

    private final int[] columnSizes = {10,4,24,13,7,10,32};
    private TableView<MidiEventInfo> table;

    private FilterBlock filterBlock;

    private  void buildPane() {
        logger.debug("Building {}", getId());

        setStyle("-fx-font-size: 10px;");

        table = new TableView<>();
        table.setFixedCellSize(20.0);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        VBox.setVgrow(table, Priority.ALWAYS);
        table.setMaxHeight(Double.MAX_VALUE);

        createEventColumns(table);
        createContextMenu(table);

        getChildren().add(table);

        logger.debug("Built {}", getId());
    }

    private void setColumnSize(TableColumn column, int size) {
        double dsize = size / 100.0;
        column.prefWidthProperty().bind(table.widthProperty().multiply(dsize));
        column.minWidthProperty().bind(table.widthProperty().multiply(dsize));
    }

    private void createEventColumns(TableView<MidiEventInfo> table) {
        TableColumn<MidiEventInfo, String> mbtColumn = new TableColumn<>("MBT");
        setColumnSize(mbtColumn, columnSizes[0]);
        mbtColumn.setCellValueFactory(new PropertyValueFactory<>("mbtPosition"));
        mbtColumn.setCellFactory(column -> createStringTableCell());
        table.getColumns().add(mbtColumn);

        TableColumn<MidiEventInfo, Integer> channelColumn = new TableColumn<>("Ch");
        setColumnSize(channelColumn, columnSizes[1]);
        channelColumn.setCellValueFactory(new PropertyValueFactory<>("channel"));
        channelColumn.setCellFactory(column -> createIntegerTableCell());
        table.getColumns().add(channelColumn);

        TableColumn<MidiEventInfo, String> kindColumn = new TableColumn<>("Description");
        setColumnSize(kindColumn, columnSizes[2]);
        kindColumn.setCellValueFactory(new PropertyValueFactory<>("description"));
        kindColumn.setCellFactory(column -> createStringTableCell());
        table.getColumns().add(kindColumn);

        TableColumn<MidiEventInfo, String> data2Column = new TableColumn<>("Comment");
        setColumnSize(data2Column, columnSizes[3]);
        data2Column.setCellValueFactory(new PropertyValueFactory<>("comment"));
        data2Column.setCellFactory(column -> createStringTableCell());
        table.getColumns().add(data2Column);

        TableColumn<MidiEventInfo, Integer> dataColumn = new TableColumn<>("Value");
        setColumnSize(dataColumn, columnSizes[4]);
        dataColumn.setCellValueFactory(new PropertyValueFactory<>("value"));
        dataColumn.setCellFactory(column -> createIntegerTableCell());
        table.getColumns().add(dataColumn);

        TableColumn<MidiEventInfo, String> durationColumn = new TableColumn<>("Duration");
        setColumnSize(durationColumn, columnSizes[5]);
        durationColumn.setCellValueFactory(new PropertyValueFactory<>("duration"));
        durationColumn.setCellFactory(column -> createStringTableCell());
        table.getColumns().add(durationColumn);

        TableColumn<MidiEventInfo, String> messageColumn = new TableColumn<>("Message");
        setColumnSize(messageColumn, columnSizes[6]);
        messageColumn.setCellValueFactory(new PropertyValueFactory<>("message"));
        messageColumn.setCellFactory(column -> createStringTableCell());
        table.getColumns().add(messageColumn);
    }

    /**
     * Column display cells
     */
    private TableCell<MidiEventInfo, String> createStringTableCell() {
        return new TableCell<>() {
            // Create a single label reuse instance per cell container
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null) {
                    // Clear both text and graphic to prevent color bleed artifacts
                    setStyle("-fx-text-fill: black;");
                    setText(null);
                } else {
                    MidiEventInfo eventInfo = getTableRow() != null ? getTableRow().getItem() : null;

                    if (eventInfo != null) {
                        setText(item);
                        String hexColor = ColorScheme.toWebColor(eventInfo.getColor());
                        setStyle("-fx-text-fill: " + hexColor + ";");
                    } else {
                        setText(null);
                        setStyle("-fx-text-fill: black;");
                    }
                }
            }
        };
    }

    private TableCell<MidiEventInfo, Integer> createIntegerTableCell() {
        return new TableCell<MidiEventInfo, Integer>() {
            // Create a single label reuse instance per cell container
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null) {
                    // Clear both text and graphic to prevent color bleed artifacts
                    setStyle("-fx-text-fill: black;");
                    setText(null);
                } else {
                    MidiEventInfo eventInfo = getTableRow() != null ? getTableRow().getItem() : null;

                    if (eventInfo != null) {
                        setText(item.toString());
                        String hexColor = ColorScheme.toWebColor(eventInfo.getColor());
                        setStyle("-fx-text-fill: " + hexColor + ";");
                    } else {
                        setText(null);
                        setStyle("-fx-text-fill: black;");
                    }
                }
            }
        };
    }

    private final BooleanProperty contextMenuItemDisable = new SimpleBooleanProperty(true);
    private final BooleanProperty editChordMenuItemDisable = new SimpleBooleanProperty(true);

    private void createContextMenu(TableView<MidiEventInfo> table) {
        ContextMenu contextMenu = new ContextMenu();
        MenuItem deleteEvent = new MenuItem("Delete");
        deleteEvent.disableProperty().bindBidirectional(contextMenuItemDisable);
        deleteEvent.setOnAction(e -> {
            List<MidiEventInfo> selectedEvents = table.getSelectionModel().getSelectedItems();

            for (MidiEventInfo selectedEvent : selectedEvents) {
                deleteEvent(selectedEvent, currentSequence);
            }

            getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
            executeFiltering();

            AppInfo.INSTANCE.setMidifileChanged(true);

            midiFileHasChangedCallback();
        });
        contextMenu.getItems().add(deleteEvent);

        SeparatorMenuItem sep = new SeparatorMenuItem();
        contextMenu.getItems().add(sep);

        MenuItem infoEvent = new MenuItem("Info");
        infoEvent.disableProperty().bindBidirectional(contextMenuItemDisable);
        infoEvent.setOnAction(e -> {
            List<MidiEventInfo> selectedEvents = table.getSelectionModel().getSelectedItems();

            if (!selectedEvents.isEmpty()) {
                EventDetailDialog dialog = new EventDetailDialog(selectedEvents.get(0));
                dialog.showAndWait();
            }
        });
        contextMenu.getItems().add(infoEvent);

        Menu chordSubMenu = new Menu("Chord");
        chordSubMenu.disableProperty().bindBidirectional(contextMenuItemDisable);
        chordSubMenu.setOnAction(e -> {
    /*            List<MidiEventInfo> selectedEvents = table.getSelectionModel().getSelectedItems();

            if (!selectedEvents.isEmpty()) {
                EventDetailDialog dialog = new EventDetailDialog(selectedEvents.get(0));
                dialog.showAndWait();
            } */
        });

        chordSubMenu.setOnShowing(event -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            editChordMenuItemDisable.set(! META_CHORD_NAME.equals(selectedEvent.getEventEventKey()));
        });

        MenuItem addChordEvent = new MenuItem("Add");
//        chordEvent.disableProperty().bindBidirectional(contextMenuItemDisable);
        addChordEvent.setOnAction(e -> {
    /*            List<MidiEventInfo> selectedEvents = table.getSelectionModel().getSelectedItems();

            if (!selectedEvents.isEmpty()) {
                EventDetailDialog dialog = new EventDetailDialog(selectedEvents.get(0));
                dialog.showAndWait();
            } */
        });

        MenuItem editChordEvent = new MenuItem("Edit");
        editChordEvent.disableProperty().bindBidirectional(editChordMenuItemDisable);
        editChordEvent.setOnAction(e -> {
    /*            List<MidiEventInfo> selectedEvents = table.getSelectionModel().getSelectedItems();

            if (!selectedEvents.isEmpty()) {
                EventDetailDialog dialog = new EventDetailDialog(selectedEvents.get(0));
                dialog.showAndWait();
            } */
        });

        chordSubMenu.getItems().addAll(addChordEvent, editChordEvent);

        contextMenu.getItems().add(chordSubMenu);

        table.setContextMenu(contextMenu);
    }

    public void deleteEvent(MidiEventInfo eventInfoToDelete, Sequence activeSequence) {
        currentEvents.remove(eventInfoToDelete);

        MidiEvent targetEvent = eventInfoToDelete.getOriginalEvent();
        if (targetEvent == null || targetEvent.getMessage() == null) return;

        // 1. Always remove the exact original event first
        for (Track track : activeSequence.getTracks()) {
            if (track.remove(targetEvent)) {
                break;
            }
        }

        // 2. If it's a channel message, also clean up nearby MSB/LSB/PC events on that channel
        if (targetEvent.getMessage() instanceof ShortMessage targetSm) {
            int targetChannel = targetSm.getChannel();

            // Use the actual tick from the event, not a guessed multiplier
            long startTick = targetEvent.getTick();
            long endTickWindow = startTick + 5;

            for (Track track : activeSequence.getTracks()) {
                List<MidiEvent> eventsToRemove = new ArrayList<>();

                for (int i = 0; i < track.size(); i++) {
                    MidiEvent currentEvent = track.get(i);
                    long currentTick = currentEvent.getTick();

                    if (currentTick >= startTick && currentTick <= endTickWindow) {
                        if (currentEvent.getMessage() instanceof ShortMessage currentSm
                                && currentSm.getChannel() == targetChannel) {

                            int cmd = currentSm.getCommand();
                            boolean isMSB = (cmd == ShortMessage.CONTROL_CHANGE && currentSm.getData1() == 0);
                            boolean isLSB = (cmd == ShortMessage.CONTROL_CHANGE && currentSm.getData1() == 32);
                            boolean isPC  = (cmd == ShortMessage.PROGRAM_CHANGE);

                            if (isMSB || isLSB || isPC) {
                                eventsToRemove.add(currentEvent);
                            }
                        }
                    }
                }

                for (MidiEvent event : eventsToRemove) {
                    track.remove(event);
                }
            }
        }
    }

    private List<MidiEventInfo> currentEvents = new ArrayList<>();
    private Sequence currentSequence = null;
    public void setEventInfo(Sequence sequence, Queue<MidiEventInfo> events) {
        currentEvents = new ArrayList<>(events);
        currentSequence = sequence;

        // Pass this information also to the File Handling Pane (just in case for saving)

        getEventListEditorPane().getFileHandlerPane().setEventInfo(sequence, events);

        if (table != null) {
            executeFiltering();
        }
    }

    private void executeFiltering() {
        List<MidiEventInfo> filteredEvents = new ArrayList<>(currentEvents);

        if (! filteredEvents.isEmpty()) {
            if (filterBlock != null) {
                /*
                 * Filter on channels using the pattern
                 */
                if (filterBlock.getFilterChannels() != 0) {
                    int check = 0x1;
                    for (int i = 0; i < 16; i++) {
                        final int val = i+1;
                        boolean filterOut = (filterBlock.getFilterChannels() & check) != 0;
                        if (filterOut) {
                            filteredEvents = filteredEvents.stream().filter(e -> e.getChannel() == null || (e.getChannel() != val)).toList();
                        }

                        check <<= 1;
                    }
                }

                if (filterBlock.isFilterMidiOut()) {
                    filteredEvents = filteredEvents.stream().filter(e -> ! e.getRootEventKey().equals(EventKeyType.MIDI)).toList();
                } else {
                    List<EventKeyType> list = filterBlock.getEventsToFilter("midi");
                    if (! list.isEmpty()) {
                        filteredEvents = filteredEvents.stream().filter(e -> ! list.contains(e.getEventEventKey())).toList();
                    }
                }

                if (filterBlock.isFilterMetaOut()) {
                    filteredEvents = filteredEvents.stream().filter(e -> ! e.getRootEventKey().equals(EventKeyType.META)).toList();
                } else {
                    List<EventKeyType> list = filterBlock.getEventsToFilter("meta");
                    if (! list.isEmpty()) {
                        filteredEvents = filteredEvents.stream().filter(e -> ! list.contains(e.getEventEventKey())).toList();
                    }
                }

                if (filterBlock.isFilterSysexOut()) {
                    filteredEvents = filteredEvents.stream().filter(e -> ! e.getRootEventKey().equals(EventKeyType.SYSEX)).toList();
                } else {
                    List<EventKeyType> list = filterBlock.getEventsToFilter("sysex");
                    if (! list.isEmpty()) {
                        filteredEvents = filteredEvents.stream().filter(e -> ! list.contains(e.getEventEventKey())).toList();
                    }
                }
            }

            List<MidiEventInfo> sortedQueue = filteredEvents.stream()
                    .sorted(Comparator.comparing(MidiEventInfo::getMbtPosition)).toList();

            contextMenuItemDisable.set(filteredEvents.isEmpty());

            ObservableList<MidiEventInfo> data = FXCollections.observableArrayList(sortedQueue);
            table.getItems().clear();
            table.setItems(data);
            table.scrollTo(0);
        } else {
            table.getItems().clear();
            contextMenuItemDisable.set(true);
        }
    }

    public void filter(FilterBlock filterBlock) {
        this.filterBlock = filterBlock;

        executeFiltering();
    }

    private final EventHandler handler = event -> {
        if (AppInfo.INSTANCE.isMidifileChanged()) {
            if (DialogFactory.getInstance().renderConfirmationDialog("Midi File Changed", "Midi file has changed. Save?")) {
                getEventListEditorPane().getEventListPane().saveMidiFile();

                AppInfo.INSTANCE.setMidifileChanged(false);
            }
        }
    };

    private void midiFileHasChangedCallback() {
        Base base = (Base) AppInfo.INSTANCE.getSpa();
        BaseClosePane closePane = base.getClosePane();

        closePane.setActionHandler(handler);

        // Also activate the save button above
        getEventListEditorPane().getEventListPane().fileHasChanged();
    }

    private Task eventsPlayTask = null;

    public static double extractBpm(Sequence sequence) {
        final int SET_TEMPO = 0x51;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                MidiMessage message = event.getMessage();

                if (message instanceof MetaMessage meta && meta.getType() == SET_TEMPO) {
                    byte[] data = meta.getData();
                    if (data.length == 3) {
                        // Combine 3 bytes (big-endian) into microseconds per quarter note
                        int mpq = ((data[0] & 0xFF) << 16)
                                | ((data[1] & 0xFF) << 8)
                                | (data[2] & 0xFF);

                        if (mpq > 0) {
                            return 60_000_000.0 / mpq;
                        }
                    }
                }
            }
        }

        return 120.0;
    }

    private Sequencer sequencer = null;

    public boolean playMidi(boolean play) {
        boolean isPlaying = false;
        try {
            if (play) {
                sequencer = MidiSystem.getSequencer(false);
                sequencer.open();
                sequencer.getTransmitter().setReceiver(AppInfo.INSTANCE.getSelectedDevice().getReceiver());

                if (!sequencer.isRunning()) {
                    sequencer.setSequence(currentSequence);
                    sequencer.setTickPosition(0); // Reset to beginning
                    sequencer.start();
                    startHighlightTracker(table, currentEvents);
                    isPlaying = true;
                }
            } else {
                if (sequencer != null && sequencer.isRunning()) {
                    sequencer.stop();
                    MidiWriter.getInstance().reset(AppInfo.INSTANCE.getSelectedDevice());
                }
                stopHighlightTracker(table);
            }
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }

        return isPlaying;
    }

    private AnimationTimer highlightTimer;
    private int lastHighlightedIndex = -1;

    private void startHighlightTracker(TableView<MidiEventInfo> eventListView, List<MidiEventInfo> eventInfos) {
        // Ensure events are sorted by tick so we can scan forward efficiently
        eventInfos.sort(Comparator.comparingLong(info -> info.getOriginalEvent().getTick()));
        lastHighlightedIndex = -1;

        highlightTimer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (sequencer == null || !sequencer.isRunning()) {
                    return;
                }

                long currentTick = sequencer.getTickPosition();
                int activeIndex = findIndexForTick(eventInfos, currentTick);

                // Only update the UI when the active event actually changes
                if (activeIndex != -1 && activeIndex != lastHighlightedIndex) {
                    lastHighlightedIndex = activeIndex;
                    eventListView.getSelectionModel().select(activeIndex);
                    eventListView.scrollTo(activeIndex);
                }
            }
        };

        highlightTimer.start();
    }

    private int findIndexForTick(List<MidiEventInfo> eventInfos, long currentTick) {
        int start = Math.max(0, lastHighlightedIndex);
        int foundIndex = -1;

        for (int i = start; i < eventInfos.size(); i++) {
            long eventTick = eventInfos.get(i).getOriginalEvent().getTick();
            if (eventTick <= currentTick) {
                foundIndex = i;
            } else {
                // Since the list is sorted, we can stop as soon as we pass currentTick
                break;
            }
        }
        return foundIndex;
    }

    private void stopHighlightTracker(TableView<MidiEventInfo> table) {
        if (highlightTimer != null) {
            highlightTimer.stop();
            highlightTimer = null;
            table.getSelectionModel().clearSelection();
            table.getSelectionModel().select(lastHighlightedIndex);
        }
    }

    // ACCESSORS
    public EventListEditorPane getEventListEditorPane() {
        return parent;
    }
}
