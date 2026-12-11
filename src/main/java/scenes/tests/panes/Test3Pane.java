package scenes.tests.panes;

import javafx.scene.layout.HBox;
import static util.Util.setPaneBackground;

public class Test3Pane extends HBox {
    public Test3Pane() {
        super();

        setId("Test3Pane");

        setPaneBackground(this);

        setupTest();
        try {
            runTest();
        } catch (Exception ex) {
            System.out.println("EXCEPTION: " + ex.getMessage());
        }
    }

    private  void  setupTest() {
    }

    private void runTest() {
    }
}
