package util.user;

import entity.events.FilterBlock;
import entity.voice.Patch;
import javafx.collections.FXCollections;
import javafx.collections.ObservableSet;
import lombok.Getter;
import lombok.Setter;
import util.app.AppInfo;
import util.files.BinaryFileReader;
import util.files.BinaryFileWriter;
import util.midi.EventKeyType;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class UserData extends UserDataBase {
    @Getter
    private static final UserData instance = new UserData();

    public static final String MIDI_EVENTS = "midi";
    public static final String META_EVENTS = "meta";
    public static final String SYSEX_EVENTS = "sysex";

    // 6-byte chunk identifiers
    private static final String CHUNK_FAVORITES = "CM_FAV";
    private static final String CHUNK_EVENT_FILTERS = "CM_FLT";
    private static final String CHUNK_EVENT_SWITCHES = "CM_SWT";
    private static final String CHUNK_CHANNEL_FILTER = "CM_CHN";

    private UserData() {
    }

    // CHUNKS
    @Getter
    private final ObservableSet<Patch> favorites = FXCollections.observableSet(new HashSet<>());
/*
    private final Map<String, List<EventKeyType>> eventFilters = new HashMap<>();
    private final Map<String, Boolean> eventSwitches = new HashMap<>();

    @Getter
    @Setter
    private Integer channelFilter = 0;
*/
    @Getter
    @Setter
    private FilterBlock filterBlock = new FilterBlock();

    // ACCESSORS
    public void addAsFavorite(Patch patch) {
        Patch favoritePatch = new Patch(patch);
        favorites.add(favoritePatch);
    }

    public void removeFromFavorites(Patch patch) {
        List<Patch> found = favorites.stream().filter(p -> p.equals(patch)).toList();
        if (!found.isEmpty()) {
            found.forEach(favorites::remove);
        }
    }

    public boolean isFavorite(Patch patch) {
        Patch found = favorites.stream().filter(p -> p.equals(patch)).findFirst().orElse(null);
        return found != null;
    }

    private void writeHeader(BinaryFileWriter writer) throws Exception {
        byte[] header = {'C', 'M', 'S', 'D'};
        writer.writeBytes(header);
    }

    protected void writeChunk(BinaryFileWriter writer, String chunkId, byte[] data) throws Exception {
        if (chunkId.length() != 6) {
            throw new IllegalArgumentException("Chunk ID must be exactly 6 characters: " + chunkId);
        }
        byte[] chunk = chunkId.getBytes(StandardCharsets.UTF_8);

        writer.writeBytes(chunk);
        writer.write32BitInt(data.length);
        writer.writeBytes(data);
    }

    // Helper to serialize any Serializable object into a byte array
    private byte[] serializeObject(Object obj) throws IOException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(obj);
            oos.flush();
            return baos.toByteArray();
        }
    }

    private void writeFavoritesChunk(BinaryFileWriter writer) throws Exception {
        byte[] byteArray;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(baos)) {

            for (Patch patch : favorites) {
                oos.writeObject(patch);
            }
            oos.flush();
            byteArray = baos.toByteArray();
        }
        writeChunk(writer, CHUNK_FAVORITES, byteArray);
    }

    private void writeEventFiltersChunk(BinaryFileWriter writer, Map<String, List<EventKeyType>> eventFilters) throws Exception {
        writeChunk(writer, CHUNK_EVENT_FILTERS, serializeObject(eventFilters));
    }

    private void writeEventSwitchesChunk(BinaryFileWriter writer, Map<String, Boolean> eventSwitches) throws Exception {
        writeChunk(writer, CHUNK_EVENT_SWITCHES, serializeObject(eventSwitches));
    }

    private void writeChannelFilterChunk(BinaryFileWriter writer, Integer channelFilter) throws Exception {
        writeChunk(writer, CHUNK_CHANNEL_FILTER, serializeObject(channelFilter));
    }

    public void save() throws Exception {
        Path filePath = Paths.get(DEFAULT_FILENAME);

        if (filePath.getParent() != null) {
            Files.createDirectories(filePath.getParent());
        }

        if (Files.notExists(filePath)) {
            Files.createFile(filePath);
        }

        try (BinaryFileWriter writer = new BinaryFileWriter(DEFAULT_FILENAME)) {
            // 1. Write main header [C,M,S,D]
            writeHeader(writer);

            // 2. Write all data chunks
            writeFavoritesChunk(writer);

            displayFilterBlock("Before save");

            Map<String, List<EventKeyType>> eventFilters = new HashMap<>();
            eventFilters.put(MIDI_EVENTS, filterBlock.getEventsToFilter(MIDI_EVENTS));
            eventFilters.put(META_EVENTS, filterBlock.getEventsToFilter(META_EVENTS));
            eventFilters.put(SYSEX_EVENTS, filterBlock.getEventsToFilter(SYSEX_EVENTS));
            writeEventFiltersChunk(writer, eventFilters);

            Map<String, Boolean> eventSwitches = new HashMap<>();
            eventSwitches.put(MIDI_EVENTS, filterBlock.isFilterMidiOut());
            eventSwitches.put(META_EVENTS, filterBlock.isFilterMetaOut());
            eventSwitches.put(SYSEX_EVENTS, filterBlock.isFilterSysexOut());
            writeEventSwitchesChunk(writer, eventSwitches);

            writeChannelFilterChunk(writer, filterBlock.getFilterChannels());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void load() {
        // Clear existing data before loading
        this.favorites.clear();

        filterBlock = new FilterBlock();

        filterBlock.setEventsToFilter(MIDI_EVENTS, new ArrayList<>());
        filterBlock.setEventsToFilter(META_EVENTS, new ArrayList<>());
        filterBlock.setEventsToFilter(SYSEX_EVENTS, new ArrayList<>());
        filterBlock.setFilterMidiOut(false);
        filterBlock.setFilterMetaOut(false);
        filterBlock.setFilterSysexOut(false);
        filterBlock.setFilterChannels(0);

        try (BinaryFileReader reader = new BinaryFileReader(DEFAULT_FILENAME)) {
            // 1. Verify main header [C, M, S, D]
            byte[] expectedHeader = {'C', 'M', 'S', 'D'};
            byte[] actualHeader = reader.readBytes(4);

            if (!Arrays.equals(expectedHeader, actualHeader)) {
                throw new IOException("Ongeldig bestandstype! Header komt niet overeen.");
            }

            // 2. Loop through chunks until EOF
            while (true) {
                byte[] chunkNameBytes;
                try {
                    chunkNameBytes = reader.readBytes(6);
                } catch (EOFException e) {
                    // Reached end of file cleanly
                    break;
                }

                // Fallback in case readBytes returns empty/short array at EOF instead of throwing EOFException
                if (chunkNameBytes == null || chunkNameBytes.length == 0) {
                    break;
                }
                if (chunkNameBytes.length < 6) {
                    throw new IOException("Corrupt file: incomplete chunk header.");
                }

                String chunkName = new String(chunkNameBytes, StandardCharsets.UTF_8);
                int dataLength = reader.read32BitInt();
                byte[] chunkData = reader.readBytes(dataLength);

                try (ByteArrayInputStream bais = new ByteArrayInputStream(chunkData);
                     ObjectInputStream ois = new ObjectInputStream(bais)) {

                    switch (chunkName) {
                        case CHUNK_FAVORITES -> {
                            while (bais.available() > 0) {
                                Patch patch = (Patch) ois.readObject();
                                this.favorites.add(patch);
                            }
                        }
                        case CHUNK_EVENT_FILTERS -> {
                            Map<String, List<EventKeyType>> loadedFilters =
                                    (Map<String, List<EventKeyType>>) ois.readObject();
                            if (loadedFilters != null) {
                                filterBlock.setEventsToFilter(MIDI_EVENTS, loadedFilters.get(MIDI_EVENTS));
                                filterBlock.setEventsToFilter(META_EVENTS, loadedFilters.get(META_EVENTS));
                                filterBlock.setEventsToFilter(SYSEX_EVENTS, loadedFilters.get(SYSEX_EVENTS));
                            }
                        }
                        case CHUNK_EVENT_SWITCHES -> {
                            Map<String, Boolean> loadedSwitches =
                                    (Map<String, Boolean>) ois.readObject();
                            if (loadedSwitches != null) {
                                filterBlock.setFilterMidiOut(loadedSwitches.get(MIDI_EVENTS));
                                filterBlock.setFilterMetaOut(loadedSwitches.get(META_EVENTS));
                                filterBlock.setFilterSysexOut(loadedSwitches.get(SYSEX_EVENTS));
                            }
                        }
                        case CHUNK_CHANNEL_FILTER -> {
                            Integer loadedChannel = (Integer) ois.readObject();
                            System.out.println("Loaded ChannelFilter " + loadedChannel);

                            filterBlock.setFilterChannels((loadedChannel != null) ? loadedChannel : 0);
                        }
                        default -> throw new IOException("Found unexpected chunk: " + chunkName);
                    }
                }
            }
        } catch (Exception e) {
        }

        displayFilterBlock("After load");
    }

    private void displayFilterBlock(String message) {
        if (AppInfo.INSTANCE.isDebugMode()) {
            System.out.println(message);
            System.out.println("CHANNELS = " + filterBlock.getFilterChannels());
            System.out.println("MIDI OUT = " + filterBlock.isFilterMidiOut());
            System.out.println("META OUT = " + filterBlock.isFilterMetaOut());
            System.out.println("SYSEX OUT = " + filterBlock.isFilterSysexOut());
            System.out.println("# MIDI = " + filterBlock.getEventsToFilter(MIDI_EVENTS).size());
            System.out.println("# META = " + filterBlock.getEventsToFilter(META_EVENTS).size());
            System.out.println("# SYSEX = " + filterBlock.getEventsToFilter(SYSEX_EVENTS).size());
        }
    }
}