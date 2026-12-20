# Gesloten PR’s zonder merge (39)

[Terug naar de beoordeling](README.md) · Eerste selectie op basis van de fork bij `894171fc`. Een voorstel of testidee is geen bewezen fout. De nummers verwijzen naar de oorspronkelijke bronnen.

## Voorstel (4)

| Bron | Beoordeling | Mogelijke vervolgstap |
| --- | --- | --- |
| [#958](https://github.com/BimmerGestalt/AAIdrive/pull/958) | Vaste iDrive-categorieën dwingen wisselen tussen verspreide voertuigwaarden af. | CarDetailedInfo.kt en AppSettings.kt: laat gebruikers op de telefoon een favorietenpagina samenstellen; bewaar alleen veldsleutels, geen ritgegevens. |
| [#295](https://github.com/BimmerGestalt/AAIdrive/pull/295) | De parkeerremweergave toont vaste Engelse tekst of ruwe codes zoals -127-. | CarDrivingStatsModel.kt: lokaliseer de bekende parkeerremstatussen en toon onbekend bij 127 of ontbrekende waarden; laat veiligheidslogica ongemoeid. |
| [#292](https://github.com/BimmerGestalt/AAIdrive/pull/292) | Schuifdakstatus 2 zonder positie levert tegelijk CLOSED en honderd procent op. | CDSMetrics.kt: laat parseWindowState bij status 2 zonder positie OPENED teruggeven; controleer ook kantelstand en ontbrekende status. |
| [#56](https://github.com/BimmerGestalt/AAIdrive/pull/56) | Bij gelijke beeldrechthoeken kan rijopvulling de uitgegeven kaart verbreden. | VirtualDisplayScreenCapture.kt: snijd extra bufferkolommen ook zonder schalen weg; controleer de JPEG-breedte bij een grotere rowStride. |

## Testidee (2)

| Bron | Beoordeling | Mogelijke vervolgstap |
| --- | --- | --- |
| [#163](https://github.com/BimmerGestalt/AAIdrive/pull/163) | De schermtest controleert de callback maar leest geen opeenvolgende beelden. | InstrumentedTestVirtualDisplay.kt: lees met getFrame meerdere kleurwisselingen uit en controleer dat nieuwe beelden beschikbaar blijven. |
| [#154](https://github.com/BimmerGestalt/AAIdrive/pull/154) | De bestaande conversietest gebruikt een beschikbaar pictogram en geen actieparameters. | GenericMusicAppControllerTest.kt: simuleer een ontbrekend pictogram en controleer dat actie-ID, naam en extras behouden blijven. |

## Aanwezig (8)

| Bron | Beoordeling |
| --- | --- |
| [#804](https://github.com/BimmerGestalt/AAIdrive/pull/804) | De bestaande Gradle-optie SEND_UNSIGNED_RESOURCES maakt een aparte bouwvariant overbodig. |
| [#705](https://github.com/BimmerGestalt/AAIdrive/pull/705) | Het sportoverzicht bevat al koppel, toerental, temperaturen en versnelling. |
| [#290](https://github.com/BimmerGestalt/AAIdrive/pull/290) | De welkomstschermen voor afhankelijkheden, muziek en meldingen bestaan inmiddels. |
| [#289](https://github.com/BimmerGestalt/AAIdrive/pull/289) | WelcomeActivity en de afzonderlijke introductiefragmenten staan al in de fork. |
| [#183](https://github.com/BimmerGestalt/AAIdrive/pull/183) | Algemeen Zweeds staat in values-sv, niet uitsluitend onder Zweden. |
| [#33](https://github.com/BimmerGestalt/AAIdrive/pull/33) | Portugese en Spaanse teksten staan inmiddels in afzonderlijke Android-taalmappen. |
| [#24](https://github.com/BimmerGestalt/AAIdrive/pull/24) | De mediasessieconversie past al leesbare actienamen toe voor Spotify en Rocket Player. |
| [#17](https://github.com/BimmerGestalt/AAIdrive/pull/17) | formatCustomActionDisplay gebruikt taalresources en kopieert acties zonder het origineel te wijzigen. |

## Vervallen (25)

| Bron | Beoordeling |
| --- | --- |
| [#843](https://github.com/BimmerGestalt/AAIdrive/pull/843) | Per ongeluk ingediend diagram zonder wijziging aan de verbindingslogica. |
| [#564](https://github.com/BimmerGestalt/AAIdrive/pull/564) | Twee Russische tekstregels moesten opnieuw op de hoofdbranch worden gebaseerd. |
| [#501](https://github.com/BimmerGestalt/AAIdrive/pull/501) | Russische vertaalupdate gesloten om de Crowdin-branch opnieuw te synchroniseren. |
| [#445](https://github.com/BimmerGestalt/AAIdrive/pull/445) | Projectbrede herformattering strandde op tabinspringing, pluginproblemen en latere bestandsconflicten. |
| [#401](https://github.com/BimmerGestalt/AAIdrive/pull/401) | Workflowproef voor Codecov bij vertaalverzoeken, zonder wijziging aan de app. |
| [#397](https://github.com/BimmerGestalt/AAIdrive/pull/397) | Vertalingen in vijf talen dienden als proef voor GitHub Actions. |
| [#376](https://github.com/BimmerGestalt/AAIdrive/pull/376) | Eén Spaanse tekstregel diende als proef zonder gemeld vertaalprobleem. |
| [#321](https://github.com/BimmerGestalt/AAIdrive/pull/321) | Hongaarse en Russische wijzigingen vereisten een nieuwe basisversie. |
| [#294](https://github.com/BimmerGestalt/AAIdrive/pull/294) | Vertaalronde gesloten voor hersynchronisatie met de afzonderlijke Poolse bijdrage. |
| [#271](https://github.com/BimmerGestalt/AAIdrive/pull/271) | Eén Italiaanse regel vervangen zonder aanwijzing voor een actueel tekstprobleem. |
| [#265](https://github.com/BimmerGestalt/AAIdrive/pull/265) | Kleine vertaalronde over twaalf bestanden zonder benoemde ontbrekende tekstsleutels. |
| [#246](https://github.com/BimmerGestalt/AAIdrive/pull/246) | Vier Zweedse regels toegevoegd zonder beschrijving van een resterend vertaalprobleem. |
| [#223](https://github.com/BimmerGestalt/AAIdrive/pull/223) | Japanse import vereiste herbasering; de fork bevat inmiddels values-ja. |
| [#171](https://github.com/BimmerGestalt/AAIdrive/pull/171) | Voornamelijk verwijderde vertaalregels zonder concreet gemeld probleem met taalkeuze. |
| [#169](https://github.com/BimmerGestalt/AAIdrive/pull/169) | Omvangrijke vertaalronde zonder gespecificeerde fouten in de huidige appteksten. |
| [#168](https://github.com/BimmerGestalt/AAIdrive/pull/168) | Tien taalbestanden herzien zonder afzonderlijk beschreven vertaalfout of functiewijziging. |
| [#159](https://github.com/BimmerGestalt/AAIdrive/pull/159) | Poolse bijdrage bevatte uitsluitend verwijderingen en raakte ook de schermopnamecode. |
| [#151](https://github.com/BimmerGestalt/AAIdrive/pull/151) | Oude Crowdin-ronde verwijderde vooral regels zonder specifieke vertaalfout te benoemen. |
| [#145](https://github.com/BimmerGestalt/AAIdrive/pull/145) | Poolse en Russische tekstvervangingen zonder aanwijzing voor een actuele regressie. |
| [#135](https://github.com/BimmerGestalt/AAIdrive/pull/135) | De herschreven README onderscheidt Connected Apps inmiddels expliciet van Android Auto-projectie. |
| [#120](https://github.com/BimmerGestalt/AAIdrive/pull/120) | Tekstvervangingen in negen taalbestanden zonder beschreven probleem met de weergave. |
| [#117](https://github.com/BimmerGestalt/AAIdrive/pull/117) | Leeg vertaalverzoek zonder gewijzigde bestanden, toevoegingen of verwijderingen. |
| [#115](https://github.com/BimmerGestalt/AAIdrive/pull/115) | Historische meertalige import zonder concrete aanwijzing welke vertalingen nu ontbreken. |
| [#114](https://github.com/BimmerGestalt/AAIdrive/pull/114) | Gemengde regionale en taalgebonden mappen passen niet bij de huidige bronstructuur. |
| [#112](https://github.com/BimmerGestalt/AAIdrive/pull/112) | Taalmappen stonden buiten de huidige Android-resourcemap van de app. |
