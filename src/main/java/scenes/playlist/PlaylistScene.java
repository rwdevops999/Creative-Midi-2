package scenes.playlist;

import javafx.concurrent.Service;
import javafx.scene.layout.Pane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.base.Base;
import scenes.base.BaseClosePane;
import scenes.eventlist.EventListPane;
import util.app.AppInfo;
import util.app.scene.IScene;
import util.registry.Registry;

public class PlaylistScene implements IScene {
    private static final Logger logger = LoggerFactory.getLogger(PlaylistScene.class);

    @Override
    public Pane render(IScene callingScene) {
        logger.debug("Starting Playlist Search");

        Registry.getInstance().showStatus("Using the playlist");

        Base base = new Base(new PlaylistPane(), callingScene, true);
        BaseClosePane closePane = base.getClosePane();
        closePane.setActionHandler(event -> {
            Service<Void> service = AppInfo.INSTANCE.getKeyboardService();
            if (service != null) {
                Registry.getInstance().showStatus("Stopped playing the playlist");

                if (service.isRunning()) {
                    System.out.println("Stopping playlist play");
                    service.cancel();
                }

                AppInfo.INSTANCE.setKeyboardService(null);
            }
        });


        return new Base(new PlaylistPane(), callingScene, true);
    }
}
