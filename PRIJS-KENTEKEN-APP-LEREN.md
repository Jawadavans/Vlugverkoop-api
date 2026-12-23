# Prijsindicatie en kentekencheck in de app: leren uitleggen

De prijsindicatie is van Jawad en de kentekencheck van Younes. Op de server is daar niets aan
veranderd; dit gaat over wat de app er nu mee doet, plus de terugknop en de zoekknop.

## Wat het doet

- Bij elke advertentie staat een kaart **Prijsindicatie**: goede deal, eerlijke prijs, te duur of
  **te weinig gegevens**.
- Na het plaatsen van een advertentie zie je die kaart meteen, met **Advertentie bekijken** en
  **Prijs aanpassen**.
- Bij een nieuwe advertentie kun je een kenteken opzoeken; het formulier wordt dan deels ingevuld.
  Zonder kenteken vul je alles zelf in.
- **Terug** op de kaart gaat naar de lijst. Zoeken kan ook met de knop **Zoeken**.

## Belangrijke bestanden (in `android/app/src/main/kotlin/nl/vlugverkoop/app/`)

| Bestand | Wat het doet |
|---|---|
| `data/ListingRepository.kt` | `priceIndication(vehicle)` en `checkPlate(plate)`: de twee vragen aan de server |
| `data/model/Models.kt` | `PriceIndication` en `PlateCheck`, en het voertuignummer `id` |
| `ui/common/PriceIndicationCard.kt` | De kaart: laden, fout, of het oordeel |
| `ui/detail/ListingDetailViewModel.kt` | Haalt de indicatie op na de advertentie |
| `ui/form/ListingFormViewModel.kt` | Kenteken opzoeken, en de stap na het plaatsen |
| `ui/form/ListingForm.kt` | `filledWith`: wat de RDW wel en niet invult |
| `ui/listings/ListingsScreen.kt` | `BackHandler` en de zoekknop |

## Drie dingen om goed te snappen

**1. Twee nummers.** Een advertentie heeft een nummer (`/listings/7`), en het voertuig erin heeft een
eigen nummer per soort (`/scooters/5`). De prijsindicatie vraag je met het **voertuignummer**. Gebruik
je het advertentienummer, dan krijg je de prijs van een ander voertuig, of 404.

**2. Waarom de indicatie pas na het opslaan komt.** De bestaande route kan alleen een voertuig
beoordelen dat al in de database staat. Daarom slaat de app eerst op en vraagt daarna de indicatie.
Mislukt die vraag, dan staat de advertentie er toch, en kun je niet per ongeluk nog een keer opslaan.

**3. "Te weinig gegevens" is geen fout.** Het is een antwoord van de server: er zijn minder dan 2
vergelijkbare voertuigen. Geen verbinding is iets anders en wordt anders getoond, met **Opnieuw
proberen**.

## Waarom deze keuzes

| Keuze | Waarom | Afgevallen |
|---|---|---|
| De bestaande routes gebruiken | De prijsberekening van Jawad blijft precies zo | Een nieuwe route, of de formule in de app nabouwen |
| Indicatie direct na het plaatsen | Kan niet eerder met de bestaande route | Stiekem een tijdelijk voertuig opslaan en weer wissen: dat vervuilt de vergelijking van anderen |
| Kenteken niet verplicht en niet bewaard | De app werkt ook zonder RDW; minder gegevens over mensen | Kenteken bij de advertentie opslaan |
| Alleen invullen wat de RDW weet | Wat je al typte, blijft staan | Het hele formulier overschrijven |
| `BackHandler` die "toon de lijst" doet | Twee keer snel drukken opent de kaart niet opnieuw | Een aan/uit-schakelaar |

## Vijf docentvragen

1. Waarom staat er bij dezelfde auto een **Geschatte waarde** en een andere **Indicatieprijs**?
2. Waarom vraagt de app de prijsindicatie met `vehicle.id` en niet met `listing.id`?
3. Wat gebeurt er als de RDW niet bereikbaar is?
4. Waarom belt de app niet zelf de RDW?
5. Wat doet `BackHandler(enabled = state.showMap)` als de kaart niet open is?

## Antwoorden

1. Het zijn twee verschillende berekeningen op de server. De geschatte waarde komt uit
   `estimatedValue()` van het voertuig zelf (afschrijving). De indicatieprijs vergelijkt met andere
   voertuigen die erop lijken (`PriceIndicator`).
2. De routes zijn `/cars/{id}/price-indication` enzovoort, en daar is `{id}` het nummer van het
   voertuig binnen zijn soort.
3. De server antwoordt 503 met de code `RDW_UNAVAILABLE`. De app toont een eigen Nederlandse tekst en
   je vult het formulier zelf in.
4. Dan staat de logica op één plek (de server), werkt het voor elke client en hoeven de app-tests de
   echte RDW niet: ze gebruiken een nep-antwoord.
5. Niets: de handler staat uit, dus de telefoon doet wat hij altijd doet.
