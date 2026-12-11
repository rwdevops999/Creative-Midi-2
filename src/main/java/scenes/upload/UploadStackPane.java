package scenes.upload;

import javafx.scene.control.ProgressBar;
import javafx.scene.layout.StackPane;

public class UploadStackPane extends StackPane  {
    public static StackPane create() {
        UploadPane uploadPane = new UploadPane();

        ProgressBar uploadProgressBar = uploadPane.getUploadProgressBar(); // Expose via getter
        uploadProgressBar.setPrefSize(300, 25);
        uploadProgressBar.setMaxSize(300, 25);
        uploadProgressBar.setVisible(false);

        return new StackPane(uploadPane, uploadProgressBar);
    }
}
