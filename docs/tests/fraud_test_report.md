# Fraud Detection Test Cases

| No | What it checks | Input | Expected | Actual | Pass/Fail |
|---|---|---|---|---|---|
| 1 | Suspicious high-value transaction | Rs 15000 from a@upi | Large amount | Large amount | PASS |
| 2 | Repeated transactions | 3 txns of Rs 100/110/120 from b@upi within 20 sec | Rapid repeated transfers | Rapid repeated transfers | PASS |
| 3 | Transaction from flagged account | c@upi: Rs 15000 then Rs 100 | Flagged account recorded | Flagged account recorded | PASS |
| 4 | Normal transaction (no alert) | Rs 500 from d@upi | no flags | no flags | PASS |
| 5 | Multiple fraud flags on one transaction | Rs 20000 from e@upi | 1 flags | 1 flags | PASS |
| 6 | Risk-level classification | Rs 15000, Rs 6000, manual LOW flag | HIGH,MEDIUM,LOW | HIGH,MEDIUM,LOW | PASS |
| 7 | Invalid fraud rule rejected | rules file with 'BOGUS 1 HIGH' | InvalidRuleException: Line 1: unknown rule BOGUS | InvalidRuleException: Line 1: unknown rule BOGUS | PASS |
| 8 | Empty report | FlaggedAccountsReport with 0 flags | empty report handled | empty report handled | PASS |
| 9 | Database failure | db.properties missing | DB error handled (SQLException) | DB error handled (SQLException) | PASS |
| 10 | Integrated: payment triggers fraud flag | payment txn 9001 of Rs 25000 (SUCCESS) | Payment txn 9001 flagged: Large amount | Payment txn 9001 flagged: Large amount | PASS |
| 11 | Frozen account: payment refused | ravi freezes, then pays Rs 100 | AccountFrozenException, status=FAILED, balance=1000.0 | AccountFrozenException, status=FAILED, balance=1000.0 | PASS |
| 12 | Unfreeze: payments work again | freeze, unfreeze, pay Rs 100 | SUCCESS, balance=900.0, frozen=false | SUCCESS, balance=900.0, frozen=false | PASS |
| 13 | Frozen account can still receive money | sita pays frozen ravi Rs 50 | SUCCESS, ravi balance=1050.0 | SUCCESS, ravi balance=1050.0 | PASS |
| 14 | Freeze an unknown account | freeze nobody@upi | InvalidUPIException: No such user: nobody@upi | InvalidUPIException: No such user: nobody@upi | PASS |
| 15 | Review needs a note | FALSE_ALARM with a blank note | IllegalArgumentException: Please write a short note. | IllegalArgumentException: Please write a short note. | PASS |
| 16 | Review status enum | fromDb('FALSE_ALARM'), fromDb('junk'), review PENDING | FALSE_ALARM,PENDING,rejected | FALSE_ALARM,PENDING,rejected | PASS |

Passed 16 of 16.
