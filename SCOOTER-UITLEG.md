# Scooter – uitleg van wat we hebben gebouwd

Dit document legt in gewone taal uit wat er voor de **scooter** in de VlugVerkoop-API is gebouwd, hoe het werkt en hoe je het test. Je hoeft geen Kotlin te kennen om dit te volgen.

---

## In het kort

- Een scooter heeft nu een **snelheid** (25 of 45 km/u) en een **kentekenkleur** (blauw of geel), zoals het plan van aanpak vraagt.
- Via het adres **`/scooters`** kan de app scooters **ophalen**, **plaatsen**, **wijzigen** en **verwijderen**, net als bij auto's.
- Scooters worden in een **database** bewaard en blijven na een herstart bestaan.
- Voor plaatsen, wijzigen en verwijderen moet je **ingelogd** zijn.
- Een scooter-advertentie kost **€ 2,95** (`listingFee`). De server bepaalt dit bedrag.
- Er zijn **8 automatische tests** voor de scooter: 5 unittests en 3 integratietests. Ze slagen allemaal.

### Scooter naast auto

Scooters hebben precies dezelfde bestanden en endpoints als auto's (gemaakt door Jawad):

| Wat | Auto | Scooter |
|---|---|---|
| Formulier (model) | `model/Car.kt` | `model/Scooter.kt` |
| Magazijn | `repository/CarRepository.kt` | `repository/ScooterRepository.kt` |
| Verpakking naar de app | `dto/CarResponse.kt` | `dto/ScooterResponse.kt` |
| Plaatsformulier van de app | `dto/CreateCarRequest.kt` | `dto/CreateScooterRequest.kt` |
| Loket | `routes/CarRoutes.kt` | `routes/ScooterRoutes.kt` |
| Alles ophalen | `GET /cars` | `GET /scooters` |
| Nieuwe plaatsen | `POST /cars` | `POST /scooters` |
| Eén wijzigen | `PUT /cars/{id}` | `PUT /scooters/{id}` |
| Eén verwijderen | `DELETE /cars/{id}` | `DELETE /scooters/{id}` |
| Voorbeeldverzoeken | `requests.http` | `requests.http` |

Het enige verschil is de **scooterregel**: plaats je een scooter met een andere snelheid dan 25 of 45 km/u, dan weigert de server hem (code 400).

---

## Hoe werkt het? (een vergelijking)

Zie de server als een winkel:

| Onderdeel | Vergelijking | Wat het doet |
|---|---|---|
| `Scooter.kt` | Het **invulformulier** | Beschrijft wat een scooter is en welke regels gelden |
| `ScooterRepository.kt` | De **magazijnmedewerker** | Bergt scooters op in de database en haalt ze eruit |
| `ScooterResponse.kt` | De **verpakking** | Bepaalt welke gegevens naar de app gaan |
| `CreateScooterRequest.kt` | Het **plaatsformulier** | Wat de app invult als iemand een scooter plaatst |
| `ScooterRoutes.kt` | Het **loket** | Het adres (`/scooters`) waar de app aanklopt |
| `Routing.kt` | De **lijst met loketten** | Zet het scooterloket open in de server |

Zo loopt een verzoek van de app:

```
App vraagt /scooters
   → loket (ScooterRoutes) haalt de scooters uit het magazijn (ScooterRepository)
   → elke scooter gaat in de verpakking (ScooterResponse)
   → de server stuurt alles als JSON terug naar de app
```

We hebben dezelfde opbouw gebruikt als Jawad voor auto's (`/cars`), zodat alles in het project op dezelfde manier werkt.

---

## De bestanden één voor één

### 1. `model/Scooter.kt` – het formulier

Elke scooter heeft wat elk voertuig heeft (id, merk, model, bouwjaar, prijs, kilometerstand). Daarnaast heeft een scooter:

- **`maxSpeedKmh`**: de maximale snelheid, 25 of 45 km/u.
- **`plateColor`**: de kentekenkleur. **Die vul je niet zelf in.** De scooter rekent hem uit op basis van de snelheid.

| Snelheid | Soort | Kenteken |
|---|---|---|
| 25 km/u | Snorfiets | Blauw (`BLUE`) |
| 45 km/u | Bromfiets | Geel (`YELLOW`) |

**Waarom rekent de scooter de kleur zelf uit?** Dan kan niemand per ongeluk "45 km/u met een blauw kenteken" invullen, want dat bestaat niet.

**Wat als je een andere snelheid invult, bijvoorbeeld 80?** Dan weigert het programma de scooter met de melding:
`maxSpeedKmh must be one of [25, 45], was 80`

De keuzelijst met kentekenkleuren staat in een eigen bestand, `model/PlateColor.kt`:

```kotlin
enum class PlateColor(val maxSpeedKmh: Int) {
    BLUE(25),
    YELLOW(45)
}
```

Een `enum` is een **vaste keuzelijst**, net als een uitklapmenu met maar twee opties.

### 2. `repository/ScooterRepository.kt` – opslaan en ophalen

De scooters staan in een H2-database. De repository kan alle scooters geven (`getAll`, `find`), er één zoeken (`getById`), toevoegen (`add`), wijzigen (`update`) en verwijderen (`delete`). Bij een reset staan er 6 voorbeeldscooters in; nummer 3 tot en met 6 horen bij een advertentie en kun je via `/scooters` niet wijzigen.

### Waarom een scooter twee nummers heeft

De database bewaart wat elk voertuig heeft (merk, model, prijs, …) in de tabel `vehicles`, en wat alleen een scooter heeft (de topsnelheid) in de tabel `scooters`.

| Nummer | Waarvoor |
|---|---|
| `scooters.id` | Het nummer in `/scooters/{id}`. Elke soort voertuig telt vanaf 1. |
| `vehicles.id` | Het nummer waarmee de rest van de database naar het voertuig wijst, bijvoorbeeld een advertentie. |

Voorbeeld: een nieuwe scooter kan `scooters.id` 7 krijgen en `vehicles.id` 19, omdat er al 18 voertuigen zijn.

### 3. `dto/ScooterResponse.kt` – de verpakking

Dit bepaalt welke gegevens de app krijgt:

| Veld | Betekenis |
|---|---|
| `id` | Nummer van de scooter (`scooters.id`) |
| `brand` | Merk |
| `model` | Model |
| `year` | Bouwjaar |
| `price` | Prijs in euro |
| `mileage` | Kilometerstand |
| `maxSpeedKmh` | Maximale snelheid (25 of 45) |
| `plateColor` | Kentekenkleur (`BLUE` of `YELLOW`) |
| `listingFee` | Advertentiekosten (nu € 2,95) |
| `estimatedValue` | Geschatte waarde |

### 4. `dto/CreateScooterRequest.kt` – het plaatsformulier

Dit vult de app in als iemand een scooter te koop zet: merk, model, bouwjaar, prijs, kilometerstand en snelheid.

De **kentekenkleur staat er niet in**. Die rekent de scooter zelf uit op basis van de snelheid.

### 5. `routes/ScooterRoutes.kt` – het loket

| Adres | Wat het doet | Als het goed gaat | Als het fout gaat | Inloggen |
|---|---|---|---|---|
| `GET /scooters` | Alle scooters (met filters) | **200** | **400** bij een fout filter | nee |
| `GET /scooters/{id}` | Eén scooter | **200** | **404**, **400** | nee |
| `POST /scooters` | Een scooter toevoegen | **201** | **400**, **401** | ja |
| `PUT /scooters/{id}` | Een scooter wijzigen | **200** | **400**, **401**, **404**, **409** | ja |
| `DELETE /scooters/{id}` | Een scooter verwijderen | **204** | **400**, **401**, **404**, **409** | ja |

Die getallen (200, 201, 204, 400, 401, 404, 409) heten **statuscodes**. Zo ziet de app meteen of iets gelukt is.

### 6. `Routing.kt` – de lijst met loketten

Hier staat `scooterRoutes(scooterRepository)`, zodat het scooterloket echt openstaat.

---

## Wat krijgt de app terug?

Zo ziet het antwoord van `/scooters` eruit (eerste scooter, in 2026; `estimatedValue` daalt elk jaar):

```json
{
  "id": 1,
  "brand": "Vespa",
  "model": "Primavera",
  "year": 2021,
  "price": 2650.0,
  "mileage": 4200,
  "maxSpeedKmh": 45,
  "plateColor": "YELLOW",
  "listingFee": 2.95,
  "estimatedValue": 1590.0
}
```

---

## De tests

**`src/test/kotlin/ScooterTest.kt`** – unittests (5). Ze testen alleen de klasse `Scooter`, zonder server:

| # | Test | Wat wordt gecontroleerd |
|---|---|---|
| 1 | `25 kmh gives a blue plate and 45 kmh gives a yellow plate` | De kentekenkleur hoort bij de snelheid. |
| 2 | `a speed class other than 25 or 45 cannot be built at all` | 80 km/u geeft `maxSpeedKmh must be one of [25, 45], was 80`. |
| 3 | `a negative price and a negative mileage are both reported` | Beide fouten komen tegelijk terug. |
| 4 | `brand, model, mileage, year and price rules hold at their limits` | Lege merk- en modelnaam, negatieve km-stand en de grenzen van bouwjaar en maximumprijs. |
| 5 | `estimated value is lower for 25 kmh scooters` | Een scooter van 25 km/u is volgens de schatting minder waard. |

**`src/test/kotlin/ScooterRoutesTest.kt`** – integratietests (3), via de echte API. Samen dekken ze alle vier de CRUD-soorten:

| # | Test | CRUD | Wat wordt gecontroleerd |
|---|---|---|---|
| 1 | `GET returns and filters scooters, and POST only stores valid ones` | Read + Create | `/scooters` geeft 200, JSON en 6 scooters; id 99 geeft 404 en `abc` geeft 400; een goede scooter krijgt 201 en id 7; 80 km/u wordt geweigerd en niet opgeslagen. |
| 2 | `PUT replaces and DELETE removes a scooter, both giving 404 for an unknown id` | Update + Delete | PUT vervangt scooter 1 zonder een extra scooter toe te voegen; 80 km/u wordt geweigerd; PUT op 99 geeft 404; DELETE geeft 204 en de scooter is weg; DELETE op 99 geeft 404. |
| 3 | `every filter works on its own and combined, and invalid filters give 400` | Read | Elk filter apart en samen, inclusief de grenswaarden; de kentekenkleuren voor het uitklapmenu; een ongeldig filter geeft 400 met alle redenen. |

Uitvoeren:

```
sh ./gradlew test --tests "nl.vlugverkoop.Scooter*"
```

---

## Zelf proberen

### De server starten

- Zet eerst het geheim `JWT_SECRET` (zie de [README](README.md#1-run-the-server)).
- **In de terminal:** `sh ./gradlew run`
- **In IntelliJ:** klik op de groene ▶ naast `main` in `main.kt`.

De voortgangsbalk blijft op **"83% EXECUTING"** staan. Dat is normaal: de server draait. Stoppen doe je met **Ctrl+C**.

Open daarna in je browser: **http://127.0.0.1:8080/scooters**

### Plaatsen en verwijderen proberen

Een browser kan alleen **ophalen** (GET). Om te **plaatsen** (POST) of te **verwijderen** (DELETE) gebruik je het bestand **`requests.http`**:

1. Start de server.
2. Open `requests.http` in IntelliJ en voer eerst de twee login-verzoeken uit.
3. Klik op de groene ▶ naast een verzoek, bijvoorbeeld *"Create a new scooter"*.
4. Onderaan zie je het antwoord van de server.

### De tests uitvoeren

- **In IntelliJ:** open `ScooterRoutesTest.kt` en klik op de groene ▶ naast `class ScooterRoutesTest`.
- **In de terminal:**
  ```
  sh ./gradlew test --tests "nl.vlugverkoop.ScooterRoutesTest"
  ```
- **Alle tests van het project tegelijk:** `sh ./gradlew test`

---

## Problemen die we tegenkwamen

| Probleem | Oorzaak | Oplossing |
|---|---|---|
| `git pull` geeft *"cannot pull with rebase: You have unstaged changes"* | Je had nog wijzigingen die niet gecommit waren. Git wil dan niet binnenhalen. | Gebruik `git pull --autostash`. Git zet je wijzigingen dan even opzij en daarna weer terug. |
| Browser toont *"HTTP header is larger than 8192 bytes"* | Je browser stuurt te veel cookies mee voor `localhost` (van andere projecten). | Gebruik **http://127.0.0.1:8080** in plaats van `localhost`, of een incognitovenster. |
| `./gradlew` geeft *"permission denied"* | Het bestand mag niet direct worden uitgevoerd. | Zet `sh` ervoor: `sh ./gradlew ...` |

---

## Advertentiekosten

De verkoper betaalt per advertentie vaste kosten. De server bepaalt het bedrag en stuurt het in elk antwoord mee als `listingFee`. De app kan het niet zelf opgeven.

| Voertuig | `listingFee` |
|---|---|
| Auto | € 9,95 |
| Motor | € 4,95 |
| Scooter | € 2,95 |

---

## Nog te doen / overleggen met het team

- **Advertentiekosten (`listingFee`).** Betalingen vallen volgens het plan buiten de scope. Bespreek of deze kosten eruit moeten.
- **Eigenaar van losse voertuigen.** Elke ingelogde gebruiker mag een scooter zonder advertentie wijzigen.

---

## Woordenlijst

| Woord | Betekenis |
|---|---|
| **class** | Een bouwtekening of formulier, bijvoorbeeld voor een scooter |
| **val** | Een vakje dat na het invullen niet meer verandert |
| **enum** | Een vaste keuzelijst (zoals blauw/geel) |
| **Int / Double** | Een heel getal (45) / een getal met komma (2650.0) |
| **override** | "Ik vul hier zelf in wat het algemene formulier verplicht stelt" |
| **endpoint** | Een adres op de server, zoals `/scooters` |
| **GET** | "Geef me gegevens" (alleen ophalen, niets veranderen) |
| **POST** | "Sla dit nieuwe ding op" (bijvoorbeeld een scooter plaatsen) |
| **PUT** | "Vervang dit" |
| **DELETE** | "Verwijder dit" |
| **Token** | Bewijs dat je bent ingelogd |
| **Statuscode** | Een getal waarmee de server zegt hoe het ging: 200/201/204 = gelukt, 400 = foute invoer, 401 = niet ingelogd, 404 = niet gevonden |
| **Request** | Wat de app naar de server stuurt (het plaatsformulier) |
| **JSON** | De tekstvorm waarin de server gegevens naar de app stuurt |
| **Repository** | De plek waar gegevens worden opgeslagen en opgehaald |
| **DTO / Response** | De "verpakking" van gegevens die naar de app gaan |
| **Compileren** | De computer vertaalt de code en controleert of er fouten in zitten |
| **Test** | Code die automatisch controleert of iets goed werkt |
| **Commit** | Je wijzigingen opslaan in Git, met een korte beschrijving |
