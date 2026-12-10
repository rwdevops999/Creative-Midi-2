package scenes.eventlist.editor;

import entity.events.ChordMbtPosition;
import entity.events.ChordResult;
import entity.events.FilterBlock;
import entity.midi.MidiEventInfo;
import fx.dialog.ChordMappingDialog;
import fx.dialog.CueDialog;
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
import util.midi.EventKeyType;
import util.midi.MidiHelper;
import util.midi.MidiTimingHelper;
import util.midi.MidiWriter;
import util.properties.AppProperties;

import javax.sound.midi.*;
import java.awt.Color;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

import static util.Util.setPaneHeightAsPercentage;
import static util.Util.showSmallPaneBorder;
import static util.app.colors.ColorScheme.getColor;
import static util.midi.EventKeyType.META_CHORD_NAME;
import static util.properties.PropertyKeys.TARGET_PPQ;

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
    private final BooleanProperty removeAllChordsMenuItemDisable = new SimpleBooleanProperty(true);
    private final BooleanProperty removeAllLyricsMenuItemDisable = new SimpleBooleanProperty(true);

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

        chordSubMenu.setOnShowing(event -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            editChordMenuItemDisable.set(! META_CHORD_NAME.equals(selectedEvent.getEventEventKey()));
        });

        MenuItem addChordEvent = new MenuItem("Add");
        addChordEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            openChordDialog(selectedEvent, false);
        });

        MenuItem editChordEvent = new MenuItem("Edit");
        editChordEvent.disableProperty().bindBidirectional(editChordMenuItemDisable);
        editChordEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            openChordDialog(selectedEvent, true);
        });

        MenuItem clearChordEvent = new MenuItem("Clear all");
        clearChordEvent.disableProperty().bindBidirectional(removeAllChordsMenuItemDisable);
        clearChordEvent.setOnAction(e -> {
            removeAllChordEvents();
        });

        chordSubMenu.getItems().addAll(addChordEvent, editChordEvent, clearChordEvent);

        contextMenu.getItems().add(chordSubMenu);

        Menu cueSubMenu = new Menu("Cue");
        cueSubMenu.disableProperty().bindBidirectional(contextMenuItemDisable);

        MenuItem addCueEvent = new MenuItem("Add cue");
        addCueEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            openCueDialog(selectedEvent, false);
        });

        MenuItem editCueEvent = new MenuItem("Edit cue");
        editCueEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            if (isLyricEvent(selectedEvent.getOriginalEvent())) {
                openCueDialog(selectedEvent, true);
            }
        });

        MenuItem clearLyricsEvent = new MenuItem("Clear lyrics");
        clearLyricsEvent.disableProperty().bindBidirectional(removeAllLyricsMenuItemDisable);
        clearLyricsEvent.setOnAction(e -> {
            removeAllLyricEvents();
        });

        cueSubMenu.getItems().addAll(addCueEvent, editCueEvent, clearLyricsEvent);
        contextMenu.getItems().add(cueSubMenu);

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

        removeAllChordsMenuItemDisable.set(! hasChordEvents(currentSequence));
        removeAllLyricsMenuItemDisable.set(! hasLyricEvents(currentSequence));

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

            Comparator<MidiEventInfo> comparator = Comparator
                    .comparingLong(MidiEventInfo::getTick)
                    .thenComparingInt(MidiEventInfo::getTrackId)
                    .thenComparingInt(info -> {
                        if (info.getRootEventKey() == null) return 99;
                        return switch (info.getRootEventKey()) {
                            case META  -> 0; // All Meta events before SysEx & Notes
                            case SYSEX -> 1;
                            case MIDI  -> 2;
                            default    -> 3;
                        };
                    })
                    .thenComparingInt(info -> {
                        if (info.getEventEventKey() == null) return 99;
                        return switch (info.getEventEventKey()) {
                            case META_MARKER             -> 0; // 1. Section Markers ("Intro A") always first
                            case META_LYRIC              -> 1; // 2. Registration Lyric Cues ("[R1]") right after Marker
                            case META_CHORD_NAME -> 2; // 3. Yamaha XF Chords ("G", "F#M7")
                            default                 -> 3; // 4. Other Meta/Channel events
                        };
                    })
                    .thenComparing(MidiEventInfo::getChannel, Comparator.nullsFirst(Integer::compareTo))
                    .thenComparing(MidiEventInfo::getMessage, Comparator.nullsLast(String::compareTo));

            List<MidiEventInfo> sortedQueue = filteredEvents.stream()
                    .sorted(comparator).toList();

          contextMenuItemDisable.set(filteredEvents.isEmpty());

            ObservableList<MidiEventInfo> data = FXCollections.observableArrayList(sortedQueue);
            table.setItems(data);
            table.refresh();
            table.scrollTo(0);
        } else {
            table.setItems(FXCollections.observableArrayList());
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
        if (play) {
            if (AppInfo.INSTANCE.getSelectedDevice() == null) {
                DialogFactory.getInstance().renderWarningDialog("No device selected");
            } else {
                sequencer = MidiHelper.getInstance().playSequence(AppInfo.INSTANCE.getSelectedDevice(), currentSequence);
                isPlaying = true;
                startHighlightTracker(table, currentEvents);
            }
        } else {
            MidiHelper.getInstance().stopSequence(AppInfo.INSTANCE.getSelectedDevice());
            stopHighlightTracker(table);
        }

        return isPlaying;
    }

    public void stopMidiTracking() {
        stopHighlightTracker(table);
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

    private static int getInitialBeatsPerBar(Sequence sequence) {
        if (sequence == null) return 4;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getMessage() instanceof MetaMessage meta && meta.getType() == 0x58) {
                    byte[] data = meta.getData();
                    if (data.length >= 1) {
                        return data[0] & 0xFF; // Numerator = beats per bar
                    }
                }
            }
        }
        return 4; // Standard MIDI default (4/4) when no 0x58 event exists
    }

    public static int getBeatsPerBarAtTick(Sequence sequence, long targetTick) {
        int beatsPerBar = 4;
        long latestTsTick = -1;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (event.getTick() > targetTick) {
                    break; // Track events are ordered by tick
                }

                if (event.getMessage() instanceof MetaMessage meta && meta.getType() == 0x58) {
                    byte[] data = meta.getData();
                    if (data.length >= 1 && event.getTick() >= latestTsTick) {
                        latestTsTick = event.getTick();
                        beatsPerBar = data[0] & 0xFF;
                    }
                }
            }
        }
        return beatsPerBar;
    }

    public void openChordDialog(MidiEventInfo selectedInfo, boolean isEditMode) {
        int targetPPQ   = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);
        int trackId     = (selectedInfo != null) ? selectedInfo.getTrackId() : 0;

        // 1. Determine initial MBT and existing bytes
        ChordMbtPosition initialPos = (selectedInfo != null && selectedInfo.getMbtPosition() != null)
                ? ChordMbtPosition.parse(selectedInfo.getMbtPosition())
                : new ChordMbtPosition(1, 1, 0);

        byte[] existingBytes = null;
        if (isEditMode && selectedInfo != null && selectedInfo.getOriginalEvent() != null
                && selectedInfo.getOriginalEvent().getMessage() instanceof MetaMessage meta) {
            existingBytes = meta.getData();
        }

        long refSeqTick = (selectedInfo != null && selectedInfo.getOriginalEvent() != null)
                ? selectedInfo.getOriginalEvent().getTick()
                : 0L;
        int beatsPerBar = getBeatsPerBarAtTick(currentSequence, refSeqTick);

        // 2. Open dialog
        ChordMappingDialog dialog = new ChordMappingDialog(initialPos, existingBytes, beatsPerBar, targetPPQ);

        dialog.showAndWait().ifPresent(result -> {
            try {
                ChordMbtPosition pos = result.position();

                long sequenceTick = MidiTimingHelper.mbtToSequenceTick(currentSequence, pos, targetPPQ);

                byte[] fullBytes = result.metaEventBytes();
                byte[] payload   = Arrays.copyOfRange(fullBytes, 3, fullBytes.length);

                Track targetTrack = currentSequence.getTracks()[trackId];

                if (isEditMode && selectedInfo != null) {
                    // --- EDIT IN PLACE (NO NEW ROW ADDED) ---
                    MidiEvent originalEvent = selectedInfo.getOriginalEvent();

                    if (originalEvent.getMessage() instanceof MetaMessage meta) {
                        meta.setMessage(0x7F, payload, payload.length);
                    }

                    // Only remove & re-add to Track if the tick actually changed
                    if (originalEvent.getTick() != sequenceTick) {
                        targetTrack.remove(originalEvent);
                        MidiEvent movedEvent = new MidiEvent(originalEvent.getMessage(), sequenceTick);
                        targetTrack.add(movedEvent);
                        selectedInfo.setOriginalEvent(movedEvent);
                    }

                    // Update existing MidiEventInfo fields directly
                    selectedInfo.setTick(sequenceTick);
                    selectedInfo.setMbtPosition(String.format("%03d:%d:%04d", pos.measure(), pos.beat(), pos.tick()));
                    selectedInfo.setDescription(result.chordName());
                    selectedInfo.setComment("XF Chord: " + result.chordName());
                    selectedInfo.setMessage(result.hexString());

                } else {
                    // --- ADD NEW EVENT ---
                    MetaMessage meta = new MetaMessage(0x7F, payload, payload.length);
                    MidiEvent newEvent = new MidiEvent(meta, sequenceTick);
                    targetTrack.add(newEvent);

                    MidiEventInfo newInfo = new MidiEventInfo("XF Chord");
                    newInfo.setRootEventKey(EventKeyType.META);
                    newInfo.setEventEventKey(META_CHORD_NAME);
                    newInfo.setTick(sequenceTick);
                    newInfo.setMbtPosition(String.format("%03d:%d:%04d", pos.measure(), pos.beat(), pos.tick()));
                    newInfo.setTrackId(trackId);
                    newInfo.setOriginalEvent(newEvent);
                    newInfo.setDescription(result.chordName());
                    newInfo.setComment("XF Chord: " + result.chordName());
                    newInfo.setMessage(result.hexString());
                    newInfo.setColor(getColor("meta"));

                    currentEvents.add(newInfo); // Add to your master list
                }

                // 3. Re-filter, re-sort, and refresh the TableView
                getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
                executeFiltering();

                AppInfo.INSTANCE.setMidifileChanged(true);

                midiFileHasChangedCallback();
            } catch (InvalidMidiDataException ex) {
                logger.error("Exception. CAUSE {}", ex.getMessage());
            }
        });
    }

    public static boolean isChordEvent(MidiEvent event) {
        if (event == null || !(event.getMessage() instanceof MetaMessage meta)) {
            return false;
        }
        if (meta.getType() != 0x7F) {
            return false;
        }
        byte[] data = meta.getData();
        return data.length >= 7
                && (data[0] & 0xFF) == 0x43
                && (data[1] & 0xFF) == 0x7B
                && (data[2] & 0xFF) == 0x01;
    }

    public void removeAllChordEvents() {
        if (currentSequence == null) return;

        // 1. Remove from every Track in the Sequence
        for (Track track : currentSequence.getTracks()) {
            List<MidiEvent> toRemove = new ArrayList<>();
            for (int i = 0; i < track.size(); i++) {
                MidiEvent event = track.get(i);
                if (isChordEvent(event)) {
                    toRemove.add(event);
                }
            }
            toRemove.forEach(track::remove);
        }

        // 2. Remove from your master List<MidiEventInfo>
        currentEvents.removeIf(info -> isChordEvent(info.getOriginalEvent()));

        // 3. Refresh TableView and disable the menu item
        executeFiltering();
        AppInfo.INSTANCE.setMidifileChanged(true);

        midiFileHasChangedCallback();

        removeAllChordsMenuItemDisable.set(true);
    }

    public boolean hasChordEvents(Sequence sequence) {
        if (sequence == null) return false;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (isChordEvent(track.get(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isLyricEvent(MidiEvent event) {
        return event != null
                && event.getMessage() instanceof MetaMessage meta
                && meta.getType() == 0x05;
    }

    public boolean hasLyricEvents(Sequence sequence) {
        if (sequence == null) return false;

        for (Track track : sequence.getTracks()) {
            for (int i = 0; i < track.size(); i++) {
                if (isLyricEvent(track.get(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    public void removeAllLyricEvents() {
        if (currentSequence == null) return;

        // 1. Remove from every Track in the Sequence (reverse loop prevents index shifting)
        for (Track track : currentSequence.getTracks()) {
            for (int i = track.size() - 1; i >= 0; i--) {
                MidiEvent event = track.get(i);
                if (isLyricEvent(event)) {
                    track.remove(event);
                }
            }
        }

        // 2. Remove from your master List<MidiEventInfo>
        currentEvents.removeIf(info -> isLyricEvent(info.getOriginalEvent()));

        // 3. Refresh TableView and disable the menu item
        executeFiltering();
        AppInfo.INSTANCE.setMidifileChanged(true);

        midiFileHasChangedCallback();

        removeAllLyricsMenuItemDisable.set(true);
    }

    public void openCueDialog(MidiEventInfo selectedInfo, boolean isEditMode) {
        if (currentSequence == null) return;

        int targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);
        int trackId   = (isEditMode && selectedInfo != null) ? selectedInfo.getTrackId() : 0;

        // 1. Determine initial MBT position and existing text (if editing)
        ChordMbtPosition initialPos = (selectedInfo != null && selectedInfo.getMbtPosition() != null)
                ? ChordMbtPosition.parse(selectedInfo.getMbtPosition())
                : new ChordMbtPosition(1, 1, 0);

        String existingText = null;
        if (isEditMode && selectedInfo != null && selectedInfo.getOriginalEvent() != null
                && selectedInfo.getOriginalEvent().getMessage() instanceof MetaMessage meta
                && meta.getType() == 0x05) {
            existingText = new String(meta.getData(), StandardCharsets.ISO_8859_1);
        }

        long refSeqTick = (selectedInfo != null && selectedInfo.getOriginalEvent() != null)
                ? selectedInfo.getOriginalEvent().getTick()
                : 0L;
        int beatsPerBar = getBeatsPerBarAtTick(currentSequence, refSeqTick);

        // 2. Open RegistrationCueDialog (default "1 measure earlier" to true only when adding)
        CueDialog dialog = new CueDialog(
                initialPos,
                existingText,
                beatsPerBar,
                targetPPQ,
                !isEditMode
        );

        dialog.showAndWait().ifPresent(result -> {
            try {
                ChordMbtPosition pos = result.position();
                long sequenceTick = MidiTimingHelper.mbtToSequenceTick(currentSequence, pos, targetPPQ);
                byte[] payload = result.metaPayload();

                Track targetTrack = currentSequence.getTracks()[trackId];

                if (isEditMode && selectedInfo != null) {
                    // --- EDIT IN PLACE ---
                    MidiEvent originalEvent = selectedInfo.getOriginalEvent();

                    if (originalEvent != null && originalEvent.getMessage() instanceof MetaMessage meta) {
                        meta.setMessage(0x05, payload, payload.length);
                    }

                    // Move event inside Track if its tick changed
                    if (originalEvent != null && originalEvent.getTick() != sequenceTick) {
                        targetTrack.remove(originalEvent);
                        MidiEvent movedEvent = new MidiEvent(originalEvent.getMessage(), sequenceTick);
                        targetTrack.add(movedEvent);
                        selectedInfo.setOriginalEvent(movedEvent);
                    }

                    // Update existing MidiEventInfo row directly
                    selectedInfo.setTick(sequenceTick);
                    selectedInfo.setMbtPosition(String.format("%03d:%d:%04d", pos.measure(), pos.beat(), pos.tick()));
                    selectedInfo.setDescription(result.cueText());
                    selectedInfo.setComment("Registration Cue: " + result.cueText());
                    selectedInfo.setMessage(result.hexString());

                } else {
                    // --- ADD NEW CUE ON TRACK 0 ---
                    MetaMessage lyricMeta = new MetaMessage(0x05, payload, payload.length);
                    MidiEvent newEvent = new MidiEvent(lyricMeta, sequenceTick);
                    targetTrack.add(newEvent);

                    MidiEventInfo newInfo = new MidiEventInfo("Lyric");
                    newInfo.setRootEventKey(EventKeyType.META);
                    newInfo.setEventEventKey(EventKeyType.META_CUE); // Adjust to your EventKeyType constant for 0x05
                    newInfo.setTick(sequenceTick);
                    newInfo.setMbtPosition(String.format("%03d:%d:%04d", pos.measure(), pos.beat(), pos.tick()));
                    newInfo.setTrackId(trackId);
                    newInfo.setOriginalEvent(newEvent);
                    newInfo.setDescription("Cue");
                    newInfo.setComment(result.cueText());
                    newInfo.setMessage(result.hexString());
                    newInfo.setColor(getColor("meta", "cue"));

                    currentEvents.add(newInfo);
                }

                // 3. Re-sort, refresh table, and update Remove All Lyrics menu state
                getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
                executeFiltering();

                AppInfo.INSTANCE.setMidifileChanged(true);

                midiFileHasChangedCallback();
                removeAllLyricsMenuItemDisable.set(!hasLyricEvents(currentSequence));

            } catch (InvalidMidiDataException ex) {
                logger.error("Exception. CAUSE {}", ex.getMessage());
            }
        });
    }

        // ACCESSORS
    public EventListEditorPane getEventListEditorPane() {
        return parent;
    }
}
