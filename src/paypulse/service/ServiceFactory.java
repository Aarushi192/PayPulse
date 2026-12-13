package paypulse.service;

import paypulse.repository.UserRepository;
import paypulse.util.DBConnection;

import java.sql.Connection;
import java.sql.SQLException;

/** Start-up code shared by the console app and the Swing app (it used to be copied in each). */
public final class ServiceFactory {

    private static final long ONE_DAY_MILLIS = 24L * 60 * 60 * 1000;

    private ServiceFactory() { }

    /** Connects to MySQL and loads the users. If MySQL is not available it runs in memory-only mode. */
    public static UserService create() {
        try (Connection con = DBConnection.getConnection()) {
            System.out.println("Connected to the database.");
            UserService service = new UserService(new UserRepository());
            System.out.println("Loaded " + service.loadFromDatabase() + " user(s) from the database.");
            return service;
        } catch (SQLException | IllegalStateException e) {
            System.out.println("Database not available (" + e.getMessage() + ").");
            System.out.println("Running in MEMORY-ONLY mode: data will be lost when you exit.");
            return new UserService();
        }
    }

    /** Starts the background thread that resets everyone's daily spending. */
    public static Thread startDailyResetThread(UserService service) {
        Thread thread = new Thread(new DailyLimitReset(service, ONE_DAY_MILLIS), "daily-reset");
        thread.setDaemon(true);                            // does not keep the program alive
        thread.start();
        return thread;
    }
}
