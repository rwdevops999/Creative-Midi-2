package util.registry;

import entity.monitor.ColoredItem;
import lombok.Getter;
import util.communication.CommunicationType;

public class CommunicationMessage {
    @Getter
    private final static CommunicationMessage instance = new CommunicationMessage();

    private CommunicationMessage() {
    }

    public void showMessage(CommunicationType type, String message) {
        ColoredItem item = new ColoredItem(message, type);
        AppEvent event = new AppEvent(AppEvent.AppEventType.MONITOR, item);
        Registry.getInstance().post(event);
    }

}
