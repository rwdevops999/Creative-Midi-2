package scenes.merge;

import fx.component.ImageButton;
import fx.dialog.DialogFactory;
import fx.dialog.NameDialog;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.concurrent.Task;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.control.*;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.RowConstraints;
import javafx.stage.FileChooser;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.app.AppInfo;
import util.keyboards.yamaha.KeyboardUtil;
import util.midi.MidiMerger;
import util.midi.MidiSplitter;
import util.registry.Registry;

import java.io.File;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static util.Util.setPaneBackground;

public class MergePane extends GridPane {
    private static final Logger logger = LoggerFactory.getLogger(MergePane.class);

    public MergePane() {
        super();

        setId("MergePane");

        int totalColumns = 10;
        double percentagePerColumn = 100.0 / totalColumns; // Dit is ~8.3333%

        for (int i = 0; i < totalColumns; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(percentagePerColumn);
            col.setHalignment(HPos.LEFT);
            getColumnConstraints().add(col);
        }

        RowConstraints rowConstraints = new RowConstraints();
        rowConstraints.setValignment(VPos.CENTER);
        getRowConstraints().add(rowConstraints);

        setPaneBackground(this);

        setVgap(10);

        setPadding(new Insets(5));

        buildPane();
    }

    private StringProperty midi1FileProperty = new SimpleStringProperty("");
    private StringProperty midi2FileProperty = new SimpleStringProperty("");
    private StringProperty mergedFileProperty = new SimpleStringProperty("");

    private BooleanProperty skipEmptyBarsProperty = new SimpleBooleanProperty(true);

    private boolean midi1Selected = false;
    private boolean midi2Selected = false;

    private BooleanProperty mergeButtonDisabledProperty = new SimpleBooleanProperty(true);

    private void buildPane() {
        logger.debug("Building {}", getId());

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select a file");

        int row = 0;

        // UPLOAD MIDI 1
        row += 1;
        Button loadMidi1FileButton = new Button("Load Midi To Start ...");
        loadMidi1FileButton.setMaxWidth(Double.MAX_VALUE);
        loadMidi1FileButton.setOnAction(event -> {
            fileChooser.getExtensionFilters().clear();
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("MIDI", "*.mid")
            );

            if (AppInfo.INSTANCE.getWorkingDir() != null) {
                fileChooser.setInitialDirectory(new File(AppInfo.INSTANCE.getWorkingDir()));
            }
            File selectedFile = fileChooser.showOpenDialog(AppInfo.INSTANCE.getPrimaryStage());
            if (selectedFile != null) {
                midi1FileProperty.set(selectedFile.getAbsolutePath());
                midi1Selected = true;
            } else {
                midi1FileProperty.set(null);
                midi1Selected = false;
            }
            mergeButtonDisabledProperty.set(!(midi1Selected && midi2Selected));
        });
        add (loadMidi1FileButton, 0, row, 2, 1);

        Label midi1FilenameLabel = new Label();
        midi1FilenameLabel.textProperty().bind(
                midi1FileProperty.map(path -> (path != null && ! path.isEmpty()) ? ("⬇ " + FilenameUtils.getBaseName(path)) : "")
        );
        add (midi1FilenameLabel, 3, row, 5, 1);


        row++;
        ImageButton mergeButton = new ImageButton("icons/merge.png", 100, 100);
        mergeButton.disableProperty().bindBidirectional(mergeButtonDisabledProperty);
        mergeButton.setOnAction(event -> {
            MidiMerger merger = new MidiMerger();
            try {
                String mergedFile = merger.mergeMidiParallel(midi1FileProperty.get(), midi2FileProperty.get(), skipEmptyBarsProperty.get());
//                String mergedFile = "C:\\Users\\SX600\\Idea\\Creative Midi 2\\data\\work\\MERGING\\Buona Sera1_2026-12-07_20-48-20.mid";
                mergedFileProperty.set(mergedFile);
            } catch (Exception e) {
                logger.error("Exception. CAUSE {}", e.getMessage());
            }
        });
        add (mergeButton, 0, row, 2, 1);

        Label mergedFilenameLabel = new Label();
        mergedFilenameLabel.textProperty().bind(
                mergedFileProperty.map(path -> (path != null && ! path.isEmpty()) ? ("⛙ " + FilenameUtils.getBaseName(path)) : "")
        );
        add (mergedFilenameLabel, 3, row, 5, 1);

        // UPLOAD MIDI 2
        row += 2;

        Button loadMidi2FileButton = new Button("Load Midi To Merge ...");
        loadMidi2FileButton.setMaxWidth(Double.MAX_VALUE);
        loadMidi2FileButton.setOnAction(event -> {
            fileChooser.getExtensionFilters().clear();
            fileChooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter("MIDI", "*.mid")
            );

            if (AppInfo.INSTANCE.getWorkingDir() != null) {
                fileChooser.setInitialDirectory(new File(AppInfo.INSTANCE.getWorkingDir()));
            }
            File selectedFile = fileChooser.showOpenDialog(AppInfo.INSTANCE.getPrimaryStage());
            if (selectedFile != null) {
                midi2FileProperty.set(selectedFile.getAbsolutePath());
                midi2Selected = true;
            } else {
                midi2FileProperty.set(null);
                midi2Selected = false;
            }
            mergeButtonDisabledProperty.set(!(midi1Selected && midi2Selected));
        });
        add (loadMidi2FileButton, 0, row, 2, 1);

        Label midi2FilenameLabel = new Label();
        midi2FilenameLabel.textProperty().bind(
                midi2FileProperty.map(path -> (path != null && ! path.isEmpty()) ? ("⬆ " + FilenameUtils.getBaseName(path)) : "")
        );
        add (midi2FilenameLabel, 3, row, 5, 1);

        row++;
        CheckBox skipEmptyBarsCheckBox = new CheckBox("Skip Empty Bars");
        skipEmptyBarsCheckBox.selectedProperty().bindBidirectional(skipEmptyBarsProperty);
        skipEmptyBarsCheckBox.setMaxWidth(Double.MAX_VALUE);
        add (skipEmptyBarsCheckBox, 0, row, 2, 1);


        logger.debug("Built {}", getId());
    }
}
