package scenes.tests.panes;

import entity.midi.TimeSignature;
import entity.playlist.ScaleInfo;
import entity.playlist.SignatureInfo;
import entity.playlist.Song;
import fx.dialog.SongInfoDialog;
import javafx.scene.layout.HBox;
import util.communication.CommunicationType;
import util.registry.CommunicationMessage;

import static util.Util.setPaneBackground;

public class Test2Pane extends HBox {
    public Test2Pane() {
        super();

        setId("Test2Pane");

        setPaneBackground(this);

        setupTest();
        runTest();
    }

    private  void  setupTest() {
    }

    private void runTest() {
        Song song = new Song();

        song.setName("My Song");
        song.getSongInfo().setPerformer("ikzelf");
        song.getSongInfo().setTempo(123);
        song.getSongInfo().setScale(new ScaleInfo());
        song.getSongInfo().setSignature(new SignatureInfo());

        new SongInfoDialog(song);
    }
}
