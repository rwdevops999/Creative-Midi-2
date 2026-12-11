package scenes.voice;

import javafx.scene.layout.VBox;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.Util;

public class VoiceResultPane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(VoiceResultPane.class);

    public VoiceResultPane() {
        super();

        setId("VoiceResultPane");
    }

    private VoicePane parent;
    public VoiceResultPane(VoicePane owner, double width) {
        this();

        Util.setPaneWidthAsPercentage(this, owner, width);

        parent = owner;

        buildPane();
    }

    @Getter
    private VoiceListPane voiceListPane;

    @Getter
    private VoiceFilterPane voiceFilterPane;

    private void buildPane() {
        logger.debug("building {}", getId());

        voiceFilterPane = new  VoiceFilterPane(this, 9.8);
        voiceListPane = new VoiceListPane(this, 79.9);

        getChildren().add(voiceFilterPane);
        getChildren().add(voiceListPane);
        getChildren().add(new  VoicePlayPane(this, 9.8));

        logger.debug("built {}", getId());
    }

    // ACCESSORS
    public VoicePane getVoicePane() {
        return parent;
    }
}

