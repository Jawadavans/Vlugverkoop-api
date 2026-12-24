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
- Last round: show the price indication and the plate check in the app, Back on the map returns to the list,
  a visible search button, and each team member shows their own feature in the demo.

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
| App and server (phase 6) | 156 backend tests, 37 app unit tests, lint, and every request in `requests.http` against a running server. On 23 December Claude drove the app on the emulator: refuse the camera and allow it later, take a photo, choose one, delete one, the thumbnail in the list, the map with its circles, a refused location, the distance from a district, a saved search (save, run, delete), a favourite, the list with the server off, and "use my location" |
| App and server (phase 7) | 164 backend tests, 43 app unit tests, lint, `requests.http`. On the emulator: a review after a completed sale, the seller's reviews, reporting a user and a listing |
| Left over from phases 4 and 5 | On the emulator on 23 December: a successful edit, accept and reject as seller, a car and a scooter, saving the profile name |
| App and server (phase 8) | 181 backend tests, 55 app unit tests, 15 screen tests, lint, every request in `requests.http`. On the emulator, with the other side through the API: sending and receiving a message, no polling in the background, sharing a location (consent asked), the other's position on the map, turning the screen (keeps sharing), Home, Back and force-stopping the app (each ends the sharing; after a force-stop within 65 seconds). The full 30 minutes were only tested with a test clock |
| Diagrams (phase 9) | The ERD was compared with `Tables.kt` table by table and column by column by a script; every Mermaid diagram was rendered |
| Start instructions (phase 9) | A fresh clone: the server built, tested and started; the app built, tested and installed |
| Demo script (phase 9) | Every step done on the emulator in Dutch; the requests of `demo-seller.http` answered as described. The script was not timed |
| Screen tests | All ran on the emulator on 23 December (15 after phase 8), none failed. A person has not tried the app yet |
| Last round | 181 server tests, 69 app unit tests, 28 screen tests (13 new, Dutch and English), lint. On the emulator in Dutch: accept, reject and complete as seller, checked on the server afterwards; the indication on three listings and after placing; a plate lookup at the real RDW; Back on the map, also after restarting; the search button with text and price; the demo script replayed on fresh data |
