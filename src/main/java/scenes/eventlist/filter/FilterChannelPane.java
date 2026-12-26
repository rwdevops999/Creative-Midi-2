package scenes.eventlist.filter;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.scene.control.CheckBox;
import javafx.scene.layout.VBox;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.eventlist.filter.subpanes.ChannelFilterPane;
import util.user.UserData;

public class FilterChannelPane extends VBox {
    private static final Logger logger = LoggerFactory.getLogger(FilterChannelPane.class);

    public FilterChannelPane() {
        super();

        setId("FilterChannelPane");
    }

    private EventListFilterPane parent;
    public FilterChannelPane(EventListFilterPane owner) {
        this();

        this.parent = owner;

        buildPane();
    }

    @Getter
    ChannelFilterPane channelFilterPane;

    private final IntegerProperty dsMask = new SimpleIntegerProperty(UserData.getInstance().getFilterBlock().getFilterChannels());

    private  void buildPane() {
        System.out.println("Building Channel Pane with value " + dsMask.get());
        channelFilterPane = new ChannelFilterPane(dsMask);
        dsMask.addListener((observable, oldValue, newValue) -> getEventListFilterPane().getEventListPane().setFilterChannels(newValue.intValue()));

        getChildren().add(channelFilterPane);
    }

    // ACCESSOR
    public EventListFilterPane getEventListFilterPane() {
        return this.parent;
    }
}
