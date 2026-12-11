package scenes.eventlist.filter;

import javafx.geometry.Pos;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

public class FilterTitlePane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(FilterTitlePane.class);

    public FilterTitlePane() {
        super();

        setId("FilterTitlePane");

        setAlignment(Pos.CENTER);

        buildPane();
    }

    private  void buildPane() {
        logger.debug("Building {}", getId());

        InputStream fontStream = getClass().getClassLoader().getResourceAsStream("fonts/FenwickWoodtype.ttf");
        Font font = Font.loadFont(fontStream, 42);
        Text title = new Text("Midi Events List");
        title.setFont(font);
        setAlignment(Pos.CENTER);
        getChildren().add(title);

        logger.debug("Built {}", getId());
    }
}
