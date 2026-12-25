# Wat is er in onze gedeelde code veranderd

Voor Jawad en Younes. Per wijziging: wat er was, wat er nu staat en waarom. Dit bestand wordt na
elke fase bijgewerkt.

## Eerst dit: zo start je de server nu

De server start alleen met de omgevingsvariabele `JWT_SECRET` (minimaal 32 tekens). Hoe je die zet
staat in de [README](../README.md#1-run-the-server). Heb je nog een databasebestand in `data/`, start dan één
keer met `./gradlew run --args="-P:database.reset=true"`. Voor `./gradlew test` hoef je niets in te
stellen.

## Fase 1: een echte database

### `nextId()` bestaat niet meer
- **Was:** elke repository had een lijst in het geheugen. De route vroeg `nextId()` en maakte daarmee
  het voertuig: `request.toCar(repository.nextId())`.
- **Nu:** `request.toCar(NEW_ID)` en daarna `val stored = repository.add(car)`. `add` geeft het
  voertuig terug met het nummer dat de database koos.
- **Waarom:** bij twee aanvragen tegelijk kon `nextId()` twee keer hetzelfde nummer geven. De
  database deelt nu nummers uit en gebruikt een nummer nooit twee keer.

### De repositories praten met de database
- **Was:** een `mutableList`. Na een herstart was alles weg.
- **Nu:** tabellen in H2 (zie [database.md](database.md)). De functies zijn `suspend`.
- **Waarom:** advertenties en reserveringen moeten bewaard blijven. `suspend` zorgt dat het wachten op
  de database geen request-thread vasthoudt.
- Dezelfde filters werken nog precies zo. Ze gebeuren nog in Kotlin.

### Merk en model: maximaal 50 tekens
- **Was:** geen maximum.
- **Nu:** `validate()` van `Car`, `Motorcycle` en `Scooter` meldt
  `brand and model must be at most 50 characters`. Het getal staat in `Vehicle.MAX_NAME_LENGTH`.
- **Waarom:** de kolom in de database is 50 tekens breed. Zonder deze controle gaf een lange naam een
  serverfout (500) in plaats van een duidelijke 400.

### `VehicleResponse`
- **Was:** `CarResponse`, `MotorcycleResponse` en `ScooterResponse` stonden los.
- **Nu:** ze horen bij de `sealed interface VehicleResponse` en hebben `@SerialName("CAR")` enzovoort.
- **Waarom:** een advertentie kan elk soort voertuig bevatten. In de JSON van `/listings` staat
  daarom `"type": "CAR"`. De JSON van `/cars`, `/motorcycles` en `/scooters` is niet veranderd.

### Kleinere dingen
- Een voertuig dat bij een advertentie hoort, kun je niet via de voertuigroutes wijzigen of wissen
  (409). Anders kon iemand buiten de advertentie om de prijs veranderen.
- De routes van de prijsindicatie kregen alleen `suspend`. De prijsberekening zelf is niet veranderd.
- De voorbeeldcode van het Ktor-template (`/users`, `documentation.yaml`, `ServerTest`) is weg.
  Swagger op `/openapi` maakt de beschrijving nu uit de routes zelf.

## Fase 2: inloggen

### POST, PUT en DELETE van voertuigen vragen om inloggen
- **Was:** iedereen kon voertuigen toevoegen, wijzigen en wissen.
- **Nu:** die drie staan in `authenticate(AUTH_JWT) { ... }`. Zonder token krijg je 401. GET is nog open.
- **Waarom:** nu er accounts zijn, mag niemand anoniem gegevens veranderen.
- **Voor jullie:** in `requests.http` log je eerst in; daarna gaat het token vanzelf mee. In tests
  gebruik je `val client = authorizedClient()`. De controles in de bestaande tests zijn niet
  veranderd.
- **Bekende beperking:** een voertuig zonder advertentie heeft geen eigenaar. Elke ingelogde
  gebruiker mag het wijzigen.

### Eén functie slaat een voertuig op
- **Was:** elke repository deed zelf twee inserts (in `vehicles` en in zijn eigen tabel).
- **Nu:** `insertVehicle` en `updateVehicle` in `VehicleStorage.kt` doen beide tabellen. De
  repositories en het plaatsen van een advertentie gebruiken dezelfde functies.
- **Waarom:** een advertentie en zijn voertuig moeten in één transactie worden opgeslagen, en die
  code wil je niet op twee plekken hebben.

### `Create...Request` hoort bij `CreateVehicleRequest`
- **Was:** drie losse klassen.
- **Nu:** ze horen bij de `sealed interface CreateVehicleRequest` en hebben `@SerialName`.
- **Waarom:** `POST /listings` kan een auto, motor of scooter bevatten; `"type"` zegt welke. Voor
  `/cars` enzovoort verandert er niets.

### `NaN` en `Infinity` worden geweigerd
- **Was:** Ktor accepteerde `"price": NaN`. Dat kwam door de controle `price <= 0` heen, werd
  opgeslagen en daarna gaf de hele lijst een serverfout.
- **Nu:** in `Serialization.kt` staat `allowSpecialFloatingPointValues = false`. Zo'n aanvraag krijgt
  400. Jullie `validate()` hoefde niet te veranderen.

## Fase 3: reserveren

Dit is vooral nieuwe code (zie [reservations.md](reservations.md)). Aan gedeelde code veranderde dit:

### Een advertentie wissen doet nu meer
- **Was:** `DELETE /listings/{id}` wiste altijd de advertentie en het voertuig.
- **Nu:** zonder reserveringen nog steeds. Met reserveringen krijgt de advertentie de status
  `WITHDRAWN` (ingetrokken). Is hij gereserveerd of verkocht, dan krijg je 409.
- **Waarom:** een koper moet zijn geschiedenis kunnen blijven zien.

### `configureRoutes` heeft een klok
- **Was:** `configureRoutes(pdokClient)`.
- **Nu:** `configureRoutes(pdokClient, clock, expiryInterval)`, allebei met een standaardwaarde.
- **Waarom:** tests moeten 48 uur vooruit kunnen zonder te wachten.

### `ListingRepository` en de database
- `delete` heet nu `remove` en zegt wat er gebeurde. De repository krijgt ook de klok.
- `connectDatabase` zet het isolatieniveau vast op READ COMMITTED.
- Jullie voertuigroutes en de prijsindicatie zijn niet veranderd.

## Documenten die zijn bijgewerkt

Op 24 december 2026 zijn deze documenten gelijkgemaakt aan de huidige code (database, inloggen, `JWT_SECRET`):
`CAR-LEERDOCUMENT.md`, `CAR-UITLEG.md`, `MOTORCYCLE-UITLEG.md`, `PRIJSINDICATIE-UITLEG.md` en
`PLATECHECK-UITLEG.md`.

## Vragen die een docent kan stellen

- **Waarom gebruiken jullie `nextId()` niet meer?** De database deelt de nummers uit, ook als twee
  aanvragen tegelijk binnenkomen.
- **Waarom is de functie in de repository `suspend`?** Zodat het wachten op de database de
  request-thread vrijlaat.
- **Wat gebeurt er bij `POST /cars` zonder token?** Ktor antwoordt 401 voordat de route wordt
  uitgevoerd.

## Fase 4: de Android-app (basis)

- Nieuw: de map `android/`. Dat is een **eigen Gradle-project**; open die map los in Android Studio.
- De server is in deze fase niet veranderd.
- Starten: zie de README. Op de emulator vraagt de debugversie één keer toegang tot het lokale
  netwerk; zonder die toestemming kan de app de server op je computer niet bereiken.


## Fase 6 (server): foto's, afstand, favorieten, zoekopdrachten

- Nieuw: `POST` en `DELETE /listings/{id}/photos`, `GET /photos/{id}`. Foto's staan als bestand in
  `data/photos/`, de namen in de database. De server slaat elke foto opnieuw op als JPEG, zonder
  GPS-gegevens of andere metadata.
- Een advertentie heeft nu `photos` (nummers), en bij de wijk het midden (`centerLatitude`,
  `centerLongitude`). De exacte plek van een voertuig gaat nog steeds nooit mee.
- `GET /listings` kan filteren op afstand: `latitude`, `longitude` en `maxDistanceKm`. De afstand
  wordt vanaf het midden van de wijk gemeten.
- Nieuw: `PUT`/`DELETE /listings/{id}/favorite`, `GET /me/favorites`, `GET`/`POST /me/searches`,
  `DELETE /me/searches/{id}`.
- `GET /districts` geeft nu ook het midden van elke wijk.
- Alleen nieuwe tabellen; bestaande tabellen zijn niet veranderd. Jullie voertuigroutes ook niet.
- In de app: foto's, afstandsfilter, kaart, favorieten, bewaarde zoekopdrachten en een lijst die ook
  zonder verbinding te zien is. De app vraagt nu toestemming voor camera en locatie; weigeren mag.

## Fase 7 (server): beoordelingen en meldingen

- Nieuw: `GET`/`POST /reservations/{id}/review`, `GET /users/{id}/reviews`,
  `POST /listings/{id}/reports`, `POST /users/{id}/reports`.
- Nieuwe tabellen `reviews` en `reports`. Meldingen worden alleen opgeslagen; er is geen beheerscherm.
- Een gemelde advertentie wordt bij verwijderen alleen ingetrokken.

## Fase 8 (server): chat en live locatie

- Nieuw: `POST /listings/{id}/conversations`, `GET /me/conversations`, `GET /conversations/{id}`,
  `GET`/`POST /conversations/{id}/messages`, `GET`/`POST`/`PUT`/`DELETE /conversations/{id}/location`.
  Alleen de koper en de verkoper van een gesprek kunnen erbij.
- Nieuwe tabellen `conversations`, `messages` en `live_locations`.
- Een advertentie waarover berichten zijn geschreven wordt bij verwijderen alleen ingetrokken.
- Belangrijk voor wie de app van GitHub haalt: in `.gitignore` stond `data/`, en daardoor ontbrak de
  hele datalaag van de app in Git. Dat is hersteld met `/data/`. Commits van vóór die reparatie
  bouwen de app niet.

## Fase 9: afronden

- De [README](../README.md) legt nu uit hoe je server en app vanaf nul start.
- Nieuw: [diagrammen](diagrams.md) (klassendiagrammen en de ERD), een [demo-draaiboek](demo-script.md) en
  `demo-seller.http`, dat tijdens de demo de tweede persoon speelt.
- In de app heten de tabbladen onderaan in het Nederlands nu **Verkopen** en **Reserveren**, omdat de
  lange woorden niet pasten.
- Aan de servercode is in deze fase niets veranderd.

## Laatste ronde: jullie functies staan in de app

Aan de servercode is niets veranderd. Jawad: je prijsberekening is precies zoals hij was. Younes: je
kentekencheck ook.

- **Jawad:** de app toont je prijsindicatie bij elke advertentie en direct na het plaatsen. Let op:
  in je routes is `{id}` het nummer van het **voertuig** (`/scooters/5`), niet van de advertentie.
- **Younes:** bij een nieuwe advertentie zit nu een veld voor het kenteken. Op 23 december gaf de
  echte RDW antwoord (tijdens het bouwen was hij niet bereikbaar).
- **Voor allebei:** lees [PRIJS-KENTEKEN-APP-LEREN.md](../PRIJS-KENTEKEN-APP-LEREN.md), want je kunt
  vragen krijgen over de schermen bij je functie. Jullie onderdeel van de demo staat in
  [demo-script.md](demo-script.md).

### Vraag die een docent kan stellen
Bij een auto staan **Geschatte waarde** en **Indicatieprijs** onder elkaar, en die kunnen ver uit
elkaar liggen (de BMW in de demodata: € 3.000 en € 8.550). Het zijn twee verschillende berekeningen:
afschrijving van dit voertuig, en een vergelijking met vergelijkbare voertuigen.

## Bekijken zonder inloggen

- **Was:** de app begon met het inlogscherm. Zonder account zag je niets.
- **Nu:** de app begint met de lijst. Een bezoeker ziet alles, maar plaatsen, reserveren, chatten, bewaren
  en melden kan pas na het inloggen. Uitloggen brengt je terug bij de lijst.
- **Waarom:** kopers willen eerst kijken en dan pas een account maken. De server stond dit al toe; aan
  de servercode is niets veranderd.
- **Voor Abram:** `AuthNavigation` is geen eigen scherm meer. De inlogschermen staan nu in
  `authEntries`, en `MainNavigation` krijgt `session = null` voor een bezoeker.

## Scooters hebben geen maximale prijs meer

- **Was:** een scooter mocht hooguit € 25.000 kosten. Auto's en motoren hadden geen maximum.
- **Nu:** voor alle drie geldt alleen: de prijs moet hoger zijn dan 0. Dit staat in `Scooter.kt` op de server
  en in `ListingForm.kt` in de app.
- **Waarom:** zo volgen de drie voertuigen dezelfde regel.
