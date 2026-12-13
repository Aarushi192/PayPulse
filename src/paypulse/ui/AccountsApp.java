package paypulse.ui;

import paypulse.service.ServiceFactory;
import paypulse.service.UserService;

import java.util.Scanner;

/**
 * Person A's console entry point: starts the service and the daily-limit thread, then opens the menu.
 * (The final Main wires all three modules the same way.)
 */
public class AccountsApp {

    public static void main(String[] args) throws InterruptedException {
        UserService service = ServiceFactory.create();
        Thread resetThread = ServiceFactory.startDailyResetThread(service);

        new AccountMenu(service, new Scanner(System.in)).run();

        resetThread.interrupt();                           // ask the reset thread to stop
        resetThread.join(1000);                            // wait up to 1 second for it
    }
}