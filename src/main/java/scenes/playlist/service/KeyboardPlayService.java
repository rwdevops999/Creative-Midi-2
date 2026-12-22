package scenes.playlist.service;

import entity.device.DeviceInfo;
import entity.playlist.Song;
import entity.playlist.SongControl;
import entity.playlist.SongMapping;
import entity.sysex.Sysex;
import javafx.concurrent.Service;
import javafx.concurrent.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.playlist.container.PlaylistContainer;
import scenes.playlist.service.helper.LoadedSongResolver;
import scenes.sysex.parameterized.Parameter;
import scenes.sysex.parameterized.ParameterizedFunctionFactory;
import scenes.sysex.parameterized.TempoFunction;
import util.Util;
import util.convertors.SysexToHexStringConvertor;
import util.communication.CommunicationType;
import util.keyboards.yamaha.KbCommunication;
import util.registry.CommunicationMessage;
import util.sysex.SysexWriter;

import javax.sound.midi.*;

import java.nio.ByteBuffer;
import java.util.*;
import java.util.function.Function;

import static util.Util.logException;
import static util.communication.CommunicationType.*;
import static util.keyboards.yamaha.General.hex;

public class KeyboardPlayService extends Service<Void> {
    private static final Logger logger = LoggerFactory.getLogger(KeyboardPlayService.class);

    private static final long FOREVER = Long.MAX_VALUE;

    /*
     * To use showMessage which transmits the message to the monitor
     */
    private final CommunicationMessage comm = CommunicationMessage.getInstance();
    private final LoadedSongResolver songResolver = LoadedSongResolver.getInstance();
    private final SysexWriter sysexWriter = SysexWriter.getInstance();
    private final PlaylistContainer playlistContainer = PlaylistContainer.getInstance();

    private String selectedSong = "";
    private boolean songIsValid = false;
    private volatile boolean songIsPlaying = false;

    private boolean preMappingsSent = false;

    private SongControl songControl = null;

    private final Map<ByteBuffer, ByteBuffer> mappingsMap = new HashMap<>();
    private final Map<ByteBuffer, String> mappingsNameMap = new HashMap<>();

    private int part = 1;

    private void processSongInformation(String songName) {
        logger.debug("PROCESSING SONG: {}", songName);

        if (! songName.equals(selectedSong)) {
            part = 1;
            logger.debug("THIS IS NOT THE SAME SONG AS IS PLAYING: {}", songName);
            System.out.println("NEW SONG NAME => PART is 1");

            songControl = new SongControl(songName);

            logger.debug("STOP STYLE: {}", songName);
            sendToKeyboard("Stop Style", "F0 43 60 7D F7");
            songIsPlaying = false;

            logger.debug("LOOKING UP SONG: {}", songName);
            Song song = playlistContainer.getSongByName(songName);
            if (song == null) {
                song = playlistContainer.getSongByName(songName+part);
            }
            if (song != null) {
                logger.debug("SONG INFORMATION IS AVAILABLE: {}", songName);
                logger.debug("SONG TEMPO: {}", song.getSongInfo().getTempo());

                if (! song.getPreMappings().isEmpty()) {
                    logger.debug("SETTING UP PRE-MAPPINGS: {}", songName);
                    songControl.setPreMappings(new ArrayList<>());

                    preMappingsSent = false;
                    for (Sysex sysex : song.getPreMappings()) {
                        Sysex newSysex = new Sysex(sysex);
                        songControl.getPreMappings().add(newSysex);

                        if (newSysex.getContent().getParameterized()) {
                            Function<Integer, Parameter> function = ParameterizedFunctionFactory.getInstance().getParameterizedFunction(newSysex.getContent().getParameterizedFunction());
                            if (function instanceof TempoFunction tempoFunction) {
                                Parameter result = tempoFunction.apply(song.getSongInfo().getTempo());
                                newSysex.getContent().setParameterized(false);
                                String tempoSysex = sysex.getContent().getSysex().replace(result.getParameterString(), result.getReplacementString());

                                newSysex.getContent().setSysex(tempoSysex);

                            }
                        }
                    }
                }

                if (! song.getMappings().isEmpty()) {
                    logger.debug("SETTING UP MAPPINGS: {}", songName);
                    for (SongMapping songMapping : song.getMappings()) {
                        mappingsMap.put(
                                ByteBuffer.wrap(songMapping.getReceive().getContent().getBytes()),
                                ByteBuffer.wrap(songMapping.getReply().getContent().getBytes()));
                        mappingsNameMap.put(
                                ByteBuffer.wrap(songMapping.getReceive().getContent().getBytes()), songMapping.getReceive().getName()
                        );
                        mappingsNameMap.put(
                                ByteBuffer.wrap(songMapping.getReply().getContent().getBytes()), songMapping.getReply().getName()
                        );
                    }
                }

                if (! song.getPostMappings().isEmpty()) {
                    logger.debug("SETTING UP POST-MAPPINGS: {}", songName);
                    songControl.setPostMappings(new ArrayList<>());
                    songControl.getPostMappings().addAll(song.getPostMappings());
                }

/*                logger.debug("SELECT REG 1: {}", songName);
                sendToKeyboard("Select Registration 1", "F0 43 73 01 52 25 11 00 02 00 00 F7");
¨
                logger.debug("SENDING PRE-MAPPINGS: {}", songName);
                sendPreMappings();
*/
                songIsValid = true;
                logger.debug("SET SONG AS CURRENT SELECTED: {}", songName);
                selectedSong = songName;
            }
        } else {
            // If this is too slow, do it when selecting a song and put the SongInfo into a list or Map
            System.out.println("SONG NAME IS THE SAME => UPDATE PART");
            part++;
            System.out.println("LOOKING UP SONG WITH PART : " + (songName+part));
            Song song = playlistContainer.getSongByName(songName+part);
            if (song != null) {
                System.out.println("SONG WITH PART FOUND : " + (songName+part));
                if (! song.getMappings().isEmpty()) {
                    System.out.println("=> HAS MAPPINGS");
                    logger.debug("SETTING UP MAPPINGS: {}", songName);
                    for (SongMapping songMapping : song.getMappings()) {
                        mappingsMap.put(
                                ByteBuffer.wrap(songMapping.getReceive().getContent().getBytes()),
                                ByteBuffer.wrap(songMapping.getReply().getContent().getBytes()));
                        mappingsNameMap.put(
                                ByteBuffer.wrap(songMapping.getReceive().getContent().getBytes()), songMapping.getReceive().getName()
                        );
                        mappingsNameMap.put(
                                ByteBuffer.wrap(songMapping.getReply().getContent().getBytes()), songMapping.getReply().getName()
                        );
                    }
                }

                if (! song.getPostMappings().isEmpty()) {
                    System.out.println("=> HAS POST MAPPINGS");
                    logger.debug("SETTING UP POST-MAPPINGS: {}", songName);
                    songControl.setPostMappings(new ArrayList<>());
                    songControl.getPostMappings().addAll(song.getPostMappings());
                }
            } else {
                System.out.println("NO SONG WITH PART FOUND " + (songName+part) + " SO DOING NOTHING");
            }
        }
    }

    private void sendPreMappings () {
        // Execute pre-mappings
        try {
            for (Sysex sysex : songControl.getPreMappings()) {
                sysexWriter.send(sysex.getName(), sysex);
                Thread.sleep(100);
            }
            preMappingsSent = true;
        } catch (InterruptedException | InvalidMidiDataException | MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }

    private void sendPostMappings () {
        // Execute post-mappings
        try {
            for (Sysex sysex : songControl.getPostMappings()) {
                sysexWriter.send(sysex.getName(), sysex);
            }
        } catch (InvalidMidiDataException | MidiUnavailableException e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }

    private void handleSysexMessage(SysexMessage message) {
        String hexMessage = SysexToHexStringConvertor.convertToHexString(message.getMessage());
        logger.debug("RECEIVED SYSEX MESSAGE: {}", hexMessage);
        if (hexMessage.startsWith("F0 43 73 01 52 26")) {
            // It is a song name => use songResolver
            logger.debug("IS A SONG");
            String songName = songResolver.resolveSongName(hexMessage);

            comm.showMessage(SELECT_SONG, songName);

            processSongInformation(songName);
        } else if (songIsPlaying) {
            logger.debug("SONG IS PLAYING => CHECKING MAPPING");
            ByteBuffer inbound = ByteBuffer.wrap(message.getMessage());
            ByteBuffer outbound = mappingsMap.get(inbound);
/*            if (outbound != null) {
                try {
                    System.out.println("RECEIVED => EXECUTE REPLY (FIRST SLEEP)");
                    Thread.sleep(1000);
                    logger.debug("MAPPING FOUND => EXECUTE REPLY");
                    comm.showMessage(INBOUND, mappingsNameMap.get(inbound));
                    sysexWriter.sendBytes(mappingsNameMap.get(outbound), outbound.array(), true);
                } catch (InvalidMidiDataException | MidiUnavailableException | InterruptedException e) {
                    logger.error("Exception. CAUSE {}", e.getMessage());
                } */
            if (outbound != null) {
                new Thread(() -> {
                    try {
                        Thread.sleep(100);
                        if (!songIsPlaying) {
                            return;
                        }
                        comm.showMessage(INBOUND, mappingsNameMap.get(inbound));
                        sysexWriter.sendBytes(mappingsNameMap.get(outbound), outbound.array(), true);
                    } catch (Exception e) {
                        logger.error("Exception. CAUSE {}", e.getMessage());
                    }
                }).start();
            } else {
                // No mapping found: just send the raw sysex hex to the monitor
                logger.debug("MAPPING NOT FOUND => JUST FORWARD");
                comm.showMessage(UNKNOWN, hexMessage);
            }
        }
    }

    private static final byte ACTIVE_SENSING = -2;
    private static final byte STOP = -4;
    private static final byte START = -6;

    private void handleMidiMessage(ShortMessage message) {
        byte[] rawBytes = message.getMessage();

        /*
         * I'm not interested in ACTIVE SENSING messages
         */
        if (rawBytes[0] != ACTIVE_SENSING) {
            if (rawBytes[0] == START && songIsValid) {
                logger.debug("STARTED SONG: {}", selectedSong);
                comm.showMessage(CommunicationType.INBOUND, "Start");
                songIsPlaying = true;
                logger.debug("SENDING PRE MAPPINGS");
                sendPreMappings();
            } else if (rawBytes[0] == STOP && songIsPlaying) {
                logger.debug("STOPPED SONG: {}", selectedSong);

                songIsPlaying = false;
                comm.showMessage(CommunicationType.INBOUND, "Stop");
                logger.debug("SENDING POST MAPPINGS");
                sendPostMappings();
            }
        }
    }

    private final DeviceInfo dev;

    public KeyboardPlayService(DeviceInfo dev) {
        this.dev = dev;
    }

    private PlayHandler interruptedHandler = null;

    public void setOnInterruptHandler(PlayHandler handler) {
        this.interruptedHandler = handler;
    }

    /**
     * This is the entry point of the service (called when service.start() is executed
     *
     * @return nothing
     */
    @Override
    protected Task<Void> createTask() {
        selectedSong = "";

        if (dev == null || dev.getMidiOutputDevice() == null) {
            return null;
        }

        return new Task<>() {

            /**
             * Entry point of the task itself. Here the thread starts executing
             */
            @Override
            protected Void call() throws Exception {
                MidiDevice outDev = dev.getMidiOutputDevice();
                if (outDev == null) {
                    return null;
                }

                Receiver keyboardReceiver = new Receiver() {
                    @Override
                    public void send(MidiMessage message, long timeStamp) {
                        if (message instanceof SysexMessage sysexMessage) {
                            handleSysexMessage(sysexMessage);
                        } else if (message instanceof ShortMessage midiMessage) {
                            handleMidiMessage(midiMessage);
                        }
                    }

                    @Override
                    public void close() {
                        // Do not close dev here
                    }
                };

                Transmitter sharedTx = dev.getTransmitter();
                Receiver previousReceiver = sharedTx.getReceiver();
                sharedTx.setReceiver(keyboardReceiver);

                try {
                    while (!isCancelled()) {
                        try {
                            Thread.sleep(FOREVER);
                        } catch (InterruptedException e) {
                            if (isCancelled()) {
                                sendToKeyboard("Stop Style", "F0 43 60 7D F7");
                                if (interruptedHandler != null) {
                                    interruptedHandler.execute();
                                }
                                break;
                            }
                        }
                    }
                } finally {
                    if (sharedTx.getReceiver() == keyboardReceiver) {
                        sharedTx.setReceiver(previousReceiver);
                    }
                }

                return null;
            }
        };
    }

    private void sendToKeyboard(String sysexName, String sysex) {
        try {
            sysexWriter.sendBytes(sysexName, hex(sysex), true);
        } catch (Exception e) {
            logger.error("Exception. CAUSE {}", e.getMessage());
        }
    }
}
