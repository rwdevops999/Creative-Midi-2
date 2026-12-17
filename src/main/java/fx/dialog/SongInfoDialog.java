package fx.dialog;

import entity.playlist.Song;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.stage.StageStyle;
import javafx.stage.Window;
import javafx.util.Duration;
import util.properties.AppProperties;
import util.properties.PropertyKeys;

import java.io.InputStream;

public class SongInfoDialog extends Dialog<Void>  {
    private Font titlefont;
    private final Font datafont;

    public SongInfoDialog() {
        super();

        try (InputStream in = SongInfoDialog.class.getClassLoader()
                .getResourceAsStream("fonts/GreatVibes-Regular.ttf")) {
            titlefont = Font.loadFont(in, 42);
        } catch (Exception e) {
            titlefont = Font.getDefault();
        }

        datafont = Font.font("System", FontWeight.BOLD, FontPosture.REGULAR, 42);
    }

    public SongInfoDialog(Song song) {
        this();

        initStyle(StageStyle.UNDECORATED);

        VBox content = new VBox(10);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(16));
        content.setMinSize(420, 260);

        buildContent(content, song);

        DialogPane pane = getDialogPane();
        pane.setPadding(Insets.EMPTY);
        pane.setBackground(new Background(
                new BackgroundFill(Color.LIGHTYELLOW, CornerRadii.EMPTY, Insets.EMPTY)
        ));
        pane.setBorder(new Border(new BorderStroke(
                Color.BLACK, BorderStrokeStyle.SOLID, CornerRadii.EMPTY, new BorderWidths(1)
        )));
        pane.setContent(content);

        this.show();

        int timing = AppProperties.getInstance().getPropertyAsInteger(PropertyKeys.SONG_TIMING, 3);
        PauseTransition delay = new PauseTransition(Duration.seconds(timing));
        delay.setOnFinished(e -> {
            getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            close();
        });
        delay.play();
    }

    private Label addSongInfo (VBox content, String data, int priority, Font font) {
        Label lbl = new Label(data);
        double fontSize = 14.0 * priority;
        lbl.setFont(Font.font(font.getFamily(), fontSize));
        content.getChildren().add(lbl);

        return lbl;
    }

    private void buildContent(VBox content, Song song) {
        String songName = song.getName();
        Label songNameLabel = addSongInfo(content, songName, 3, titlefont);
        songNameLabel.setTextOverrun(OverrunStyle.CLIP);
        songNameLabel.setWrapText(false);
        songNameLabel.textProperty().addListener((obs, oldText, newText) ->
                Platform.runLater(() -> {
                    getDialogPane().autosize();
                    getDialogPane().requestLayout();
                    Window window = getDialogPane().getScene() != null ? getDialogPane().getScene().getWindow() : null;
                    if (window != null) {
                        window.sizeToScene();
                    }
                })
        );

        if (song.getSongInfo() != null) {
            String performer = song.getSongInfo().getPerformer();
            addSongInfo(content, performer, 2, titlefont);
            String scale = song.getSongInfo().getScale().toString();
            String signature = song.getSongInfo().getSignature().toString();
            String tempo = song.getSongInfo().getTempo() + " bpm";
            addSongInfo(content, String.format("(%s\t%s\t%s)", scale, signature, tempo), 1, datafont);
        }
    }
}
