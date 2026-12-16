package scenes.tests.panes;

import entity.midi.TimeSignature;
import entity.playlist.ScaleInfo;
import entity.playlist.SignatureInfo;
import entity.playlist.Song;
import fx.dialog.SongInfoDialog;
import javafx.scene.control.Button;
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
//        runTest();
//        runTest2();
    }

    private  void  setupTest() {
        Button test1 = new Button("Test1");
        getChildren().add(test1);
        test1.setOnAction(e -> runTest());
        Button test2 = new Button("Test2");
        getChildren().add(test2);
        test2.setOnAction(e -> runTest2());
    }

    private void runTest() {
        Song song = new Song();

        song.setName("My Song in a very, very long string");
        song.getSongInfo().setPerformer("ikzelf");
        song.getSongInfo().setTempo(123);
        song.getSongInfo().setScale(new ScaleInfo());
        song.getSongInfo().setSignature(new SignatureInfo());

        new SongInfoDialog(song);
    }

    private void runTest2() {
        Song song = new Song();

        song.setName("Du");
        song.getSongInfo().setPerformer("Peter Maffay");
        song.getSongInfo().setTempo(123);
        song.getSongInfo().setScale(new ScaleInfo());
        song.getSongInfo().setSignature(new SignatureInfo());

        new SongInfoDialog(song);
    }
}
