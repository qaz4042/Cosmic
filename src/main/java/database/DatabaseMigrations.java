package database;

import liquibase.Liquibase;
import liquibase.UpdateSummaryOutputEnum;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.flywaydb.core.Flyway;
import tools.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Apply changes to the database so that the server and database work in harmony.
 *
 * <p>Liquibase owns the historical baseline schema and data. Flyway is reserved for
 * migrations added after the baseline, using {@code V2__description.sql} and newer.</p>
 *
 * @author Ponk
 */
public class DatabaseMigrations {
    private static final String ROOT_CHANGELOG_FILE = "db/changelog-root.xml";
    private static final String FLYWAY_MIGRATION_LOCATION = "classpath:db/flyway";
    private static final String FLYWAY_BASELINE_VERSION = "1";

    public static void runDatabaseMigrations() {
        suppressLiquibaseLogs();
        runLiquibaseUpdate();
        runFlywayMigrations();
    }

    private static void suppressLiquibaseLogs() {
        Logger liquibaseLogger = Logger.getLogger("liquibase");
        liquibaseLogger.setLevel(Level.WARNING);
    }

    private static void runLiquibaseUpdate() {
        try (Connection connection = DatabaseConnection.getConnection()) {
            liquibase.database.DatabaseConnection databaseConnection = new JdbcConnection(connection);
            Liquibase liquibase = new Liquibase(ROOT_CHANGELOG_FILE, new ClassLoaderResourceAccessor(),
                    databaseConnection);
            liquibase.setShowSummaryOutput(UpdateSummaryOutputEnum.LOG);
            liquibase.update();
        } catch (SQLException | LiquibaseException e) {
            throw new RuntimeException("Failed to run database migrations", e);
        }
    }

    private static void runFlywayMigrations() {
        Flyway.configure()
                .dataSource(DatabaseConnection.getDataSource())
                .locations(FLYWAY_MIGRATION_LOCATION)
                .baselineOnMigrate(true)
                .baselineVersion(FLYWAY_BASELINE_VERSION)
                .baselineDescription("Legacy Liquibase schema")
                .loggers("slf4j")
                .load()
                .migrate();
    }
}
