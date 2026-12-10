package scenes.eventlist;

import javafx.scene.layout.Pane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.base.Base;
import scenes.base.BaseClosePane;
import scenes.sysex.SysexPane;
import scenes.sysex.container.SysexContainer;
import util.app.AppInfo;
import util.app.scene.IScene;
import util.midi.MultiMidiPlayer;
import util.registry.Registry;

public class EventListScene implements IScene {
    private static final Logger logger = LoggerFactory.getLogger(EventListScene.class);

    @Override
    public Pane render(IScene callingScene) {
        logger.debug("Starting EventList Scene");

        Registry.getInstance().showStatus("Edit events");

        Base base = new Base(new EventListPane(), callingScene, true);
        BaseClosePane closePane = base.getClosePane();
        closePane.setActionHandler(event -> {
            EventListPane rootPane = (EventListPane)base.getContent();
            // TODO If it is necessary to stop playing when the pane is quitted uncomment next statement
//            MultiMidiPlayer.getInstance().stop();
        });

        return base;
    }
}
