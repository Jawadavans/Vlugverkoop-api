# Decisions

Choices made while building, with the reason. Choices that differ from the team's plan are in
[deviations-from-plan.md](deviations-from-plan.md).

## Phase 3: reservations

| Choice | Why | Rejected |
|---|---|---|
| State pattern with a sealed interface | The rules differ per state and per person; each state keeps its own rules | Enum with one large `when`: shorter, but all rules in one place |
| Time is checked in `Reservation`, not in the states | One place for the 48 hours | A time check in every state |
| Row lock on the listing, plus a version on the reservation | The lock makes transactions take turns; the version catches a user with an old screen | Only one of the two |
| Isolation READ COMMITTED, set explicitly | After waiting for the lock a transaction must see the newest data | SERIALIZABLE: more aborted transactions |
| Exposed keeps 3 attempts | Safe: a block only reads and writes the database and checks everything again | 1 attempt: more 409 answers for nothing |
| Times as milliseconds since 1970 | No time zone or summer time problems, exactly 48 hours stays exact | Timestamp columns |
| One moment per transaction, read after the lock | A reservation cannot expire halfway through an action, and waiting for a lock cannot make a late action succeed | Asking the clock in every rule, or before the lock |
| Error answers carry a `code` where the status is not enough | The app shows Dutch or English; it must not show the server's text | Matching the English text in the app |
| Someone else's reservation gives 404, not 403 | Its existence is private | 403, as for listings, which are public |
| Own listing gives 403, not available gives 409 | 403: never allowed; 409: not now | |
| The answer lists the allowed `actions` | The app does not repeat the rules | Rules in the app as well |
| Deleting a withdrawn listing gives 409 | It is already gone for others; nothing to do | 204 again |
| Someone who once asked can still open a withdrawn listing | History | Only the seller |
