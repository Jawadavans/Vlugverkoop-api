# VlugVerkoop

A marketplace for cars, motorcycles and scooters. This repository holds the Ktor backend; the
Android app follows in the folder `android/`.

## Run

You need JDK 21.

| Command | What it does |
|---------|--------------|
| `./gradlew run` | Starts the server on http://127.0.0.1:8080 |
| `./gradlew run --args="-P:database.reset=true"` | Starts with fresh demo data. **Throws away all stored data.** |
| `./gradlew test` | Runs the tests (each with its own database in memory) |

The data is stored in `data/`, which is not in git. The API documentation is at
http://127.0.0.1:8080/openapi. `requests.http` and `demo-price-indication.http` hold example requests.

## Documentation

- [Database design](docs/database.md)
- [Deviations from the plan](docs/deviations-from-plan.md)
