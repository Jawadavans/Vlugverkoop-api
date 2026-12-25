# Prijsindicatie – uitleg

Dit document legt in simpele taal uit wat de **prijsindicatie** doet, hoe het rekent en hoe je het laat zien.

---

## In het kort

- De app kan voor **één advertentie** zeggen wat die **ongeveer waard** is.
- Dat werkt voor **scooters**, **auto's** en **motoren**.
- De app kijkt naar **andere advertenties die erop lijken**.
- Je krijgt een **label** terug:

| Label | Betekenis |
|---|---|
| `GOOD_DEAL` | De vraagprijs is **meer dan 15% lager** dan de indicatie. Goede koop! |
| `FAIR` | De vraagprijs ligt **binnen 15%** van de indicatie. Precies 15% telt ook als eerlijk. |
| `TOO_EXPENSIVE` | De vraagprijs is **meer dan 15% hoger** dan de indicatie. Te duur. |
| `NOT_ENOUGH_DATA` | Er zijn **minder dan 2** advertenties om mee te vergelijken. |

---

## De adressen (endpoints)

| Verzoek | Antwoord |
|---|---|
| `GET /scooters/{id}/price-indication` | 200 met de indicatie |
| `GET /cars/{id}/price-indication` | 200 met de indicatie |
| `GET /motorcycles/{id}/price-indication` | 200 met de indicatie |
| id is geen getal, bijvoorbeeld `abc` | **400** `id must be a whole number` |
| id bestaat niet, bijvoorbeeld `99` | **404** `Scooter not found` (of `Car` / `Motorcycle`) |

Een antwoord ziet er zo uit:

```json
{
  "vehicleId": 4,
  "askingPrice": 1750.0,
  "indicationPrice": 2661,
  "differencePercent": -34.2,
  "label": "GOOD_DEAL",
  "comparedWithIds": [1, 6]
}
```

| Veld | Betekenis |
|---|---|
| `vehicleId` | Het nummer van het **voertuig** (zoals in `/scooters/4`), niet van de advertentie |
| `askingPrice` | De **vraagprijs** van de verkoper |
| `indicationPrice` | Wat het **ongeveer waard** is, in hele euro's. `null` bij te weinig data |
| `differencePercent` | Hoeveel procent de vraagprijs **hoger (+)** of **lager (−)** is. `null` bij te weinig data |
| `label` | Het oordeel |
| `comparedWithIds` | Met **welke voertuigen** is vergeleken (hun nummers) |

---

## Het algoritme in 4 stappen

### Stap 1 – Zoek advertenties die erop lijken

Een andere advertentie telt mee als:

- het **hetzelfde soort voertuig** is (scooter met scooter),
- het **niet de advertentie zelf** is,
- het bouwjaar **maximaal 5 jaar** verschilt,
- het in **dezelfde klasse** zit:

| Soort | Dezelfde klasse betekent |
|---|---|
| Scooter | Dezelfde **topsnelheid**. Een scooter van 25 km/u vergelijk je **nooit** met een van 45 km/u. |
| Motor | Hetzelfde **rijbewijs** (A1, A2 of A) |
| Auto | **Alle** auto's |

Zijn er minder dan 2? Dan stopt het hier met `NOT_ENOUGH_DATA`.

### Stap 2 – Maak de prijzen eerlijk

Een oudere scooter is minder waard. Een scooter met veel kilometers ook.
Daarom passen we de prijs van elke andere advertentie aan, alsof die **net zo oud** is en **net zoveel kilometers** heeft als die van ons.

- Is **onze** advertentie **nieuwer**? Dan gaat de prijs **omhoog**.
- Heeft **onze** advertentie **minder kilometers**? Dan gaat de prijs **omhoog**.
- Andersom gaat de prijs **omlaag**.

Hoeveel? Dat verschilt per soort:

| Soort | Per jaar verschil | Per 1.000 km verschil | Waarom |
|---|---|---|---|
| Scooter | 8% | 3% | Een scooter is vaak op na 20.000 à 30.000 km. Elke kilometer telt zwaar. |
| Auto | 7% | 0,5% | Een auto rijdt makkelijk 200.000 km. 1.000 km is maar weinig. |
| Motor | 7% | 1% | Een motor gaat meestal 50.000 à 100.000 km mee. Daar tussenin. |

We noemen het getal waarmee we de prijs vermenigvuldigen de **correctiefactor**.
Die blijft altijd **tussen 0,5 en 1,5**. Dus nooit minder dan de helft en nooit meer dan anderhalf keer de prijs. Zo kan één rare advertentie geen gekke prijs geven.

### Stap 3 – Neem de mediaan

De **mediaan** is het **middelste getal** als je alles op volgorde zet.

- 1.000, **1.200**, 5.000 → de mediaan is **1.200**
- Bij een even aantal neem je het gemiddelde van de twee middelste: 1.000, **1.200**, **1.400**, 5.000 → (1.200 + 1.400) / 2 = **1.300**

Waarom niet het gemiddelde? Eén hele dure advertentie (die 5.000) trekt het gemiddelde omhoog. De mediaan heeft daar geen last van.

De mediaan, afgerond op hele euro's, is de **indicatieprijs**.

### Stap 4 – Kies het label

Verschil in procent = (vraagprijs − indicatieprijs) / indicatieprijs × 100.
We ronden af op 1 decimaal. Daarna:

- lager dan −15 → `GOOD_DEAL`
- hoger dan +15 → `TOO_EXPENSIVE`
- anders → `FAIR`

---

## Rekenvoorbeeld met de echte data

We berekenen de indicatie van **scooter 4**: de **Peugeot Kisbee**.

| | Bouwjaar | Kilometers | Prijs | Snelheid |
|---|---|---|---|---|
| **Kisbee (4)** – onze scooter | 2022 | 2.500 | € 1.750 | 45 km/u |

**Stap 1.** Welke scooters zijn ook 45 km/u? Scooter **1** (Vespa) en scooter **6** (SYM Fiddle).
Scooters 2, 3 en 5 zijn 25 km/u. Die tellen dus **niet** mee.

| | Bouwjaar | Kilometers | Prijs |
|---|---|---|---|
| Vespa (1) | 2021 | 4.200 | € 2.650 |
| Fiddle (6) | 2021 | 7.400 | € 1.895 |

**Stap 2.** Maak de prijzen eerlijk (scooter: 8% per jaar, 3% per 1.000 km).

*Vespa:*
- De Kisbee is **1 jaar nieuwer** → +8%
- De Kisbee heeft **1.700 km minder** → 1,7 × 3% = +5,1%
- Correctiefactor = 1 + 0,08 + 0,051 = **1,131**
- € 2.650 × 1,131 = **€ 2.997,15**

*Fiddle:*
- De Kisbee is **1 jaar nieuwer** → +8%
- De Kisbee heeft **4.900 km minder** → 4,9 × 3% = +14,7%
- Correctiefactor = 1 + 0,08 + 0,147 = **1,227**
- € 1.895 × 1,227 = **€ 2.325,17**

**Stap 3.** De mediaan van twee prijzen is het gemiddelde:
(2.997,15 + 2.325,17) / 2 = 2.661,16 → indicatieprijs **€ 2.661**

**Stap 4.** Het verschil:
(1.750 − 2.661) / 2.661 × 100 = **−34,2%**
Dat is meer dan 15% lager → **`GOOD_DEAL`** 🎉

*Voorbeeld van de grens 0,5:* bij scooter 2 (Piaggio Zip, 2019, 9.800 km) is de Yamaha Neo's (2023, 900 km) veel nieuwer.
De factor zou 1 − 0,32 − 0,267 = 0,413 worden. Dat is lager dan 0,5, dus de app gebruikt **0,5**.

---

## Beperkingen

De prijsindicatie is een **schatting**. Dit zijn de zwakke punten. Goed om te noemen als iemand ernaar vraagt.

### 1. Het merk telt niet mee

De app kijkt alleen naar **bouwjaar**, **kilometers** en **klasse**. Niet naar het merk.

*Voorbeeld:* scooter 4 is een **Peugeot** Kisbee. Die wordt vergeleken met een **Vespa**.
Een Vespa is een duur merk dat zijn waarde goed houdt. Daardoor wordt de indicatie hoger.
De Kisbee krijgt `GOOD_DEAL` (−34,2%). Maar dat komt **deels** doordat een Peugeot gewoon goedkoper is dan een Vespa.

Daarom is in de demo **scooter 6** het hoofdvoorbeeld. Die wordt vergeleken met een duurder merk (Vespa) **én** een goedkoper merk (Peugeot). Dat middelt elkaar uit.

### 2. Afschrijving is lineair

Elk jaar telt **even zwaar**: altijd 8% (scooter) of 7% (auto, motor).
In het echt verliest een voertuig in de **eerste jaren** veel meer waarde dan later.
Hetzelfde geldt voor kilometers: elke 1.000 km telt even zwaar.
De grens van 0,5 tot 1,5 zorgt er wel voor dat het nooit helemaal uit de hand loopt.

### 3. Het label kijkt naar het afgeronde percentage

Eerst wordt het percentage afgerond op **1 decimaal**. Daarna wordt het label gekozen.

*Voorbeeld:* een verschil van 15,04% wordt **15,0%**. Dat is precies 15%, dus `FAIR`.
Zonder afronden was het net boven de 15% geweest, en dus `TOO_EXPENSIVE`.
Ook de indicatieprijs wordt eerst afgerond op hele euro's.
Voordeel: het label past altijd bij het getal dat de gebruiker **ziet**.

---

## Hoe zit de code in elkaar?

Alles staat in het nieuwe package `nl.vlugverkoop.pricing`.

| Bestand | Vergelijking | Wat het doet |
|---|---|---|
| `PriceLabel.kt` | Keuzelijst | De 4 labels |
| `PricingRules.kt` | Het **contract** | Zegt wat elke soort moet kunnen: `isComparable`, `percentPerYear`, `percentPer1000Km` |
| `ScooterPricingRules.kt` | Regels voor scooters | Zelfde snelheid, 8% / 3% |
| `CarPricingRules.kt` | Regels voor auto's | Alle auto's, 7% / 0,5% |
| `MotorcyclePricingRules.kt` | Regels voor motoren | Zelfde rijbewijs, 7% / 1% |
| `PriceIndicator.kt` | De **rekenmachine** | De 4 stappen. Werkt met **elke** set regels |
| `PriceIndication.kt` | De **uitslag** | Het resultaat van de rekenmachine. Weet niets van JSON of de app |
| `dto/PriceIndicationResponse.kt` | De **verpakking** | Wat er naar de app gaat. `toResponse()` maakt van de uitslag een verpakking |
| `routes/PriceIndicationRoutes.kt` | Het **loket** | De 3 nieuwe adressen |

### Scheiding van lagen

De rekenmachine geeft een `PriceIndication` terug, **geen** DTO.
Het loket zet die om met `toResponse()`. Dat is precies hetzelfde als bij `Scooter.toResponse()`.

Waarom? De rekenmachine hoort bij de **logica**. De DTO hoort bij de **app**.
Verandert de app later van JSON-vorm? Dan hoef je alleen de DTO aan te passen. De rekenmachine blijft hetzelfde.

### Eén hulpfunctie voor drie adressen

De drie adressen doen precies hetzelfde: id lezen, voertuig zoeken, indicatie berekenen.
Daarom staat dat **één keer** in de generieke hulpfunctie `priceIndicationRoute`. Elk adres geeft alleen mee wat verschilt:

```kotlin
priceIndicationRoute(
    basePath = "/scooters",
    notFoundMessage = SCOOTER_NOT_FOUND,
    indicator = PriceIndicator(ScooterPricingRules()),
    findById = scooters::getById,
    findAll = scooters::getAll
)
```

`scooters::getById` betekent: "geef deze functie van de repository mee, dan roept de hulpfunctie hem later aan."

In `Routing.kt` is één ding veranderd: elke repository wordt nu **één keer** gemaakt en aan beide loketten gegeven.
Zo telt een nieuwe advertentie meteen mee bij de prijsindicatie.

---

## De OO-begrippen

### Interface

Een **interface** is een **contract**. Het zegt **wat** een klasse moet kunnen, maar niet **hoe**.

`PricingRules` zegt: "Elke soort voertuig moet vertellen welke advertenties vergelijkbaar zijn, en hoeveel procent een jaar en 1.000 km waard zijn."

### Polymorfisme

**Polymorfisme** betekent: **één vorm, verschillend gedrag**.

`PriceIndicator` roept altijd `rules.isComparable(...)` aan. Maar wat er gebeurt, hangt af van welke regels je erin stopt:

- `ScooterPricingRules` → kijkt naar de **snelheid**
- `MotorcyclePricingRules` → kijkt naar het **rijbewijs**
- `CarPricingRules` → zegt altijd **ja**

### Strategy-pattern

Het **Strategy-pattern** betekent: je stopt het deel dat **verschilt** in een aparte klasse, en je kunt die **uitwisselen**.

```kotlin
val scooterIndicator = PriceIndicator(ScooterPricingRules())
val carIndicator = PriceIndicator(CarPricingRules())
```

Dezelfde rekenmachine, andere regels. Wil je later ook **fietsen** toevoegen? Dan maak je alleen `BicyclePricingRules`. Aan `PriceIndicator` hoef je **niets** te veranderen.

**Zin voor de presentatie:** *"Het algoritme is hetzelfde voor elk voertuig. Alleen de regels verschillen. Die regels geef ik mee als strategie, via de interface `PricingRules`."*

---

## Zo laat je het zien (demo)

1. Zet eerst het geheim `JWT_SECRET` (zie de [README](README.md#1-run-the-server)) en start de server met verse demodata: `./gradlew run --args="-P:database.reset=true"`. Let op: dat wist wat er was opgeslagen.
2. Open **`demo-price-indication.http`** in IntelliJ.
3. Voer eerst het verzoek uit dat inlogt. `POST /motorcycles` werkt alleen als je bent ingelogd.
4. Klik op het groene pijltje naast een verzoek.

Goede volgorde voor een demo:

| Verzoek | Wat je laat zien |
|---|---|
| `GET /scooters/6/price-indication` | **Hoofdvoorbeeld:** `FAIR` (+1,1%). Eerlijk vergeleken met een duurder en een goedkoper merk |
| `GET /scooters/4/price-indication` | `GOOD_DEAL` – het rekenvoorbeeld hierboven. Vertel er de beperking van het merk bij |
| `GET /scooters/1/price-indication` | `TOO_EXPENSIVE` |
| `GET /scooters/2/price-indication` | Alleen vergeleken met **25 km/u**-scooters (3 en 5) |
| `GET /motorcycles/1/price-indication` | `NOT_ENOUGH_DATA` – maar 1 andere A2-motor |
| `POST /motorcycles` (Suzuki, A2) en daarna nog eens `GET /motorcycles/1/price-indication` | Nu wél een indicatie (`FAIR`): de nieuwe motor telt meteen mee |
| `GET /cars/abc/price-indication` | **400** |
| `GET /cars/99/price-indication` | **404** |

---

## De tests

**`PriceIndicatorTest`** – 8 unittests met **eigen testdata**:

| Test | Wat het bewijst |
|---|---|
| mediaan | Het middelste getal, of het gemiddelde van de twee middelste |
| bouwjaar | 2 jaar nieuwer → +16%, 2 jaar ouder → −16% |
| kilometers | 10.000 km minder dan de rest → +30% bij scooters, maar maar +5% bij auto's |
| grens 0,5 en 1,5 | De factor gaat nooit lager dan 0,5 of hoger dan 1,5 |
| grens 15% | Precies 15% is `FAIR`, 15,1% is te duur of een goede koop |
| te weinig data | `NOT_ENOUGH_DATA` bij 1 vergelijkbare advertentie; precies 5 jaar verschil telt nog mee |
| 25 en 45 km/u | Worden **nooit** met elkaar vergeleken |
| rijbewijs | Motoren alleen met hetzelfde rijbewijs |

**`PriceIndicationRoutesTest`** – 3 integratietests, één per adres. Elk test **200**, **400** en **404**.

Draai alle tests met: `./gradlew test`. Daarvan zijn er **11** voor de prijsindicatie.
