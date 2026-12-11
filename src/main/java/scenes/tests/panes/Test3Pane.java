package scenes.tests.panes;

import entity.NameEntity;
import entity.sysex.Sysex;
import fx.component.LightIndicatorButton;
import javafx.geometry.Insets;
import javafx.scene.layout.HBox;
import scenes.sysex.container.SysexContainer;
import scenes.sysex.parametrized.Parameter;
import scenes.sysex.parametrized.ParametrizedFunctionFactory;
import scenes.sysex.parametrized.ParametrizedFunctions;
import util.app.AppInfo;
import util.sysex.SysexWriter;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiUnavailableException;
import java.util.function.Function;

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
