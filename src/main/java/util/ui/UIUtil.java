package util.ui;

import javafx.scene.control.Spinner;

public class UIUtil {
    public static Spinner<Integer> createMbtSpinner(int min, int max, int initial, double width) {
        Spinner<Integer> spinner = new Spinner<>(min, max, initial);
        spinner.setEditable(true);
        spinner.setPrefWidth(width);
        spinner.setMinWidth(width);
        spinner.setMaxWidth(width);

        spinner.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                spinner.increment(0);
            }
        });
        return spinner;
    }


}
