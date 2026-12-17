package fx.component;

import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;

import java.util.Objects;

public class IconButton extends HBox {
    public IconButton() {
        super();

        setSpacing(5);
        setAlignment(Pos.CENTER);

        setPadding(new Insets(5));
    }

    public IconButton(String name, String tooltip, String iconName, EventHandler<ActionEvent> handler) {
        this();

        Tooltip tooltipField = new Tooltip( tooltip);

//        Image icon = new Image(Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(iconName)));
        Image icon = new Image(
                Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(iconName)),
                48, 48, true, true
        );
        ImageView imageView = new ImageView(icon);
        imageView.setFitWidth(24);
        imageView.setFitHeight(24);
        System.out.println(iconName + " | error=" + icon.isError() + " | size=" + icon.getWidth() + "x" + icon.getHeight());

        Button button = new Button();
        button.setId(name);
        button.setGraphic(imageView);
        button.setOnAction(handler);
        button.setTooltip(tooltipField);

        getChildren().add(button);
    }
}
