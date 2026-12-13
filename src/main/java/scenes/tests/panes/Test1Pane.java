package scenes.tests.panes;

import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import util.communication.CommunicationType;
import util.keyboards.yamaha.KeyboardUtil;
import util.keyboards.yamaha.entity.KbDrive;
import util.keyboards.yamaha.entity.Keyboard;
import util.registry.CommunicationMessage;

import java.util.HashMap;
import java.util.Map;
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
        Button testButton = new Button("Test");
        testButton.setOnAction(event -> handleTest());
        getChildren().add(testButton);
    }

    private final CommunicationMessage comm = CommunicationMessage.getInstance();

    private void handleTest() {
        comm.showMessage(CommunicationType.SELECT_SONG, "This is a select song");
        comm.showMessage(CommunicationType.INBOUND, "This is an inbound message");
        comm.showMessage(CommunicationType.OUTBOUND, "This is an outbound message");
        comm.showMessage(CommunicationType.ERROR, "This is an error");
        comm.showMessage(CommunicationType.WARNING, "This is a warning");
        comm.showMessage(CommunicationType.INFO, "This is information");
        comm.showMessage(CommunicationType.UNKNOWN, "This is an unknown message");
    }

    private void runTest() {

    }
}
