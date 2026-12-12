import org.apache.logging.log4j.core.config.Configurator;
import org.fusesource.jansi.AnsiConsole;
import app.CreativeApp;
import util.app.AppInfo;
import util.app.Logging;

import java.net.URL;

public class Creative {
    // Ansi constants to display color
    private static final String ANSI_RED = "\u001B[31m";
    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_GREEN = "\u001B[32m";
    private static final String ANSI_BLUE = "\u001B[34m";

    private static final String HELP = "-h";
    private static final String DEBUG = "-d";
    private static final String LOGGING = "-l";
    private static final String LOGGING_FILE = "-f=";

    static {
        try {
            URL configUrl = Thread.currentThread().getContextClassLoader().getResource("log4j2.xml");
            if (configUrl != null) {
                // Force the initialization direct bij the first JVM contact
                Configurator.initialize(null, configUrl.toURI().toString());
            } else {
                Configurator.setRootLevel(org.apache.logging.log4j.Level.OFF);
            }
        } catch (Exception e) {
            Configurator.setRootLevel(org.apache.logging.log4j.Level.OFF);
        }
    }


    /**
     * Main startup application:
     *
     * @param args: additional arguments
     *            -T = test mode
     */
    public static void main(String[] args) {
        AppInfo appInfo = AppInfo.INSTANCE;

        // to render colors in System.out
        System.setProperty("jansi.passthrough", "true");
        AnsiConsole.systemInstall();

        System.out.println(ANSI_RED + "Running Creative Midi with '-h' displays help" + ANSI_RESET);

        boolean enableLogging = false;
        boolean dynamicLogging = false;
        for (String arg : args) {
            if (HELP.equalsIgnoreCase(arg)) {
                System.out.println(ANSI_BLUE+"Use application with arguments");
                System.out.println("-h this screen");
                System.out.println("-t activate in test mode");
                System.out.println("-l switch logging on");
                System.out.println("-f=logging-control-file switch dynamic logging on"+ANSI_RESET);

                AnsiConsole.systemUninstall();
                System.exit(0);
            }

            if (DEBUG.equalsIgnoreCase(arg)) {
                appInfo.setDebugMode(true);
            }

            if (LOGGING.equalsIgnoreCase(arg)) {
                enableLogging = true;
            }

            if (arg.startsWith(LOGGING_FILE)) {
                String filterFile = System.getProperty("logfilter", "debug-classes.txt");

                filterFile = arg.substring(LOGGING_FILE.length());
                Logging.configureFromFile(filterFile);
                dynamicLogging = true;

                appInfo.INSTANCE.setDynamicLogging(true);
            }
        }

        if (! dynamicLogging) {
            Logging.setup(enableLogging);
        }

        StartupApplication(args);
        System.out.println(ANSI_GREEN + "Finished Creative Midi neatly" + ANSI_RESET);
        AnsiConsole.systemUninstall();
    }

    private static void StartupApplication(String[] args) {
        CreativeApp.startup(args);
    }
}
