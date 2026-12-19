package app.root.root.header.panes;

import fx.component.IconButton;
import fx.dialog.DialogFactory;
import javafx.concurrent.Service;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.RowConstraints;
import org.fusesource.jansi.AnsiConsole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import scenes.playlist.service.KeyboardPlayService;
import scenes.playlist.service.PlayHandler;
import util.Theme;
import util.Util;
import util.app.AppInfo;
import util.midi.MidiWriter;
import util.midi.MultiMidiPlayer;
import util.registry.Registry;
import util.user.UserData;

import java.util.Objects;

public class AppButtons extends GridPane {
    private static final Logger logger = LoggerFactory.getLogger(AppButtons.class);

    public AppButtons() {
        super();

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(50);
        col1.setHalignment(HPos.CENTER);

        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(50);
        col2.setHalignment(HPos.CENTER);

        getColumnConstraints().addAll(col1, col2);

        RowConstraints row1 = new RowConstraints();
        row1.setPercentHeight(50);
        row1.setValignment(VPos.CENTER);

        RowConstraints row2 = new RowConstraints();
        row2.setPercentHeight(50);
        row2.setValignment(VPos.CENTER);

        getRowConstraints().addAll(row1, row2);

        buildPane();
    }

    private PlayHandler interruptHandler = new PlayHandler() {

        @Override
        public void execute() {
            AnsiConsole.systemUninstall();
            Runtime.getRuntime().halt(0);
//            System.exit(0);
        }
    };

    private void buildPane() {
        IconButton exitButton = new IconButton("exit", "Exit creative midi", "icons/exit.png", e -> {
            System.out.println("SAVING USER DATA");
            // 1. Save User data
            try {
                UserData.getInstance().save();
            } catch (Exception ex) {
                logger.error("Exception. CAUSE {}", ex.getMessage());
            }

            System.out.println("STOP MIDI PLAYING");
            // 2. Stop any playing midi
            if (MultiMidiPlayer.getInstance().isPlaying()) {
                MultiMidiPlayer.getInstance().stop(true, true);
            }

            System.out.println("STOP KEYBOARD PLAYING");
            KeyboardPlayService playService = (KeyboardPlayService)AppInfo.INSTANCE.getKeyboardService();
            if (playService != null && playService.isRunning()) {
                playService.setOnInterruptHandler(interruptHandler);
                playService.cancel();
            } else {
                // 3. Exit
                System.out.println("EXITING");
                AnsiConsole.systemUninstall();
                Runtime.getRuntime().halt(0);
//                System.exit(0);
            }
        });

        add(exitButton, 1, 0);
        IconButton midiResetButton = new IconButton("midiReset", "Shut-up midi", "icons/midi.png", e -> {
            if (AppInfo.INSTANCE.getSelectedDevice() == null) {
                DialogFactory.getInstance().renderErrorDialog("No device selected for MIDI");
            } else {
                Registry.getInstance().showStatus("Resetting midi");
                MidiWriter.getInstance().reset();

                if (MultiMidiPlayer.getInstance().isPlaying()) {
                    MultiMidiPlayer.getInstance().stop(true, false);
                }
            }
        });
        add(midiResetButton, 1, 1);
        IconButton midiSoundButton = new IconButton("midiSound", "Play midi sound", "icons/tuning-fork.png", e -> {
            if (AppInfo.INSTANCE.getSelectedDevice() == null) {
                DialogFactory.getInstance().renderErrorDialog("No device selected");
            } else {
                Registry.getInstance().showStatus("Testing midi");
                MidiWriter.getInstance().testTone();
            }
        });

        add(midiSoundButton, 0, 1);

        Theme themeInstance = Theme.getInstance();

        ToggleButton themeButton = new ToggleButton();
        themeButton.setSelected(!themeInstance.isModeLight());
        setButtonIcon(themeButton, themeInstance.getThemeIcon());
        Tooltip tooltipField = new Tooltip("Change theme");
        themeButton.setTooltip(tooltipField);
        themeButton.setOnAction(e -> {
            Theme.getInstance().switchMode(!themeButton.isSelected());
            setButtonIcon(themeButton, themeInstance.getThemeIcon());
            themeInstance.switchTheme(AppInfo.INSTANCE.getRootScene());
        });
        add(themeButton, 0, 0);
    }

    public void setButtonIcon (ButtonBase button, String iconname) {
//        Image icon = new Image(Objects.requireNonNull(Util.class.getClassLoader().getResourceAsStream(iconname)));
        Image icon = new Image(
                Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream(iconname)),
                48, 48, true, true
        );

        ImageView imageView = new ImageView(icon);
        imageView.setFitWidth(24);
        imageView.setFitHeight(24);

        button.setGraphic(imageView);
    }
}
