package scenes.tests.panes;

import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import util.keyboards.yamaha.KeyboardUtil;
import util.keyboards.yamaha.entity.KbDrive;
import util.keyboards.yamaha.entity.Keyboard;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static util.Util.setPaneBackground;

public class Test1Pane extends HBox {
    public Test1Pane() {
        super();

        setId("Test1Pane");

        setPaneBackground(this);

        setupTest();
        runTest();
    }

    private  void  setupTest() {
        setSpacing(5);
        buildPane();
    }

    private void buildPane() {
        Button testButton = new Button("Test");
        testButton.setOnAction(event -> handleTest());
        getChildren().add(testButton);
    }

    private static final Map<String, String> driveInfo = new HashMap<>();

    static {
        driveInfo.put("USB1", "AUDIO");
        driveInfo.put("USER", "SONG");
    }

    private final Consumer<KbDrive> driveConsumer = kbDrive -> {
        String folder = driveInfo.get(kbDrive.getName());
        kbDrive.getFolders().stream().filter(f -> f.getName().equalsIgnoreCase(folder)).findFirst().ifPresentOrElse(fldr -> System.out.println("Folder found: " + fldr.getName()), () -> System.out.println("Folder not found"));
    };

    private void handleTest() {
        KeyboardUtil keyboardUtil = new KeyboardUtil();

        try {
            Keyboard kb = keyboardUtil.getDrives();
            for (String drive: driveInfo.keySet()) {
                kb.getDrives().stream().filter(d -> d.getName().equalsIgnoreCase(drive)).findFirst().ifPresent(driveConsumer);
            }
        } catch (Exception e) {
            System.out.println("Exception: " + e.getMessage());
        }
    }

    private void runTest() {

    }
}
