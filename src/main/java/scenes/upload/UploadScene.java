package scenes.upload;

import javafx.scene.layout.Pane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.base.Base;
import util.app.scene.IScene;
import util.registry.Registry;

public class UploadScene implements IScene {
    private static final Logger logger = LoggerFactory.getLogger(UploadScene.class);

    @Override
    public Pane render(IScene callingScene) {
        logger.debug("Starting Upload Scene");

        Registry.getInstance().showStatus("Upload Style or Midi");

//        return new Base(new UploadPane(), callingScene, true);
        return new Base(UploadStackPane.create(), callingScene, true);
    }
}
