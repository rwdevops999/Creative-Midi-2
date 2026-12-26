package scenes.tests.panes;

import javafx.scene.layout.HBox;
import util.midi.MidiExtensions;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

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
        File withMeta = new File("./data/work/with.mid");
        File withoutMeta = new File("./data/work/without.mid");
        File outFile = new File("./data/work/metamerged.mid");

        Set<Integer> allowedMetaTypes = new HashSet<>();
        allowedMetaTypes.add(0x05);
        allowedMetaTypes.add(0x7F);

        try {
            MidiExtensions.mergeMetaEvents(withMeta, withoutMeta, outFile, allowedMetaTypes);
        } catch (Exception e) {
            System.out.println("Error while merging midi");
        }
    }
}
