# Use of AI

This document records who did what on the branch `feature/vlugverkoop-app`, so nobody has to guess.
The code that was on `master` before 22 December 2026 is earlier team work and is not covered here.

## Who wrote the code

**Claude (the AI assistant Claude Code, by Anthropic) wrote the code, the tests and the documents on this
branch**, on the instructions of Abram. That includes `cancel` in the reservation states: at first Abram was
going to write it, and on 22 December 2026 Abram asked Claude to write it instead.

Abram did not write code on this branch. Abram studies it afterwards with the learning documents.

## Choices Abram made

Given in the instructions:

- Abram builds the whole app (agreed with Jawad and Younes).
- H2 instead of SQL Server, Ktor Client instead of Retrofit, Navigation 3, Material 3, CameraX, MapLibre,
  Room and DataStore.
- The order of the phases and what each feature must do.
- The reservation rules: the states, who may do what, 48 hours, which conflicts to solve, and that the State
  pattern is used.
- Privacy and security rules: other users see only the district; the JWT secret only from an environment
  variable; no password in any answer or log; GPS data removed from photos; live location only with consent
  and for at most 30 minutes.
- The price indication of Jawad stays as it is.

## Choices Claude made

Listed with their reasons in [decisions.md](decisions.md) and, where they differ from the team plan, in
[deviations-from-plan.md](deviations-from-plan.md).

## Review

- Up to and including the reservation states, Abram read Claude's report after each phase and approved it
  before the next one started.
- From the reservations with database onwards, Abram asked Claude to continue without stopping. Those parts
  were not reviewed by Abram while they were built.

## How it was checked

| Check | What was done |
|---|---|
| Automated tests | `./gradlew test` after every step; the number is in [progress.md](progress.md) |
| Conflicts | Row lock and version check were each removed for a moment to see the tests fail, then restored |
| Requests | `requests.http` run against a running server |
| Restart | A reservation made, the server process stopped and started, the reservation read again |
| Secrets | gitleaks over the commits of phase 1 and 2; no leaks found |
| App (phase 4) | 20 unit tests and 7 screen tests; the screen tests run on the emulator. Claude also drove the app on the emulator against a real server: register, log in, create, a 409 when saving after a change elsewhere (a successful edit was not run), delete, rotate, server off, a refused token, Dutch. A person has not tried the app yet |
| App (phase 5) | Unit and screen tests for reservations. Claude drove the flow on the emulator: ask to reserve, the seller accepting elsewhere while the buyer pressed cancel (409), then completing the sale as the seller. The seller's "accept" and "reject" buttons were only tried in the screen test |
| App and server (phase 6) | 156 backend tests, 38 app unit tests, lint, and every request in `requests.http` against a running server. **The app of this phase has not been run on an emulator or phone yet**: the computer was too busy to start one. The screen tests did not run since the photo step |
