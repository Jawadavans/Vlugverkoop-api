# Chat en live locatie: leren uitleggen (fase 8)

## Wat het doet

- Een koper start vanaf een advertentie een chat met de verkoper. Er is **één gesprek per koper per
  advertentie**. Alleen die twee kunnen het lezen en erin schrijven.
- In de chat kun je je **live locatie** delen: elke keer met toestemming, alleen met de chat open,
  maximaal 30 minuten, met een stopknop. Alleen de laatste positie wordt bewaard en die wordt gewist
  als het delen stopt.

## Belangrijke bestanden

| Bestand | Wat het doet |
|---|---|
| `src/.../routes/ChatRoutes.kt` | De routes van de chat; `conversationOrRespond` is de toegangscontrole |
| `src/.../repository/ChatRepository.kt` | Gesprekken en berichten |
| `src/.../routes/LiveLocationRoutes.kt` | Starten, bijwerken, stoppen en lezen van een locatie |
| `src/.../repository/LiveLocationRepository.kt` | Wist afgelopen delingen; hier staan de 30 minuten en 60 seconden |
| `android/.../ui/chat/ChatViewModel.kt` | Vraagt elke 3 seconden om nieuwe berichten (polling) |
| `android/.../ui/chat/LiveLocationViewModel.kt` | Start, stuurt elke 10 seconden en stopt |
| `android/.../ui/chat/LiveLocationBar.kt` | De toestemmingsvraag en de stopknop |

## Vier dingen om goed te snappen

**1. Toegang op één plek.** Elke chat- en locatieroute haalt eerst het gesprek op voor de ingelogde
gebruiker. Doe je niet mee, dan krijg je 404: hetzelfde antwoord als voor een gesprek dat niet bestaat.

**2. Polling met een nummer.** De app vraagt `messages?after=12`: alles na bericht 12. De server
vergrendelt de advertentie bij het opslaan, zodat berichten in volgorde zichtbaar worden en er geen
gemist wordt. De app voegt je eigen bericht niet zelf toe, maar haalt het op; anders zou een bericht
van de ander dat net eerder binnenkwam worden overgeslagen.

**3. Starten en bijwerken zijn twee verschillende verzoeken.** `POST` start en zet de eindtijd.
`PUT` werkt alleen een lopende deling bij en verlengt nooit. Zo kan een verzoek dat te laat aankomt
het delen niet opnieuw aanzetten nadat je op Stop tikte.

**4. "Alleen met de app open" controleert ook de server.** De app stopt als je de chat of de app
verlaat. Wordt de app hard afgesloten, dan kan hij niets meer sturen; daarom ziet de server een deling
na 60 seconden stilte als afgelopen. Draaien van het scherm stopt niets.

## Waarom deze keuzes

| Keuze | Waarom | Afgevallen |
|---|---|---|
| Polling elke 3 seconden | Gewone GET-verzoeken, makkelijk te testen en uit te leggen | WebSockets: een tweede soort verbinding om te beheren |
| Vaste duur van 30 minuten | Het maximum uit de opdracht; één keuze minder | Zelf een duur kiezen |
| Eén rij per persoon per gesprek, overschreven | Er ontstaat geen spoor van waar iemand was | Alle posities bewaren |
| Positie in de body, nooit in het adres | Adressen komen in logbestanden | `?latitude=...` |
| Seconden in het antwoord | Een verkeerde telefoonklok maakt niet uit | Een eindtijdstip |

## Vijf docentvragen

1. Waarom geen WebSockets?
2. Een derde gebruiker raadt het nummer van een gesprek. Wat ziet hij?
3. Je tikt op Stop, maar een `PUT` was al onderweg. Wat gebeurt er?
4. Hoe test je dat een deling na 30 minuten stopt zonder 30 minuten te wachten?
5. De exacte plek van een voertuig gaat nooit naar anderen. Waarom mag die van een persoon hier wel?

## Antwoorden

1. Voor een chat tussen twee mensen is elke 3 seconden vragen genoeg. Het is dezelfde soort route als
   de rest, met dezelfde beveiliging en tests. Nadeel: tot 3 seconden vertraging en extra verzoeken.
2. 404, net als bij een nummer dat niet bestaat. Hij leert niet eens dat het gesprek er is.
3. De `PUT` vindt geen lopende deling en geeft 409 `NOT_SHARING`. Er wordt niets opgeslagen.
4. De server krijgt een klok als parameter. De test gebruikt `MutableClock` en zet die vooruit.
5. Omdat de gebruiker er zelf, op dat moment, om vraagt en ziet dat het aan staat. Het is de enige
   uitzondering, met een maximumduur en een stopknop.
