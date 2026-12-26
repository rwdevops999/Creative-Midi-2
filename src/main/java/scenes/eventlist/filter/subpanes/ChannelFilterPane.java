package scenes.eventlist.filter.subpanes;

import entity.events.FilterBlock;
import javafx.beans.property.IntegerProperty;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

public class ChannelFilterPane extends VBox {
    public ChannelFilterPane() {
        super();

        setId("ChannelFilterPane");

        setMinSize(307.0, 153.0);
        setPrefSize(307.0, 153.0);
        setMaxSize(307.0, 153.0);
    }

    private IntegerProperty dsLocalMask;
    public ChannelFilterPane(IntegerProperty dsMask) {
        this();

        dsLocalMask = dsMask;

        buildPane(dsMask);
    }

    private static void toggleBit(IntegerProperty dsMask, int bitPosition) {
        dsMask.set(dsMask.get() ^ (1 << bitPosition));
    }

    public void buildPane(IntegerProperty dsMask) {
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(10);
        grid.setPadding(new Insets(0, 0, 0, 20));

        for (int i = 1; i <= 16; i++) {
            boolean isSelected = (dsLocalMask.get() & (1 << (i-1))) != 0;
            CheckBox checkBox = new CheckBox("Ch " + i);
            checkBox.setSelected(isSelected);
            final int val = i-1;
            checkBox.setOnAction(event -> toggleBit(dsMask, val));
            checkBox.setId("Ch" + i);

            // Add to the grid (column, row) -> creates a mice 4x4 matrix
            int col = (i - 1) % 4;
            int row = (i - 1) / 4;
            grid.add(checkBox, col, row);
        }

        boolean isSelected = (dsLocalMask.get() & (1 << 16)) != 0;
        CheckBox checkBox = new CheckBox("Empty");
        checkBox.setSelected(isSelected);
        checkBox.setId("Empty");
        checkBox.setOnAction(event -> toggleBit(dsMask, 16));

        // Add to the grid (column, row) -> creates a mice 4x4 matrix
        grid.add(checkBox, 0, 4);

        getChildren().add(grid);
    }

    public void selectAll() {
        for (int i = 1; i <= 16; i++) {
            CheckBox cb = (CheckBox)lookup("#Ch" + i);
            cb.setSelected(true);
        }

        CheckBox cb = (CheckBox)lookup("#Empty");
        cb.setSelected(true);

        dsLocalMask.set(0x1FFFF);
    }

    public void selectNone() {
        for (int i = 1; i <= 16; i++) {
            CheckBox cb = (CheckBox)lookup("#Ch" + i);
            cb.setSelected(false);
        }


        CheckBox cb = (CheckBox)lookup("#Empty");
        cb.setSelected(false);

        dsLocalMask.set(0x00000);
    }

    public void selectVoices() {
        for (int i = 1; i <= 16; i++) {
            CheckBox cb = (CheckBox)lookup("#Ch" + i);
            cb.setSelected(i > 3);
        }

        CheckBox cb = (CheckBox)lookup("#Empty");
        cb.setSelected(true);

        dsLocalMask.set(0x1FFF8);
    }

    public void selectRhythms() {
        for (int i = 1; i <= 16; i++) {
            CheckBox cb = (CheckBox)lookup("#Ch" + i);
            cb.setSelected(i < 9);
        }

        CheckBox cb = (CheckBox)lookup("#Empty");
        cb.setSelected(true);
        dsLocalMask.set(0x100FF);
    }
}
