# VlugVerkoop

A marketplace for cars, motorcycles and scooters. This repository holds the Ktor backend and, in
the folder `android/`, the Android app.

Without an account you can look at everything; to place, reserve or chat you log in.

The app can: register and log in; search and filter listings, also by distance; place a listing with
photos; reserve, accept and complete a sale; show a map with the district of a vehicle; save
favourites and searches; review and report; chat between buyer and seller, with live location.

## What you need

| For | Install |
|---|---|
| everything | Git, and this repository: `git clone https://github.com/Jawadavans/Vlugverkoop-api.git` |
| the server | JDK 21 (for example Eclipse Temurin) |
| the app | Android Studio, a recent version. It brings the Android SDK and an emulator |

The first build downloads Gradle and the libraries, so it needs internet and takes a while.

## 1. Run the server

The server signs login tokens with a secret that you provide in the environment variable
`JWT_SECRET` (at least 32 characters). It is never stored in git. Without it the server does not
start.

```sh
# macOS or Linux
cp .env.example .env          # then put a value after JWT_SECRET=, from: openssl rand -base64 48
set -a && source .env && set +a
./gradlew run
```

```bat
:: Windows, Command Prompt
:: replace REPLACE_ME by your own random value of at least 32 characters
set JWT_SECRET=REPLACE_ME
gradlew.bat run
```

In PowerShell that is `$env:JWT_SECRET = "REPLACE_ME"` and then `.\gradlew.bat run`.
In IntelliJ: Run → Edit Configurations → Environment variables. The `.env` file is not read
automatically.

The server is ready when the log says `Responding at http://0.0.0.0:8080`. Check it with
http://127.0.0.1:8080/openapi. Leave this window open.

| Command | What it does |
|---------|--------------|
| `./gradlew run` | Starts the server on port 8080 |
| `./gradlew run --args="-P:database.reset=true"` | Starts with fresh demo data. **Throws away all stored data and photos.** |
| `./gradlew test` | Runs the tests (each with its own database in memory) |

The data is stored in `data/`, which is not in git. If the server says the database was made by an
older version, start once with the reset.

### Demo accounts

An empty database is filled with listings and three made-up users: `sanne@example.com`,
`daan@example.com` and `noor@example.com`, all with the password `demo-password`. These accounts are
**only for use on your own computer**: the server listens on all network interfaces, so do not run the
demo data on a network you do not trust. You can also register your own account in the app.

## 2. Run the app

Start the server first.

**With Android Studio:** open the folder `android/` (not the root), wait for the sync, create an
emulator in the Device Manager if you have none, and press Run. Android Studio offers to install the
SDK platform it needs (API 37.1) when it is missing.

**From the command line** (macOS; on Linux the SDK is usually in `~/Android/Sdk`):

```sh
cd android
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # Android Studio does this itself
./gradlew installDebug                                        # with an emulator running
```

Then open VlugVerkoop on the emulator.

- On the first start of a debug build, Android may ask whether the app may reach devices on the local
  network. Press **Allow**: without it the app cannot reach your server.
- The app talks to `http://10.0.2.2:8080`, which is your own computer as seen from the emulator.
- Another address: `./gradlew installDebug -PapiUrl=http://…`. Plain HTTP only works to `10.0.2.2`,
  `127.0.0.1` and `localhost`, and only in the debug build. A real phone over USB should work with
  `adb reverse tcp:8080 tcp:8080` and `-PapiUrl=http://127.0.0.1:8080`, but we have not tried that.

### Location and camera on the emulator

An emulator has no real GPS. Set a place in the emulator panel under **Extended controls → Location**,
or send it from a terminal *while the app is asking for your location*:

```sh
~/Library/Android/sdk/platform-tools/adb emu geo fix 4.7759 51.5890   # longitude latitude: Breda
```

The app asks for the camera and location permission when you first use them. Saying no is fine: you
can still choose a photo from the gallery and pick a district by hand.

Placing a listing with your location asks the free PDOK service for the district. Without internet the
server answers that you have to choose the district yourself.

## 3. Test the app

```sh
cd android
./gradlew testDebugUnitTest             # unit tests, no emulator needed
./gradlew lintDebug                     # also fails on a missing translation
./gradlew connectedDebugAndroidTest     # screen tests, with an emulator running
```

`connectedDebugAndroidTest` removes the app from the emulator when it is done; install it again with
`./gradlew installDebug`. Gradle skips tests that did not change: add `--rerun` to run them anyway.

## Trying the API without the app

`requests.http` holds an example for every route and can be run from IntelliJ. Start the server with
fresh demo data first. `demo-seller.http` plays the second person during a demo, and
`demo-price-indication.http` shows the price indication. The API documentation is at
http://127.0.0.1:8080/openapi.

## Documentation

- [Class diagrams, sequence diagram and ERD](docs/diagrams.md)
- [Database design](docs/database.md)
- [Accounts, permissions and `version`](docs/authentication.md)
- [Reservations, locking and expiry](docs/reservations.md)
- [Demo script, in Dutch](docs/demo-script.md)
- [Decisions and why](docs/decisions.md)
- [Changes to shared code, in Dutch](docs/changes-for-team.md)
- [Deviations from the plan](docs/deviations-from-plan.md)
- [How AI was used, in Dutch](docs/ai-usage.md)
