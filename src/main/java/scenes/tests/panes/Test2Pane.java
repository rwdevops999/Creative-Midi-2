package scenes.tests.panes;

import entity.midi.Midi;
import fx.dialog.SrcDstListDialog;
import javafx.geometry.Insets;
import javafx.scene.layout.HBox;
import util.keyboards.yamaha.KbCommunication;
import util.midi.MidiWriter;
import util.sysex.SysexWriter;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.ShortMessage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static util.Util.setPaneBackground;
import static util.keyboards.yamaha.General.hex;

public class Test2Pane extends HBox {
    public Test2Pane() {
        super();

        setId("Test2Pane");

        setPaneBackground(this);

        setupTest();
        runTest();
    }

    private  void  setupTest() {
    }

    private void runTest() {
    }

}
