# Database

## Choices

**H2 in a file.** The team plan names H2 with Exposed. The server stores its data in
`data/vlugverkoop.mv.db`, so it survives a restart. Every test gets its own H2 database in memory.

**JDBC, not R2DBC.** H2 itself blocks while it reads and writes. The R2DBC driver for H2 runs on top
of those blocking internals, so it would add reactive code without making the database non-blocking.
With JDBC the blocking is explicit, and we move it off the request threads in one place:

```kotlin
suspend fun <T> Database.query(block: JdbcTransaction.() -> T): T = withContext(Dispatchers.IO) {
    transaction(this@query) { block() }
}
```

The function is `suspend`: the request pauses until the database is done. A thread of
`Dispatchers.IO`, which is meant for waiting, does the blocking work.

**No connection pool.** H2 runs inside the server process, so opening a connection is cheap.

## Tables for accounts and listings

```mermaid
erDiagram
    users ||--o{ listings : sells
    districts ||--o{ listings : "is in"
    vehicles ||--o| listings : "offered as"
    vehicles ||--o| cars : "is a"
    vehicles ||--o| motorcycles : "is a"
    vehicles ||--o| scooters : "is a"

    users { int id PK  string email UK  string display_name  string password_hash }
    districts { string code PK  string name  string city  double center_latitude  double center_longitude }
    vehicles { int id PK  string type  string brand  string model  int build_year  double price  int mileage }
    cars { int id PK  int vehicle_id FK  int doors }
    motorcycles { int id PK  int vehicle_id FK  int engine_cc  int power_kw  string style  string license_category }
    scooters { int id PK  int vehicle_id FK  int max_speed_kmh }
    listings { int id PK  int seller_id FK  int vehicle_id FK  string district_code FK  double latitude  double longitude  string status  int version }
```

All tables together are in the [ERD](diagrams.md#erd). Reservations are explained in [reservations](reservations.md).

## From inheritance to tables

In Kotlin, `Car`, `Motorcycle` and `Scooter` extend `Vehicle`. A relational database has no
inheritance. We store the base class in one table and each subclass in its own table.

### Example: a scooter

`Scooter(brand = "Vespa", model = "Primavera", year = 2021, price = 2650.0, mileage = 4200, maxSpeedKmh = 45)`
becomes two rows:

`vehicles` (what `Vehicle` has)

| id | type | brand | model | build_year | price | mileage |
|----|------|-------|-------|------------|-------|---------|
| 7  | SCOOTER | Vespa | Primavera | 2021 | 2650.0 | 4200 |

`scooters` (what only `Scooter` has)

| id | vehicle_id | max_speed_kmh |
|----|------------|---------------|
| 1  | 7          | 45            |

1. **Saving** (`insertVehicle`): first the row in `vehicles`, because the row in `scooters`
   needs its id. Both happen in one transaction: both rows are stored, or neither. A new listing is
   the third row in that same transaction.
2. **Reading** (`toScooter`): an inner join of `scooters` and `vehicles` gives one row with every
   column, from which the constructor of `Scooter` is called.
3. **Deleting**: the row in `vehicles` is deleted and the database removes the `scooters` row with it
   (`ON DELETE CASCADE`).

`plateColor` is not stored: the class derives it from `maxSpeedKmh`, so the two can never disagree.

### Two numbers

`scooters.id` is the number in `/scooters/{id}`, so every vehicle type counts from 1 as before.
`vehicles.id` is the number the rest of the database uses, for example `listings.vehicle_id`.

### Rejected alternatives

- **One big `vehicles` table** with `doors`, `engine_cc`, `max_speed_kmh`, ...: no joins, but most
  columns would be empty in every row. A plain `NOT NULL` is then no longer possible; requiring a
  column only for one type needs extra CHECK constraints.
- **A separate, complete table per subclass** (no `vehicles` table): the shared columns would exist
  three times, and `listings` could not have one foreign key to "a vehicle".
- **`vehicles.id` as the primary key of the subclass tables**: one column less, but the numbers would
  be shared between the types, so `/scooters/1` would no longer exist.

The database does not check that `vehicles.type` matches the subclass table that holds the row. The
repositories guarantee it, by writing both rows in one transaction.

A new vehicle type needs a new table, a new subclass, a request and response class and a branch in
the `when` expressions (`VehicleStorage`, `ListingRepository`, `CreateVehicleRequest.validated`,
`toVehicleResponse`). The existing tables do not change.

## Price and listings

The price is stored once, in `vehicles`. The vehicle routes can create a vehicle without a listing,
and that vehicle needs a price too. A listing reads the price through the join.
It is a `double` because the domain model already uses `Double`.

A request for a listing has the price inside `vehicle`. The answer shows it twice (`price` and
`vehicle.price`); both come from the one column `vehicles.price`.

A vehicle that belongs to a listing cannot be changed or deleted through `/cars`, `/motorcycles` or
`/scooters` (409 Conflict). The foreign key from `listings` also stops the database from deleting it.

## Location privacy

`listings.latitude` and `listings.longitude` are never selected for other users, and the domain class
`Listing` has no property for them. `ListingRoutesTest` checks that no response contains them.

## Demo data

An empty database is filled with 3 made-up sellers (`sanne@`, `daan@` and `noor@example.com`,
password `demo-password`, only for your own computer), 6 vehicles of every type and listings for
number 3 to 6 of each type. To start over:

```sh
./gradlew run --args="-P:database.reset=true"
```

The tables are created when they are missing, but existing tables are not altered. After a change to
a table in a later phase, start once with the reset.

The district names and centres come from CBS and Kadaster, retrieved through the PDOK Locatieserver.
