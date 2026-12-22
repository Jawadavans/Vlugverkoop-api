# Reserveren in de app: leren uitleggen (fase 5)

De regels staan op de server ([RESERVEREN-LEREN.md](RESERVEREN-LEREN.md)). Dit document gaat over wat de
app ermee doet.

## Wat het doet

- Op een advertentie van een ander: "Reservering aanvragen".
- Een tabblad Reserveringen, met de geschiedenis "Als koper" en "Als verkoper".
- Een scherm per reservering: status, prijs, resterende tijd en de knoppen die nu mogen.
- Elke knop vraagt eerst "Weet je het zeker?".
- Weigert de server, dan zie je waarom en daarna de nieuwe gegevens.

## Belangrijke bestanden

Onder `android/app/src/main/kotlin/nl/vlugverkoop/app/`.

| Bestand | Wat het doet |
|---|---|
| `data/model/Reservation.kt` | Wat de server stuurt, met `actions` en `secondsLeft` |
| `data/ReservationRepository.kt` | Aanvragen, geschiedenis, ophalen en een actie doen |
| `ui/reservations/ReservationDetailViewModel.kt` | Stuurt de `version` mee en herlaadt na een weigering |
| `ui/reservations/ReservationDetailScreen.kt` | Toont alleen de knoppen uit `actions` |
| `ui/reservations/ReservationLabels.kt` | Teksten en het aftellen |
| `ui/detail/ListingDetailViewModel.kt` | `reserve()` |

## Drie dingen om goed te snappen

**1. De app kent de regels niet.** De server stuurt `actions`, bijvoorbeeld `["ACCEPT","REJECT"]`. De app
tekent daar knoppen voor. Verandert een regel, dan hoeft de app niet mee te veranderen.

**2. De versie.** De app stuurt de `version` mee die op het scherm stond. Heeft de ander intussen iets
gedaan, dan is die verouderd. De server antwoordt 409, de app toont "Dit is intussen gewijzigd" en haalt
de nieuwe gegevens op. Uitgeprobeerd: verkoper accepteert buiten de app, koper drukt daarna op
annuleren.

**3. De tijd.** De server stuurt `secondsLeft`, niet alleen een tijdstip. Staat de klok van de telefoon
verkeerd, dan klopt het aftellen toch.

## Wanneer het scherm ververst

Elke keer dat het scherm weer actief wordt (`LifecycleResumeEffect`), en met de knop rechtsboven in de
lijst. Er is geen automatisch verversen en geen pushmelding: de ander ziet een aanvraag pas als die het
scherm opent.

## Waarom deze keuzes

| Keuze | Waarom | Afgevallen |
|---|---|---|
| Knoppen uit `actions` | Regels op één plek | De statusregels in de app herhalen |
| Bevestigen bij elke actie | Niets kan teruggedraaid worden | Alleen bij annuleren |
| Verversen bij terugkomen | Eenvoudig en genoeg | Steeds opnieuw vragen (polling), of pushmeldingen |

## Vijf docentvragen

1. De koper en de verkoper hebben allebei het scherm open en drukken tegelijk. Wat gebeurt er?
2. Waarom stuurt de app de `version` mee als de server de status toch zelf controleert?
3. Waar staat in de app dat alleen de verkoper mag accepteren?
4. De telefoon staat een uur voor. Klopt de resterende tijd?
5. Iemand past de app aan en toont de knop "Accepteren" aan de koper. Kan de koper nu accepteren?

## Antwoorden

1. De server laat de ene transactie op de andere wachten. De tweede krijgt 409, ziet een melding en de
   nieuwe status.
2. Een actie kan nog toegestaan zijn terwijl de gebruiker iets anders voor zich had. Voorbeeld:
   annuleren mag ook na acceptatie, maar wie een openstaande aanvraag ziet, moet eerst weten dat hij
   geaccepteerd is.
3. Nergens. De server zet in `actions` wat jij mag.
4. Ja: de app telt af vanaf `secondsLeft`, dat de server heeft uitgerekend.
5. Nee. De server controleert de rol uit het token en antwoordt 403.
