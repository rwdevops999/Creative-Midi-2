package scenes.tests.panes;

import javafx.scene.layout.HBox;
import static util.Util.setPaneBackground;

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
