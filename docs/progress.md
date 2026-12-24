# Progress

Read this first when you pick up the work. Updated with every finished step.

## Where we are

| Phase | Content | State |
|---|---|---|
| 0-2 | Research, database and listings, accounts | done |
| 3A | Reservation states (State pattern) and cancelling | done |
| 3B | Reservations: database, routes, conflicts (122 backend tests) | done |
| 4 | Android app: login, register, list, detail, create, edit, delete (20 unit + 7 UI tests) | done |
| 5 | Reservations and history in the app (22 unit + 9 UI tests in total) | done |
| 6 | Photos, map, distance filter, favourites, saved searches | done, checked on the emulator on 2026-12-23 |
| 7 | Reviews and reporting | done (164 backend, 43 app unit, 12 screen tests), checked on the emulator |
| 8 | Chat, then live location | done (181 backend, 55 app unit, 15 screen tests), checked on the emulator |
| 9 | Translations, tests, diagrams, README, demo script, final report | done (181 backend, 55 app unit, 15 screen tests), checked on the emulator |

## Checked on the emulator (2026-12-23)

All 12 screen tests, and by hand everything of phases 6 and 7 and what was left of 4 and 5. Two things were found
and fixed: "use my location" never found anything on the emulator (GPS stayed off), and "1 reviews".

To give the emulator a position, send it **while** the app is asking:
`adb emu geo fix <longitude> <latitude>` a few times in a row. Test accounts and data live in a database outside
the repository; a fresh one can be filled with `requests.http`.

Phase 8 was checked the same way.

In phase 9 the README was followed in a fresh clone, the demo script was walked through in Dutch and the
remaining functions were tried once more on that build. Found and fixed: the Dutch tab bar cut a word.
Nothing of the assignment is left to build. Still to do by the owner: push the branch, try the app, study the
learning documents, practise the demo.

## How to continue

```sh
git checkout feature/vlugverkoop-app
./gradlew test          # backend; must be green before the next phase
cd android && ./gradlew testDebugUnitTest lintDebug connectedDebugAndroidTest   # app
```

## Android build (tried out 2026-12-22)

AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0, KSP 2.3.16, compileSdk 37.1, targetSdk 37, minSdk 26.
Emulator: `~/Library/Android/sdk/emulator/emulator -avd Medium_Phone_API_37.0 -no-window`.
An app with targetSdk 37 needs `ACCESS_LOCAL_NETWORK` to reach `10.0.2.2` (without it: time-out).
`android/local.properties` (not in git) must hold `sdk.dir=...`.
Trap: inside `http.request { }` a parameter named `build` is shadowed by `HttpRequestBuilder.build()`.
ExtendedFloatingActionButton text is not in the semantics tree: put the description on the icon.
Learning documents: `RESERVEREN-LEREN.md` (3), `APP-LEREN.md` (4), `RESERVEREN-APP-LEREN.md` (5), `FOTOS-KAART-LEREN.md` (6), `BEOORDELINGEN-LEREN.md` (7), `CHAT-LOCATIE-LEREN.md` (8).
Commits before `3d12cca` do not contain the data layer of the app (`.gitignore` had `data/`).
The emulator gets slow after an hour or two (System UI stops responding): restart it.

## Rules (from the owner, 2026-12-22)

- Build 3B up to 9 without waiting for approval per phase.
- Branch `feature/vlugverkoop-app`. Commit per finished step. Never push. No mention of Claude in commits.
- Start a next phase only when the build and all tests pass. Never remove or weaken a test to make it pass.
- Keep `docs/changes-for-team.md` (simple Dutch) and `docs/deviations-from-plan.md` up to date.
- When in doubt, take the simplest safe option and write it in `docs/decisions.md`.
- Stop and ask only when: something that is not ours must be deleted or git history changed; a paid account, key or
  password of the owner is needed; a requirement is impossible or two requirements contradict each other.
- Code, comments and technical documents in English; talk to the owner in simple Dutch.

## Requirements per phase

**4 (app basis).** Folder `android/`, MVVM with `UiState`, Navigation 3, Ktor Client, Material 3, Coil. Login,
register, list, detail, create, edit, delete. Token stored encrypted and excluded from backups; on 401 the app
removes the token and shows the login screen. Dutch and English from the first screen. Loading, error and empty state
on every screen. Check whether `10.0.2.2` needs an extra permission on API 37. Cleartext HTTP only in the debug build.
No logic in composables (screen, ViewModel, repository, API layer). Check the current stable version of every library.

**5 (reservations in the app).** Request, accept, reject, cancel, complete; history as buyer and as seller. On 409 a
clear message and the fresh data. Show the time that is left.

**6 (camera, map, search).** Server checks type and size of photos and removes GPS data. CameraX. MapLibre without API
key (check the terms). The map shows only the centre of the district; the exact spot never leaves the server. The app
keeps working when camera or location is refused. Distance filter. Favourites and saved searches. Room cache,
DataStore.

**7 (reviews, reporting).** One review per completed reservation, only by the buyer, 1-5 plus text. Reporting.

**8 (chat, live location).** One conversation per buyer and listing, polling first. Only buyer and seller of that
conversation have access. Live location: consent every time, only while the app is open, at most 30 minutes, visible
stop button, only the last position stored and removed afterwards.

**9 (finish).** At least 3 unit tests and 3 UI tests in the app, UI tests really run on the emulator. Class diagram,
sequence diagram and ERD that match the code. All texts in both languages. README with which a teammate can start
server and app from zero. `docs/demo-script.md`: 10-minute demo with backend, app, sensors and tests.

**Every phase.** A short Dutch learning document in the repository root (next to the scooter documents): what it does
and which files matter, why this choice and what was rejected, five teacher questions with the answers at the bottom.
`docs/ai-usage.md` records honestly who wrote what, which choices the owner made and how it was checked.

## Final report (at the very end)

Run again: clean build, all tests, `requests.http`, the app by hand on the emulator. Then report:

1. per feature: works, works partly, or not built
2. number of tests and the outcome
3. what could not be checked
4. known bugs and limitations
5. what the owner still has to do
6. how to start the app, step by step

Only call something "works" when it has been run.

## Dates

Web assessment 2027-01-12, Kotlin assessment 2027-01-19 (maybe 01-26). Hand-in date unknown. If phase 6 is not done on
Saturday 2027-01-09, ask what to drop.

## Last round (23 December): four requested points

| Point | State |
|---|---|
| Price indication (Jawad) on a listing and after placing | Done |
| Licence plate check (Younes) in the form for a new listing; it was not in the app yet | Done |
| Back on the map returns to the list | Done |
| Search button for text and price | Done |
| Tests for these, in Dutch and English | Done |
| Accept, reject and complete as seller in the app, on the latest version | Done by hand |
| Demo script with each team member's own feature | Done and replayed on fresh data |

Checks on the final code: clean build and 181 server tests, 69 app unit tests, 28 screen tests on the
emulator, lint without issues, `requests.http` 131 requests (one 404 for a plate RDW does not know,
which the file allows). No server code changed in this round.
