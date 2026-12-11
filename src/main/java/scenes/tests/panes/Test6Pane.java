package scenes.tests.panes;

import javafx.scene.layout.VBox;
import util.registry.Registry;
import static util.Util.setPaneBackground;

public class Test6Pane extends VBox {
    public Test6Pane() {
        super();

        setId("Test6Pane");

        setPaneBackground(this);

        Registry.getInstance().showStatus("Running Test6");

        setupTest();
        runTest();
    }

    private void setupTest() {
        setSpacing(10);
    }

    private void runTest() {
    }
}
