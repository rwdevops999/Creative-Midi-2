package fx.dialog;

import javafx.scene.Scene;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

public class AboutDialog extends Stage {
    public AboutDialog(Window owner, String version) {
        if (owner != null) {
            initOwner(owner);
        }

        initStyle(StageStyle.UNDECORATED);
        setTitle("About Creative Midi");

        VBox content = new VBox(10);
        content.setStyle("-fx-padding: 20px; -fx-alignment: center; -fx-background-color: white; -fx-border-color: black; -fx-border-width: 1px;");
        content.getChildren().add(new Label("Creative Midi Version : " + version));

        setScene(new Scene(content));
        centerOnScreen();
    }
}