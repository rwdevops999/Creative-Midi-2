package util;

import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.util.Duration;

public class Toast {

    public static void show(Stage owner, String message, Color bgColor, double width, double height) {
/*        Label label = new Label(message);
        label.setTextFill(Color.BLACK);
        label.setFont(Font.font("System", FontWeight.BOLD, 16)); // Bold text, 16px size
        label.setWrapText(true);                                  // Wraps long text onto new lines
        label.setAlignment(Pos.CENTER);                           // Centers text inside the box
        label.setPrefSize(width, height);                         // Sets exact popup dimensions
        label.setPadding(new Insets(15));
        label.setBackground(new Background(new BackgroundFill(bgColor, new CornerRadii(8), Insets.EMPTY)));

        Popup popup = new Popup();
        popup.getContent().add(label);
        popup.show(owner);

        PauseTransition delay = new PauseTransition(Duration.seconds(3));
        delay.setOnFinished(e -> popup.hide());
        delay.play(); */
    }
}
