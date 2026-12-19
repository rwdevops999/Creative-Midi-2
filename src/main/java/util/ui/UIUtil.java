package util.ui;

import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Spinner;
import javafx.util.StringConverter;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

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

    public static <T> void makeSearchable(
            ComboBox<T> comboBox,
            ObservableList<T> allItems,
            Function<T, String> labelExtractor
    ) {
        comboBox.setEditable(true);
        AtomicBoolean isUpdating = new AtomicBoolean(false);

        comboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : labelExtractor.apply(item);
            }

            @Override
            public T fromString(String text) {
                if (text == null || text.isBlank()) {
                    return null;
                }
                return allItems.stream()
                        .filter(item -> labelExtractor.apply(item).equalsIgnoreCase(text.trim()))
                        .findFirst()
                        .orElse(null);
            }
        });

        FilteredList<T> filteredItems = new FilteredList<>(allItems, p -> true);
        comboBox.setItems(filteredItems);

        // When user picks an item from the dropdown, write its label cleanly without re-filtering
        comboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                isUpdating.set(true);
                try {
                    comboBox.getEditor().setText(labelExtractor.apply(newVal));
                } finally {
                    isUpdating.set(false);
                }
            }
        });

        // Filter only when the user actually types in the editor
        comboBox.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            if (isUpdating.get()) {
                return;
            }

            T selected = comboBox.getSelectionModel().getSelectedItem();
            if (selected != null && labelExtractor.apply(selected).equals(newText)) {
                return;
            }

            Platform.runLater(() -> {
                isUpdating.set(true);
                try {
                    // Clear the active selection so JavaFX doesn't overwrite your typed characters
                    comboBox.getSelectionModel().clearSelection();

                    String query = (newText == null) ? "" : newText.trim().toLowerCase();
                    filteredItems.setPredicate(item ->
                            query.isEmpty() || labelExtractor.apply(item).toLowerCase().contains(query)
                    );

                    // Restore what the user typed in case clearing selection touched the editor
                    if (!Objects.equals(comboBox.getEditor().getText(), newText)) {
                        comboBox.getEditor().setText(newText);
                        comboBox.getEditor().positionCaret(newText != null ? newText.length() : 0);
                    }

                    if (!filteredItems.isEmpty() && !comboBox.isShowing()) {
                        comboBox.show();
                    }
                } finally {
                    isUpdating.set(false);
                }
            });
        });
    }
}
