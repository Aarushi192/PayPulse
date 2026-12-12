package paypulse.ui;

import paypulse.exception.AccountLockedException;
import paypulse.exception.InvalidPinException;
import paypulse.exception.InvalidUPIException;
import paypulse.model.User;
import paypulse.service.PaymentProcessor;
import paypulse.service.UserService;
import paypulse.util.ValidationUtil;

import java.util.Scanner;

/** Person B: every question the payment screens ask, each one repeating until the answer is valid. */
public class PaymentInput {

    private final Scanner sc;
    private final UserService service;
    private final User sender;
    private final PaymentProcessor processor;
    private boolean loggedOut = false;               // becomes true if the account gets locked by wrong PINs

    public PaymentInput(Scanner sc, UserService service, User sender, PaymentProcessor processor) {
        this.sc = sc;
        this.service = service;
        this.sender = sender;
        this.processor = processor;
    }

    /** True once 3 wrong PINs have locked the account. */
    public boolean isLoggedOut() {
        return loggedOut;
    }

    public String ask(String prompt) {
        System.out.print(prompt);
        return sc.nextLine().trim();
    }

    /** Keeps asking until the amount is a number above zero. Returns null if the user cancels. */
    public Double askAmount() {
        while (true) {
            String raw = ask("Amount: ");
            if (raw.equalsIgnoreCase("cancel")) {
                return null;
            }
            try {
                return ValidationUtil.parseAmount(raw);          // double is boxed into a Double
            } catch (IllegalArgumentException e) {
                System.out.println("Invalid amount: " + e.getMessage());
            }
        }
    }

    /** Keeps asking until the UPI ID is valid and belongs to another user. Returns null if cancelled. */
    public User askReceiver(String prompt) {
        while (true) {
            String upi = ask(prompt);
            if (upi.equalsIgnoreCase("cancel")) {
                return null;
            }
            try {
                ValidationUtil.validateUpi(upi);
            } catch (InvalidUPIException e) {
                System.out.println("Invalid UPI ID: " + e.getMessage());
                continue;
            }
            String problem = processor.receiverProblem(upi);
            if (problem != null) {
                System.out.println(problem);
                continue;
            }
            User receiver = service.getUser(upi);
            System.out.println("Paying " + receiver.getName() + " (" + receiver.getMaskedUpi() + ")");
            return receiver;
        }
    }

    public boolean askYesNo(String prompt) {
        while (true) {
            String answer = ask(prompt).toLowerCase();
            if (answer.equals("y") || answer.equals("yes")) {
                return true;
            }
            if (answer.equals("n") || answer.equals("no")) {
                return false;
            }
            System.out.println("Please answer y or n.");
        }
    }

    /**
     * Keeps asking until the PIN is right. It uses the same login() check as the login screen,
     * so wrong PINs are counted and 3 wrong ones lock the account.
     */
    public boolean askPin(String prompt) {
        while (true) {
            String pin = ask(prompt);
            if (pin.equalsIgnoreCase("cancel")) {
                System.out.println("Payment cancelled.");
                return false;
            }
            try {
                sender.login(pin);
                return true;
            } catch (InvalidPinException e) {
                System.out.println(e.getMessage());          // "Wrong PIN. Attempts left: 2"
                service.saveUser(sender);                    // keep the attempt count
            } catch (AccountLockedException e) {
                System.out.println(e.getMessage() + " You are logged out.");
                service.saveUser(sender);                    // keep the lock
                loggedOut = true;
                return false;
            }
        }
    }
}