package scenes.merge;

import javafx.scene.layout.Pane;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.base.Base;
import scenes.upload.UploadPane;
import util.app.scene.IScene;
import util.registry.Registry;

public class MergeScene implements IScene {
    private static final Logger logger = LoggerFactory.getLogger(MergeScene.class);

    @Override
    public Pane render(IScene callingScene) {
        logger.debug("Starting Merge Scene");

        Registry.getInstance().showStatus("Merge Midi");

        return new Base(new MergePane(), callingScene, true);
    }
}
