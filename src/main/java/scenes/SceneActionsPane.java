package scenes;

import entity.NameEntity;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.playlist.PlaylistPane;
import scenes.sysex.SysexPane;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

import static util.Util.*;

public class SceneActionsPane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(SceneActionsPane.class);

    public SceneActionsPane() {
        super();

        setId("SceneActionsPane");

        setAlignment(Pos.TOP_CENTER);
        setPadding(new Insets(5, 0, 0, 0));
        setSpacing(5);
    }

    private Pane parent;

    public SceneActionsPane(Pane owner, int width, int height, BiConsumer<NameEntity, Pane>[] consumers, Supplier<NameEntity> supplier) {
        this();

        this.parent = owner;

        setPaneSizeAsPercentage(this, owner, width, height);

        setPaneBackground(this);

        buildPane(consumers, supplier);
    }

    private static final int BUTTON_WIDTH = 100;
    private void buildPane(BiConsumer<NameEntity, Pane>[] consumers, Supplier<NameEntity> supplier) {
        logger.debug("Building {}", getId());

        final Pane pane = this;

        for (BiConsumer<NameEntity, Pane> consumer : consumers) {
            if (consumer instanceof NameEntity nameConsumer) {
                Button button = new Button(nameConsumer.getName());
                button.setId(nameConsumer.getName());
                button.setMaxWidth(BUTTON_WIDTH);
                button.setPrefWidth(BUTTON_WIDTH);
                button.setMinWidth(BUTTON_WIDTH);
                button.setId(nameConsumer.getName());
                button.setVisible(false);
                button.setOnAction(event -> consumer.accept(supplier.get(), pane));
                getChildren().add(button);
            }
        }

        logger.debug("Built {}", getId());
    }

    public void hideAllButtons() {
        getChildren().forEach(node -> node.setVisible(false));
    }

    public boolean showButton(String name, boolean show) {
        Button button = (Button)lookup("#" + name);
        if (button != null) {
          button.setVisible(show);
          return true;
        }

        return false;
    }

    public void showButtonNames(String ...names) {
        for (String name : names) {
            if (showButton(name, true)) {
                break;
            }
        }
    }

    public void renameActionButtonName(String currentName, String newName) {
        Button button = (Button)lookup("#" + currentName);
        if (button != null) {
            button.setText(newName);
            button.setId(newName);
        }
    }

    // ACCESSOR
/*    public SysexPane getSysexPane() {
        return (SysexPane) parent;
    }

    public PlaylistPane getPlaylistPane() {
        return (PlaylistPane) parent;
    } */

    public <T> T getPane() {
        return (T)parent;
    }
}
