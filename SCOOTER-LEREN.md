# Scooter – leerdocument

Dit document bevat **alles** wat we voor de scooter in de VlugVerkoop-API hebben gemaakt:
- wat we hebben gebouwd en waarom
- hoe alles samenwerkt
- **alle bestanden met de volledige code**
- uitleg van elk stukje code in gewone taal
- hoe we het hebben gebouwd (stap voor stap, ook Git)
- een spiekbriefje met Kotlin-begrippen
- overhoorvragen met antwoorden

> **Bijgewerkt in december 2026**, na fase 1 (database) en fase 2 (inloggen en advertenties). De code hieronder is de huidige code.

> **Tip voor de andere chat:** plak dit hele document en schrijf erbij:
> *"Ik ben beginner in Kotlin. Hieronder staat alle code en uitleg van mijn scooter-onderdeel. Leg het stap voor stap uit, bestand voor bestand, en overhoor me daarna met vragen."*

---

## Inhoud

1. Het grote plaatje
2. De eisen: waarom de scooter zo werkt
3. Hoe alles samenwerkt
4. Overzicht van de bestanden
5. Alle bestanden met code en uitleg
6. Statuscodes
7. Ontwerpkeuzes: waarom we het zo hebben gedaan
8. Hoe we het hebben gebouwd (stap voor stap)
9. Git: wat we hebben gedaan
10. Nog te doen
11. Spiekbriefje Kotlin
12. Overhoorvragen

---

## 1. Het grote plaatje

**VlugVerkoop** is een app (zoals Marktplaats, maar alleen voor voertuigen) waarmee mensen hun **auto, motor of scooter** te koop zetten. Het project bestaat uit twee delen:

| Deel | Wat | Techniek |
|---|---|---|
| Deel 1 | De **server** (backend / API) | Kotlin + **Ktor** |
| Deel 2 | De **Android-app** | Kotlin + Jetpack Compose |

Dit document gaat over **deel 1, de server**. De server bewaart de voertuigen en advertenties in een database. De app vraagt via internet gegevens op bij de server.

**Taakverdeling in het team:**

| Voertuig | Wie |
|---|---|
| Auto (`Car`) | Jawad |
| Motor (`Motorcycle`) | Younes |
| Scooter (`Scooter`) | Abram |

### Wat is een API?

Een **API** is een manier waarop twee programma's met elkaar praten. De app stuurt een **verzoek** (request) naar een **adres** (endpoint) op de server. De server stuurt een **antwoord** (response) terug in **JSON**.

Voorbeeld:
- De app vraagt: `GET http://127.0.0.1:8080/scooters`
- De server antwoordt met een lijst scooters in JSON.

### Wat is JSON?

JSON is tekst in een vaste vorm, die zowel mensen als computers kunnen lezen:

```json
{
  "id": 1,
  "brand": "Vespa",
  "maxSpeedKmh": 45,
  "plateColor": "YELLOW"
}
```

---

## 2. De eisen: waarom de scooter zo werkt

### Uit het plan van aanpak

| Eis | Waar het staat |
|---|---|
| Car, Motorcycle en Scooter **erven** van de abstracte basisklasse `Vehicle` | §2 en klassendiagram |
| Een scooter heeft een **snelheidsklasse (25 / 45 km/u)** en een **kenteken geel of blauw** | Tabel in §2 |
| Er is een enum **`PlateColor`** | Lijst met enums |
| Code en documentatie volgen de **Kotlin-codeconventies** | Afspraken |
| Deel 1 testen: **integratietesten met Ktor testApplication** | Teststrategie §8 |

### De Nederlandse regels voor scooters

| Snelheid | Soort | Kenteken |
|---|---|---|
| 25 km/u | Snorfiets | **Blauw** |
| 45 km/u | Bromfiets | **Geel** |

Een andere snelheid bestaat niet voor scooters. "45 km/u met een blauw kenteken" kan ook niet.

### Uit het brandbook

- De naam schrijf je als **VlugVerkoop**, met twee hoofdletters en aan elkaar.

---

## 3. Hoe alles samenwerkt

Zie de server als een **winkel**:

| Onderdeel | Vergelijking | Bestand |
|---|---|---|
| Model | Het **invulformulier** voor een scooter + de regels | `Scooter.kt` |
| Repository | De **magazijnmedewerker** die scooters opbergt en pakt | `ScooterRepository.kt` |
| Database | Het **magazijn** zelf | `Tables.kt` (H2) |
| Response (DTO) | De **verpakking** waarin de scooter naar de app gaat | `ScooterResponse.kt` |
| Request (DTO) | Het **plaatsformulier** dat de app invult | `CreateScooterRequest.kt` |
| Routes | Het **loket** waar de app aanklopt | `ScooterRoutes.kt` |
| Security | De **portier** die je pas controleert | `Security.kt` |
| Routing | De **lijst met loketten** in de winkel | `Routing.kt` |

### Alle scooters ophalen (GET, zonder inloggen)

```
App:  GET /scooters
  → ScooterRoutes vraagt de repository: "geef alle scooters"
  → ScooterRepository leest de tabellen scooters en vehicles
  → van elke rij wordt weer een Scooter gemaakt, en daarvan een ScooterResponse
  → server stuurt de lijst als JSON terug, met statuscode 200 OK
```

### Een scooter plaatsen (POST, met inloggen)

```
App:  POST /scooters  + Authorization: Bearer <token> + JSON {brand, model, year, price, mileage, maxSpeedKmh}
  → de portier controleert het token      niet goed? → 401 Unauthorized
  → ScooterRoutes leest de JSON in als CreateScooterRequest
  → er wordt een Scooter van gemaakt      snelheid niet 25 of 45? → 400 Bad Request
  → validate() controleert de rest        fout? → 400 met alle foutmeldingen
  → de repository slaat hem op: één rij in vehicles en één in scooters, in één transactie
  → server stuurt de nieuwe scooter terug, met statuscode 201 Created
```

`POST /scooters` maakt alleen een **voertuig**. Een **advertentie** (met verkoper en wijk) plaats je met
`POST /listings` en `"type": "SCOOTER"` in het voertuig.

### Een scooter verwijderen (DELETE, met inloggen)

```
App:  DELETE /scooters/1
  → geen geldig token?          → 401
  → geen geldig getal?          → 400
  → scooter bestaat niet?       → 404
  → hoort bij een advertentie?  → 409 Conflict
  → anders verwijderd           → 204 No Content
```

---

## 4. Overzicht van de bestanden

```
Vlugverkoop-api/
├── requests.http                         ← voorbeeldverzoeken om met de hand te testen
├── SCOOTER-UITLEG.md                     ← korte uitleg
├── .env.example                          ← voorbeeld voor het geheim JWT_SECRET
└── src/
    ├── main/kotlin/
    │   ├── Routing.kt                    ← lijst met loketten
    │   └── nl/vlugverkoop/
    │       ├── model/
    │       │   ├── Vehicle.kt            ← basisklasse
    │       │   ├── PlateColor.kt         ← kentekenkleur
    │       │   └── Scooter.kt            ← scooter
    │       ├── database/
    │       │   ├── Tables.kt             ← de tabellen
    │       │   └── VehicleStorage.kt     ← voertuig opslaan en teruglezen
    │       ├── dto/
    │       │   ├── ScooterResponse.kt    ← verpakking naar de app
    │       │   └── CreateScooterRequest.kt ← plaatsformulier van de app
    │       ├── repository/
    │       │   └── ScooterRepository.kt  ← opslaan, zoeken, wijzigen, wissen
    │       ├── security/                 ← wachtwoorden en tokens
    │       └── routes/
    │           └── ScooterRoutes.kt      ← loket: GET, POST, PUT, DELETE
    └── test/kotlin/
        ├── ScooterTest.kt                ← 5 unittests
        └── ScooterRoutesTest.kt          ← 3 integratietests
```

### Scooter naast auto

| Wat | Auto | Scooter |
|---|---|---|
| Model | `Car.kt` | `Scooter.kt` |
| Repository | `CarRepository.kt` | `ScooterRepository.kt` |
| Tabel | `cars` | `scooters` |
| Verpakking | `CarResponse.kt` | `ScooterResponse.kt` |
| Plaatsformulier | `CreateCarRequest.kt` | `CreateScooterRequest.kt` |
| Loket | `CarRoutes.kt` | `ScooterRoutes.kt` |
| Adres | `/cars` | `/scooters` |

**Verschil:** een auto heeft `doors` (aantal deuren). Een scooter heeft `maxSpeedKmh` en `plateColor`, en weigert een snelheid die niet 25 of 45 is.

---

## 5. Alle bestanden met code en uitleg

De `package`- en `import`-regels zijn weggelaten.

### 5.1 `model/Vehicle.kt` – de basisklasse

```kotlin
/**
 * Base class for every vehicle that can be listed on VlugVerkoop.
 */
abstract class Vehicle(
    val id: Int,
    val brand: String,
    val model: String,
    val year: Int,
    val price: Double,
    val mileage: Int
) {
    /** Fee the seller pays to place a listing. Differs per vehicle type. */
    abstract fun calculateListingFee(): Double

    /**
     * Extra value factor that differs per vehicle type.
     * 1.0 means no change, 0.9 means 10% less value.
     */
    protected abstract fun valueFactor(): Double

    /**
     * Estimates what this vehicle is worth today.
     * The value goes down with age and mileage, and with the vehicle's own [valueFactor].
     *
     * @param currentYear the year to calculate with; defaults to this year.
     * @return the estimated value, rounded to 2 decimals.
     */
    fun estimatedValue(currentYear: Int = Year.now().value): Double {
        // 1. Age: 8% less value per year, for at most 10 years
        val age = (currentYear - year).coerceAtLeast(0)
        val ageFactor = 1.0 - minOf(age, MAX_AGE_YEARS) * DEPRECIATION_PER_YEAR

        // 2. Mileage: more kilometres means less value
        val mileageFactor = when {
            mileage < 50_000 -> 1.0
            mileage < 100_000 -> 0.9
            mileage < 150_000 -> 0.8
            else -> 0.7
        }

        // 3. Combine everything with the vehicle's own factor and round to 2 decimals
        val value = price * ageFactor * mileageFactor * valueFactor()
        return (value * 100).roundToLong() / 100.0
    }

    companion object {
        /** Longest brand or model name the database can hold. */
        const val MAX_NAME_LENGTH = 50

        private const val DEPRECIATION_PER_YEAR = 0.08
        private const val MAX_AGE_YEARS = 10
    }
}
```

**Uitleg:**

- `abstract class Vehicle(...)` → een algemeen formulier waarvan je **zelf geen exemplaar kunt maken**. Alleen van `Car`, `Motorcycle` en `Scooter`.
- De velden `id`, `brand`, `model`, `year`, `price`, `mileage` heeft **elk** voertuig. `val` betekent: verandert niet meer.
- `abstract fun calculateListingFee()` en `abstract fun valueFactor()` → **verplichte functies zonder inhoud**. Elke subklasse vult ze zelf in. Dat is **polymorfisme**.
- `estimatedValue()` → rekent de waarde uit met leeftijd, kilometers en de factor van het soort voertuig.
- `MAX_NAME_LENGTH` → merk en model mogen niet langer zijn dan de kolom in de database.

### 5.2 `model/Scooter.kt` en `model/PlateColor.kt`

```kotlin
/**
 * Colour of a Dutch scooter licence plate. The colour is tied to the legal top speed.
 *
 * @property maxSpeedKmh legal top speed in km/h that belongs to this plate colour.
 */
enum class PlateColor(val maxSpeedKmh: Int) {
    /** Snorfiets, max 25 km/h. */
    BLUE(25),

    /** Bromfiets, max 45 km/h. */
    YELLOW(45);

    companion object {
        /** Every speed class a Dutch scooter is allowed to have. */
        val allowedSpeeds: Set<Int> get() = entries.map { it.maxSpeedKmh }.toSet()

        /** Returns the plate colour that belongs to [maxSpeedKmh], or null when no colour matches. */
        fun forSpeed(maxSpeedKmh: Int): PlateColor? = entries.find { it.maxSpeedKmh == maxSpeedKmh }
    }
}
```

```kotlin
/**
 * A scooter listed for sale on VlugVerkoop.
 *
 * The plate colour is never supplied by the app: it is derived from [maxSpeedKmh],
 * so a listing with a speed and a plate colour that contradict each other cannot exist.
 *
 * @property maxSpeedKmh legal top speed in km/h (25 or 45 in the Netherlands).
 * @property plateColor licence plate colour that matches [maxSpeedKmh].
 * @throws IllegalArgumentException if [maxSpeedKmh] is not 25 or 45.
 */
class Scooter(
    id: Int,
    brand: String,
    model: String,
    year: Int,
    price: Double,
    mileage: Int,
    val maxSpeedKmh: Int
) : Vehicle(id, brand, model, year, price, mileage), Validatable {

    val plateColor: PlateColor = requireNotNull(PlateColor.forSpeed(maxSpeedKmh)) {
        "maxSpeedKmh must be one of ${PlateColor.allowedSpeeds}, was $maxSpeedKmh"
    }

    override fun calculateListingFee(): Double = LISTING_FEE

    /** 25 km/h scooters are worth a bit less than 45 km/h scooters. */
    override fun valueFactor(): Double = if (maxSpeedKmh >= FAST_SPEED_KMH) 1.0 else 0.9

    /**
     * Checks whether this scooter may be listed.
     * Returns a list of error messages; an empty list means the scooter is valid.
     *
     * The speed class is not checked here: an invalid speed never gets this far,
     * because the constructor refuses to build such a scooter at all.
     */
    override fun validate(): List<String> {
        val errors = mutableListOf<String>()
        val currentYear = Year.now().value

        if (brand.isBlank()) {
            errors.add("brand is required")
        }
        if (model.isBlank()) {
            errors.add("model is required")
        }
        if (brand.length > MAX_NAME_LENGTH || model.length > MAX_NAME_LENGTH) {
            errors.add("brand and model must be at most $MAX_NAME_LENGTH characters")
        }
        if (price <= 0) {
            errors.add("price must be greater than 0")
        }
        if (price > MAX_PRICE) {
            errors.add("price must not be higher than $MAX_PRICE")
        }
        if (mileage < 0) {
            errors.add("mileage cannot be negative")
        }
        if (year !in MIN_YEAR..currentYear) {
            errors.add("year must be between $MIN_YEAR and $currentYear")
        }
        return errors
    }

    companion object {
        private const val LISTING_FEE = 2.95
        private const val MIN_YEAR = 1950
        private const val MAX_PRICE = 25_000.0
        private const val FAST_SPEED_KMH = 45
    }
}
```

**Uitleg:**

- `enum class PlateColor` → een **vaste keuzelijst**: alleen `BLUE` (25 km/u) en `YELLOW` (45 km/u).
- `: Vehicle(...)` → **overerving**: een Scooter **is een** Vehicle.
- `val plateColor = requireNotNull(PlateColor.forSpeed(maxSpeedKmh))` → de kleur wordt **uitgerekend**, niet ingevuld. Geen kleur bij deze snelheid? Dan stopt het maken met een `IllegalArgumentException`.
- `validate()` → verzamelt **alle** fouten in een lijst, zodat de app ze tegelijk kan tonen.
- `valueFactor()` → een scooter van 25 km/u is 10% minder waard.

### 5.3 De database: waarom een scooter **twee nummers** heeft

Een database kent geen overerving. Daarom staat wat **elk voertuig** heeft in de tabel `vehicles`, en wat **alleen een scooter** heeft in de tabel `scooters`:

```kotlin
object Vehicles : IntIdTable("vehicles") {
    val type = enumerationByName("type", ENUM_LENGTH, VehicleType::class)
    val brand = varchar("brand", Vehicle.MAX_NAME_LENGTH)
    val model = varchar("model", Vehicle.MAX_NAME_LENGTH)

    // Not called "year", because YEAR is a reserved word in SQL
    val year = integer("build_year")
    val price = double("price")
    val mileage = integer("mileage")
}

object Scooters : IntIdTable("scooters") {
    val vehicleId = reference("vehicle_id", Vehicles, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val maxSpeedKmh = integer("max_speed_kmh")
}
```

Een nieuwe Vespa wordt dus **twee rijen**:

`vehicles`

| id | type | brand | model | build_year | price | mileage |
|----|------|-------|-------|------------|-------|---------|
| **19** | SCOOTER | Vespa | Primavera | 2021 | 2650.0 | 4200 |

`scooters`

| id | vehicle_id | max_speed_kmh |
|----|------------|---------------|
| **7** | **19** | 45 |

| Nummer | Waar je het ziet | Waarvoor |
|---|---|---|
| `scooters.id` (7) | in `/scooters/7` en in `"id"` van de JSON | elke soort voertuig telt vanaf 1, net als vroeger: auto 1, motor 1 en scooter 1 bestaan allemaal |
| `vehicles.id` (19) | alleen in de database, bijvoorbeeld `listings.vehicle_id` | een advertentie moet naar **één** voertuig kunnen wijzen, van welk soort ook |

**Waarom niet één nummer?** Dan zouden auto's, motoren en scooters de nummers delen en bestond `/scooters/1` niet meer. **Waarom niet één tabel per soort zonder `vehicles`?** Dan staan merk, prijs enzovoort drie keer, en kan `listings` niet met één verwijzing naar "een voertuig" wijzen.

### 5.4 `database/VehicleStorage.kt` – opslaan en teruglezen

```kotlin
/** Builds a scooter from a row that holds the columns of both [Vehicles] and [Scooters]. */
fun ResultRow.toScooter() = Scooter(
    id = this[Scooters.id].value,
    brand = this[Vehicles.brand],
    model = this[Vehicles.model],
    year = this[Vehicles.year],
    price = this[Vehicles.price],
    mileage = this[Vehicles.mileage],
    maxSpeedKmh = this[Scooters.maxSpeedKmh]
)
```

```kotlin
/**
 * Stores a vehicle in both of its tables: the shared part in [Vehicles], the rest in the table
 * of its own type. Returns the id in [Vehicles].
 */
fun insertVehicle(vehicle: Vehicle): EntityID<Int> {
    val vehicleId = Vehicles.insertAndGetId {
        it[type] = typeOf(vehicle)
        it[brand] = vehicle.brand
        it[model] = vehicle.model
        it[year] = vehicle.year
        it[price] = vehicle.price
        it[mileage] = vehicle.mileage
    }
    when (vehicle) {
        is Car -> Cars.insert {
            it[Cars.vehicleId] = vehicleId
            it[doors] = vehicle.doors
        }
        is Motorcycle -> Motorcycles.insert {
            it[Motorcycles.vehicleId] = vehicleId
            it[engineCc] = vehicle.engineCc
            it[powerKw] = vehicle.powerKw
            it[style] = vehicle.style
            it[licenseCategory] = vehicle.licenseCategory
        }
        is Scooter -> Scooters.insert {
            it[Scooters.vehicleId] = vehicleId
            it[maxSpeedKmh] = vehicle.maxSpeedKmh
        }
    }
    return vehicleId
}
```

- `insertVehicle` zet **eerst** de rij in `vehicles`, want de rij in `scooters` heeft dat nummer nodig. Alles gebeurt in **één transactie**: allebei opgeslagen of geen van beide.
- `toScooter` doet het omgekeerde: uit één rij met de kolommen van beide tabellen (een *join*) wordt weer een `Scooter` gebouwd.
- `plateColor` staat **niet** in de database: de klasse rekent hem uit, dus hij kan nooit afwijken.

### 5.5 `dto/ScooterResponse.kt` – de verpakking naar de app

```kotlin
/**
 * Scooter data as it is sent to the Android app in JSON.
 */
@Serializable
@SerialName("SCOOTER")
data class ScooterResponse(
    val id: Int,
    val brand: String,
    val model: String,
    val year: Int,
    val price: Double,
    val mileage: Int,
    val maxSpeedKmh: Int,
    val plateColor: PlateColor,
    val listingFee: Double,
    val estimatedValue: Double
) : VehicleResponse

/** Converts a Scooter into a ScooterResponse. */
fun Scooter.toResponse(): ScooterResponse = ScooterResponse(
    id = id,
    brand = brand,
    model = model,
    year = year,
    price = price,
    mileage = mileage,
    maxSpeedKmh = maxSpeedKmh,
    plateColor = plateColor,
    listingFee = calculateListingFee(),
    estimatedValue = estimatedValue()
)
```

- `@Serializable` → kan automatisch naar JSON. `@SerialName("SCOOTER")` → binnen een advertentie staat er `"type": "SCOOTER"` bij.
- Een **DTO** bepaalt precies wat de app te zien krijgt. Daarom kun je het model veranderen zonder dat de app stukgaat.
- `fun Scooter.toResponse()` → een **extension function**.

### 5.6 `dto/CreateScooterRequest.kt` – het plaatsformulier

```kotlin
/**
 * Data the Android app sends to create or update a scooter listing.
 * It has no id: the server decides the id.
 * The plate colour is not sent: the scooter derives it from [maxSpeedKmh].
 */
@Serializable
@SerialName("SCOOTER")
data class CreateScooterRequest(
    val brand: String,
    val model: String,
    val year: Int,
    val price: Double,
    val mileage: Int,
    val maxSpeedKmh: Int
) : CreateVehicleRequest

/**
 * Builds a scooter with the given [id] from this request.
 *
 * @throws IllegalArgumentException if [CreateScooterRequest.maxSpeedKmh] is not 25 or 45.
 */
fun CreateScooterRequest.toScooter(id: Int): Scooter = Scooter(
    id = id,
    brand = brand.trim(),
    model = model.trim(),
    year = year,
    price = price,
    mileage = mileage,
    maxSpeedKmh = maxSpeedKmh
)
```

Er ontbreken bewust drie dingen: het `id` (geeft de database), de `plateColor` (rekent de scooter uit) en de `listingFee` (bepaalt de server).

### 5.7 `repository/ScooterRepository.kt`

```kotlin
/**
 * Stores scooters in the database: the shared part in [Vehicles], the rest in [Scooters].
 */
class ScooterRepository(private val database: Database) {

    /** Returns all scooters, ordered by id. */
    suspend fun getAll(): List<Scooter> = database.query {
        (Scooters innerJoin Vehicles).selectAll().orderBy(Scooters.id).map { it.toScooter() }
    }

    /**
     * Returns the scooters that pass every filter. A filter that is null is skipped.
     *
     * @param search text that must appear in the brand or model, e.g. "vespa".
     * @param plateColor only scooters with this licence plate colour.
     * @param maxPrice highest price the buyer wants to pay.
     * @param maxMileage highest mileage the buyer accepts.
     */
    suspend fun find(
        search: String? = null,
        plateColor: PlateColor? = null,
        maxPrice: Double? = null,
        maxMileage: Int? = null
    ): List<Scooter> = getAll().filter {
        (search.isNullOrBlank() || "${it.brand} ${it.model}".contains(search.trim(), ignoreCase = true)) &&
            (plateColor == null || it.plateColor == plateColor) &&
            (maxPrice == null || it.price <= maxPrice) &&
            (maxMileage == null || it.mileage <= maxMileage)
    }

    /** Returns the scooter with this [id], or null when it does not exist. */
    suspend fun getById(id: Int): Scooter? = database.query { findById(id) }

    /** Stores a new scooter and returns it with the id the database gave it. The id of [scooter] is ignored. */
    suspend fun add(scooter: Scooter): Scooter = database.query {
        val vehicleId = insertVehicle(scooter)
        (Scooters innerJoin Vehicles).selectAll().where { Vehicles.id eq vehicleId }.single().toScooter()
    }

    /**
     * Replaces the stored scooter that has the same id as [scooter].
     *
     * @return false when no scooter with that id exists.
     * @throws nl.vlugverkoop.model.ListedVehicleException when the scooter belongs to a listing.
     */
    suspend fun update(scooter: Scooter): Boolean = database.query {
        val vehicleId = findVehicleId(scooter.id) ?: return@query false
        requireNotListed(vehicleId)
        updateVehicle(vehicleId, scooter)
        true
    }

    /**
     * Removes the scooter with this [id]. Returns false when it did not exist.
     *
     * @throws nl.vlugverkoop.model.ListedVehicleException when the scooter belongs to a listing.
     */
    suspend fun delete(id: Int): Boolean = database.query {
        val vehicleId = findVehicleId(id) ?: return@query false
        requireNotListed(vehicleId)
        deleteVehicle(vehicleId)
        true
    }

    private fun findById(id: Int): Scooter? =
        (Scooters innerJoin Vehicles).selectAll().where { Scooters.id eq id }.singleOrNull()?.toScooter()

    private fun findVehicleId(id: Int) =
        Scooters.selectAll().where { Scooters.id eq id }.singleOrNull()?.get(Scooters.vehicleId)
}
```

- `database.query { ... }` → één transactie, uitgevoerd op `Dispatchers.IO`. Wachten op de database houdt zo geen request-thread vast.
- `suspend` → de functie mag **pauzeren** zonder de thread te blokkeren.
- `innerJoin` → zet de rij uit `scooters` en die uit `vehicles` naast elkaar.
- `requireNotListed` → een voertuig met een advertentie kun je hier niet wijzigen of wissen (409).
- De database deelt de nummers uit. Vroeger deed de code dat zelf (hoogste + 1), wat bij twee aanvragen tegelijk mis kon gaan.

### 5.8 `routes/ScooterRoutes.kt` – het loket

```kotlin
private const val INVALID_BODY = "request body must be valid scooter JSON"
private const val SCOOTER_NOT_FOUND = "Scooter not found"

/**
 * All endpoints for scooters.
 *
 * Error handling:
 * - 401 Unauthorized: a POST, PUT or DELETE without logging in.
 * - 404 Not Found: the scooter does not exist (body is a [ValidationErrorResponse]).
 * - 400 Bad Request: the data in the request is not correct (body is a [ValidationErrorResponse]).
 * - 409 Conflict: a PUT or DELETE on a vehicle that belongs to a listing.
 */
fun Route.scooterRoutes(repository: ScooterRepository) {
    route("/scooters") {

        // GET /scooters → all scooters, optionally filtered
        // Example: /scooters?search=vespa&plateColor=YELLOW&maxPrice=3000&maxMileage=5000
        get {
            val query = call.request.queryParameters
            val errors = mutableListOf<String>()
            val plateColor = query.enumOrError<PlateColor>("plateColor", errors)
            val maxPrice = query.doubleOrError("maxPrice", errors)
            val maxMileage = query.intOrError("maxMileage", errors)

            if (errors.isNotEmpty()) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                return@get
            }

            val scooters = repository.find(
                search = query["search"],
                plateColor = plateColor,
                maxPrice = maxPrice,
                maxMileage = maxMileage
            )
            call.respond(scooters.map { it.toResponse() })
        }

        // GET /scooters/plate-colors → the plate colours, for the dropdown in the app
        get("/plate-colors") {
            call.respond(PlateColor.entries.toList())
        }

        // GET /scooters/{id} → one scooter
        get("/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
                return@get
            }

            val scooter = repository.getById(id)
            if (scooter == null) {
                call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(SCOOTER_NOT_FOUND)))
                return@get
            }
            call.respond(scooter.toResponse())
        }

        // Changing data requires logging in; reading does not
        authenticate(AUTH_JWT) {
            // POST /scooters → adds a scooter that has no listing
            post {
                val request = call.receiveOrNull<CreateScooterRequest>()
                if (request == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_BODY)))
                    return@post
                }

                val (scooter, errors) = request.validated(NEW_ID)
                if (scooter == null || errors.isNotEmpty()) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                    return@post
                }

                val stored = repository.add(scooter)
                call.respond(HttpStatusCode.Created, stored.toResponse())
            }

            // PUT /scooters/{id} → replaces a scooter without a listing
            put("/{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                if (id == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
                    return@put
                }

                if (repository.getById(id) == null) {
                    call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(SCOOTER_NOT_FOUND)))
                    return@put
                }

                val request = call.receiveOrNull<CreateScooterRequest>()
                if (request == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_BODY)))
                    return@put
                }

                val (scooter, errors) = request.validated(id)
                if (scooter == null || errors.isNotEmpty()) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(errors))
                    return@put
                }

                if (repository.update(scooter)) {
                    call.respond(scooter.toResponse())
                } else {
                    call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(SCOOTER_NOT_FOUND)))
                }
            }

            // DELETE /scooters/{id} → removes a scooter without a listing
            delete("/{id}") {
                val id = call.parameters["id"]?.toIntOrNull()
                if (id == null) {
                    call.respond(HttpStatusCode.BadRequest, ValidationErrorResponse(listOf(INVALID_ID)))
                    return@delete
                }

                if (repository.delete(id)) {
                    call.respond(HttpStatusCode.NoContent)
                } else {
                    call.respond(HttpStatusCode.NotFound, ValidationErrorResponse(listOf(SCOOTER_NOT_FOUND)))
                }
            }
        }
    }
}

/**
 * Builds a scooter from this request and collects every problem with it.
 *
 * The scooter is null when the speed class makes a scooter impossible to build at all;
 * in that case the message from the constructor is the only error.
 */
private fun CreateScooterRequest.validated(id: Int): Pair<Scooter?, List<String>> {
    val scooter = try {
        toScooter(id)
    } catch (e: IllegalArgumentException) {
        return null to listOf(e.message ?: "invalid scooter data")
    }
    return scooter to scooter.validate()
}
```

- `route("/scooters")` → alles hierbinnen begint met `/scooters`.
- `authenticate(AUTH_JWT) { ... }` → de routes hierbinnen werken alleen met een geldig token. GET staat erbuiten.
- `call.receiveOrNull<...>()` → leest de JSON; is die kapot, dan `null` en wij antwoorden 400.
- `validated(...)` → maakt de scooter en vangt de fout van de constructor op, zodat een verkeerde snelheid 400 wordt en geen 500.

### 5.9 `Routing.kt` – de lijst met loketten

Het scooterdeel:

```kotlin
val scooterRepository = ScooterRepository(database)

routing {
    scooterRoutes(scooterRepository)
    ...
}
```

Er is **één** repository, die ook de prijsindicatie gebruikt. `ScooterRepository(database)` krijgt de database van buitenaf mee (**Dependency Injection**).

### 5.10 `ScooterRoutesTest.kt` – de integratietests

```kotlin
/**
 * Integration tests: the real routes, repository, model and DTOs together.
 *
 * The two tests are grouped by what they prove rather than by endpoint, so that
 * all four CRUD requests are covered: reading and filtering plus creating in the
 * first test, replacing and deleting in the second.
 */
class ScooterRoutesTest {

    private companion object {
        /** How many scooters the repository starts with. */
        const val SEEDED = 6

        /** The spaces around the brand check that the server removes them. */
        const val VALID_BODY = """
            {"brand":" Peugeot ","model":"Kisbee","year":2022,"price":1750.0,"mileage":2500,"maxSpeedKmh":25}
        """

        const val INVALID_SPEED_BODY = """
            {"brand":"Peugeot","model":"Kisbee","year":2022,"price":1750.0,"mileage":2500,"maxSpeedKmh":80}
        """
    }

    @Test
    fun `GET returns and filters scooters, and POST only stores valid ones`() = testApplication {
        configureTestApp()
        val client = authorizedClient()

        // GET: all scooters, with their details and the derived plate colour
        val all = client.get("/scooters")
        assertEquals(HttpStatusCode.OK, all.status)
        assertEquals(ContentType.Application.Json, all.contentType()?.withoutParameters())

        val scooters = Json.decodeFromString<List<ScooterResponse>>(all.bodyAsText())
        assertEquals(SEEDED, scooters.size)
        val vespa = scooters.first { it.id == 1 }
        assertEquals("Vespa", vespa.brand)
        assertEquals(2650.0, vespa.price)
        assertEquals(PlateColor.YELLOW, vespa.plateColor)
        assertEquals(2.95, vespa.listingFee)

        // GET by id: that scooter, 404 for an id that does not exist, 400 for an id that is not a number
        val byId = Json.decodeFromString<ScooterResponse>(client.get("/scooters/1").bodyAsText())
        assertEquals("Vespa", byId.brand)
        val unknown = client.get("/scooters/99")
        assertEquals(HttpStatusCode.NotFound, unknown.status)
        assertEquals(
            listOf("Scooter not found"),
            Json.decodeFromString<ValidationErrorResponse>(unknown.bodyAsText()).errors
        )
        assertEquals(HttpStatusCode.BadRequest, client.get("/scooters/abc").status)

        // GET with filters: only blue plates up to 1500 euro
        val filtered = Json.decodeFromString<List<ScooterResponse>>(
            client.get("/scooters?plateColor=BLUE&maxPrice=1500").bodyAsText()
        )
        assertEquals(listOf(2, 3), filtered.map { it.id })

        // GET with filters that are not valid: 400 with every reason
        val badFilter = client.get("/scooters?plateColor=RED&maxPrice=cheap")
        assertEquals(HttpStatusCode.BadRequest, badFilter.status)
        assertEquals(
            listOf("plateColor must be one of [BLUE, YELLOW]", "maxPrice must be a number"),
            Json.decodeFromString<ValidationErrorResponse>(badFilter.bodyAsText()).errors
        )

        // POST without a JSON body: 400, not a server error
        assertEquals(HttpStatusCode.BadRequest, client.post("/scooters").status)

        // POST with valid data: 201 and the plate colour derived from the speed class
        val created = client.post("/scooters") {
            contentType(ContentType.Application.Json)
            setBody(VALID_BODY)
        }
        assertEquals(HttpStatusCode.Created, created.status)
        val newScooter = Json.decodeFromString<ScooterResponse>(created.bodyAsText())
        assertEquals(SEEDED + 1, newScooter.id)
        assertEquals("Peugeot", newScooter.brand)
        assertEquals(2.95, newScooter.listingFee)
        assertEquals(PlateColor.BLUE, newScooter.plateColor)

        // POST with an impossible speed class: 400 with the reason, and nothing is stored
        val rejected = client.post("/scooters") {
            contentType(ContentType.Application.Json)
            setBody(INVALID_SPEED_BODY)
        }
        assertEquals(HttpStatusCode.BadRequest, rejected.status)
        assertEquals(
            listOf("maxSpeedKmh must be one of [25, 45], was 80"),
            Json.decodeFromString<ValidationErrorResponse>(rejected.bodyAsText()).errors
        )
        val afterPost = Json.decodeFromString<List<ScooterResponse>>(client.get("/scooters").bodyAsText())
        assertEquals(SEEDED + 1, afterPost.size, "an invalid scooter must not be saved")
    }

    @Test
    fun `PUT replaces and DELETE removes a scooter, both giving 404 for an unknown id`() = testApplication {
        configureTestApp()
        val client = authorizedClient()

        // PUT on an existing scooter: 200, replaced in place, no extra listing
        val replaced = client.put("/scooters/1") {
            contentType(ContentType.Application.Json)
            setBody(VALID_BODY)
        }
        assertEquals(HttpStatusCode.OK, replaced.status)
        val updated = Json.decodeFromString<ScooterResponse>(replaced.bodyAsText())
        assertEquals(1, updated.id)
        assertEquals("Peugeot", updated.brand)
        assertEquals(2.95, updated.listingFee)
        assertEquals(PlateColor.BLUE, updated.plateColor)

        val afterPut = Json.decodeFromString<List<ScooterResponse>>(client.get("/scooters").bodyAsText())
        assertEquals(SEEDED, afterPut.size, "an update must not add a scooter")
        assertEquals("Peugeot", afterPut.first { it.id == 1 }.brand)

        // PUT with an impossible speed class: 400 with the reason, and the scooter stays unchanged
        val rejected = client.put("/scooters/1") {
            contentType(ContentType.Application.Json)
            setBody(INVALID_SPEED_BODY)
        }
        assertEquals(HttpStatusCode.BadRequest, rejected.status)
        assertEquals(
            listOf("maxSpeedKmh must be one of [25, 45], was 80"),
            Json.decodeFromString<ValidationErrorResponse>(rejected.bodyAsText()).errors
        )
        val unchanged = Json.decodeFromString<ScooterResponse>(client.get("/scooters/1").bodyAsText())
        assertEquals(25, unchanged.maxSpeedKmh, "an invalid update must not be saved")

        // PUT on an id that does not exist: 404
        val unknownPut = client.put("/scooters/99") {
            contentType(ContentType.Application.Json)
            setBody(VALID_BODY)
        }
        assertEquals(HttpStatusCode.NotFound, unknownPut.status)

        // DELETE on an existing scooter: 204 and really gone
        assertEquals(HttpStatusCode.NoContent, client.delete("/scooters/1").status)
        val afterDelete = Json.decodeFromString<List<ScooterResponse>>(client.get("/scooters").bodyAsText())
        assertTrue(afterDelete.none { it.id == 1 }, "the scooter should be gone")
        assertEquals(SEEDED - 1, afterDelete.size)

        // DELETE on an id that does not exist: 404
        assertEquals(HttpStatusCode.NotFound, client.delete("/scooters/99").status)

        // DELETE on an id that is not a number: 400
        assertEquals(HttpStatusCode.BadRequest, client.delete("/scooters/abc").status)
    }

    @Test
    fun `every filter works on its own and combined, and invalid filters give 400`() = testApplication {
        configureTestApp()

        suspend fun ids(query: String) =
            Json.decodeFromString<List<ScooterResponse>>(client.get("/scooters?$query").bodyAsText()).map { it.id }

        // Search: on brand, model or both, not case sensitive; empty search is ignored
        assertEquals(listOf(2), ids("search=ZIP"))
        assertEquals(listOf(2), ids("search=piaggio%20zip"))
        assertEquals(SEEDED, ids("search=%20").size)
        assertEquals(emptyList(), ids("search=honda"))

        // Choice filter, not case sensitive
        assertEquals(listOf(1, 4, 6), ids("plateColor=yellow"))

        // Limits include the value itself
        assertEquals(listOf(2, 3), ids("maxPrice=1395"))
        assertEquals(listOf(4, 5), ids("maxMileage=2500"))

        // Combined: a scooter must pass every filter
        assertEquals(listOf(4), ids("plateColor=YELLOW&maxPrice=2000&maxMileage=5000"))

        // The plate colours for the dropdown
        assertEquals("""["BLUE","YELLOW"]""", client.get("/scooters/plate-colors").bodyAsText())

        // Invalid values: 400 with every reason
        val rejected = client.get("/scooters?plateColor=RED&maxMileage=far")
        assertEquals(HttpStatusCode.BadRequest, rejected.status)
        assertEquals(
            listOf("plateColor must be one of [BLUE, YELLOW]", "maxMileage must be a whole number"),
            Json.decodeFromString<ValidationErrorResponse>(rejected.bodyAsText()).errors
        )
    }
}
```

| # | Test | Wat wordt gecontroleerd |
|---|---|---|
| 1 | `GET returns and filters scooters, and POST only stores valid ones` | lijst, filters, 404 en 400; een goede scooter krijgt 201 en id 7; 80 km/u wordt niet opgeslagen |
| 2 | `PUT replaces and DELETE removes a scooter, ...` | wijzigen en wissen, ook 404 en 400 |
| 3 | `every filter works on its own and combined, ...` | elk filter, grenswaarden en ongeldige waarden |

- `configureTestApp()` → een **testserver in het geheugen** met een eigen, lege database. De echte server hoeft niet aan te staan.
- `val client = authorizedClient()` → een nep-app die **ingelogd** is als de voorbeeldverkoper Sanne.

De unittests staan in `ScooterTest.kt`: die testen alleen de klasse `Scooter`, zonder server en zonder database.

```sh
sh ./gradlew test --tests "nl.vlugverkoop.Scooter*"
```

### 5.11 `requests.http` – met de hand testen

1. Zet `JWT_SECRET` (zie README) en start de server: `sh ./gradlew run --args="-P:database.reset=true"`.
2. Open `requests.http` en voer eerst de twee **login**-verzoeken uit. Het token wordt bewaard.
3. Klik op de groene ▶ naast een scooterverzoek. Scooter 1 en 2 kun je wijzigen; 3 tot en met 6 horen bij een advertentie.

---

## 6. Statuscodes

| Code | Naam | Betekenis | Wanneer bij scooters |
|---|---|---|---|
| **200** | OK | Gelukt, hier zijn de gegevens | `GET /scooters` |
| **201** | Created | Iets nieuws aangemaakt | `POST /scooters` |
| **204** | No Content | Gelukt, niets terug te sturen | `DELETE /scooters/1` |
| **400** | Bad Request | Foute invoer | POST met 80 km/u, of `/scooters/abc` |
| **401** | Unauthorized | We weten niet wie je bent | POST zonder token |
| **403** | Forbidden | We weten wie je bent, maar dit mag niet | de advertentie van een ander wijzigen |
| **404** | Not Found | Bestaat niet | `DELETE /scooters/99` |
| **409** | Conflict | Botst met de huidige toestand | scooter met advertentie wijzigen |
| **500** | Internal Server Error | Fout in de server | een fout die niemand opvangt |

Ezelsbruggetje: **2xx = gelukt**, **4xx = fout van de gebruiker**, **5xx = fout van de server**.

---

## 7. Ontwerpkeuzes: waarom we het zo hebben gedaan

| Keuze | Waarom |
|---|---|
| **De kentekenkleur wordt uitgerekend** | Snelheid en kleur horen altijd bij elkaar. Een foute combinatie is onmogelijk. |
| **Snelheid niet 25 of 45 geeft een fout** | Er kan nooit een foute scooter bestaan. |
| **Twee tabellen (`vehicles` + `scooters`)** | Lijkt op de overerving in Kotlin, geen lege kolommen, en een advertentie kan naar elk voertuig wijzen. |
| **Eigen nummer per soort** | `/scooters/1` blijft bestaan zoals vroeger. |
| **H2 in een bestand** | Gegevens blijven na een herstart. Tests gebruiken H2 in het geheugen. |
| **Aparte Response en Request (DTO's)** | De app krijgt alleen wat hij nodig heeft. |
| **Wijzigen vraagt om inloggen** | Niemand mag anoniem gegevens veranderen. |
| **Repository wordt meegegeven aan de routes** | Makkelijk te testen en te vervangen. |

**Bekende beperking:** een scooter zonder advertentie heeft geen eigenaar. Elke ingelogde gebruiker mag hem wijzigen.

---

## 8. Hoe we het hebben gebouwd (stap voor stap)

1. **Documentatie gelezen.** In het **plan van aanpak** staan de eisen (snelheid 25/45, kenteken geel/blauw, enum `PlateColor`, overerving, tests). Het **brandbook** geeft de schrijfwijze "VlugVerkoop".
2. **`Scooter.kt` verbeterd**, als enige bestand: `PlateColor` toegevoegd, de kleur afgeleid van de snelheid, foute snelheden geweigerd en de naam goed gespeld. Daarna gecompileerd om te zien dat alles werkt.
3. **Code van het team binnengehaald.** `git pull` gaf een fout vanwege lokale wijzigingen. Opgelost (zie hoofdstuk 9).
4. **Jawads opbouw voor auto's gevolgd.** Hij had `GET /cars` gemaakt met `CarResponse`, `CarRepository` en `CarRoutes`. Wij maakten hetzelfde voor scooters: `ScooterResponse`, `ScooterRepository`, `ScooterRoutes` en 1 regel in `Routing.kt`.
5. **Met de hand getest.** De server gestart en `/scooters` en `/cars` opgevraagd. Beide gaven 200 OK met de juiste JSON.
6. **3 endpoint-tests geschreven** voor `GET /scooters`. Alle 3 groen.
7. **Browserfout opgelost:** "HTTP header is larger than 8192 bytes" → `127.0.0.1` gebruiken in plaats van `localhost`.
8. **Uitleg geschreven:** `SCOOTER-UITLEG.md`.
9. **Gecommit en gepusht.** Eerst Younes' motorwerk binnengehaald, alle tests gedraaid, daarna 2 commits gepusht.
10. **Jawad voegde POST en DELETE toe voor auto's.** Wij deden hetzelfde voor scooters: `CreateScooterRequest`, `add` en `delete` in het magazijn, POST en DELETE in de routes en voorbeelden in `requests.http`. Plus de scooterregel: een foute snelheid geeft 400.
11. **3 extra tests** (plaatsen, weigeren, verwijderen). Nu 6 in totaal, alle 6 groen.
12. **Gecommit en gepusht.**
13. **Later:** PUT, filters en validatie toegevoegd; de tests gegroepeerd tot 3 integratietests en 5 unittests.
14. **Database (fase 1):** de lijst in het geheugen vervangen door de tabellen `vehicles` en `scooters`.
15. **Inloggen (fase 2):** POST, PUT en DELETE vragen om een token.

**Commits op GitHub:**

| Commit | Wat |
|---|---|
| `Add GET /scooters endpoint with plate colour and tests` | Scooter met kentekenkleur, GET /scooters, 3 tests, uitleg |
| `Use official Kotlin code style for the project` | IntelliJ maakt de code bij iedereen hetzelfde op |
| `Add POST /scooters and DELETE /scooters/{id} endpoints` | Plaatsen en verwijderen, 3 extra tests, requests.http |

---

## 9. Git: wat we hebben gedaan

**Git** houdt alle versies van de code bij. **GitHub** is de online plek waar het team de code deelt.

| Commando | Betekenis |
|---|---|
| `git status` | Laat zien wat je hebt veranderd |
| `git fetch` | Kijk wat er nieuw is op GitHub (verandert nog niets aan jouw bestanden) |
| `git pull` | Haal de nieuwe code van GitHub binnen |
| `git pull --autostash` | Hetzelfde, maar zet je eigen wijzigingen even opzij en daarna terug |
| `git merge --ff-only origin/master` | Neem de nieuwe code van GitHub over, alleen als dat zonder botsingen kan |
| `git add <bestand>` | Zet een bestand klaar voor de volgende commit |
| `git commit` | Sla de klaargezette wijzigingen op, met een beschrijving |
| `git push` | Stuur je commits naar GitHub |

**Het probleem dat we hadden:**
- `git pull` gaf: *"cannot pull with rebase: You have unstaged changes."*
- **Oorzaak:** er waren nog wijzigingen die niet gecommit waren, en op deze computer weigert `git pull` dan.
- **Oplossing:** eerst kijken wat er nieuw was (`git fetch`). De nieuwe code bevatte precies dezelfde wijziging als wij lokaal hadden, dus onze kopie kon weg. Daarna de nieuwe code overgenomen (`git merge --ff-only`).
- **Volgende keer:** `git pull --autostash`.

**Bestanden die we expres NIET naar GitHub sturen:**

| Bestand | Waarom niet |
|---|---|
| `data/` | De database van jouw computer |
| `.env` | Jouw geheim `JWT_SECRET` |
| `.idea/claudeCodeEditorTabs.xml` | Jouw persoonlijke instellingen |
| `.idea/claudeCodeTabState.xml` | Jouw persoonlijke instellingen |

---

## 10. Nog te doen

| Punt | Uitleg |
|---|---|
| **Reserveringen** | Fase 3: een koper kan een advertentie reserveren. |
| **Android-app** | Fase 4 en later. |
| **Advertentiekosten** | Betalingen vallen buiten de scope. Met het team bespreken of `calculateListingFee` eruit moet. |
| **Eigenaar van losse voertuigen** | Nu mag elke ingelogde gebruiker een voertuig zonder advertentie wijzigen. |

---

## 11. Spiekbriefje Kotlin

| Begrip | Voorbeeld | Betekenis |
|---|---|---|
| `package` | `package nl.vlugverkoop.model` | In welk pakket (map) de code hoort |
| `import` | `import nl.vlugverkoop.model.Scooter` | Code uit een ander bestand gebruiken |
| `class` | `class Scooter(...)` | Een bouwtekening of formulier |
| constructor | `Scooter(1, "Vespa", ...)` | Wat je invult om een object te maken |
| `abstract class` | `abstract class Vehicle` | Een algemene klasse waarvan je zelf geen object kunt maken |
| overerving | `class Scooter(...) : Vehicle(...)` | "Scooter **is een** Vehicle" en krijgt alles van Vehicle |
| `override` | `override fun calculateListingFee()` | Een verplichte functie van de ouder invullen |
| `val` | `val maxSpeedKmh: Int` | Vaste waarde, verandert niet |
| `var` | (niet gebruikt) | Waarde die wél kan veranderen |
| `Int` | `45` | Heel getal |
| `Double` | `2650.0` | Kommagetal |
| `String` | `"Vespa"` | Tekst |
| `Boolean` | `true` / `false` | Waar of niet waar |
| `List` / `mutableListOf` | `mutableListOf(a, b)` | Lijst die je niet / wel kunt veranderen |
| `enum class` | `enum class PlateColor { BLUE, YELLOW }` | Vaste keuzelijst |
| `data class` | `data class ScooterResponse(...)` | Klasse alleen voor gegevens |
| `@Serializable` | boven een data class | Kan automatisch naar en van JSON |
| `fun` | `fun getAll(): List<Scooter>` | Een functie |
| `: Type` na een functie | `fun add(...): Scooter` | Wat de functie teruggeeft |
| `= ...` functie | `fun x(): Double = 2.95` | Functie van één regel |
| extension function | `fun Scooter.toResponse()` | Een functie "vastplakken" aan een bestaande klasse |
| named arguments | `brand = request.brand` | Bij het aanroepen zeggen welke waarde bij welke naam hoort |
| lambda `{ }` | `find { it.id == 1 }` | Een stukje code dat je meegeeft aan een functie |
| `it` | `{ it.id == id }` | Het element dat nu wordt bekeken |
| `null` | | "Niets", geen waarde |
| `?.` | `x?.toIntOrNull()` | Safe call: doe dit alleen als `x` niet `null` is |
| `?:` | `x ?: 0` | Elvis: is `x` `null`, gebruik dan `0` |
| `requireNotNull(x) { "..." }` | | Is `x` `null`, gooi dan een fout met deze melding |
| `$naam` / `${...}` | `"was $maxSpeedKmh"` | Een waarde in een tekst zetten |
| `"""..."""` | `"""{"a":1}"""` | Raw string: tekst waarin `"` gewoon mag |
| `suspend` | `suspend fun getAll()` | Functie die mag pauzeren zonder de thread te blokkeren |
| transactie | `database.query { }` | Alles erin lukt samen, of helemaal niet |
| `sealed interface` | `sealed interface VehicleResponse` | De compiler kent alle soorten die erbij horen |
| `try { } catch (e: ...) { }` | | Probeer iets. Gaat het fout, doe dan dit. |
| `return@post` | | Stop het `post { }`-blok |
| `if ... else` | `if (a) X else Y` | Keuze. In Kotlin geeft `if` ook een waarde terug. |
| `.map { }` | `list.map { it.toResponse() }` | Maak van elk element iets nieuws |
| `.find { }` | | Eerste element dat klopt, anders `null` |
| `.first { }` | | Eerste element dat klopt, anders een fout |
| `.forEach { }` | | Doe iets met elk element |
| `.none { }` | | `true` als **geen enkel** element klopt |
| `.removeIf { }` | | Verwijder de elementen die kloppen. `true` als er iets is verwijderd. |
| `.maxOfOrNull { }` | | Hoogste waarde, of `null` bij een lege lijst |
| `/** ... */` | | KDoc: uitleg boven code |
| `// ...` | | Opmerking op één regel |

**Ktor-begrippen:**

| Begrip | Betekenis |
|---|---|
| **Ktor** | Kotlin-bibliotheek om een server te bouwen |
| `routing { }` | Hierbinnen staan alle adressen |
| `route("/scooters") { }` | Groep adressen die met `/scooters` beginnen |
| `get { }` / `post { }` / `delete("/{id}") { }` | Wat er gebeurt bij dat soort verzoek |
| `call` | Het huidige verzoek en antwoord |
| `authenticate(AUTH_JWT) { }` | Alleen met een geldig token |
| `call.receive<T>()` | Lees de JSON van de app in als object van type T |
| `call.respond(x)` | Stuur een antwoord (automatisch als JSON) |
| `call.respond(HttpStatusCode.X, y)` | Stuur een antwoord met een bepaalde statuscode |
| `call.parameters["id"]` | Lees `{id}` uit het adres |
| `testApplication { }` | Testserver in het geheugen |
| `client.get(...)` / `client.post(...)` | Nep-app die verzoeken stuurt in een test |

**Architectuurbegrippen:**

| Begrip | Betekenis |
|---|---|
| **Model** | De klasse die beschrijft wat iets is (`Scooter`) |
| **DTO** | Data Transfer Object: de "verpakking" tussen server en app (`ScooterResponse`, `CreateScooterRequest`) |
| **Repository** | De plek waar gegevens worden bewaard en opgehaald |
| **Route / Endpoint** | Een adres op de server (`GET /scooters`) |
| **Overerving** | Een klasse neemt alles over van een andere klasse |
| **Polymorfisme** | Dezelfde functie werkt per klasse anders (`calculateListingFee`) |
| **Dependency Injection** | Een onderdeel krijgt wat het nodig heeft van buitenaf mee |
| **Integratietest** | Test waarin meerdere onderdelen samen worden getest |
| **Unit-test** | Test van één klein stukje code apart |

---

## 12. Overhoorvragen

Probeer eerst zelf te antwoorden. De antwoorden staan eronder.

1. Wat is het verschil tussen `Vehicle` en `Scooter`?
2. Waarom kun je geen `Vehicle` maken?
3. Welke twee velden heeft een scooter extra ten opzichte van een voertuig?
4. Wat gebeurt er als je `Scooter(1, "Vespa", "X", 2020, 1000.0, 500, 80)` maakt?
5. Waarom vult de app de kentekenkleur niet zelf in?
6. Wat is een `enum`, en welke waarden heeft `PlateColor`?
7. Wat doet `requireNotNull`?
8. Wat is het verschil tussen `Scooter` en `ScooterResponse`?
9. Waarom staan `id` en `plateColor` niet in `CreateScooterRequest`?
10. Wie bepaalt het nummer van een nieuwe scooter?
11. Waarom wordt een scooter met 80 km/u nooit opgeslagen?
12. Welke endpoints heeft de scooter, en welke vragen om inloggen?
13. Waarom vangen we de fout van de constructor zelf op?
14. Wat betekent `?.` en wat betekent `?:`?
15. Wat doet `testApplication`, en moet de echte server daarvoor aanstaan?
16. Waarom heeft een scooter twee nummers?
17. Wat is het verschil tussen een integratietest en een unit-test?
18. Wat doe je als `git pull` zegt dat je "unstaged changes" hebt?
19. Wat doe je als de browser "HTTP header is larger than 8192 bytes" geeft?
20. Wat is polymorfisme? Geef een voorbeeld uit dit project.

### Antwoorden

1. `Vehicle` is de **algemene basisklasse** met wat elk voertuig heeft. `Scooter` **erft** daarvan en voegt snelheid en kentekenkleur toe.
2. Omdat `Vehicle` **abstract** is. Het is alleen een basis voor Car, Motorcycle en Scooter.
3. `maxSpeedKmh` (snelheid) en `plateColor` (kentekenkleur).
4. Het gaat **fout**: `requireNotNull` gooit een `IllegalArgumentException` met *"maxSpeedKmh must be one of [25, 45], was 80"*.
5. Omdat de kleur altijd bij de snelheid hoort. Door hem uit te rekenen kan er nooit een foute combinatie ontstaan.
6. Een vaste keuzelijst. `PlateColor` heeft `BLUE(25)` en `YELLOW(45)`.
7. Controleert dat iets niet `null` is. Is het wel `null`, dan geeft het een fout met de meegegeven melding.
8. `Scooter` is het **model** dat de server zelf gebruikt. `ScooterResponse` is de **verpakking** (DTO) die naar de app gaat, met `listingFee` en `estimatedValue` erbij.
9. Het `id` geeft de **server**, en de `plateColor` rekent de **scooter zelf** uit.
10. De **database**. Die geeft elk nummer maar één keer, ook bij twee aanvragen tegelijk.
11. Omdat de scooter eerst wordt **gemaakt** en daarna pas **opgeslagen**. Bij 80 gaat het maken al fout, dus het opslaan gebeurt nooit.
12. `GET /scooters`, `GET /scooters/{id}` en `GET /scooters/plate-colors` zijn open. `POST`, `PUT` en `DELETE` vragen om een token.
13. Anders wordt het een **500** (serverfout), terwijl het een fout van de **gebruiker** is. Dat hoort een **400** te zijn.
14. `?.` = **safe call**: alleen uitvoeren als het niet `null` is. `?:` = **Elvis**: is het `null`, gebruik dan de waarde rechts.
15. Het start een **testserver in het geheugen**. De echte server hoeft **niet** aan te staan.
16. `scooters.id` is het nummer in `/scooters/{id}`, zodat elke soort vanaf 1 telt. `vehicles.id` is het nummer waarmee de rest van de database (zoals een advertentie) naar een voertuig wijst, van welke soort ook.
17. Een **integratietest** test meerdere onderdelen samen (loket, magazijn, model, verpakking). Een **unit-test** test één klein stukje apart, bijvoorbeeld alleen de klasse `Scooter`.
18. `git pull --autostash` gebruiken, of eerst je wijzigingen committen.
19. `http://127.0.0.1:8080` gebruiken in plaats van `localhost`, of een incognitovenster.
20. Dezelfde functie werkt per klasse anders. Voorbeeld: `calculateListingFee()` staat in `Vehicle`, maar Car, Motorcycle en Scooter vullen hem elk zelf in (Auto: 9.95, Motor: 4.95, Scooter: 2.95).
