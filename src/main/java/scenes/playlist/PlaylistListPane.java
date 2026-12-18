package scenes.playlist;

import entity.playlist.Song;
import fx.dialog.DialogFactory;
import fx.dialog.SongInfoDialog;
import fx.display.EntityListCell;
import javafx.collections.FXCollections;
import javafx.scene.control.ListView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.playlist.container.PlaylistContainer;
import scenes.sysex.statemachine.States;
import util.registry.AppEvent;
import util.registry.Registry;

import java.util.List;

import static util.Util.*;
import static util.app.colors.ColorScheme.getColor;

public class PlaylistListPane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(PlaylistListPane.class);

    public PlaylistListPane() {
        super();

        setId("PlaylistListPane");
    }

    PlaylistPane parent;
    public PlaylistListPane(PlaylistPane owner, double width, double height) {
        this();

        this.parent = owner;

        setPaneSizeAsPercentage(this, owner, width, height);
//        showSmallPaneBorder(this, getColor("border", "red"));

        setPaneBackground(this);

        buildPane();
        setListviewItems();

        Registry.getInstance().register("SongHandler", event -> {
            if (event != null && AppEvent.AppEventType.SONG.equals(event.type())) {
                String songName = (String)event.data();

                int part = 1;

                boolean available = PlaylistContainer.getInstance().contains(songName);
                if (! available) {
                    songName = songName+part;
                    available = PlaylistContainer.getInstance().contains(songName);
                }

                if (! available) {
                    DialogFactory.getInstance().renderErrorDialog("Song is not in playlist");
                } else {
                    Song selectedSong = PlaylistContainer.getInstance().getSongByName(songName);

                    new SongInfoDialog(selectedSong);

                    // This should trigger the change listener in (1)
                    songListView.getSelectionModel().select(PlaylistContainer.getInstance().getSongByName(songName));
                }
            }
        });
    }

    private ListView<Song> songListView;
    private void buildPane() {
        logger.debug("Building {}", getId());

        songListView = new ListView<>();
        songListView.setCellFactory(listView -> new EntityListCell<>());
        VBox.setVgrow(songListView, Priority.ALWAYS);
        getChildren().add(songListView);

        // (1) Song select change listener
        songListView.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, newValue) -> {
            getPlaylistPane().changeState(States.SELECT);
            getPlaylistPane().getPlaylistDetailsPane().getSongDetailsPane().setSong(newValue, false);
        });

        logger.debug("Built {}", getId());
    }

    private void setListviewItems() {
        songListView.getItems().clear();
        List<Song> songList = PlaylistContainer.getInstance().getPlayList().stream().sorted().toList();
        songListView.setItems(FXCollections.observableArrayList(songList));
    }

    public void reload(Song songToSelect) {
        setListviewItems();
        if (songToSelect != null) {
            songListView.getSelectionModel().select(songToSelect);
            songListView.scrollTo(songToSelect);
        } else {
            songListView.getSelectionModel().clearSelection();
            getPlaylistPane().changeState(States.IDLE);
            getPlaylistPane().getPlaylistDetailsPane().getSongDetailsPane().setSong(null, false);
        }
    }

    // ACCESSORS
    public PlaylistPane getPlaylistPane() {
        return parent;
    }
}
