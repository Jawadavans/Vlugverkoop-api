# Demo van 10 minuten

In de app speel je **Daan** (koper, en in het deel van Younes even zelf verkoper). **Sanne**, de andere
verkoper, speel je met `demo-seller.http` in IntelliJ, zodat je maar één emulator nodig hebt.

## Wie laat wat zien

| Teamlid | Eigen functie | In de app | In de code |
|---|---|---|---|
| **Jawad** | Prijsindicatie (Strategy-patroon) | De kaart "Prijsindicatie" bij een advertentie en na het plaatsen | `pricing/PriceIndicator.kt`, `pricing/PricingRules.kt`, `routes/PriceIndicationRoutes.kt` |
| **Younes** | Kentekencheck bij de RDW | Het veld "Kenteken (niet verplicht)" bij een nieuwe advertentie | `routes/PlateRoutes.kt`, `rdw/RdwClient.kt`, `model/A2Restriction.kt` |
| **Abram** | Reserveren met conflicten (State-patroon) | "Reservering aanvragen" en het tabblad Reserveren | `model/ReservationState.kt`, `reservation/ReservationService.kt`, `repository/ReservationRepository.kt` |

De schermen in de app voor de prijsindicatie en de kentekencheck zijn later toegevoegd. Jawad en
Younes: lees van tevoren ook dat deel, want je kunt er vragen over krijgen
(`ui/common/PriceIndicationCard.kt`, `ui/form/ListingFormScreen.kt` en `ListingFormViewModel.kt`).

## Van tevoren (niet in de 10 minuten)

1. Start de server met verse demodata (zie de README voor `JWT_SECRET`):
   `./gradlew run --args="-P:database.reset=true"`
2. Start de emulator en zet de app erop: `cd android && ./gradlew installDebug`.
3. Open de app, kies **Toestaan** bij de vraag over het lokale netwerk, tik op **Inloggen** en log in als
   `daan@example.com` / `demo-password`. Stond er al iemand ingelogd, log dan eerst uit.
4. Open in IntelliJ `demo-seller.http` en voer verzoek 1 uit (Sanne logt in).
5. Draai de UI-tests één keer: `cd android && ./gradlew connectedDebugAndroidTest`. Dat haalt de app van
   de emulator: doe daarna stap 2 en 3 opnieuw. Laat het rapport open staan:
   `android/app/build/reports/androidTests/connected/debug/index.html`.
6. Draai `./gradlew test` en `cd android && ./gradlew testDebugUnitTest` één keer, dan gaat het straks snel.
7. Zet de plek van de emulator klaar in een terminal:
   `~/Library/Android/sdk/platform-tools/adb emu geo fix 4.7759 51.5890`
   (Breda). Een emulator onthoudt dit niet altijd: voer het nog eens uit **terwijl** de app zoekt.
8. **Younes:** zoek een kenteken uit dat je mag gebruiken (bijvoorbeeld van je eigen voertuig) en
   test het. Zet het niet in git: de repo is openbaar.
9. Open `docs/diagrams.md` in IntelliJ of op GitHub.

## Het draaiboek

| Tijd | Wie | Doen | Vertellen |
|---|---|---|---|
| 0:00 – 0:45 | Abram | Laat de plaatjes "Layers of the app" en "Layers of the server" zien | Marktplaats voor auto's, motoren en scooters. Ktor-server met H2, Android-app met Compose en MVVM |
| 0:45 – 2:00 | Abram | In de app: kies **Scooter**, typ bij **Max. prijs** 3000 en tik **Zoeken**. Kies **Afstand** → **Gebruik mijn locatie** → **25 km**. Open de kaart met de knop rechtsboven en druk op de **terugknop van de telefoon**: je bent weer bij de lijst. Gebruik deze waarden: bij strengere filters verdwijnt de Yamaha die je straks nodig hebt | GPS is de eerste sensor. Anderen zien alleen de wijk, nooit de exacte plek |
| 2:00 – 3:15 | **Jawad** | Open de **Yamaha Neo's**: de kaart zegt **Te duur**. Ga terug, kies **Motor**, maak **Max. prijs** leeg, tik **Zoeken** en open de **Kawasaki Ninja 650**: **Te weinig gegevens**. Ga terug en kies **Scooter**. Toon het klassendiagram "Price indication (Strategy pattern)" | De server vergelijkt met voertuigen die erop lijken: scooters met dezelfde topsnelheid, motoren met hetzelfde rijbewijs, hooguit 5 jaar verschil. Elk soort heeft zijn eigen regels (Strategy). Onder de 2 vergelijkbare zegt hij eerlijk dat hij het niet weet |
| 3:15 – 4:45 | **Younes** | Tab **Verkopen** → **Nieuwe advertentie**. Typ je kenteken en tik **Opzoeken**. Vul prijs en kilometerstand in, tik **Gebruik mijn locatie** en **Opslaan**. Het scherm "Je advertentie staat online" verschijnt met de prijsindicatie. Tik **Advertentie bekijken**, dan **Foto maken** (de eerste keer de camera toestaan) → **Foto nemen** | De server vraagt de RDW en vult het formulier in; zonder kenteken vul je alles zelf in. Het kenteken wordt niet bewaard. De camera is de tweede sensor; de server haalt de GPS-gegevens uit de foto |
| 4:45 – 6:15 | **Abram** | Ga terug, tab **Zoeken**, open de **Yamaha Neo's** en tik **Reservering aanvragen**. Voer verzoek 2, 3 en 4 uit. Ga terug tot je de tabbladen ziet, open de tab **Reserveren** en tik op de Yamaha | Het State-patroon bepaalt wie wat mag. Verzoek 4 krijgt 409: het scherm was oud. Toon het sequence diagram: rij-slot, versie en unieke index. Na 48 uur verloopt een verzoek; dat testen we met een nagebootste klok |
| 6:15 – 7:15 | Abram | **Advertentie bekijken** → **Chat met verkoper**, stuur een bericht. Voer verzoek 5 en 6 uit | Alleen koper en verkoper komen in dit gesprek; een ander krijgt 404. De app vraagt elke 3 seconden om nieuwe berichten, en alleen als het scherm zichtbaar is |
| 7:15 – 8:30 | Abram | **Deel mijn live locatie** → **Delen** (de eerste keer ook de vraag van Android toestaan). Voer verzoek 7 uit. Voer verzoek 8 uit en tik **Kaart tonen**. Voer 9 uit en tik **Stop** | Elke keer toestemming, alleen met de app open, maximaal 30 minuten, alleen de laatste plek, daarna gewist. Voer 7 nog eens uit na het stoppen: het antwoord is leeg |
| 8:30 – 10:00 | Allemaal | `./gradlew test --tests PriceIndicatorTest --tests PlateRoutesTest --tests ReservationConflictTest --rerun` en daarna `cd android && ./gradlew testDebugUnitTest --rerun`. Laat het rapport van de UI-tests zien (samen ongeveer een minuut) | Ieder zegt één zin over zijn eigen test. Twee tegelijk reserveren: precies één wint. De tests gebruiken nooit de echte PDOK- of RDW-dienst |

## Als er iets misgaat

| Probleem | Oplossing |
|---|---|
| De app zegt dat de server niet bereikbaar is | Draait de server nog? Is het lokale netwerk toegestaan? |
| De locatie wordt niet gevonden | Voer `adb emu geo fix` uit terwijl de app zoekt, of kies zelf een wijk |
| De Yamaha staat niet in de lijst | De filters staan te streng: kies **Alles**, **Elke afstand**, maak de prijs leeg en tik **Zoeken** |
| De RDW is niet bereikbaar, of er is geen internet | Vul het formulier zelf in: **Scooter**, Vespa, Primavera, 2022, 2500, 1000 km. De kaart blijft dan ook leeg en de wijk kies je met de hand |
| Verzoek 2 of 5 geeft een fout | Eerst de stap in de app doen. Staat er oude data, start de server dan opnieuw met `database.reset` |
| Sanne's plek is al weg in de app | Delen stopt na een minuut zonder nieuwe plek: voer verzoek 8 nog eens uit |

De labels **Te duur** (Yamaha) en **Te weinig gegevens** (Kawasaki) gelden met verse demodata.
