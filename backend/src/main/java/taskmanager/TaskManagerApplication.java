package taskmanager;

import java.util.Set;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * Composition root. Direct sub-packages are application modules checked by Spring Modulith. The classes in this package
 * wire ports of one module to what another module offers, because no module may depend on the other in that direction.
 */
@SpringBootApplication
public class TaskManagerApplication {
    /** Container commands that run once and exit instead of starting the web server (TASK-024). */
    private static final Set<String> ADMIN_COMMANDS = Set.of("bootstrap-admin", "reset-admin-password");
    /** Builds the search projection again from the owning modules (TASK-029). */
    static final String REBUILD_SEARCH = "rebuild-search";
    /** Runs the background jobs without a web server, from the same image as the web process (TASK-054). */
    static final String WORKER = "worker";
    /** Prepares and releases an installation that was restored from a backup point (TASK-131). */
    static final String AFTER_RESTORE = "after-restore";
    /** The one schema change of an update in the operations template (TASK-132). */
    static final String MIGRATE = "migrate";
    /** Writes the diagnostics package of the installation without secrets and business content (TASK-133). */
    static final String DIAGNOSTICS = "diagnostics";

    public static void main(String[] args) {
        // The operations template puts "operations" in front of every command (TASK-137, N1): such a process never migrates
        // at the start. The demonstration starts without it and keeps its behaviour.
        boolean operations = args.length > 0 && taskmanager.operations.OperationsStart.ARGUMENT.equals(args[0]);
        if (operations) {
            args = java.util.Arrays.copyOfRange(args, 1, args.length);
            // Both image settings together, before anything else (TASK-139, F7).
            String refusal = taskmanager.operations.OperationsStart.imageRefusal(System.getenv());
            if (refusal != null) {
                System.err.println("Refused: " + refusal);
                System.exit(2);
            }
        }
        if (args.length > 0 && ADMIN_COMMANDS.contains(args[0])) {
            System.exit(runAdminCommand(operations, args, new String[0]));
        }
        if (args.length > 0 && REBUILD_SEARCH.equals(args[0])) {
            System.exit(runSearchCommand(operations, args, new String[0]));
        }
        if (args.length > 0 && AFTER_RESTORE.equals(args[0])) {
            System.exit(runRestoreCommand(operations, args, new String[0]));
        }
        if (args.length > 0 && MIGRATE.equals(args[0])) {
            System.exit(runMigrateCommand(operations, args, new String[0]));
        }
        if (args.length > 0 && DIAGNOSTICS.equals(args[0])) {
            System.exit(runDiagnosticsCommand(operations, args, new String[0]));
        }
        if (args.length > 0 && WORKER.equals(args[0])) {
            int code = runWorker(operations, args, new String[0]);
            // After a regular stop the JVM is already shutting down; only a usage error needs its own exit code.
            if (code != 0) {
                System.exit(code);
            }
            return;
        }
        runWeb(operations, args);
    }

    /** The web process; with {@code operations} it checks the schema and never migrates (TASK-137, N1). */
    static org.springframework.context.ConfigurableApplicationContext runWeb(boolean operations, String... args) {
        var application = new SpringApplication(TaskManagerApplication.class);
        if (operations) {
            taskmanager.operations.OperationsStart.register(application);
        }
        return application.run(args);
    }

    private static SpringApplicationBuilder marked(SpringApplicationBuilder builder, boolean operations) {
        if (operations) {
            taskmanager.operations.OperationsStart.register(builder.application());
        }
        return builder;
    }

    static int runAdminCommand(String[] args, String... extraProperties) {
        return runAdminCommand(false, args, extraProperties);
    }

    static int runSearchCommand(String[] args, String... extraProperties) {
        return runSearchCommand(false, args, extraProperties);
    }

    static int runRestoreCommand(String[] args, String... extraProperties) {
        return runRestoreCommand(false, args, extraProperties);
    }

    static int runMigrateCommand(String[] args, String... extraProperties) {
        return runMigrateCommand(false, args, extraProperties);
    }

    static int runDiagnosticsCommand(String[] args, String... extraProperties) {
        return runDiagnosticsCommand(false, args, extraProperties);
    }

    static int runWorker(String[] args, String... extraProperties) {
        return runWorker(false, args, extraProperties);
    }

    static int runAdminCommand(boolean operations, String[] args, String... extraProperties) {
        if (args.length != 2) {
            System.err.println("Usage: " + args[0] + " <login name>");
            return 2;
        }
        var builder = new SpringApplicationBuilder(TaskManagerApplication.class)
            .web(WebApplicationType.NONE)
            .bannerMode(org.springframework.boot.Banner.Mode.OFF)
            .properties("taskmanager.process=command", "taskmanager.admin-command=" + args[0], "taskmanager.admin-username=" + args[1],
                "logging.level.root=WARN", "spring.main.log-startup-info=false");
        taskmanager.operations.ContainerCommand.register(marked(builder, operations).application(), args[0]);
        // Command line arguments, so that tests can override settings that application.yaml resolves from the environment.
        var context = builder.run(java.util.Arrays.stream(extraProperties).map(property -> "--" + property).toArray(String[]::new));
        return SpringApplication.exit(context);
    }

    static int runSearchCommand(boolean operations, String[] args, String... extraProperties) {
        if (args.length != 1) {
            System.err.println("Usage: " + REBUILD_SEARCH);
            return 2;
        }
        var builder = new SpringApplicationBuilder(TaskManagerApplication.class)
            .web(WebApplicationType.NONE)
            .bannerMode(org.springframework.boot.Banner.Mode.OFF)
            .properties("taskmanager.process=command", "taskmanager.search-command=" + args[0], "logging.level.root=WARN", "spring.main.log-startup-info=false");
        taskmanager.operations.ContainerCommand.register(marked(builder, operations).application(), args[0]);
        var context = builder.run(java.util.Arrays.stream(extraProperties).map(property -> "--" + property).toArray(String[]::new));
        return SpringApplication.exit(context);
    }

    /**
     * Prints the diagnostics package as one JSON object to standard output (TASK-133). The log does not use the console, so
     * the output is the package alone; a failure to start is reported on standard error by its class names only, because
     * the text of an exception can carry a value of the settings. Exit codes: 0 written, 2 usage, 1 failed.
     */
    static int runDiagnosticsCommand(boolean operations, String[] args, String... extraProperties) {
        if (args.length != 1) {
            System.err.println("Usage: " + DIAGNOSTICS);
            return 2;
        }
        var builder = new SpringApplicationBuilder(TaskManagerApplication.class)
            .web(WebApplicationType.NONE)
            .bannerMode(org.springframework.boot.Banner.Mode.OFF)
            .properties("taskmanager.process=command", "logging.console.enabled=false", "logging.level.root=WARN",
                "spring.main.log-startup-info=false");
        taskmanager.operations.ContainerCommand.register(marked(builder, operations).application(), DIAGNOSTICS);
        try {
            var context = builder.run(java.util.Arrays.stream(extraProperties).map(property -> "--" + property).toArray(String[]::new));
            return SpringApplication.exit(context);
        } catch (RuntimeException failure) {
            StringBuilder names = new StringBuilder();
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (names.length() > 0) {
                    names.append(" <- ");
                }
                names.append(cause.getClass().getName());
            }
            System.err.println("The diagnostics package could not be written: " + names);
            return 1;
        }
    }

    static int runRestoreCommand(boolean operations, String[] args, String... extraProperties) {
        if (args.length != 2 || args[1].isBlank() || args[1].length() > 200) {
            System.err.println("Usage: " + AFTER_RESTORE + " <operator>");
            return 2;
        }
        var builder = new SpringApplicationBuilder(TaskManagerApplication.class)
            .web(WebApplicationType.NONE)
            .bannerMode(org.springframework.boot.Banner.Mode.OFF)
            .properties("taskmanager.process=command", "taskmanager.operations-operator=" + args[1],
                "logging.level.root=WARN", "spring.main.log-startup-info=false");
        taskmanager.operations.ContainerCommand.register(marked(builder, operations).application(), args[0]);
        var context = builder.run(java.util.Arrays.stream(extraProperties).map(property -> "--" + property).toArray(String[]::new));
        return SpringApplication.exit(context);
    }

    /**
     * Applies the pending migrations once and reports the schema version (TASK-132). Exit codes: 0 done or already up to
     * date, 2 refused or failed (usage, a database newer than the image, a migration that failed in an earlier run or in
     * this one, changed Flyway settings), 1 unexpected error.
     */
    static int runMigrateCommand(boolean operations, String[] args, String... extraProperties) {
        if (args.length != 1) {
            System.err.println("Usage: " + MIGRATE);
            return 2;
        }
        var builder = new SpringApplicationBuilder(TaskManagerApplication.class)
            .web(WebApplicationType.NONE)
            .bannerMode(org.springframework.boot.Banner.Mode.OFF)
            .properties("taskmanager.process=command", "logging.level.root=WARN",
                "spring.main.log-startup-info=false");
        taskmanager.operations.ContainerCommand.register(marked(builder, operations).application(), MIGRATE);
        try {
            var context = builder.run(java.util.Arrays.stream(extraProperties).map(property -> "--" + property).toArray(String[]::new));
            return SpringApplication.exit(context);
        } catch (RuntimeException failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof taskmanager.operations.SchemaVersionException refused) {
                    System.err.println("Refused: " + refused.getMessage());
                    return 2;
                }
            }
            throw failure;
        }
    }

    /**
     * Starts the job executor without a web server and waits until the context closes, which a stop of the container does
     * through the shutdown hook; running jobs get the grace period of the executor.
     */
    static int runWorker(boolean operations, String[] args, String... extraProperties) {
        if (args.length != 1) {
            System.err.println("Usage: " + WORKER);
            return 2;
        }
        var closed = new java.util.concurrent.CountDownLatch(1);
        var builder = new SpringApplicationBuilder(TaskManagerApplication.class)
            .web(WebApplicationType.NONE)
            .properties("taskmanager.process=worker")
            .listeners((org.springframework.context.ApplicationListener<org.springframework.context.event.ContextClosedEvent>) event -> closed.countDown());
        marked(builder, operations);
        builder.run(java.util.Arrays.stream(extraProperties).map(property -> "--" + property).toArray(String[]::new));
        try {
            closed.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        return 0;
    }
}
