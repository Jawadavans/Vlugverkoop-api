# Afronden: leren uitleggen (fase 9)

## Wat het doet

Fase 9 voegt niets nieuws toe voor de gebruiker. Het zorgt dat iemand anders het project kan
begrijpen, starten en controleren: diagrammen, een README, een demo-draaiboek en een laatste
controle van alle tests.

## Belangrijke bestanden

| Bestand | Wat het doet |
|---|---|
| `docs/diagrams.md` | Klassendiagrammen en de ERD van alle 16 tabellen |
| `docs/reservations.md` | Sequence diagram: twee keer accepteren op hetzelfde moment |
| `README.md` | Server en app vanaf nul starten |
| `docs/demo-script.md` en `demo-seller.http` | De demo van 10 minuten; het bestand speelt de tweede persoon |
| `src/.../database/Tables.kt` | De bron van de ERD |
| `android/app/src/test/...` | Unit-tests van de app (zonder emulator) |
| `android/app/src/androidTest/...` | UI-tests (op de emulator) |

## Drie dingen om goed te snappen

**1. Drie soorten tests in dit project.**
De servertests roepen de routes echt aan, met een database in het geheugen, een nagebootste PDOK en
een klok die de test zelf vooruit zet. De unit-tests van de app testen een ViewModel met een nep
repository: geen netwerk, geen scherm. De UI-tests zetten een scherm op de emulator en tikken erop.

**2. Waarom een repository een interface is.** De ViewModel kent alleen `ChatRepository`. In de app is
dat `ApiChatRepository`, in een test `FakeChats`. Daardoor kun je testen wat er op het scherm komt als
de server iets weigert, zonder server.

**3. Vertalingen worden door de computer bewaakt.** Elke tekst staat in `values/strings.xml` (Engels)
en `values-nl/strings.xml` (Nederlands). `lintDebug` faalt als er een vertaling ontbreekt of als er
een tekst vast in een scherm staat.

## Waarom deze keuzes

| Keuze | Waarom | Afgevallen |
|---|---|---|
| Diagrammen in Mermaid, als tekst in Git | Je ziet in een commit wat er veranderde, en GitHub tekent ze | Plaatjes uit een tekenprogramma: verouderen ongemerkt |
| Een paar kleine klassendiagrammen | Elk past op één scherm en is uit te leggen | Eén groot diagram met alle klassen |
| De tweede persoon in de demo via een `.http`-bestand | Eén emulator is genoeg en het gaat snel | Twee emulators: zwaar voor een laptop |

## Vijf docentvragen

1. Wat is het verschil tussen een unit-test en een UI-test in deze app?
2. Hoe weet je dat de ERD klopt met de code?
3. Waarom gebruiken de tests niet de echte PDOK-dienst?
4. In het sequence diagram krijgt de tweede `INVALID_STATE`. Wanneer krijg je `CHANGED`?
5. Een teamgenoot start de server en hij stopt meteen. Wat is de meest waarschijnlijke oorzaak?

## Antwoorden

1. Een unit-test draait op je computer en test een ViewModel of functie met een nep repository. Een
   UI-test draait op de emulator en controleert wat er op het scherm staat en wat een tik doet.
2. Hij is gemaakt uit `Tables.kt` en daar tabel voor tabel en kolom voor kolom mee vergeleken. Er is
   geen test die dat blijft bewaken: verandert een tabel, dan moet je de ERD zelf aanpassen.
3. Dan zouden ze afhangen van internet en van gegevens die wij niet beheren, en belasten we een
   openbare dienst. Een nagebootste client geeft altijd hetzelfde antwoord, ook "niet bereikbaar".
4. Als je actie op zich nog wel mag, maar de versie oud is. Voorbeeld: de verkoper heeft geaccepteerd
   en de koper annuleert vanaf een oud scherm. Annuleren mag bij `ACCEPTED`, maar de koper had de
   acceptatie nog niet gezien.
5. `JWT_SECRET` ontbreekt of is korter dan 32 tekens. Het `.env`-bestand wordt niet vanzelf gelezen.
   Een andere mogelijkheid: een database van een oudere versie; dan eenmaal starten met
   `database.reset`.
