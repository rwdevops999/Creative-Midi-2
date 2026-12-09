package scenes.tests.panes;

import fx.component.LightIndicatorButton;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import util.AppNotifications;
import util.Constants;
import util.Toast;
import util.app.AppInfo;
import util.communication.CommunicationType;
import util.registry.CommunicationMessage;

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
        Button testButton = new Button("Test");
        testButton.setOnAction(event -> {
            Toast.show(AppInfo.INSTANCE.getPrimaryStage(), "Weisse Rosen Aus Athen", Color.ALICEBLUE, Constants.APP_WIDTH * .8, Constants.APP_HEIGHT * .6);
        });
        getChildren().add(testButton);
    }

    private void runTest() {

    }
}
