# Decisions

Choices made while building, with the reason. Choices that differ from the team's plan are in
[deviations-from-plan.md](deviations-from-plan.md).

## Phase 3: reservations

| Choice | Why | Rejected |
|---|---|---|
| State pattern with a sealed interface | The rules differ per state and per person; each state keeps its own rules | Enum with one large `when`: shorter, but all rules in one place |
| Time is checked in `Reservation`, not in the states | One place for the 48 hours | A time check in every state |
