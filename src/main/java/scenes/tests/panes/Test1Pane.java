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
import util.registry.CommunicationMessage;
import util.sysex.SysexWriter;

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
//        MbtSpinner mbtSpinner = new MbtSpinner(4, 1920);
//        getChildren().add(mbtSpinner);
/*        Button testButton = new Button("Test");
        testButton.setOnAction(event -> handleTest());
        getChildren().add(testButton); */
    }

    private final CommunicationMessage comm = CommunicationMessage.getInstance();

    private void handleTest() {
        Sysex sysex = SysexContainer.getInstance().getSysexByName("Tempo");
        if (sysex != null) {
            TempoFunction tf = (TempoFunction)ParameterizedFunctionFactory.getInstance().getParameterizedFunction("Tempo");
            Parameter param = tf.apply(117);

            String tempoSysex = sysex.getContent().getSysex().replace(param.getParameterString(), param.getReplacementString());
            sysex.getContent().setParameterized(false);
            sysex.getContent().setSysex(tempoSysex);
            try {
                SysexWriter.getInstance().sendBytes(sysex.getContent().getBytes(), true);
            } catch (Exception e) {
                System.out.println("EXCEPTION: " + e.getMessage());
            }
        }
    }

    private void runTest() {

    }
}
