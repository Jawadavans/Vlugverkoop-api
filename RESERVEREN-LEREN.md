# Reserveren: leren uitleggen

Dit is jouw complexe functie. Dit document loopt de code door in de volgorde waarin je het het beste
kunt uitleggen. De tekeningen staan in [docs/reservations.md](docs/reservations.md).

## Wat het doet

Een koper vraagt een voertuig aan. De verkoper accepteert of weigert. Na acceptatie is de advertentie
gereserveerd, en de verkoper rondt de verkoop af. Een aanvraag en een acceptatie verlopen na 48 uur.
Als twee mensen tegelijk iets doen, gaat er precies één goed.

## Belangrijke bestanden

| Bestand | Wat het doet |
|---|---|
| `model/ReservationState.kt` | De zes statussen en wie wat mag |
| `model/Reservation.kt` | Status plus vervaltijd, met een `Clock` |
| `reservation/ReservationService.kt` | Elke wijziging als één transactie |
| `database/ReservationStorage.kt` | De query's, de rijvergrendeling en de versiecontrole |
| `database/Tables.kt` (`Reservations`) | De tabel met de twee unieke indexen |
| `reservation/ExpiryTask.kt` | De taak die elke minuut draait |
| `routes/ReservationRoutes.kt` | De HTTP-routes |

Alle paden staan onder `src/main/kotlin/nl/vlugverkoop/`.

## Stap 1: de regels (zonder database)

```kotlin
sealed interface ReservationState {
    fun accept(by: Role): ReservationState = refuse("accept")
    ...
    data object Requested : ReservationState {
        override fun accept(by: Role): ReservationState {
            requireRole(by, "accept", Role.SELLER)
            return Accepted
        }
```

- De interface **weigert alles**. Een status overschrijft alleen wat wél mag.
- Daarom hoef je bij `Rejected` of `Completed` niets te schrijven: daar mag niets.
- Een actie verandert niets, maar **geeft de volgende status terug**.
- `cancel` heeft bij `Requested` alleen `BUYER` en bij `Accepted` `BUYER` en `SELLER`.

`Reservation` voegt de tijd toe:

```kotlin
private fun isDue(now: Instant): Boolean = state.canExpire && !now.isBefore(expiresAt)
```

`!now.isBefore(expiresAt)` betekent: op `expiresAt` of erna. Op precies 48 uur is hij dus verlopen.

## Stap 2: een aanvraag (`ReservationService.request`)

```kotlin
suspend fun request(listingId: Int, buyerId: Int): Int = inTransaction { now ->
    val listing = lockListing(listingId) ?: throw ListingNotFoundException()
    if (listing.sellerId == buyerId) throw OwnListingException()
    if (listing.status == ListingStatus.WITHDRAWN) throw ListingNotFoundException()
    val current = expireDueReservations(listing, now)
    if (current.status != ListingStatus.AVAILABLE) throw ListingNotAvailableException()
    ...
    insertReservation(listingId, buyerId, priceOf(current), Reservation.request(now), now.instant())
}
```

1. **Eerst de advertentie vergrendelen.** Wie hetzelfde wil, wacht nu.
2. Niet je eigen advertentie.
3. Eerst oude reserveringen laten verlopen, anders blokkeert een verlopen acceptatie een nieuwe koper.
4. Pas dan kijken of hij beschikbaar is.
5. De prijs van nu wordt meebewaard.

## Stap 3: accepteren (`ReservationService.perform`)

```kotlin
val listingId = findReservation(reservationId)?.listingId ?: ...   // 1
val listing = lockListing(listingId) ?: ...                        // 2
val before = findReservation(reservationId) ?: ...                 // 3
val role = when (userId) { before.buyerId -> Role.BUYER; listing.sellerId -> Role.SELLER; else -> ... }
val current = expireDueReservations(listing, now)                  // 4
val next = stored.reservation.perform(action, role, now)           // 5
changeListingFor(current, stored.reservation.state, next.state)    // 6
if (!saveReservation(stored, next, expectedVersion)) throw ReservationChangedException()  // 7
if (next.state == ReservationState.Accepted) rejectOpenRequests(listingId)               // 8
```

1. Alleen om te weten welke advertentie je moet vergrendelen.
2. Vergrendelen.
3. **Opnieuw lezen.** Wat je bij 1 las, kan intussen veranderd zijn.
4. Verlopen reserveringen opslaan.
5. De status beslist of dit mag (State-pattern).
6. De advertentie aanpassen, alleen als zijn status en versie nog kloppen.
7. De reservering opslaan, alleen als de versie klopt. Nul rijen is 409.
8. De andere aanvragen weigeren.

Gaat er ergens iets mis, dan wordt **alles** teruggedraaid: het is één transactie.

## Stap 4: de drie beschermingen

| Bescherming | Code | Tegen |
|---|---|---|
| Rijvergrendeling | `.forUpdate()` | twee transacties tegelijk over dezelfde advertentie |
| Versie | `Reservations.version eq expectedVersion` | iemand met een oud scherm |
| Unieke index | `accepted_listing_id`, `open_buyer_id` | een fout in onze eigen code |

Het voorbeeld dat je moet kunnen vertellen: de verkoper accepteert, en tegelijk annuleert de koper.
Dankzij de vergrendeling gaan ze na elkaar. Stel dat accepteren eerst is. Dan mag annuleren volgens de
statussen nog steeds (`ACCEPTED` → `CANCELLED`). **Alleen de versie** laat zien dat de koper de acceptatie
niet gezien had.

Claude heeft dit tijdens het bouwen getest door elke bescherming even weg te halen. Doe het zelf ook,
dan kun je erover vertellen (zet de regel daarna terug):

| Haal weg uit `database/ReservationStorage.kt` | Draai | Wat je ziet |
|---|---|---|
| `(Reservations.version eq expectedVersion) and` | `./gradlew test --tests "nl.vlugverkoop.ReservationConflictTest"` | accepteren en annuleren krijgen allebei 200 |
| `.forUpdate()` | dezelfde test | soms een open aanvraag op een gereserveerde of verdwenen advertentie |

## Stap 5: verlopen

Het lastige: de gebruiker moet 409 krijgen, maar `EXPIRED` moet wél bewaard blijven. Een exception in een
transactie draait alles terug. Daarom geeft de transactie `true` terug, wordt hij gewoon afgerond, en komt
de exception erna:

```kotlin
val expired = inTransaction { ... return@inTransaction true ... }
if (expired) throw ReservationExpiredException()
```

## Waarom zo, en wat viel af

| Keuze | Afgevallen | Waarom |
|---|---|---|
| Vergrendelen én versie | alleen een versie | dan moet elke regel met meerdere rijen apart bewaakt worden; een nieuwe aanvraag tijdens accepteren glipt erdoor |
| Vergrendelen én versie | alleen vergrendelen | een oud scherm wordt dan niet opgemerkt |
| Unieke index met `NULL` | alleen controleren in code | één vergeten controle geeft dubbele acceptaties |
| READ COMMITTED | SERIALIZABLE | geeft meer afgebroken transacties en is moeilijker uit te leggen |
| Tijd als milliseconden | datum met tijdzone | geen gedoe met zomertijd |
| `actions` in het antwoord | regels nog eens in de app | dan staan de regels op twee plekken |

## Vijf moeilijke docentvragen

Denk eerst zelf na. De antwoorden staan onderaan.

1. Je vergrendelt de rij al. Waarom heb je dan nog een versie nodig?
2. Waarom lees je de reservering twee keer in `perform`?
3. Exposed probeert een transactie zelf opnieuw. Wanneer zou dat gevaarlijk zijn?
4. Waarom geeft de transactie `true` terug in plaats van meteen een exception te gooien bij verlopen?
5. Kan er bij jouw code een deadlock ontstaan? Wat gebeurt er als het toch gebeurt?

&nbsp;

&nbsp;

&nbsp;

## Antwoorden

1. De vergrendeling zorgt dat twee transacties na elkaar lopen. Maar de tweede kan nog steeds iets doen
   wat volgens de statussen mag, terwijl de gebruiker dat niet bedoelde: annuleren nadat er net
   geaccepteerd is. De versie zegt: je hebt de laatste stand niet gezien.
2. De eerste keer is alleen om te weten welke advertentie ik moet vergrendelen. Die lezing is niet
   beschermd. Na de vergrendeling lees ik opnieuw, en pas die waarde kan niet meer veranderen.
3. Als het blok iets buiten de database doet, bijvoorbeeld een e-mail sturen of een betaling starten: dan
   gebeurt dat twee of drie keer. Of als het blok waarden gebruikt die het de eerste keer zelf veranderde.
   Ons blok doet alleen database-werk en leest alles opnieuw.
4. Een exception draait de transactie terug, en dan is `EXPIRED` niet opgeslagen. Eerst opslaan en
   afronden, daarna de fout geven.
5. Tussen onze eigen transacties niet: iedereen vergrendelt eerst de advertentie, dus niemand wacht op
   iemand die op hem wacht. Komt het toch voor (SQL-status 40001), dan probeert Exposed het opnieuw, en
   lukt dat niet, dan krijgt de gebruiker 409 in plaats van 500.
