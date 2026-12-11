package fx.component;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.VBox;
import lombok.Getter;

public class CopyButtonsPane extends VBox {
    public CopyButtonsPane() {
        super();

        setId("CopyButtonsPane");

        setSpacing(5);

        setMinSize(40, 140);
        setMaxSize(40, 140);
        setPrefSize(40, 140);

        setAlignment(Pos.CENTER);

        buildPane();
    }

    private static final String flatButtonStyle =
            "-fx-background-color: #a9a9a9; " +          // Gray background (or 'transparent')
                    "-fx-background-radius: 0; " +       // Square corners
                    "-fx-text-fill: #333333; " +         // Text color
                    "-fx-font-size: 14px; " +            // Text size
                    "-fx-font-weight: bold; " +          // Bold text
                    "-fx-cursor: hand;";

    @Getter
    private Button addAllButton;
    @Getter
    private Button addSelectionButton;
    @Getter
    private Button deleteSelectionButton;
    @Getter
    private Button deleteAllButton;

    private void buildPane() {
        addAllButton = new Button("»"); // >>
        addAllButton.setAlignment(Pos.CENTER);
        addAllButton.setStyle(flatButtonStyle);
        addAllButton.setOnAction(e -> {
        });
        getChildren().add(addAllButton);

        addSelectionButton = new Button(">"); // >
        addSelectionButton.setStyle(flatButtonStyle);
        addSelectionButton.setAlignment(Pos.CENTER);
        addSelectionButton.setOnAction(e -> {
        });
        getChildren().add(addSelectionButton);

        deleteSelectionButton = new Button("<"); // <
        deleteSelectionButton.setStyle(flatButtonStyle);
        deleteSelectionButton.setAlignment(Pos.CENTER);
        deleteSelectionButton.setOnAction(e -> {
        });
        getChildren().add(deleteSelectionButton);

        deleteAllButton = new Button("«"); // <<
        deleteAllButton.setAlignment(Pos.CENTER);
        deleteAllButton.setStyle(flatButtonStyle);
        deleteAllButton.setOnAction(e -> {
        });
        getChildren().add(deleteAllButton);
    }
}
