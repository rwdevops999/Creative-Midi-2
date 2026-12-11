package scenes.voice;

import javafx.scene.layout.HBox;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.sysex.consumers.*;
import static util.Util.setPaneBackground;

@Getter
public class VoicePane extends HBox {
    private static final Logger logger = LoggerFactory.getLogger(VoicePane.class);

    public VoicePane() {
        super();

        setId("VoicePane");

        buildPane();
    }

    // ACCESSORS
    private VoiceSearchPane voiceSearchPane;
    private VoiceResultPane voiceResultPane;
    private void buildPane() {
        logger.debug("Building {}", getId());

        setPaneBackground(this);

        /*
         * This needs to be created first because it is used in voiceSearchPane
         */
        voiceResultPane = new VoiceResultPane(this, 74.8);
        voiceSearchPane = new VoiceSearchPane(this, 25);
        getChildren().add(voiceSearchPane);
        getChildren().add(voiceResultPane);

        logger.debug("Built {}", getId());
    }

}
