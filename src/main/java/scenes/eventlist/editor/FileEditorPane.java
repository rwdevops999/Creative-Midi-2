package scenes.eventlist.editor;

import entity.events.EventMbtPosition;
import entity.events.FilterBlock;
import entity.midi.MidiEventInfo;
import fx.dialog.*;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.base.Base;
import scenes.base.BaseClosePane;
import util.app.AppInfo;
import util.app.colors.ColorScheme;
import util.midi.EventKeyType;
import util.midi.MidiTimingHelper;
import util.midi.MidiUtil;
import util.midi.MultiMidiPlayer;
import util.properties.AppProperties;

import javax.sound.midi.*;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.function.Consumer;

import static util.Util.logException;
import static util.app.colors.ColorScheme.getColor;
import static util.midi.EventKeyType.*;
import static util.midi.MidiUtil.*;
import static util.properties.PropertyKeys.TARGET_PPQ;
import entity.voice.Patch;
import util.user.UserData;
import util.voice.VoiceFinder;

public class FileEditorPane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(FileEditorPane.class);

    private final MultiMidiPlayer midiPlayer = MultiMidiPlayer.getInstance();

    public FileEditorPane() {
        super();

        setId("EditorPane");
    }

    private EventListEditorPane parent;
    public FileEditorPane(EventListEditorPane owner) {
        this();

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

        createTableColumns(table);
        createContextMenu(table);
        createRowFactory(table);

        getChildren().add(table);

        logger.debug("Built {}", getId());
    }

    private void setColumnSize(TableColumn<?,?> column, int size) {
        double doubleSize = size / 100.0;
        column.prefWidthProperty().bind(table.widthProperty().multiply(doubleSize));
        column.minWidthProperty().bind(table.widthProperty().multiply(doubleSize));
    }

    private void createTableColumns(TableView<MidiEventInfo> table) {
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
        return new TableCell<>() {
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
    private final BooleanProperty removeAllVolumeMenuItemDisable = new SimpleBooleanProperty(true);
    private final BooleanProperty editCueMenuItemDisable = new SimpleBooleanProperty(true);
    private final BooleanProperty editVolumeMenuItemDisable = new SimpleBooleanProperty(true);
    private final BooleanProperty removeAllPatchesMenuItemDisable = new SimpleBooleanProperty(true);
    private final BooleanProperty editPatchMenuItemDisable = new SimpleBooleanProperty(true);

    private void createContextMenu(TableView<MidiEventInfo> table) {
        ContextMenu contextMenu = new ContextMenu();
        MenuItem deleteEvent = new MenuItem("Delete");
        deleteEvent.disableProperty().bindBidirectional(contextMenuItemDisable);
        deleteEvent.setOnAction(e -> {
            List<MidiEventInfo> selectedEvents = table.getSelectionModel().getSelectedItems();

            for (MidiEventInfo selectedEvent : selectedEvents) {
                deleteEvent(currentEvents, selectedEvent, currentSequence);
            }

            getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
            executeFiltering();

            AppInfo.INSTANCE.setMidiFileChanged(true);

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
                EventDetailDialog dialog = new EventDetailDialog(selectedEvents.getFirst());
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
        clearChordEvent.setOnAction(e -> removeAllChordEvents());

        chordSubMenu.getItems().addAll(addChordEvent, editChordEvent, clearChordEvent);

        contextMenu.getItems().add(chordSubMenu);

        Menu cueSubMenu = new Menu("Cue");
        cueSubMenu.disableProperty().bindBidirectional(contextMenuItemDisable);

        cueSubMenu.setOnShowing(event -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            editCueMenuItemDisable.set(! META_CUE.equals(selectedEvent.getEventEventKey()));
        });

        MenuItem addCueEvent = new MenuItem("Add");
        addCueEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            openCueDialog(selectedEvent, false);
        });

        MenuItem editCueEvent = new MenuItem("Edit");
        editCueEvent.disableProperty().bindBidirectional(editCueMenuItemDisable);
        editCueEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            if (isLyricEvent(selectedEvent.getOriginalEvent())) {
                openCueDialog(selectedEvent, true);
            }
        });

        MenuItem clearLyricsEvent = new MenuItem("Clear all");
        clearLyricsEvent.disableProperty().bindBidirectional(removeAllLyricsMenuItemDisable);
        clearLyricsEvent.setOnAction(e -> removeAllLyricEvents());

        cueSubMenu.getItems().addAll(addCueEvent, editCueEvent, clearLyricsEvent);
        contextMenu.getItems().add(cueSubMenu);

        Menu volumeSubMenu = new Menu("Volume");
        volumeSubMenu.disableProperty().bindBidirectional(contextMenuItemDisable);

        volumeSubMenu.setOnShowing(event -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            editVolumeMenuItemDisable.set(! MIDI_MAIN_VOLUME.equals(selectedEvent.getEventEventKey()));
        });

        MenuItem addVolumeEvent = new MenuItem("Add");
        addVolumeEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            openVolumeDialog(selectedEvent, false);
        });

        MenuItem editVolumeEvent = new MenuItem("Edit");
        editVolumeEvent.disableProperty().bindBidirectional(editVolumeMenuItemDisable);
        editVolumeEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            if (isVolumeEvent(selectedEvent.getOriginalEvent())) {
                openVolumeDialog(selectedEvent, true);
            }
        });

        MenuItem clearVolumeEvents = new MenuItem("Clear all");
        clearVolumeEvents.disableProperty().bindBidirectional(removeAllVolumeMenuItemDisable);
        clearVolumeEvents.setOnAction(e -> removeAllVolumeEvents());

        volumeSubMenu.getItems().addAll(addVolumeEvent, editVolumeEvent, clearVolumeEvents);
        contextMenu.getItems().add(volumeSubMenu);

        Menu patchSubMenu = new Menu("Patch");
        patchSubMenu.disableProperty().bindBidirectional(contextMenuItemDisable);

        patchSubMenu.setOnShowing(event -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            boolean isPatchRelated = MidiUtil.isPatchEvent(selectedEvent);
            editPatchMenuItemDisable.set(!isPatchRelated);
        });

        MenuItem addPatchEvent = new MenuItem("Add");
        addPatchEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            openPatchDialog(selectedEvent, false);
        });

        MenuItem editPatchEvent = new MenuItem("Edit");
        editPatchEvent.disableProperty().bindBidirectional(editPatchMenuItemDisable);
        editPatchEvent.setOnAction(e -> {
            MidiEventInfo selectedEvent = table.getSelectionModel().getSelectedItem();
            if (isPatchEvent(selectedEvent)) {
                openPatchDialog(selectedEvent, true);
            }
        });

        MenuItem clearPatchEvents = new MenuItem("Clear all");
        clearPatchEvents.disableProperty().bindBidirectional(removeAllPatchesMenuItemDisable);
        clearPatchEvents.setOnAction(e -> removeAllPatchEvents());

        patchSubMenu.getItems().addAll(addPatchEvent, editPatchEvent, clearPatchEvents);
        contextMenu.getItems().add(patchSubMenu);

        contextMenu.getItems().add(new SeparatorMenuItem());

        MenuItem exportEventsItem = new MenuItem("Export Events Table...");
        exportEventsItem.disableProperty().bindBidirectional(contextMenuItemDisable);
        exportEventsItem.setOnAction(e -> exportEventsTable());
        contextMenu.getItems().add(exportEventsItem);

        contextMenu.getItems().add(new SeparatorMenuItem());

        MenuItem cleanScoreNotesItem = new MenuItem("Clean Ch 1 Notes for Score");
        cleanScoreNotesItem.disableProperty().bindBidirectional(contextMenuItemDisable);
        cleanScoreNotesItem.setOnAction(e -> alignSongToBarOneAndCleanNotes());
        contextMenu.getItems().add(cleanScoreNotesItem);

        table.setContextMenu(contextMenu);
    }

    private void alignSongToBarOneAndCleanNotes() {
        if (currentSequence == null || currentSequence.getTracks().length == 0) {
            return;
        }

        try {
            int res = currentSequence.getResolution(); // e.g., 960 PPQ
            Track track0 = currentSequence.getTracks()[0];

            // 1. Read actual Time Signature at Tick 0 (default 4/4 if none present)
            int numerator = 4;
            int denominatorPower = 2; // 2^2 = 4 (quarter note)
            for (int i = 0; i < track0.size(); i++) {
                MidiEvent ev = track0.get(i);
                if (ev.getTick() == 0 && ev.getMessage() instanceof MetaMessage meta
                        && meta.getType() == 0x58 && meta.getData().length >= 2) {
                    numerator = meta.getData()[0] & 0xFF;
                    denominatorPower = meta.getData()[1] & 0xFF;
                    break;
                }
            }

            // Exact ticks in Bar 1 for ANY time signature (6/4 = 6 * res = 5,760; 4/4 = 4 * res = 3,840)
            long barOneTicks = (long) numerator * res * 4L / (1L << denominatorPower);
            long gridStep = res / 4; // 240 ticks (16th note at 960 PPQ)
            long snapTolerance = 15L;

            // 2. Remove SFF2 and SInt markers from Track 0
            for (int i = track0.size() - 1; i >= 0; i--) {
                MidiEvent ev = track0.get(i);
                if (ev.getMessage() instanceof MetaMessage meta && meta.getType() == 0x06) {
                    String text = new String(meta.getData(), StandardCharsets.ISO_8859_1);
                    if ("SFF2".equals(text) || "SInt".equals(text)) {
                        track0.remove(ev);
                    }
                }
            }

            // 3. Shift all events across all tracks backward by exact Bar 1 ticks
            for (Track track : currentSequence.getTracks()) {
                List<MidiEvent> shifted = new ArrayList<>(track.size());
                for (int i = 0; i < track.size(); i++) {
                    MidiEvent ev = track.get(i);
                    long newTick = Math.max(0L, ev.getTick() - barOneTicks);
                    long nearestGrid = Math.round((double) newTick / gridStep) * gridStep;
                    if (Math.abs(newTick - nearestGrid) <= snapTolerance) {
                        newTick = nearestGrid;
                    }
                    shifted.add(new MidiEvent(ev.getMessage(), newTick));
                }
                while (track.size() > 0) {
                    track.remove(track.get(0));
                }
                for (MidiEvent ev : shifted) {
                    track.add(ev);
                }
            }

            // 4. Refresh sequence & file handler so Save writes the updated Sequence to disk
            getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
            getEventListEditorPane().getFileHandlerPane().setEventInfo(currentSequence, new LinkedList<>(currentEvents));

            executeFiltering();

            AppInfo.INSTANCE.setMidiFileChanged(true);
            midiFileHasChangedCallback();

        } catch (Exception ex) {
            logger.error("Exception aligning song to Bar 1. CAUSE {}", ex.getMessage());
        }
    }

    private List<MidiEventInfo> currentEvents = new ArrayList<>();
    private Sequence currentSequence = null;
    public void setEventInfo(Sequence sequence, Queue<MidiEventInfo> events) {
        currentEvents = new ArrayList<>(events);
        currentSequence = sequence;

        removeAllChordsMenuItemDisable.set(! hasChordEvents(currentSequence));
        removeAllLyricsMenuItemDisable.set(! hasLyricEvents(currentSequence));
        removeAllVolumeMenuItemDisable.set(! hasVolumeEvents(currentSequence));
        removeAllPatchesMenuItemDisable.set(! hasPatchEvents(currentSequence));

        // Pass this information also to the File Handling Pane (just in case for saving)
        getEventListEditorPane().getFileHandlerPane().setEventInfo(sequence, events);

        if (table != null) {
            filterBlock = UserData.getInstance().getFilterBlock();
            executeFiltering();
        }

        if (midiPlayer.isPlaying()) {
            midiPlayer.setHighlightHandlers(() -> lastHighlightedIndex, highlightConsumer);
        }
    }

    private void executeFiltering() {
        MidiEventInfo previouslySelected = table.getSelectionModel().getSelectedItem();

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

                boolean filterNull = (filterBlock.getFilterChannels() & 0x10000) != 0;
                if (filterNull) {
                    filteredEvents = filteredEvents.stream().filter(e -> e.getChannel() != null).toList();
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
                    .thenComparing(MidiEventInfo::getMbtPosition, Comparator.nullsLast(String::compareTo))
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

            if (previouslySelected != null && data.contains(previouslySelected)) {
                table.getSelectionModel().select(previouslySelected);
                table.scrollTo(previouslySelected);
            }
        } else {
            table.setItems(FXCollections.observableArrayList());
            contextMenuItemDisable.set(true);
        }
    }

    public void filter(FilterBlock filterBlock) {
        this.filterBlock = filterBlock;

        executeFiltering();
    }

    private final EventHandler<ActionEvent> handler = event -> {
        if (AppInfo.INSTANCE.isMidiFileChanged()) {
            if (DialogFactory.getInstance().renderConfirmationDialog("Midi File Changed", "Midi file has changed. Save?")) {
                getEventListEditorPane().getEventListPane().saveMidiFile();

                AppInfo.INSTANCE.setMidiFileChanged(false);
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

    public void playMidi() {
        table.getSelectionModel().clearSelection();

        midiPlayer.setHighlightHandlers(() -> lastHighlightedIndex, highlightConsumer);
        midiPlayer.play();
    }

    private int lastHighlightedIndex = -1;

    public Consumer<Integer> highlightConsumer = new Consumer<>() {
        @Override
        public void accept(Integer activeIndex) {
            if (activeIndex != null && activeIndex >= 0 && activeIndex < currentEvents.size()) {
                MidiEventInfo info = currentEvents.get(activeIndex);
                if (info == null || info.getOriginalEvent() == null) {
                    return;
                }
                if (!(info.getOriginalEvent().getMessage() instanceof ShortMessage sm)
                        || sm.getCommand() != ShortMessage.NOTE_ON
                        || sm.getData2() <= 0) {
                    return;
                }

                int visibleIndex = table.getItems().indexOf(info);
                if (visibleIndex >= 0 && visibleIndex != lastHighlightedIndex) {
                    lastHighlightedIndex = visibleIndex;
                    table.getSelectionModel().clearAndSelect(visibleIndex);
                    table.scrollTo(visibleIndex);
                }
            } else {
                // Keep the last played row visually selected & visible in the TableView
                if (lastHighlightedIndex >= 0 && lastHighlightedIndex < table.getItems().size()) {
                    table.getSelectionModel().clearAndSelect(lastHighlightedIndex);
                    table.scrollTo(lastHighlightedIndex);
                }
                // Reset internal tracker to -1 so the next play() starts searching from 0
                lastHighlightedIndex = -1;
            }
        }
    };

    private void openChordDialog(MidiEventInfo selectedInfo, boolean isEditMode) {
        int targetPPQ   = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);
        int trackId     = (selectedInfo != null) ? selectedInfo.getTrackId() : 0;

        // 1. Determine initial MBT and existing bytes
        EventMbtPosition initialPos = (selectedInfo != null && selectedInfo.getMbtPosition() != null)
                ? EventMbtPosition.parse(selectedInfo.getMbtPosition())
                : new EventMbtPosition(1, 1, 0);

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
                EventMbtPosition pos = result.position();

                long sequenceTick = MidiTimingHelper.mbtToSequenceTick(currentSequence, pos, targetPPQ);

                byte[] fullBytes = result.eventBytes();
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
                    selectedInfo.setMbtPosition(pos.toString());
                    selectedInfo.setDescription("XF Chord");
                    selectedInfo.setComment(result.eventName());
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
                    newInfo.setDescription("XF Chord");
                    newInfo.setComment(result.eventName());
                    newInfo.setMessage(result.hexString());
                    newInfo.setColor(getColor("meta"));

                    currentEvents.add(newInfo);
                }

                // 3. Re-filter, re-sort, and refresh the TableView
                getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
                executeFiltering();

                AppInfo.INSTANCE.setMidiFileChanged(true);

                midiFileHasChangedCallback();
            } catch (InvalidMidiDataException ex) {
                logException(logger, ex);
            }
        });
    }

    private void removeAllChordEvents() {
        if (removeChordEvents(currentSequence, currentEvents)) {
            executeFiltering();
            AppInfo.INSTANCE.setMidiFileChanged(true);

            midiFileHasChangedCallback();

            removeAllChordsMenuItemDisable.set(true);
        }
    }

    public void removeAllLyricEvents() {
        if (removeLyricEvents(currentSequence, currentEvents)) {
            executeFiltering();
            AppInfo.INSTANCE.setMidiFileChanged(true);

            midiFileHasChangedCallback();

            removeAllLyricsMenuItemDisable.set(true);
        }
    }

    public void removeAllVolumeEvents() {
        if (removeVolumeEvents(currentSequence, currentEvents)) {
            executeFiltering();
            AppInfo.INSTANCE.setMidiFileChanged(true);

            midiFileHasChangedCallback();

            removeAllVolumeMenuItemDisable.set(true);
        }
    }

    private void openCueDialog(MidiEventInfo selectedInfo, boolean isEditMode) {
        if (currentSequence == null) return;

        int targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);
        int trackId   = (isEditMode && selectedInfo != null) ? selectedInfo.getTrackId() : 0;

        // 1. Determine initial MBT position and existing text (if editing)
        EventMbtPosition initialPos = (selectedInfo != null && selectedInfo.getMbtPosition() != null)
                ? EventMbtPosition.parse(selectedInfo.getMbtPosition())
                : new EventMbtPosition(1, 1, 0);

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
                EventMbtPosition pos = result.position();
                long sequenceTick = MidiTimingHelper.mbtToSequenceTick(currentSequence, pos, targetPPQ);
                byte[] payload = result.eventBytes();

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
                    selectedInfo.setEventEventKey(EventKeyType.META_CUE); // Adjust to your EventKeyType constant for 0x05
                    selectedInfo.setTick(sequenceTick);
                    selectedInfo.setMbtPosition(pos.toString());
                    selectedInfo.setDescription("Cue");
                    selectedInfo.setComment(result.eventName());
                    selectedInfo.setMessage(result.hexString());

                } else {
                    // --- ADD NEW CUE ON TRACK 0 ---
                    MetaMessage lyricMeta = new MetaMessage(0x05, payload, payload.length);
                    MidiEvent newEvent = new MidiEvent(lyricMeta, sequenceTick);
                    targetTrack.add(newEvent);

                    MidiEventInfo newInfo = new MidiEventInfo("Cue");
                    newInfo.setRootEventKey(EventKeyType.META);
                    newInfo.setEventEventKey(EventKeyType.META_CUE); // Adjust to your EventKeyType constant for 0x05
                    newInfo.setTick(sequenceTick);
                    newInfo.setMbtPosition(String.format("%03d:%d:%04d", pos.measure(), pos.beat(), pos.tick()));
                    newInfo.setTrackId(trackId);
                    newInfo.setOriginalEvent(newEvent);
                    newInfo.setDescription("Cue");
                    newInfo.setComment(result.eventName());
                    newInfo.setMessage(result.hexString());
                    newInfo.setColor(getColor("meta", "cue"));

                    currentEvents.add(newInfo);
                }

                // 3. Re-sort, refresh table, and update Remove All Lyrics menu state
                getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
                executeFiltering();

                AppInfo.INSTANCE.setMidiFileChanged(true);

                midiFileHasChangedCallback();
                removeAllLyricsMenuItemDisable.set(!hasLyricEvents(currentSequence));

            } catch (InvalidMidiDataException ex) {
                logException(logger, ex);
            }
        });
    }

    private void openVolumeDialog(MidiEventInfo selectedInfo, boolean isEditMode) {
        if (currentSequence == null) return;

        int targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);
        int trackId = (selectedInfo != null) ? selectedInfo.getTrackId() : 0;

        // 1. Determine initial MBT position, channel, and existing volume (if editing)
        EventMbtPosition initialPos = (selectedInfo != null && selectedInfo.getMbtPosition() != null)
                ? EventMbtPosition.parse(selectedInfo.getMbtPosition())
                : new EventMbtPosition(1, 1, 0);

        int initialChannel = 0;
        int initialVolume = 100;

        if (selectedInfo != null && selectedInfo.getOriginalEvent() != null
                && selectedInfo.getOriginalEvent().getMessage() instanceof ShortMessage sm) {
            initialChannel = sm.getChannel();
            if (isEditMode && sm.getCommand() == ShortMessage.CONTROL_CHANGE && sm.getData1() == 7) {
                initialVolume = sm.getData2();
            }
        }

        long refSeqTick = (selectedInfo != null && selectedInfo.getOriginalEvent() != null)
                ? selectedInfo.getOriginalEvent().getTick()
                : 0L;
        int beatsPerBar = getBeatsPerBarAtTick(currentSequence, refSeqTick);

        // 2. Open VolumeDialog
        VolumeDialog dialog = new VolumeDialog(
                initialPos,
                initialChannel,
                initialVolume,
                beatsPerBar,
                targetPPQ,
                isEditMode
        );

        dialog.showAndWait().ifPresent(result -> {
            try {
                EventMbtPosition pos = result.position();
                long sequenceTick = MidiTimingHelper.mbtToSequenceTick(currentSequence, pos, targetPPQ);
                int channel = result.channel();
                int volume = Math.clamp(result.value(), 0, 127);

                Track targetTrack = currentSequence.getTracks()[trackId];

                if (isEditMode && selectedInfo != null) {
                    // --- EDIT IN PLACE ---
                    MidiEvent originalEvent = selectedInfo.getOriginalEvent();

                    if (originalEvent != null && originalEvent.getMessage() instanceof ShortMessage sm) {
                        sm.setMessage(ShortMessage.CONTROL_CHANGE, channel, 7, volume);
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
                    selectedInfo.setMbtPosition(pos.toString());
                    selectedInfo.setDescription("Main Volume");
                    selectedInfo.setChannel(result.channel() + 1);
                    selectedInfo.setValue(result.value());
                    selectedInfo.setMessage(result.hexString());
                } else {
                    // --- ADD NEW VOLUME EVENT (CC 7) ---
                    ShortMessage volMsg = new ShortMessage(ShortMessage.CONTROL_CHANGE, channel, 7, volume);
                    MidiEvent newEvent = new MidiEvent(volMsg, sequenceTick);
                    targetTrack.add(newEvent);

                    MidiEventInfo newInfo = new MidiEventInfo("Control Change");
                    newInfo.setRootEventKey(MIDI);      // Adjust to your EventKeyType constant
                    newInfo.setEventEventKey(EventKeyType.MIDI_MAIN_VOLUME);   // Adjust to your EventKeyType constant for CC 7
                    newInfo.setTick(sequenceTick);
                    newInfo.setMbtPosition(pos.toString());
                    newInfo.setTrackId(trackId);
                    newInfo.setOriginalEvent(newEvent);
                    newInfo.setDescription("Main Volume");
                    newInfo.setValue(result.value());
                    newInfo.setMessage(result.hexString());
                    newInfo.setColor(getColor("midi", "main volume"));
                    newInfo.setChannel(result.channel() + 1);

                    currentEvents.add(newInfo);
                }

                // 3. Re-sort, refresh table, and update Remove All Volume menu state
                getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
                executeFiltering();

                AppInfo.INSTANCE.setMidiFileChanged(true);

                midiFileHasChangedCallback();
                removeAllVolumeMenuItemDisable.set(!hasVolumeEvents(currentSequence));

            } catch (InvalidMidiDataException ex) {
                logException(logger, ex);
            }
        });
    }

    private void openPatchDialog(MidiEventInfo selectedInfo, boolean isEditMode) {
        if (currentSequence == null) return;

        int targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);
        int trackId = (selectedInfo != null) ? selectedInfo.getTrackId() : 0;

        // 1. Determine initial MBT position and channel
        EventMbtPosition initialPos = (selectedInfo != null && selectedInfo.getMbtPosition() != null)
                ? EventMbtPosition.parse(selectedInfo.getMbtPosition())
                : new EventMbtPosition(1, 1, 0);

        int initialChannel = 0;
        Patch initialPatch = null;

        if (selectedInfo != null && selectedInfo.getOriginalEvent() != null
                && selectedInfo.getOriginalEvent().getMessage() instanceof ShortMessage sm) {
            initialChannel = sm.getChannel();
            if (isEditMode) {
                initialPatch = findPatchAtTickAndChannel(selectedInfo.getTick(), initialChannel, trackId);
            }
        }

        // Effectively final copy for use inside the lambda
        final int originalChannel = initialChannel;

        long refSeqTick = (selectedInfo != null && selectedInfo.getOriginalEvent() != null)
                ? selectedInfo.getOriginalEvent().getTick()
                : 0L;
        int beatsPerBar = getBeatsPerBarAtTick(currentSequence, refSeqTick);

        // 2. Prepare your patches list (populate/filter via dialog.getFavoritesCheckBox() as needed)
        ObservableList<Patch> patches = FXCollections.observableArrayList(VoiceFinder.getAllPatches());
        PatchDialog dialog = new PatchDialog(
                initialPos,
                initialChannel,
                initialPatch,
                patches,
                beatsPerBar,
                targetPPQ,
                isEditMode
        );

        // Optional: hook your favorites checkbox here to swap/filter items
        // dialog.getFavoritesCheckBox().selectedProperty().addListener((obs, oldVal, isFav) -> { ... });

        dialog.showAndWait().ifPresent(result -> {
            MidiEventInfo focusEvent = null;

            try {
                EventMbtPosition pos = result.position();
                long sequenceTick = MidiTimingHelper.mbtToSequenceTick(currentSequence, pos, targetPPQ);
                int channel = result.channel();
                Patch patch = result.patch();
                Track targetTrack = currentSequence.getTracks()[trackId];

                // In edit mode, remove the existing MSB / LSB / PC group at the old tick & channel first
                if (isEditMode && selectedInfo != null) {
                    removePatchGroupAtTickAndChannel(targetTrack, selectedInfo.getTick(), originalChannel, trackId);
                }

                // Insert MSB (CC 0), LSB (CC 32), and Program Change (0xC0)
                if (patch.getMsb() != null) {
                    int msb = Math.clamp(patch.getMsb(), 0, 127);
                    String hex = String.format("%02X 00 %02X", 0xB0 | (channel & 0x0F), msb);
                    focusEvent = addShortMidiEvent(
                            targetTrack, trackId, sequenceTick, pos, channel,
                            ShortMessage.CONTROL_CHANGE, 0, msb,
                            "Control Change", MIDI_BANK_SELECT_MSB, // Adjust to your EventKeyType constant
                            "Bank Select MSB", null, msb, hex
                    );
                }

                if (patch.getLsb() != null) {
                    int lsb = Math.clamp(patch.getLsb(), 0, 127);
                    String hex = String.format("%02X 20 %02X", 0xB0 | (channel & 0x0F), lsb);
                    focusEvent = addShortMidiEvent(
                            targetTrack, trackId, sequenceTick, pos, channel,
                            ShortMessage.CONTROL_CHANGE, 32, lsb,
                            "Control Change", MIDI_BANK_SELECT_LSB, // Adjust to your EventKeyType constant
                            "Bank Select LSB", null, lsb, hex
                    );
                }

                if (patch.getPc() != null) {
                    int pc = Math.clamp(patch.getPc(), 0, 127);
                    String hex = String.format("%02X %02X", 0xC0 | (channel & 0x0F), pc);
                    focusEvent = addShortMidiEvent(
                            targetTrack, trackId, sequenceTick, pos, channel,
                            ShortMessage.PROGRAM_CHANGE, pc, 0,
                            "Program Change", MIDI_PROGRAM_CHANGE, // Adjust to your EventKeyType constant
                            "Program Change", patch.getName(), pc, hex
                    );
                }

                // 3. Re-sort, refresh table, and mark file changed
                getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
                executeFiltering();

                if (focusEvent != null) {
                    int idx = table.getItems().indexOf(focusEvent);
                    if (idx >= 0) {
                        table.getSelectionModel().clearAndSelect(idx);
                        table.scrollTo(idx);
                    }
                }

                AppInfo.INSTANCE.setMidiFileChanged(true);
                midiFileHasChangedCallback();
                removeAllPatchesMenuItemDisable.set(!hasPatchEvents(currentSequence));

            } catch (InvalidMidiDataException ex) {
                logger.error("Exception adding patch event. CAUSE {}", ex.getMessage());
            }
        });
    }

    private MidiEventInfo addShortMidiEvent(
            Track targetTrack,
            int trackId,
            long sequenceTick,
            EventMbtPosition pos,
            int channel,
            int command,
            int data1,
            int data2,
            String eventTitle,
            EventKeyType eventKeyType,
            String description,
            String comment,
            int value,
            String hex
    ) throws InvalidMidiDataException {
        ShortMessage msg = new ShortMessage(command, channel, data1, data2);
        MidiEvent newEvent = new MidiEvent(msg, sequenceTick);
        targetTrack.add(newEvent);

        MidiEventInfo newInfo = new MidiEventInfo(eventTitle);
        newInfo.setRootEventKey(MIDI);
        newInfo.setEventEventKey(eventKeyType);
        newInfo.setTick(sequenceTick);
        newInfo.setMbtPosition(pos.toString());
        newInfo.setTrackId(trackId);
        newInfo.setOriginalEvent(newEvent);
        newInfo.setDescription(description);
        newInfo.setComment(comment);
        newInfo.setValue(value);
        newInfo.setMessage(hex);
        newInfo.setColor(getColor("midi", "program change")); // Adjust color key to match your ColorScheme
        newInfo.setChannel(channel + 1);

        currentEvents.add(newInfo);
        return newInfo;
    }

    private void removePatchGroupAtTickAndChannel(Track track, long tick, int midiChannel, int trackId) {
        long tickTolerance = 5L;
        Iterator<MidiEventInfo> it = currentEvents.iterator();

        while (it.hasNext()) {
            MidiEventInfo info = it.next();
            if (info.getTrackId() == trackId
                    && Math.abs(info.getTick() - tick) <= tickTolerance
                    && info.getOriginalEvent() != null
                    && info.getOriginalEvent().getMessage() instanceof ShortMessage sm
                    && sm.getChannel() == midiChannel) {

                int cmd = sm.getCommand();
                int d1 = sm.getData1();
                boolean isPatchMsg = (cmd == ShortMessage.PROGRAM_CHANGE)
                        || (cmd == ShortMessage.CONTROL_CHANGE && (d1 == 0 || d1 == 32));

                if (isPatchMsg) {
                    track.remove(info.getOriginalEvent());
                    it.remove();
                }
            }
        }
    }

    private void removeAllPatchEvents() {
        if (currentSequence == null) return;
        boolean removed = false;

        for (Track track : currentSequence.getTracks()) {
            for (int i = track.size() - 1; i >= 0; i--) {
                MidiEvent ev = track.get(i);
                if (ev.getMessage() instanceof ShortMessage sm) {
                    int cmd = sm.getCommand();
                    int d1 = sm.getData1();
                    if (cmd == ShortMessage.PROGRAM_CHANGE
                            || (cmd == ShortMessage.CONTROL_CHANGE && (d1 == 0 || d1 == 32))) {
                        track.remove(ev);
                        removed = true;
                    }
                }
            }
        }

        currentEvents.removeIf(MidiUtil::isPatchEvent);

        if (removed) {
            getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
            executeFiltering();
            AppInfo.INSTANCE.setMidiFileChanged(true);
            midiFileHasChangedCallback();
            removeAllPatchesMenuItemDisable.set(true);
        }
    }

    public Patch findPatchAtTickAndChannel(long tick, int midiChannel, int trackId) {
        Integer msb = null;
        Integer lsb = null;
        Integer pc = null;

        long tickTolerance = 5L;

        for (MidiEventInfo info : currentEvents) {
            if (info.getTrackId() == trackId
                    && Math.abs(info.getTick() - tick) <= tickTolerance
                    && info.getOriginalEvent() != null
                    && info.getOriginalEvent().getMessage() instanceof ShortMessage sm
                    && sm.getChannel() == midiChannel) {
                if (sm.getCommand() == ShortMessage.CONTROL_CHANGE && sm.getData1() == 0) {
                    msb = sm.getData2();
                } else if (sm.getCommand() == ShortMessage.CONTROL_CHANGE && sm.getData1() == 32) {
                    lsb = sm.getData2();
                } else if (sm.getCommand() == ShortMessage.PROGRAM_CHANGE) {
                    pc = sm.getData1();
                }
            }
        }

        if (msb == null && lsb == null && pc == null) {
            return null;
        }

        // Default missing MSB/LSB to 0 so Patch.equals() matches VoiceFinder entries
        return new Patch(msb != null ? msb : 0, lsb != null ? lsb : 0, pc != null ? pc : 0);
    }

    private void createRowFactory(TableView<MidiEventInfo> table) {
        table.setRowFactory(tv -> {
            TableRow<MidiEventInfo> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2
                        && event.getButton() == javafx.scene.input.MouseButton.PRIMARY
                        && !row.isEmpty()) {
                    MidiEventInfo selectedEvent = row.getItem();
                    if (selectedEvent == null) return;

                    EventKeyType key = selectedEvent.getEventEventKey();

                    if (META_CHORD_NAME.equals(key)) {
                        openChordDialog(selectedEvent, true);
                    } else if (META_CUE.equals(key) && isLyricEvent(selectedEvent.getOriginalEvent())) {
                        openCueDialog(selectedEvent, true);
                    } else if (MIDI_MAIN_VOLUME.equals(key) && isVolumeEvent(selectedEvent.getOriginalEvent())) {
                        openVolumeDialog(selectedEvent, true);
                    } else if (MidiUtil.isPatchEvent(selectedEvent)) {
                        openPatchDialog(selectedEvent, true);
                    } else if (isNoteOnEvent(selectedEvent)) {
                        openNoteDialog(selectedEvent);
                    }
                }
            });
            return row;
        });
    }

    private void openNoteDialog(MidiEventInfo selectedInfo) {
        if (currentSequence == null || selectedInfo == null || selectedInfo.getOriginalEvent() == null) return;
        if (!(selectedInfo.getOriginalEvent().getMessage() instanceof ShortMessage originalSm)) return;
        if (originalSm.getCommand() != ShortMessage.NOTE_ON || originalSm.getData2() <= 0) return;

        int targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);

        EventMbtPosition initialPos = (selectedInfo.getMbtPosition() != null)
                ? EventMbtPosition.parse(selectedInfo.getMbtPosition())
                : new EventMbtPosition(1, 1, 0);

        final int channel = originalSm.getChannel();
        final int oldNote = originalSm.getData1();
        final int velocity = originalSm.getData2(); // Remains unchanged
        final long oldNoteOnTick = selectedInfo.getTick();
        final int trackId = selectedInfo.getTrackId();

        int beatsPerBar = getBeatsPerBarAtTick(currentSequence, oldNoteOnTick);

        NoteDialog dialog = new NoteDialog(initialPos, channel, oldNote, velocity, beatsPerBar, targetPPQ);

        dialog.showAndWait().ifPresent(result -> {
            EventMbtPosition newPos = result.position();
            long newNoteOnTick = MidiTimingHelper.mbtToSequenceTick(currentSequence, newPos, targetPPQ);
            int newNote = Math.clamp(result.note(), 0, 127);

            // Exit only if neither the note pitch nor the tick position changed
            if (newNote == oldNote && newNoteOnTick == oldNoteOnTick) {
                return;
            }

            try {
                Track targetTrack = currentSequence.getTracks()[trackId];
                MidiEvent originalNoteOnEvent = selectedInfo.getOriginalEvent();

                // 1. Update the Note-On ShortMessage pitch (keeping command, channel, and velocity intact)
                originalSm.setMessage(ShortMessage.NOTE_ON, channel, newNote, velocity);

                // 2. Find, update pitch, and shift tick of the matching Note-Off event to preserve note duration
                long tickDelta = newNoteOnTick - oldNoteOnTick;
                updateMatchingNoteOff(targetTrack, oldNoteOnTick, tickDelta, channel, oldNote, newNote);

                // 3. Move the Note-On event inside the Track if its tick changed
                if (newNoteOnTick != oldNoteOnTick) {
                    targetTrack.remove(originalNoteOnEvent);
                    MidiEvent movedNoteOnEvent = new MidiEvent(originalSm, newNoteOnTick);
                    targetTrack.add(movedNoteOnEvent);
                    selectedInfo.setOriginalEvent(movedNoteOnEvent);
                }

                // 4. Update the MidiEventInfo row in the TableView
                selectedInfo.setTick(newNoteOnTick);
                selectedInfo.setMbtPosition(newPos.toString());
                selectedInfo.setComment(NoteDialog.formatNoteNameOnly(newNote));
                selectedInfo.setValue(velocity);
                selectedInfo.setMessage(result.hex());

                // 5. Refresh sequence, table, and dirty state
                getEventListEditorPane().getEventListPane().updateSequence(currentSequence);
                executeFiltering();

                AppInfo.INSTANCE.setMidiFileChanged(true);
                midiFileHasChangedCallback();

            } catch (InvalidMidiDataException ex) {
                logger.error("Exception updating note event. CAUSE {}", ex.getMessage());
            }
        });
    }

    private void updateMatchingNoteOff(
            Track track,
            long oldNoteOnTick,
            long tickDelta,
            int channel,
            int oldNote,
            int newNote
    ) throws InvalidMidiDataException {
        for (int i = 0; i < track.size(); i++) {
            MidiEvent ev = track.get(i);
            if (ev.getTick() < oldNoteOnTick) continue;

            if (ev.getMessage() instanceof ShortMessage sm && sm.getChannel() == channel && sm.getData1() == oldNote) {
                boolean isNoteOff = (sm.getCommand() == ShortMessage.NOTE_OFF)
                        || (sm.getCommand() == ShortMessage.NOTE_ON && sm.getData2() == 0);

                if (isNoteOff) {
                    sm.setMessage(sm.getCommand(), channel, newNote, sm.getData2());

                    if (tickDelta != 0) {
                        long newNoteOffTick = Math.max(0L, ev.getTick() + tickDelta);
                        track.remove(ev);
                        track.add(new MidiEvent(sm, newNoteOffTick));
                    }
                    break;
                }
            }
        }
    }

    private void exportEventsTable() {
        List<MidiEventInfo> rowsToExport = table.getItems();
        if (rowsToExport == null || rowsToExport.isEmpty()) {
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Export Events Table");
        fileChooser.setInitialFileName("midi_events_export.txt");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Aligned Text Table (*.txt)", "*.txt"),
                new FileChooser.ExtensionFilter("CSV Spreadsheet (*.csv)", "*.csv")
        );

        File targetFile = fileChooser.showSaveDialog(getScene().getWindow());
        if (targetFile == null) {
            return;
        }

        boolean isCsv = targetFile.getName().toLowerCase().endsWith(".csv");

        try (BufferedWriter writer = Files.newBufferedWriter(targetFile.toPath(), StandardCharsets.UTF_8)) {
            if (isCsv) {
                writer.write("Tick,MBT,Track,Ch,Description,Comment,Value,Duration,Message");
                writer.newLine();
                for (MidiEventInfo info : rowsToExport) {
                    writer.write(String.format("%d,%s,%d,%s,%s,%s,%s,%s,%s",
                            info.getTick(),
                            escapeCsv(info.getMbtPosition()),
                            info.getTrackId(),
                            info.getChannel() != null ? info.getChannel() : "",
                            escapeCsv(info.getDescription()),
                            escapeCsv(info.getComment()),
                            info.getValue() != null ? info.getValue() : "",
                            escapeCsv(info.getDuration()),
                            escapeCsv(info.getMessage())
                    ));
                    writer.newLine();
                }
            } else {
                int resolution = (currentSequence != null) ? currentSequence.getResolution() : 0;
                writer.write(String.format("MIDI Sequence Resolution (PPQ): %d | Total Exported Events: %d",
                        resolution, rowsToExport.size()));
                writer.newLine();
                writer.write("------------------------------------------------------------------------------------------------------------------------");
                writer.newLine();
                writer.write(String.format("%-10s %-13s %-5s %-4s %-22s %-18s %-6s %-10s %s",
                        "Tick", "MBT", "Trk", "Ch", "Description", "Comment", "Val", "Duration", "Message"));
                writer.newLine();
                writer.write("------------------------------------------------------------------------------------------------------------------------");
                writer.newLine();

                for (MidiEventInfo info : rowsToExport) {
                    writer.write(String.format("%-10d %-13s %-5d %-4s %-22s %-18s %-6s %-10s %s",
                            info.getTick(),
                            nullToEmpty(info.getMbtPosition()),
                            info.getTrackId(),
                            info.getChannel() != null ? info.getChannel().toString() : "",
                            truncate(nullToEmpty(info.getDescription()), 21),
                            truncate(nullToEmpty(info.getComment()), 17),
                            info.getValue() != null ? info.getValue().toString() : "",
                            nullToEmpty(info.getDuration()),
                            nullToEmpty(info.getMessage())
                    ));
                    writer.newLine();
                }
            }

            logger.info("Exported {} MIDI events to {}", rowsToExport.size(), targetFile.getAbsolutePath());

        } catch (IOException ex) {
            logger.error("Failed to export events table. CAUSE: {}", ex.getMessage());
        }
    }

    private String nullToEmpty(String s) {
        return (s == null) ? "" : s;
    }

    private String truncate(String s, int maxLen) {
        return (s.length() <= maxLen) ? s : s.substring(0, maxLen - 1) + "…";
    }

    private String escapeCsv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    // ACCESSORS
    public EventListEditorPane getEventListEditorPane() {
        return parent;
    }
}
