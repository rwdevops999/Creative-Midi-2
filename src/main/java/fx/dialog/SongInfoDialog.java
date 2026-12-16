package fx.dialog;

import entity.playlist.ScaleInfo;
import entity.playlist.Song;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import util.properties.AppProperties;
import util.properties.PropertyKeys;

import java.io.InputStream;

public class SongInfoDialog extends Dialog<Void>  {
    private Font font;

    public SongInfoDialog() {
        super();

/*        try (InputStream in = SongInfoDialog.class.getClassLoader()
                .getResourceAsStream("fonts/GreatVibes-Regular.ttf")) {
            font = Font.loadFont(in, 42);
        } catch (Exception e) {
            font = Font.getDefault();
        } */
        font = Font.font("System", FontWeight.BOLD, FontPosture.REGULAR, 42);
    }

    public SongInfoDialog(Song song) {
        this();

        initStyle(StageStyle.UNDECORATED);

        VBox content = new VBox(10);
        content.setAlignment(Pos.CENTER);

        buildContent(content, song);

        Background bg = new Background(
                new BackgroundFill(Color.LIGHTYELLOW, CornerRadii.EMPTY, Insets.EMPTY)
        );

        getDialogPane().setBackground(bg);
        getDialogPane().setContent(content);
        getDialogPane().setStyle("-fx-border-color: black; -fx-border-width: 1px;");

        DialogPane pane = getDialogPane();
        pane.setPrefSize(420, 260);

//        pane.setMinSize(420, 260);
//        pane.setMaxSize(420, 260);

        this.show();

        int timing = AppProperties.getInstance().getPropertyAsInteger(PropertyKeys.SONG_TIMING, 3);
        PauseTransition delay = new PauseTransition(Duration.seconds(timing));
        delay.setOnFinished(e -> {
            getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            close();
        });
        delay.play();
    }

    private void addSongInfo (VBox content, String data, int priority) {
        Label lbl = new Label(data);
        double fontSize = 14.0 * priority;
        lbl.setFont(Font.font(font.getFamily(), fontSize));
        content.getChildren().add(lbl);
    }

    private void buildContent(VBox content, Song song) {
        String songName = song.getName();
        addSongInfo(content, songName, 3);

        if (song.getSongInfo() != null) {
            String performer = song.getSongInfo().getPerformer();
            addSongInfo(content, performer, 2);
            String scale = song.getSongInfo().getScale().toString();
            String signature = song.getSongInfo().getSignature().toString();
            String tempo = song.getSongInfo().getTempo() + " bpm";
            addSongInfo(content, String.format("(%s\t%s\t%s)", scale, signature, tempo), 1);
        }
    }
}
