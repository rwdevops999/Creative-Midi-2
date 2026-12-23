package scenes.tests.panes;

import entity.sysex.Sysex;
import fx.component.MbtSpinner;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import scenes.sysex.container.SysexContainer;
import scenes.sysex.parameterized.Parameter;
import scenes.sysex.parameterized.ParameterizedFunctionFactory;
import scenes.sysex.parameterized.TempoFunction;
import util.communication.CommunicationType;
import util.keyboards.yamaha.KeyboardUtil;
import util.keyboards.yamaha.entity.KbDrive;
import util.keyboards.yamaha.entity.Keyboard;
import util.midi.MidiMetaMerger;
import util.registry.CommunicationMessage;
import util.sysex.SysexWriter;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static util.Util.setPaneBackground;

public class Test1Pane extends HBox {
    public Test1Pane() {
        super();

        setId("Test1Pane");

        setPaneBackground(this);

        setupTest();
        runTest();
    }

    private  void  setupTest() {
        setSpacing(5);
        buildPane();
    }

    private void buildPane() {
        runTest();
    }

    private void handleTest() {
    }

    private void runTest() {
        File metaFile = new File("./data/work/meta.mid");
        File nonmetaFile = new File("./data/work/non-meta.mid");
        File outFile = new File("./data/work/merged.mid");

        Set<Integer> allowed = new HashSet<>();
        allowed.add(0x05);
        allowed.add(0x7F);

        try {
            MidiMetaMerger.mergeMetaEvents(metaFile, nonmetaFile, outFile, allowed);
        } catch (Exception e) {
            System.out.println("Error while merging meta and non-meta files");
        }
    }
}
