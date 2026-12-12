package paypulse;

import paypulse.ui.AdminMenu;
import paypulse.service.FraudService;
import java.util.Scanner;

public class FraudDemoMain {
    public static void main(String[] args) {
        new AdminMenu(new FraudService(), new Scanner(System.in)).run();
    }
}
