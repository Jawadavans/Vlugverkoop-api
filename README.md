# VlugVerkoop

A marketplace for cars, motorcycles and scooters. This repository holds the Ktor backend and, in
the folder `android/`, the Android app.

## Run the server

You need JDK 21.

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
:: Windows (Command Prompt)
:: replace the text after = by your own random value of at least 32 characters
set JWT_SECRET=REPLACE_ME
gradlew.bat run
```

In IntelliJ: Run → Edit Configurations → Environment variables. The `.env` file is not read
automatically.

| Command | What it does |
|---------|--------------|
| `./gradlew run` | Starts the server on http://127.0.0.1:8080 |
| `./gradlew run --args="-P:database.reset=true"` | Starts with fresh demo data. **Throws away all stored data.** |
| `./gradlew test` | Runs the tests (each with its own database in memory) |

The demo sellers are `sanne@example.com`, `daan@example.com` and `noor@example.com` with the
password `demo-password`. They only exist in the demo data and are **only for use on your own
computer**: the server listens on all network interfaces, so do not run the demo data on a network
you do not trust.

The data is stored in `data/`, which is not in git. A database file from phase 1 has no passwords:
start once with the reset. The API documentation is at
http://127.0.0.1:8080/openapi. `requests.http` and `demo-price-indication.http` hold example requests.

## Run the app

You need the Android SDK and an emulator (or Android Studio, which brings both). Open the folder
`android/` in Android Studio, or from the command line:

```sh
cd android
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # macOS; Android Studio does this itself
./gradlew installDebug                  # with an emulator running
./gradlew testDebugUnitTest             # unit tests
./gradlew connectedDebugAndroidTest     # screen tests on the emulator
```

Start the server first. The app talks to `http://10.0.2.2:8080`, which is your own computer as
seen from the emulator. Another address: `./gradlew installDebug -PapiUrl=http://…`; plain HTTP
only works to `10.0.2.2`, `127.0.0.1` and `localhost`, and only in the debug build.

## Documentation

- [Database design](docs/database.md)
- [Accounts, permissions and `version`](docs/authentication.md)
- [Reservations, locking and expiry](docs/reservations.md)
- [Changes to shared code, in Dutch](docs/changes-for-team.md)
- [Deviations from the plan](docs/deviations-from-plan.md)
