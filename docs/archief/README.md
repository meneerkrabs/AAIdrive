# Wat uit de gesloten meldingen nog bruikbaar is

Op 20 december 2026 hebben zeven Astra 6.3-agents 671 unieke nummers uit [BimmerGestalt/AAIdrive](https://github.com/BimmerGestalt/AAIdrive) beoordeeld. De eerste selectie leverde **33 voorstellen** en **72 testideeën** op. De fork bevat inmiddels gerichte wijzigingen bij 5 van die voorstellen. De overige 28 zijn geen bevestigde defecten.

## Doorgevoerd in deze fork

| Bron | Onderdeel | Wat er verandert | Regressietest |
| --- | --- | --- |
| [#590](https://github.com/BimmerGestalt/AAIdrive/issues/590) | Agenda | Ook de eerste agenda en de eerste afspraak uit de cursor worden verwerkt. Dit repareert geen ontbrekende synchronisatie door een andere app. | [CalendarProviderCursorTest](../../app/src/test/java/me/hufman/androidautoidrive/calendar/CalendarProviderCursorTest.kt) |
| [#665](https://github.com/BimmerGestalt/AAIdrive/pull/665) | Kompas | De pijl en tekst gebruiken dezelfde acht sectoren. Bij 300° staat er nu NW, bij 340° N. | [CDSMetricsTest](../../app/src/test/java/me/hufman/androidautoidrive/cds/CDSMetricsTest.kt) |
| [#292](https://github.com/BimmerGestalt/AAIdrive/pull/292) | Ramen en schuifdak | Status 2 zonder positie wordt niet meer tegelijk als gesloten en 100% open weergegeven. De bestaande kantelstand blijft apart. | [CDSMetricsTest](../../app/src/test/java/me/hufman/androidautoidrive/cds/CDSMetricsTest.kt) |
| [#128](https://github.com/BimmerGestalt/AAIdrive/pull/128) | Wachtrij | Verouderde of ongeldige rijverzoeken na inkorten of leegmaken van de lijst veroorzaken geen ongeldige uitsnede meer. | [testQueueWindowAfterShrinkAndClear](../../app/src/test/java/me/hufman/androidautoidrive/music/MusicAppTest.kt) |
| [#328](https://github.com/BimmerGestalt/AAIdrive/issues/328) | Dashboard | Na het huidige nummer is er ruimte voor maximaal 25 volgende nummers in plaats van 24. Dit is geen onbeperkte afspeellijst. | [testInstrumentClusterQueueLimits](../../app/src/test/java/me/hufman/androidautoidrive/music/MusicAppTest.kt) |

Deze tests faalden eerst op de oude code. Ze bewijzen het omschreven gedrag met testgegevens, niet dat de oorspronkelijke melder er in de auto hetzelfde resultaat mee krijgt. Het nummer verwijst naar de aanleiding. Het probleem dat bij de controle boven water kwam, kan smaller zijn dan het oorspronkelijke verzoek.

## Interessant voor een volgende versie

- **Favorieten op het dashboard ([#958](https://github.com/BimmerGestalt/AAIdrive/pull/958)).** Begin met één pagina met zelfgekozen voertuigwaarden. Sla alleen de veldkeuze op, geen ritten of locaties. Neem niet de hele oude PR over.
- **Kaart bij ontbrekende koers ([#540](https://github.com/BimmerGestalt/AAIdrive/issues/540)).** Houd de auto in het midden zolang de richting onbekend is. Toets apart dat een gemeten koers van 0° wel geldig is. Dit betreft de optionele Mapbox-variant.
- **Muziek hervatten ([#217](https://github.com/BimmerGestalt/AAIdrive/issues/217)).** Simuleer dat Spotify pas antwoordt nadat de verbinding is afgesloten. Controleer dat de oude sessie geen nieuwe callbacks meer krijgt.
- **Waze en Flitsmeister ([#768](https://github.com/BimmerGestalt/AAIdrive/issues/768), [#716](https://github.com/BimmerGestalt/AAIdrive/issues/716)).** Test een echte navigatiemelding van begin tot einde, inclusief het verwijderen van de laatste afslag. Het openen van een bestemming is geen projectie van de kaart.

## Volledige selectie per nummer

| Bron | Totaal | Voorstel | Testidee | Aanwezig | Extern | Vervallen | Onzeker |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| [Gesloten issues](issues.md) | 399 | 19 | 54 | 122 | 100 | 61 | 43 |
| [Gesloten PR’s zonder merge](gesloten-prs.md) | 39 | 4 | 2 | 8 | 0 | 25 | 0 |
| [Gemergede PR’s](gemergede-prs.md) | 233 | 10 | 16 | 199 | 0 | 7 | 1 |
| **Totaal** | **671** | 33 | 72 | 329 | 100 | 93 | 44 |

**Methode.** Momentopname van upstream `cc81d8e` en de fork vóór deze wijzigingen (`894171fc`). Per nummer zijn titel, beschrijving, laatste reacties en bij PR’s bestandsnamen samengevat. Voor kansrijke onderwerpen zijn discussies en relevante code nader bekeken. Dit is geen regel-voor-regelcontrole van alle historische patches. De groepsindeling en de GitHub-aantallen zijn gecontroleerd op ontbrekende en dubbele nummers.

**Leeswijzer.** Voorstel = mogelijke verbetering, testidee = nog te controleren gedrag, aanwezig = er lijkt al een voorziening voor te zijn, extern = afhankelijk van een ander product of een voertuig, vervallen = achterhaald of vervangen, onzeker = onvoldoende bewijs. De drie tabellen bewaren de oorspronkelijke selectie, ook voor de hierboven doorgevoerde wijzigingen. Geen upstream-issue is door deze beoordeling heropend of gesloten.
