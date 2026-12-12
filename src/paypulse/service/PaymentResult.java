package paypulse.service;

import paypulse.model.Transaction;

/**
 * What happened to one payment attempt. It carries text only, so a console menu
 * and a Swing screen can both show it in their own way.
 *
 * @param transaction the payment that was attempted
 * @param success     true if the money moved
 * @param message     one line for the user ("Payment successful." or the reason it failed)
 * @param saveError   why the database save failed, or null if it was saved (or there is no database)
 */
public record PaymentResult(Transaction transaction, boolean success, String message, String saveError) {
}