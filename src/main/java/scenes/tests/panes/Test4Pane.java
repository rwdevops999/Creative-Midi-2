package scenes.tests.panes;

import javafx.scene.layout.HBox;
import util.keyboards.yamaha.SysexBuilder;
import util.midi.MidiHelper;

import static util.Util.setPaneBackground;

public class Test4Pane extends HBox {

    public Test4Pane() {
        super();

        setId("Test4Pane");

        setPaneBackground(this);

        setupTest();
        runTest();
    }

    private  void  setupTest() {
    }

    private void runTest() {
    }
}
