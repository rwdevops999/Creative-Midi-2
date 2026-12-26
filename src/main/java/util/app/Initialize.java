package util.app;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.config.Configurator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import util.Theme;
import util.device.DeviceScanner;
import util.filter.DetailFilter;
import util.midi.MBTCalculator;
import util.properties.AppProperties;
import util.user.UserData;

import static util.properties.PropertyKeys.*;

public class Initialize {
    private static final Logger logger = LoggerFactory.getLogger(Initialize.class);

    public Initialize() {
        initApp();
    }

    private void initApp() {

        logger.info("Initializing Application");

        // 1. Read Properties
        AppProperties.getInstance().loadAllProperties();
        if (AppInfo.INSTANCE.isDynamicLogging()) {
            String levelStr = AppProperties.getInstance().getPropertyAsString(APP_LOG_LEVEL, Logging.LOG_LEVEL.name());
            Level rootLevel = Level.toLevel(levelStr, Logging.LOG_LEVEL);
            Logging.reapplyWithRootLevel(rootLevel);
        }

        // 2. Set device everywhere to null
        Distribution.distributeDevice(null);

        // 3. Startup the Device Scanner task
/*        DeviceScanner task = new DeviceScanner();
        Thread thread = new Thread(task);
        thread.start(); */

        // 4. Set the PPQ from the properties file
        int targetPPQ = AppProperties.getInstance().getPropertyAsInteger(TARGET_PPQ, 480);
        MBTCalculator.setTargetPPQ(targetPPQ);

        // 5. force creation of detail filter classes
        DetailFilter.getInstance().printAlive();

        // 6. Setup theme
        String theme = AppProperties.getInstance().getPropertyAsString(APP_THEME, "dark").toUpperCase();
        Theme.getInstance().setAppTheme(Theme.ThemeType.valueOf(theme));
        Theme.getInstance().switchTheme(AppInfo.INSTANCE.getRootScene());

        // 7. Set working dir
        String workPath = AppProperties.getInstance().getPropertyAsString(WORK_DIR, "./data/work");
        AppInfo.INSTANCE.setWorkingDir(workPath);

        // 8. Load User Data
//        try {
            UserData.getInstance().load();
/*        } catch (Exception e) {
            logger.debug("Exception. CAUSE {}", e.getMessage());
        } */
    }
}
