# Account Management Test Cases

| No | What it checks | Type | Input | Expected result | Actual result | Pass/Fail |
|---|---|---|---|---|---|---|
| 1 | Register a valid user | Normal | ravi@upi / ravi kumar / 1234 | REGISTERED Ravi Kumar, balance 0.00 | REGISTERED Ravi Kumar, balance 0.00 | PASS |
| 2 | Duplicate UPI ID is rejected | Failure | ravi@upi registered twice | InvalidUPIException | InvalidUPIException | PASS |
| 3 | UPI ID without '@' is rejected | Failure | ravi | InvalidUPIException | InvalidUPIException | PASS |
| 4 | UPI handle with exactly 3 characters is accepted | Boundary | abc@upi | REGISTERED abc@upi | REGISTERED abc@upi | PASS |
| 5 | Name containing digits is rejected | Failure | name = Ravi123 | IllegalArgumentException | IllegalArgumentException | PASS |
| 6 | PIN with 3 digits is rejected | Boundary | pin = 123 | InvalidPinException | InvalidPinException | PASS |
| 7 | Login with the correct PIN | Normal | ravi@upi / 1234 | LOGIN OK Ravi Kumar | LOGIN OK Ravi Kumar | PASS |
| 8 | Three wrong PINs lock the account | Failure | ravi@upi / 0000 three times | AccountLockedException | AccountLockedException | PASS |
| 9 | Locked account rejects even the correct PIN | Failure | locked ravi@upi / 1234 | AccountLockedException | AccountLockedException | PASS |
| 10 | Add money increases the balance | Normal | add 500.50 | Balance 500.50 | Balance 500.50 | PASS |
| 11 | Withdraw exactly the full balance | Boundary | balance 500, withdraw 500 | Balance 0.00 | Balance 0.00 | PASS |
| 12 | Withdraw more than the balance | Failure | balance 100, withdraw 100.01 | InsufficientBalanceException | InsufficientBalanceException | PASS |
| 13 | Update the name (cleaned and saved) | Normal | new name = '  sITA ram ' | Name Sita Ram | Name Sita Ram | PASS |

Result: 13 of 13 passed.
