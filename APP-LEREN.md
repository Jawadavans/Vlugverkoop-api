# De app: leren uitleggen (fase 4)

De basis van de Android-app: account maken, inloggen, advertenties bekijken, plaatsen, wijzigen en
verwijderen.

## Wat het doet

- Zonder inloggen ben je **bezoeker**: je ziet alle advertenties, de kaart, de prijsindicatie en de
  beoordelingen. Plaatsen, reserveren, chatten, bewaren en melden kan pas na het inloggen.
- Een bezoeker heeft twee tabbladen: Zoeken en Inloggen. Na het inloggen zijn dat er vijf: Zoeken,
  Verkopen, Reserveren, Berichten en Profiel.
- Elk scherm met gegevens van de server toont laden, een fout met "Opnieuw proberen", of leeg.
- Alles staat in het Nederlands en in het Engels, naar de taal van de telefoon.

## Belangrijke bestanden

Alles staat onder `android/app/src/main/kotlin/nl/vlugverkoop/app/`.

| Bestand | Wat het doet |
|---|---|
| `data/api/ApiClient.kt` | De enige plek die HTTP doet. Zet het token erbij, wist het bij 401 |
| `data/ListingRepository.kt`, `data/AccountRepository.kt` | Wat de schermen nodig hebben, als interface |
| `data/session/TokenCipher.kt` | Versleutelt het token met een sleutel uit de Android Keystore |
| `ui/…/…ViewModel.kt` | Houdt de `UiState` bij en doet de acties |
| `ui/…/…Screen.kt` | Tekent alleen. Krijgt de state en lambda's |
| `ui/form/ListingForm.kt` | De regels van het formulier, gewone Kotlin zonder Android |
| `ui/navigation/` | Navigation 3: elk scherm is een sleutel op een stapel |
| `ui/AppRoot.kt` | Geeft de sessie door aan `MainNavigation`. Geen sessie (`null`) betekent bezoeker |
| `VlugVerkoopApp.kt` | Maakt de objecten één keer (`AppContainer`) |

## De lagen (MVVM)

```
Screen  --- state --->  (tekent)
Screen  --- klik  --->  ViewModel  --->  Repository  --->  ApiClient  --->  server
```

Een scherm weet niets van HTTP. Een ViewModel weet niets van Compose. Daardoor kun je ze apart testen.

## Inloggen en het token

1. De app stuurt e-mail en wachtwoord. Het wachtwoord wordt nergens bewaard.
2. Het token wordt versleuteld (AES/GCM) en in DataStore gezet. De sleutel blijft in de Keystore.
3. Dat bestand staat niet in back-ups (`res/xml/data_extraction_rules.xml`, `allowBackup="false"`).
4. `AppRoot` kijkt naar de sessie. Verandert die, dan verandert het scherm vanzelf.
5. Antwoordt de server 401 op een verzoek mét token, dan wist `ApiClient` de sessie. Daardoor ben je
   vanzelf weer bezoeker.

## Bekijken zonder inloggen

- `MainNavigation(container, session)` krijgt `session = null` voor een bezoeker. Dat kiest de tabbladen
  en `isGuest` voor de schermen.
- Bij een advertentie ziet een bezoeker `GuestActions` (uitleg en een knop **Inloggen**). Een koper
  ziet op die plek `BuyerActions` (reserveren, chatten, melden).
- De app verbergt alleen knoppen. De echte beveiliging zit op de server: die geeft 401 als je zonder
  token iets wilt plaatsen.
- Na het inloggen begin je weer bij de lijst.

## Android 17: toegang tot het lokale netwerk

`10.0.2.2` is "jouw computer" vanaf de emulator. Met targetSdk 37 geeft Android alleen verbinding
als de app `ACCESS_LOCAL_NETWORK` heeft. Zonder die toestemming krijg je een time-out, geen
duidelijke fout. Alleen de **debugversie** vraagt erom en alleen die mag gewoon `http` gebruiken
(map `app/src/debug/`).

## Een fout die we vonden (goed om te kunnen vertellen)

In `ApiClient` heette een parameter eerst `build`:

```kotlin
suspend fun send(..., build: HttpRequestBuilder.() -> Unit) {
    http.request(path) { build() }   // riep NIET mijn parameter aan
}
```

`HttpRequestBuilder` heeft zelf een methode `build()`, en een methode wint van een parameter met een
functietype. Gevolg: de inhoud van het verzoek werd nooit gezet, en het adres werd `localhost`. De app
zei "Geen verbinding". Een test met `MockEngine` (`ApiClientTest`) liet het echte adres zien. De
parameter heet nu `configure`.

## Waarom deze keuzes

| Keuze | Waarom | Afgevallen |
|---|---|---|
| Ktor Client | Zelfde bibliotheek als de server, werkt met `suspend` | Retrofit |
| Objecten met de hand maken | Het zijn er een paar en je ziet wat van wat afhangt | Hilt |
| Repository als interface | In een test geef je een nep-repository | De ViewModel direct laten bellen |
| Eigen `ListingForm` | De regels zijn zonder emulator te testen | Controle in het scherm |
| "18.750" is achttienduizend | De app toont prijzen zo, dus zo typt men | Punt altijd als komma |

## Zelf proberen

```sh
./gradlew run                      # de server, in de hoofdmap (met JWT_SECRET)
cd android
./gradlew installDebug             # de app op de emulator
./gradlew testDebugUnitTest        # 20 tests, zonder emulator
./gradlew connectedDebugAndroidTest   # 7 schermtests, op de emulator
```

`connectedDebugAndroidTest` verwijdert de app daarna weer van de emulator.

## Vijf docentvragen

1. Waarom staat er geen logica in een composable?
2. Wat gebeurt er met het scherm als je de telefoon draait terwijl je een formulier invult?
3. Het token is verlopen. Wat ziet de gebruiker, en welk stukje code regelt dat?
4. Waarom wordt de oude zoekopdracht geannuleerd als je een nieuwe start?
5. Waarom is `ListingRepository` een interface terwijl er maar één echte versie is?

## Antwoorden

1. Een composable wordt vaak opnieuw getekend. Logica daar zou steeds opnieuw lopen en is lastig te
   testen. Het scherm toont de state, de ViewModel maakt die.
2. De activiteit wordt opnieuw gemaakt, maar de ViewModel blijft bestaan. De ingevulde velden staan in
   de ViewModel, dus ze blijven staan. De schermstapel wordt met `rememberNavBackStack` bewaard.
3. De lijst, als bezoeker. `ApiClient.send` ziet 401 op een verzoek met token en roept `session.clear()` aan.
   `AppRoot` volgt de sessie en geeft dan `null` door aan `MainNavigation`.
4. Anders kan een traag, oud antwoord het nieuwe overschrijven. `ListingsViewModel.refresh` annuleert
   de vorige `Job`. Er is een test voor (`ViewModelTest`).
5. Voor de tests: die geven een nep-repository die antwoordt wat de test nodig heeft, ook fouten zoals
   409. Zo test je de ViewModel zonder server.
