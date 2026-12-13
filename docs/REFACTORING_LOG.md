# Code Review and Refactoring Log (Person A)

## A. Changes made to the account classes

| # | Problem found | Change | Files |
|---|---|---|---|
| 1 | The same three checks (UPI ID, name, PIN) were written in the registration code and again in the CSV importer | One method `ValidationUtil.validateAccount()` returns an `AccountDetails` record; both callers use it | `ValidationUtil`, `UserService`, `CsvUserImporter` |
| 2 | The PIN was parsed twice in the menu (`readPin` and `parsePin`), and the name was validated in the menu and again in the service | Removed the menu copies; `ValidationUtil` is the only place with input rules | `AccountMenu` |
| 3 | The menu did service work: it called the CSV importer, then the service, then built summary lines | `UserService.importFromFile()` does the whole import; the result carries `getSummary()` | `UserService`, `CsvUserImporter`, `AccountMenu` |
| 4 | Report text was built inside the menu, so the Swing screen would have needed a copy | New `AccountReports.build()` used by both | `AccountReports`, `AccountMenu`, `ReportsDialog` |
| 5 | Start-up code (connect, load, start reset thread) was inside `AccountsApp`, and the Swing app needed the same | New `ServiceFactory.create()` and `startDailyResetThread()` | `ServiceFactory`, `AccountsApp`, `AccountGui` |
| 6 | The "remove the user from memory if the save fails" lines appeared in two places | Extracted `saveNewOrRollback()` | `UserService` |
| 7 | No way to change account data after registration (needed for the "account updates" tests) | Added `UserService.updateName()` (validates first, restores the old name if the save fails) | `UserService`, `AccountMenu` |
| 8 | Dead code: `askYesNo`, `readPin`, `askName`, the public `importUsers()` and the 5-case `AccountTests` | Removed; `AccountTestSuite` (13 cases) replaces `AccountTests` | `AccountMenu`, `UserService` |
| 9 | Outdated comments such as "Phase 3" and "will become user_type" | Reworded | `User`, `CollectionsDemo`, `ThreadsDemo` |
| 10 | Unused imports | Checked every account file with a script; none are left | all |

Re-tested after the changes: `AccountTestSuite` 13 of 13 pass, the console menu flow and the CSV import
work, and rename, lockout and import survive a restart when MySQL is used.

## B. Review of Person B's payment classes

I have not seen Person B's code, only the file names in the commit (`PaymentMenu`, `PaymentCommandParser`,
`ReceiptFormatter`, `HistoryService`, `MonthlySpendTable`, `PaymentLog`, `PaymentTests`). Fill this table in
after reading the real code. These are the points most likely to matter:

| # | What to check in B's code | Suggested improvement if it is a problem |
|---|---|---|
| 1 | Is the balance checked and then withdrawn in two separate steps by the caller? | Call `User.withdraw()` directly and catch `InsufficientBalanceException`; the check and the debit are already one synchronized step |
| 2 | Is the amount parsed in `PaymentMenu` and again in `PaymentCommandParser`? | One parsing and validation method used by both |
| 3 | Does `PaymentMenu` print, read input, validate and process in one class? | Split the processing into a service class and keep only input and output in the menu (this is also item 27 in B's list) |
| 4 | When a transfer locks two accounts, is the order always the same (by UPI ID)? | Lock the smaller UPI ID first so two opposite transfers cannot deadlock |
| 5 | After a transfer, are both users saved to the database? | Call `UserService.saveUser(user)` for both |

## C. Feedback received from Person C

(Write here when Person C sends feedback, and what you changed because of it.)