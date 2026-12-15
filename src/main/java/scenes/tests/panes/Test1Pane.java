package scenes.tests.panes;

import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import scenes.sysex.parameterized.Parameter;
import scenes.sysex.parameterized.ParameterizedFunctionFactory;
import scenes.sysex.parameterized.TempoFunction;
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
        TempoFunction tf = (TempoFunction)ParameterizedFunctionFactory.getInstance().getParameterizedFunction("Tempo");
        Parameter sysex = tf.apply(117);

        System.out.println("BREAKIE");
    }

    private void runTest() {

    }
}
