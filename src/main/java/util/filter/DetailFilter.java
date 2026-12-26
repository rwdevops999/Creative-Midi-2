package util.filter;

import entity.events.FilterBlock;
import fx.dialog.SrcDstListDialog;
import lombok.Getter;
import util.app.AppInfo;
import util.midi.EventKeyType;
import util.user.UserData;

import java.util.*;

import static util.Util.toPascalCaseWithAcronyms;

public class DetailFilter {
    @Getter
    private static final DetailFilter instance = new DetailFilter();
    private DetailFilter() {
    }

    public FilterBlock executeFiltering(String type, FilterBlock filterBlock, List<String> acronyms) {
        String key = type.toUpperCase() + "_";

        List<EventKeyType> dstTypeList = filterBlock.getEventsToFilter(type);

        // 1. Retrieve the events from EventKeyType
        List<EventKeyType> srcTypeList = new ArrayList<>(Arrays.asList(EventKeyType.values()));
        if (dstTypeList != null && ! dstTypeList.isEmpty()) {
            srcTypeList.removeAll(dstTypeList);
        }

        List<String> srcEvents = srcTypeList.stream().map(Enum::toString).filter(s -> s.startsWith(key)).toList();

        // 2. Make list readable;
        // - This means remove key from the elements
        // - Change XXX_YYY to pascal case Xxx Yyy (e. NOTE_ON => Note On)
        srcEvents = srcEvents.stream().map(s -> toPascalCaseWithAcronyms(s.replaceFirst("_", "@#").split("@#")[1], acronyms)).sorted().toList();

        // 3. Get the events from FilterBlock
//        List<EventKeyType> dstTypeList = filterBlock.getEventsToFilter(type);
        List<String> dstEvents = dstTypeList.stream().map(Enum::toString).filter(s -> s.contains(key)).toList();

        // 4. Make List readable
        dstEvents = dstEvents.stream().map(s -> toPascalCaseWithAcronyms(s.replaceFirst("_", "@#").split("@#")[1], acronyms)).sorted().toList();

        SrcDstListDialog<String> dialog = new SrcDstListDialog<>("Filter " + type + " events", "Determine the events to be shown or hidden", "Filter", "Visible", "Hidden", srcEvents, dstEvents);
        Optional<List<String>> result = dialog.showAndWait();
        result.ifPresent(list -> {
            if (list.isEmpty()) {
                filterBlock.setEventsToFilter(type, new ArrayList<>());
            } else {
                // 5. Convert list back to EventTypeKey values
                List<EventKeyType> res = list.stream().map(s -> {
                   s = s.toUpperCase().replace(" ", "_");
                   return EventKeyType.valueOf(key + s);
                }).toList();

                filterBlock.setEventsToFilter(type, res);
                UserData.getInstance().putEventFilter(type, res);
            }
        });

        return filterBlock;
    }

    public void printAlive() {
        if (AppInfo.INSTANCE.isDebugMode()) {
            System.out.println("Detail Filter Up and Running");
        }
    }
}
