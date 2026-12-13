package paypulse.service;

import paypulse.model.User;

/** Builds the account report text once, for both the console menu and the Swing screen. */
public final class AccountReports {

    private AccountReports() { }

    public static String build(UserService service) {
        StringBuilder sb = new StringBuilder();
        sb.append("Users (A to Z):\n");
        for (User u : service.getUsersSortedByName()) {
            sb.append("  ").append(u).append('\n');
        }
        sb.append("\nTop 3 richest:\n");
        for (User u : service.getRichestUsers(3)) {
            sb.append(String.format("  %s  %.2f%n", u.getName(), u.getBalance()));
        }
        sb.append("\nLocked accounts: ")
                .append(service.getLockedAccounts().stream().map(User::getName).toList()).append('\n');
        sb.append(String.format("Total money in the system: %.2f%n", service.getTotalMoney()));
        sb.append("Recent logins: ").append(service.getRecentLogins()).append('\n');
        return sb.toString();
    }
}