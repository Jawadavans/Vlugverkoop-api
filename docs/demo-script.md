# Demo van 10 minuten

Twee personen: **Daan** is de koper in de app op de emulator, **Sanne** is de verkoper. Sanne speel je
met `demo-seller.http` in IntelliJ, zodat je maar één emulator nodig hebt.

## Van tevoren (niet in de 10 minuten)

1. Start de server met verse demodata (zie de README voor `JWT_SECRET`):
   `./gradlew run --args="-P:database.reset=true"`
2. Start de emulator en zet de app erop: `cd android && ./gradlew installDebug`.
3. Open de app, kies **Toestaan** bij de vraag over het lokale netwerk, en log in als
   `daan@example.com` / `demo-password`. Stond er al iemand ingelogd, log dan eerst uit.
4. Open in IntelliJ `demo-seller.http` en voer verzoek 1 uit (Sanne logt in).
5. Draai de UI-tests één keer: `cd android && ./gradlew connectedDebugAndroidTest`. Dat haalt de app van
   de emulator: doe daarna stap 2 en 3 opnieuw. Laat het rapport open staan:
   `android/app/build/reports/androidTests/connected/debug/index.html`.
6. Draai `./gradlew test` en `cd android && ./gradlew testDebugUnitTest` één keer, dan gaat het straks snel.
7. Zet de plek van de emulator klaar in een terminal:
   `~/Library/Android/sdk/platform-tools/adb emu geo fix 4.7759 51.5890`
   (Breda). Een emulator onthoudt dit niet altijd: voer het nog eens uit **terwijl** de app zoekt.
8. Open `docs/diagrams.md` in IntelliJ of op GitHub.

## Het draaiboek

| Tijd | Doen | Vertellen |
|---|---|---|
| 0:00 – 1:00 | Laat het plaatje "Layers of the app" en "Layers of the server" zien | Marktplaats voor auto's, motoren en scooters. Ktor-server met H2, Android-app met Compose en MVVM |
| 1:00 – 2:30 | In de app: de lijst. Kies **Scooter**, typ bij **Max. prijs** 3000 en druk op de zoektoets van het toetsenbord. Kies **Afstand** → **Gebruik mijn locatie** → **25 km**. Open de kaart met de knop rechtsboven en ga met dezelfde knop terug naar de lijst. Gebruik deze waarden: bij strengere filters verdwijnt de Yamaha die je straks nodig hebt | GPS is de eerste sensor. Anderen zien alleen de wijk, nooit de exacte plek |
| 2:30 – 4:00 | Tab **Verkopen** → **Nieuwe advertentie** → **Scooter**: Vespa, Primavera, 2022, 2500, 1000 km. **Gebruik mijn locatie**, **Opslaan**. Dan **Foto maken** → **Foto nemen** | De camera is de tweede sensor. De server haalt de GPS-gegevens uit de foto en bewaart een bestand, het pad staat in de database. Weigeren van een toestemming breekt niets |
| 4:00 – 5:45 | Ga terug, tab **Zoeken**, open de **Yamaha Neo's** en tik **Reservering aanvragen**. Voer verzoek 2, 3 en 4 uit. Ga terug tot je de tabbladen ziet, open de tab **Reserveren** en tik op de Yamaha | Het State-patroon bepaalt wie wat mag. Verzoek 4 krijgt 409: het scherm was oud. Toon het sequence diagram: rij-slot, versie en unieke index. Na 48 uur verloopt een verzoek; dat testen we met een nagebootste klok |
| 5:45 – 7:00 | **Advertentie bekijken** → **Chat met verkoper**, stuur een bericht. Voer verzoek 5 en 6 uit | Alleen koper en verkoper komen in dit gesprek; een ander krijgt 404. De app vraagt elke 3 seconden om nieuwe berichten, en alleen als het scherm zichtbaar is |
| 7:00 – 8:30 | **Deel mijn live locatie** → **Delen** (de eerste keer ook de vraag van Android toestaan). Voer verzoek 7 uit. Voer verzoek 8 uit en tik **Kaart tonen**. Voer 9 uit en tik **Stop** | Elke keer toestemming, alleen met de app open, maximaal 30 minuten, alleen de laatste plek, daarna gewist. Voer 7 nog eens uit na het stoppen: het antwoord is leeg |
| 8:30 – 10:00 | `./gradlew test --tests ReservationConflictTest --rerun` en daarna `cd android && ./gradlew testDebugUnitTest --rerun`. Laat het rapport van de UI-tests zien (de twee commando’s duren samen ongeveer een minuut) | Twee tegelijk: precies één wint. De tests gebruiken nooit de echte PDOK-dienst |

## Als er iets misgaat

| Probleem | Oplossing |
|---|---|
| De app zegt dat de server niet bereikbaar is | Draait de server nog? Is het lokale netwerk toegestaan? |
| De locatie wordt niet gevonden | Voer `adb emu geo fix` uit terwijl de app zoekt, of kies zelf een wijk |
| De Yamaha staat niet in de lijst | De filters staan te streng: kies **Alles**, **Elke afstand** en maak de prijs leeg |
| Geen internet | De kaart blijft leeg en de wijk kies je met de hand; de rest werkt |
| Verzoek 2 of 5 geeft een fout | Eerst de stap in de app doen. Staat er oude data, start de server dan opnieuw met `database.reset` |
| Sanne's plek is al weg in de app | Delen stopt na een minuut zonder nieuwe plek: voer verzoek 8 nog eens uit |
