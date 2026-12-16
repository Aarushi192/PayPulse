# Admin features: Freeze account and Review flag (Person C)

## 1. Freeze / unfreeze account
- Admin freezes a flagged account. Every payment sent FROM it is refused.
- `User` has `frozen` and `frozenReason` (separate from `locked`, which is the 3-wrong-PIN lock).
- `Transaction.process()` checks `sender.isFrozen()` first and throws `AccountFrozenException`
  (unchecked, like `AccountLockedException`). The transaction becomes FAILED and no balance changes.
  P2P payments, bill payments and the queue worker all go through this one method.
- `UserService.freezeAccount / unfreezeAccount` change memory, then save to MySQL (`UPDATE users`).
  If the save fails the old state is restored.
- Still allowed on a frozen account: login, receiving money, moving money to savings (it is the user's own money).
- Syllabus: exceptions (custom unchecked), database update (JDBC), synchronized object state (volatile fields).

## 2. Review a flag
- `ReviewStatus` enum: PENDING, CONFIRMED_FRAUD, FALSE_ALARM (stored as text in `fraud_flags.review_status`).
- `FraudFlagRepository.review(id, status, note)` runs a JDBC `UPDATE`; `findByReviewStatus` and
  `flagCountPerReviewStatus` (GROUP BY) read the result.
- `FlagReviewService` validates first (decision chosen, note not blank, max 255 characters).
- After CONFIRMED_FRAUD the admin is offered "Freeze this sender now?".
- Syllabus: enums (`values()`, `valueOf`, fields, methods, EnumMap), JDBC UPDATE / PreparedStatement.

## 3. Database changes
| Table | New column | Meaning |
|---|---|---|
| users | frozen BOOLEAN | admin froze the account |
| users | frozen_reason VARCHAR(255) | why |
| fraud_flags | review_status VARCHAR(20) | PENDING / CONFIRMED_FRAUD / FALSE_ALARM |
| fraud_flags | review_note VARCHAR(255) | admin's note |
| fraud_flags | reviewed_at DATETIME | when |

`sql/schema.sql` has them for new databases. An older database gets them automatically the first time the app
connects (`SchemaUpdater`), or run `sql/migration_freeze_review.sql` once.

## 4. Where to use it
- Swing: Admin and Fraud -> login -> `Review Flags` and `Accounts` buttons.
- Console: Main -> 3 (Admin) -> option 13 (review) and 14 (freeze / unfreeze).

## 5. Tests
- `FraudTestRunner`: cases 11 to 16 (no database needed).
- `FreezeReviewTests`: 10 checks against MySQL (needs seed.sql). It cleans up after itself.

## 6. Limitations
- A freeze is seen immediately only by programs that share the same `UserService` (the Swing start page and Main).
  Separate programs started earlier load users at start-up, so they see it after a restart.
- Only flags saved in MySQL can be reviewed.
- Admin password is still the demo password.
