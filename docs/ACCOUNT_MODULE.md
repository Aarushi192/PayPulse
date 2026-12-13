# Account Management Module (Person A)

## 1. What the module does

Registers users, logs them in with a PIN, locks an account after 3 wrong PINs, keeps each user's wallet
balance safe when many threads use it, resets the daily spending limit in the background, saves users
in MySQL and imports users from a CSV file. Person B's payment code calls the wallet methods, and the
console menu and the Swing screens both call the same service class.

## 2. Architecture

```
Console menu (AccountMenu)    Swing screens (gui package)
              \                  /
               UserService  (all account rules)
              /      |        \
 ValidationUtil  CsvUserImporter  UserRepository --> MySQL (users table)
                                   (JDBC, PreparedStatement)
 Background: DailyLimitReset thread        Start-up: ServiceFactory
```

Rule of the design: **screens only read input and show output; every rule lives in UserService or ValidationUtil.**

## 3. Class responsibilities

| Package | Class | Responsibility |
|---|---|---|
| model | `Authenticatable` | Interface: `login(pin)` and `lock()` |
| model | `User` | Abstract base class: fields, PIN check and lockout, synchronized wallet, masked UPI, natural order by name |
| model | `RegularUser` | Daily limit 50,000, type REGULAR |
| model | `MerchantUser` | Daily limit 200,000, type MERCHANT |
| exception | `InvalidUPIException`, `InvalidPinException` | Checked: bad UPI ID, bad or wrong PIN |
| exception | `AccountLockedException` | Unchecked: account is locked |
| util | `ValidationUtil` | UPI, name, PIN and amount rules (Predicate lambdas), `validateAccount()` |
| util | `DBConnection` | Reads `db.properties`, opens JDBC connections |
| repository | `Repository<T, ID>` | Generic interface shared by all modules |
| repository | `UserRepository` | CRUD on the users table, maps rows to Regular or Merchant, SQL injection demo |
| service | `UserService` | Register, login, add money, rename, contacts, sorting, streams, CSV import, saving |
| service | `CsvUserImporter` | Reads and validates CSV rows (accepted map, rejected list) |
| service | `AccountReports` | Builds the report text for both the menu and the screen |
| service | `ServiceFactory` | Start-up: connects to MySQL (or memory-only) and starts the reset thread |
| service | `DailyLimitReset` | `Runnable` background thread that sets daily spending back to 0 |
| service | `AccountNotifier` | wait/notifyAll demo queue (used by `ThreadsDemo` only) |
| ui | `AccountMenu`, `AccountsApp` | Console menus and entry point |
| gui | `MainFrame`, `LoginPanel`, `RegisterPanel`, `AccountPanel`, `ImportDialog`, `ReportsDialog`, `GuiUtil`, `AccountGui` | Swing screens |

## 4. User, RegularUser, MerchantUser, Authenticatable

- `Authenticatable` is a contract. Any class that implements it must provide `login` and `lock`.
- `User` is **abstract** because every account is either regular or merchant. It declares two abstract
  methods, `getDailyLimit()` and `getUserType()`.
- `RegularUser` and `MerchantUser` extend `User` and override those two methods. A `List<User>` can hold
  both, and calling `getDailyLimit()` gives each one its own limit (polymorphism).
- `User.login()`: a locked account throws `AccountLockedException`; a correct PIN resets
  `failedAttempts`; a wrong PIN increases it; the 3rd wrong PIN calls `lock()` and throws
  `AccountLockedException`.

## 5. users table

| Column | Type | Rule |
|---|---|---|
| upi_id | VARCHAR(50) | Primary key |
| name | VARCHAR(100) | Required |
| pin_hash | VARCHAR(100) | Required (plain PIN for now) |
| balance | DECIMAL(12,2) | Required, default 0, CHECK >= 0 |
| failed_attempts | INT | Required, default 0, CHECK >= 0 |
| locked | BOOLEAN | Required, default FALSE |
| daily_spent | DECIMAL(12,2) | Required, default 0, CHECK >= 0 |
| user_type | VARCHAR(20) | Required, default REGULAR, CHECK in (REGULAR, MERCHANT) |

Relationships: `transactions.sender_upi` and `transactions.receiver_upi` are foreign keys to
`users.upi_id`. `fraud_flags` reaches a user through its transaction.

## 6. ER diagram (account part)

```mermaid
erDiagram
    USERS ||--o{ TRANSACTIONS : "sends (sender_upi)"
    USERS ||--o{ TRANSACTIONS : "receives (receiver_upi)"
    TRANSACTIONS ||--o{ FRAUD_FLAGS : "is flagged by"
    USERS {
        varchar upi_id PK
        varchar name
        varchar pin_hash
        decimal balance
        int failed_attempts
        boolean locked
        decimal daily_spent
        varchar user_type
    }
```

## 7. Main flows

- **Register:** screen, `UserService.registerNew()`, `ValidationUtil.validateAccount()`, duplicate check, `RegularUser`, `UserRepository.save()`.
- **Login:** `UserService.login()`, `User.login()`; the `finally` block saves failed attempts and the lock, so a lock survives a restart.
- **Add money:** `UserService.addMoney()`, `User.deposit()` (synchronized), `UserRepository.update()`.
- **Start-up:** `ServiceFactory.create()` tests the connection, loads all users, falls back to memory-only mode if MySQL is not available.

## 8. Syllabus mapping (account topics)

| Topic | Where in PayPulse |
|---|---|
| Classes, constructors, `this(...)`, `static` | `User` (chained constructors, `totalUsers`) |
| Inheritance, overriding, polymorphism | `RegularUser`, `MerchantUser`, `getDailyLimit()` |
| Abstract classes and interfaces | `User`, `Authenticatable`, `Repository<T, ID>` |
| 2D arrays | Balance table in `SyllabusDemo` |
| Strings, regex, String pool | `ValidationUtil`, `SyllabusDemo.stringPool()` |
| StringBuilder | `User.getMaskedUpi()`, `ValidationUtil.cleanName()` |
| Wrappers and autoboxing | `SyllabusDemo.autoboxing()`, `Integer.parseInt` in `parsePin()` |
| try, catch, finally, multi-catch | multi-catch in `ValidationUtil.parseAmount()`; `finally` in `UserService.login()` |
| throw, throws, custom exceptions, chaining | `InvalidUPIException`, `InvalidPinException`, `AccountLockedException`; cause kept in `parsePin()` |
| List, Set, Map | `ArrayList` contacts, `HashSet` UPI IDs, `HashMap` users |
| Deque, Iterator | Recent logins, `removeInactiveUsers()` |
| Comparable, Comparator | `User.compareTo()`, `UserService.BY_BALANCE` |
| Threads, sleep, interrupt, join | `DailyLimitReset`, `ServiceFactory`, `ThreadsDemo` |
| Synchronization, wait/notify | `User.deposit/withdraw`, `AccountNotifier` |
| JDBC, PreparedStatement, ResultSet, CRUD | `UserRepository`, `DBConnection` |
| Lambdas, method references, streams | `ValidationUtil` rules, `User::getName`, `UserService.getRichestUsers()` |
| Generics | `Repository<T, ID>` |
| File handling | `CsvUserImporter` (BufferedReader, FileReader, try-with-resources) |
| Swing | `gui` package (JFrame, JPanel, JTextField, JButton, JOptionPane, CardLayout, GridBagLayout) |

## 9. Test cases

13 documented cases (registration, login, duplicate UPI, invalid input, locking, balance, update)
with normal, boundary and failure cases: see `docs/account_test_cases.md`.
Run `ui/AccountTestSuite` to regenerate it with fresh actual results.

## 10. Limitations

- PINs are stored as plain text (hashing is future scope).
- The daily reset runs 24 hours after the program starts, not at midnight, and not while the program is off.
- A locked account has no unlock option yet.
- Every database call opens a new connection (no connection pool).
- The Swing screens call the database on the screen thread; for large data a `SwingWorker` would be better.
- `AccountNotifier` is a demo class and is not part of the menus.