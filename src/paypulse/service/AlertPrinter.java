package paypulse.service;

// Thread banane ka pehla tareeka: extends Thread
public class AlertPrinter extends Thread {
    private final FraudService service;

    public AlertPrinter(FraudService service) {
        super("AlertPrinter");   // thread ka naam
        this.service = service;
    }

    @Override
    public void run() {
        System.out.println("Recent alerts (latest first):");
        for (String a : service.getRecentAlerts()) System.out.println("  ! " + a);
    }
}
