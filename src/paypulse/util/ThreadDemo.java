package paypulse.util;

import paypulse.model.P2PTransaction;
import paypulse.service.AlertPrinter;
import paypulse.service.FraudMonitor;
import paypulse.service.FraudInbox;
import paypulse.service.FraudService;

import java.util.concurrent.atomic.AtomicInteger;

public class ThreadDemo {

    // plain int pe race condition, Atomic pe nahi
    private static int unsafeCounter = 0;
    private static final AtomicInteger safeCounter = new AtomicInteger();
    private static int syncCounter = 0;
    private static final Object lock = new Object();

    // ---- Item 14: thread states ----
    public static void showStates() throws InterruptedException {
        Object monitor = new Object();
        Thread sleeper = new Thread(() -> {
            try { Thread.sleep(300); } catch (InterruptedException e) { }
        }, "sleeper");
        Thread waiter = new Thread(() -> {
            synchronized (monitor) {
                try { monitor.wait(); } catch (InterruptedException e) { }
            }
        }, "waiter");

        System.out.println("sleeper: " + sleeper.getState());   // NEW
        sleeper.start();
        waiter.start();
        Thread.sleep(100);
        System.out.println("sleeper: " + sleeper.getState());   // TIMED_WAITING (sleep chal rahi)
        System.out.println("waiter : " + waiter.getState());    // WAITING (wait() pe)
        synchronized (monitor) { monitor.notify(); }
        sleeper.join();
        waiter.join();
        System.out.println("sleeper: " + sleeper.getState());   // TERMINATED
        System.out.println("waiter : " + waiter.getState());    // TERMINATED
    }

    // ---- Item 15: race condition vs synchronized vs atomic ----
    public static void raceDemo() throws InterruptedException {
        unsafeCounter = 0; syncCounter = 0; safeCounter.set(0);
        Runnable work = () -> {
            for (int i = 0; i < 10000; i++) {
                int tmp = unsafeCounter; Thread.yield(); unsafeCounter = tmp + 1;   // read-modify-write alag steps => race
                safeCounter.incrementAndGet();            // atomic
                synchronized (lock) { syncCounter++; }    // lock se safe
            }
        };
        Thread[] ts = new Thread[4];
        for (int i = 0; i < ts.length; i++) { ts[i] = new Thread(work); ts[i].start(); }
        for (Thread t : ts) t.join();
        System.out.println("Expected      : 40000");
        System.out.println("int (unsafe)  : " + unsafeCounter + "   <- aksar kam aata hai");
        System.out.println("synchronized  : " + syncCounter);
        System.out.println("AtomicInteger : " + safeCounter.get());
    }

    // ---- Items 13 + 16: producer-consumer with wait/notify ----
    public static void producerConsumer(FraudService service) throws InterruptedException {
        FraudInbox inbox = new FraudInbox();

        FraudMonitor monitor = new FraudMonitor(inbox, service, true);
        Thread consumer = new Thread(monitor, "Fraud-Monitor");
        consumer.start();

        // Main thread producer hai.
        for (int i = 1; i <= 10; i++) {
            double amount = (i % 4 == 0) ? 15000 : 200 * i;
            inbox.submit(new P2PTransaction(
                    "user" + (i % 3) + "@upi", "shop@upi", amount
            ));
        }

        // Monitor ko 10 transactions process karne do.
        while (monitor.getProcessed() < 10) {
            Thread.sleep(10);
        }

        consumer.interrupt();
        consumer.join();

        System.out.println("Total processed = " + monitor.getProcessed());

        AlertPrinter printer = new AlertPrinter(service);
        printer.start();
        printer.join();
    }

}
