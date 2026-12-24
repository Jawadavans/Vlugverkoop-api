# Beoordelingen en melden: leren uitleggen (fase 7)

## Wat het doet

- Na een **afgeronde** reservering kan de koper de verkoper één keer beoordelen: 1 tot 5 sterren
  en een tekst.
- Iedereen kan de beoordelingen van een verkoper lezen, ook zonder account.
- Een ingelogde gebruiker kan een advertentie of een gebruiker melden, met een reden. De melding
  wordt alleen opgeslagen; er is geen beheerscherm.

## Belangrijke bestanden

| Bestand | Wat het doet |
|---|---|
| `src/.../routes/ReviewRoutes.kt` | Controleert wie mag en wanneer |
| `src/.../repository/ReviewRepository.kt` | Slaat op en telt per verkoper |
| `src/.../repository/ReportRepository.kt` | Eén melding per persoon per doel |
| `src/.../database/Tables.kt` | `Reviews` en `Reports` |
| `android/.../ui/review/` | Formulier, verkopersscherm en meldscherm |

## Drie dingen om goed te snappen

**1. Een beoordeling verwijst alleen naar de reservering.** Wie haar schreef en over wie, volgt uit de
reservering. Er kan dus nooit staan dat iemand beoordeelt die niets heeft gekocht.

**2. Eén keer, ook bij twee tikken tegelijk.** De server vergrendelt de rij van de advertentie, kijkt of
er al een beoordeling is en voegt haar dan toe. De unieke index op `reservation_id` is het vangnet.

**3. Een gemelde advertentie blijft bestaan.** Verwijdert de verkoper haar, dan wordt ze alleen
ingetrokken. Anders is weg wat gemeld is.

## Waarom deze keuzes

| Keuze | Waarom | Afgevallen |
|---|---|---|
| Alleen na afronden | Zonder verkoop valt er niets te beoordelen | Ook na een geannuleerde reservering |
| Niet te wijzigen | Niets extra's te bouwen of uit te leggen | Wijzigen binnen een tijdje |
| Gemiddelde uitrekenen bij het opvragen | Kan niet uit de pas lopen | Een teller bij de gebruiker bijhouden |
| Eén melding per persoon per doel | Eén account kan de tabel niet vullen | Onbeperkt |

## Vijf docentvragen

1. Hoe weet de server dat iemand de koper was?
2. Kan de verkoper zichzelf een goede beoordeling geven?
3. Waarom mag je reviews lezen zonder in te loggen, en wat staat er dan niet in?
4. Wat is het nadeel van het gemiddelde bij elke aanvraag uitrekenen?
5. Iemand meldt tien keer dezelfde advertentie. Wat staat er in de database?

## Antwoorden

1. Het gebruikers-id komt uit het token. Dat moet gelijk zijn aan `buyer_id` van de reservering.
2. Niet via zijn eigen verkoop: de server geeft 403. Met een tweede account zou hij een eigen
   advertentie kunnen "kopen"; daar doet dit project niets tegen.
3. Een koper wil kijken voordat hij een account maakt. Er staat alleen de weergavenaam in, nooit een
   e-mailadres.
4. Bij heel veel beoordelingen wordt het langzaam. Voor deze grootte maakt dat niet uit.
5. Eén rij. De volgende meldingen geven ook 204, maar voegen niets toe.
