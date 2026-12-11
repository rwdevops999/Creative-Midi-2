package scenes.tests.panes;

import entity.voice.Group;
import entity.voice.Patch;
import fx.component.ImageButton;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import util.app.AppInfo;
import util.registry.Registry;
import util.voice.InstrumentProvider;
import util.voice.InstrumentProviderFactory;

import java.awt.Image;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.*;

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
