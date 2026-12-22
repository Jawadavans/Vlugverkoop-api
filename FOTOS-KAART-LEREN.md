# Foto's, afstand, kaart, favorieten en zoekopdrachten: leren uitleggen (fase 6)

## Wat het doet

- Foto's maken met de camera of kiezen uit de galerij, en ze weer verwijderen (hooguit 6).
- Zoeken op afstand, vanaf je eigen locatie of vanaf een wijk die je kiest.
- Een kaart met per wijk één cirkel, met het aantal advertenties.
- Favorieten (het hartje) en bewaarde zoekopdrachten, die bij je account horen.
- Zonder verbinding zie je de lijst van de vorige keer.

## Belangrijke bestanden

Server, onder `src/main/kotlin/nl/vlugverkoop/`.

| Bestand | Wat het doet |
|---|---|
| `photo/PhotoProcessor.kt` | Controleert de foto en slaat hem opnieuw op als JPEG, zonder metadata |
| `photo/PhotoStorage.kt` | Schrijft en leest de bestanden |
| `location/Distance.kt` | De haversine-formule |
| `routes/ListingRoutes.kt` | Het afstandsfilter |
| `routes/AccountExtraRoutes.kt` | Favorieten en zoekopdrachten |

App, onder `android/app/src/main/kotlin/nl/vlugverkoop/app/`.

| Bestand | Wat het doet |
|---|---|
| `ui/photo/PreparePhoto.kt` | Maakt een foto rechtop en klein genoeg om te sturen |
| `ui/photo/CameraScreen.kt` | De camera (CameraX) en de toestemming |
| `data/location/DeviceLocation.kt` | Waar de telefoon nu is |
| `ui/map/DistrictPins.kt` en `DistrictMap.kt` | Groeperen per wijk, en de kaart |
| `data/cache/ListingCache.kt` | De Room-database voor de lijst zonder verbinding |
| `data/SettingsStore.kt` | Onthoudt lijst of kaart (DataStore) |

## Vier dingen om goed te snappen

**1. GPS in foto's.** Een telefoon zet in een foto waar hij is gemaakt. De server leest de pixels en
schrijft een nieuwe JPEG. Wat niet uit pixels bestaat, gaat dus niet mee. Vooraf leest hij de
oriëntatie, anders ligt de foto op zijn kant.

**2. Afstand vanaf het midden van de wijk.** Zou de server vanaf de echte plek meten, dan kun je vanaf
drie punten de afstand opvragen en uitrekenen waar de verkoper woont.

**3. Toestemming weigeren mag.** Geen camera: kies een foto uit de galerij (de fotokiezer van Android
heeft geen toestemming nodig). Geen locatie: kies een wijk.

**4. De cache.** Alleen de ongefilterde lijst wordt bewaard. Een gefilterde lijst zou zonder
verbinding lijken alsof dat alles is.

## Waarom deze keuzes

| Keuze | Waarom | Afgevallen |
|---|---|---|
| Foto's als bestand, naam in de database | Gevraagd in de opdracht; de database blijft klein | De bytes in de database: dan staat alles op één plek |
| `LocationManager` van Android | Werkt zonder Google Play-diensten | Fused Location Provider van Google |
| MapLibre met OpenFreeMap | Gratis, zonder sleutel | Google Maps: sleutel en betaalaccount nodig |
| Eén cirkel per wijk | Alle advertenties van een wijk hebben hetzelfde punt | Een marker per advertentie: die vallen op elkaar |
| Room met de JSON per advertentie | De cache wordt alleen in zijn geheel gelezen | Een kolom per veld |

## Vijf docentvragen

1. Ik stuur een bestand `foto.jpg` dat eigenlijk een programma is. Wat doet de server?
2. Waarom meet de server de afstand niet vanaf de exacte plek, ook niet afgerond?
3. Wat gebeurt er als de gebruiker de locatie weigert bij het plaatsen van een advertentie?
4. Waarom staat het uploaden in de ViewModel en niet in het scherm?
5. Waarom staan favorieten op de server en de keuze lijst of kaart op de telefoon?

## Antwoorden

1. Hij kijkt naar de eerste bytes en niet naar de naam. Het is geen JPEG of PNG, dus 415.
2. Ook een afgeronde afstand lekt informatie als je vaak genoeg vanaf andere punten vraagt. Vanaf het
   midden van de wijk zegt de afstand niets meer dan de wijknaam al zegt.
3. De app krijgt geen plek, zegt dat en laat de gebruiker een wijk kiezen.
4. Draai je de telefoon tijdens het uploaden, dan wordt het scherm opnieuw gemaakt, maar de ViewModel
   blijft bestaan en het uploaden loopt door.
5. Favorieten horen bij het account: op een andere telefoon wil je ze ook zien. Lijst of kaart is een
   gewoonte op dit toestel.
