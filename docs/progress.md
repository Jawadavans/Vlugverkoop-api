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
| 6 | Photos, map, distance filter, favourites, saved searches | code done (156 backend, 37 app unit tests, lint); **not yet run on the emulator**, see below |
| 7 | Reviews and reporting | code done (164 backend, 43 app unit tests, lint); not yet run on the emulator |
| 8 | Chat, then live location | to do |
| 9 | Translations, tests, diagrams, README, demo script, final report | to do |

## Not yet run on the emulator

Do these as soon as an emulator can run (on 2026-12-22 the Mac was swapping 25 of 26 GB):

- `./gradlew connectedDebugAndroidTest` since the photo step (`PreparePhotoTest` has never run).
- By hand: take and choose a photo, refuse the camera, delete a photo, photos in the list.
- By hand: the map (tiles, circles, tapping one), refuse the location, distance from a district, place a listing with "use my location" (`adb emu geo fix <longitude> <latitude>`).
- By hand: heart on a listing, save and run a search, delete a search, the list with the server off (from the cache).
- From phases 4 and 5: a successful edit, accept and reject as seller, create a car and a scooter, save the profile name.

Stopped on 2026-12-22 around 21:00, at the owner's request. Next step: `connectedDebugAndroidTest`. The first
try built fine but could not install the APK (Android had just booted and its package service was gone), so
**no UI test ran**, although Gradle said BUILD SUCCESSFUL: check the number of tests. The second try was
interrupted. After that: the checks by hand above, then phase 8.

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
Learning documents: `RESERVEREN-LEREN.md` (3), `APP-LEREN.md` (4), `RESERVEREN-APP-LEREN.md` (5), `FOTOS-KAART-LEREN.md` (6), `BEOORDELINGEN-LEREN.md` (7).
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
