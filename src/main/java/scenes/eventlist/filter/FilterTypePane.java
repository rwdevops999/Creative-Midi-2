package scenes.eventlist.filter;

import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.eventlist.filter.subpanes.MidiTypeFilterPane;

public class FilterTypePane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(FilterTypePane.class);

    public FilterTypePane() {
        super();

        setId("FilterTypePane");
    }

    private EventListFilterPane parent;
    public FilterTypePane(EventListFilterPane owner) {
        this();

        this.parent = owner;

        buildPane();
    }

    private  void buildPane() {
        MidiTypeFilterPane midiTypeFilterPane = new MidiTypeFilterPane(this);
        getChildren().add(midiTypeFilterPane);
    }

    // ACCESSORS
    public EventListFilterPane getEventListFilterPane() {
        return parent;
    }
}
