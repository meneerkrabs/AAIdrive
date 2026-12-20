# Gesloten issues (399)

[Terug naar de beoordeling](README.md) · Eerste selectie op basis van de fork bij `894171fc`. Een voorstel of testidee is geen bewezen fout. De nummers verwijzen naar de oorspronkelijke bronnen.

## Voorstel (19)

| Bron | Beoordeling | Mogelijke vervolgstap |
| --- | --- | --- |
| [#935](https://github.com/BimmerGestalt/AAIdrive/issues/935) | De assistentlijst zoekt alleen VOICE_COMMAND, terwijl starten drie acties ondersteunt. | AssistantControllerAndroid.kt en app/src/main/AndroidManifest.xml: zoek ook toegankelijke handsfree- en ASSIST-handlers, dedupliceer per pakket en toets spraakondersteuning afzonderlijk. |
| [#903](https://github.com/BimmerGestalt/AAIdrive/issues/903) | De wizard noemt het koppelmenu maar niet het vernieuwen van voertuigservices. | ConnectionTipsModel.kt: vermeld bij ontbrekende BMW Apps de optionele serviceverversing in iDrive, zonder abonnementsadvies. |
| [#877](https://github.com/BimmerGestalt/AAIdrive/issues/877) | Spotify-toestemming lukte in gesplitst scherm; stille aanvragen missen gerichte hulp. | PermissionsController.kt en MusicPermissionsFragment.kt: toon bij uitblijvend antwoord een tijdelijke tip om Spotify ernaast te openen. |
| [#844](https://github.com/BimmerGestalt/AAIdrive/issues/844) | Ontbrekend remsignaal kan als niet remmen verschijnen; bitbetekenissen blijven onzeker. | CarDetailedInfo.kt: toon bij ontbrekend brakeContact een neutrale onbekendmelding, behoud afzonderlijke parkeerremindicatie. |
| [#825](https://github.com/BimmerGestalt/AAIdrive/issues/825) | App Remote-time-out krijgt geen gerichte uitleg naast geslaagde webautorisatie. | PermissionsModel.kt: herken time-outs, adviseer Spotify vooraan te openen en behoud de afzonderlijke zoekstatus. |
| [#707](https://github.com/BimmerGestalt/AAIdrive/issues/707) | Navigatie kiest de voorkeurskaart ook wanneer de kaartdienst uitstaat. | NavigationStatusModel.kt en NavigationTrigger.kt: controleer ENABLED_MAPS vóór verzending, toon bij uitgeschakelde voorkeurskaart een activeringshint en test beide kaartvarianten. |
| [#666](https://github.com/BimmerGestalt/AAIdrive/issues/666) | Na mislukte clusterupdate kan de stuurwielkeuze een nieuwe wachtrij aanspreken. | GlobalMetadata.kt: verwerp rijselecties na IOException en probeer dezelfde wachtrij opnieuw bij de volgende redraw. |
| [#624](https://github.com/BimmerGestalt/AAIdrive/issues/624) | Mapbox corrigeert ID4-koers, maar de Google-variant schakelt die correctie uit. | app/src/gmap/java/me/hufman/androidautoidrive/carapp/maps/MapAppService.kt: geef isId4 door aan CdsLocationProvider; vergelijk beide kaartvarianten met dezelfde koersinvoer. |
| [#590](https://github.com/BimmerGestalt/AAIdrive/issues/590) | Beide cursorlussen slaan de eerste agenda of afspraak over. | CalendarProvider.kt: verwijder de dubbele cursorstap; test nul, één en meerdere rijen met beide zichtbaarheidsinstellingen. |
| [#540](https://github.com/BimmerGestalt/AAIdrive/issues/540) | Zonder geldige koers berekent Mapbox alsnog een noordwaartse cameraverschuiving. | MapboxController.kt: centreer beide camerapaden bij ontbrekende koers; onderscheid geldige nul graden van geen koers. |
| [#456](https://github.com/BimmerGestalt/AAIdrive/issues/456) | Onleesbare meldingsiconen laten een lege kolom achter in de iDrive-lijst. | NotificationListView.kt: gebruik bij ontbrekend pictogram een lokaal standaardicoon zonder ruimere pakketinzage. |
| [#425](https://github.com/BimmerGestalt/AAIdrive/issues/425) | Het tijdsfilter van 500 ms kan de laatste sleepstand weggooien. | PlaybackView.kt: verwerk de laatste geldige positie na de wachttijd en annuleer bij nummerwissel of focusverlies. |
| [#328](https://github.com/BimmerGestalt/AAIdrive/issues/328) | De exclusieve bovengrens toont maximaal 24 volgende nummers in plaats van 25. | GlobalMetadata.kt: corrigeer de eindindex in prepareQueue; test begin, midden en einde zonder skipacties mee te tellen. |
| [#305](https://github.com/BimmerGestalt/AAIdrive/issues/305) | Een verbonden auto en aanwezige A2DP-uitgang bewijzen niet welke audiobron actief is. | MusicAppService.kt: maak automatisch maximaliseren optioneel en standaard uit; wijzig niets bij onzekere uitvoer en annuleer uitgestelde pogingen na succes of stoppen. |
| [#217](https://github.com/BimmerGestalt/AAIdrive/issues/217) | Na disconnect kan een laat gekoppelde Spotify-controller alsnog callbacks activeren. | CombinedMusicAppController.kt: markeer de sessie als gesloten, sluit late controllers direct en test dat geen ontdekking of abonnement meer start. |
| [#138](https://github.com/BimmerGestalt/AAIdrive/issues/138) | Lege Spotify-afbeeldingsadressen passeren beide controles en bereiken alsnog de afbeeldingsdienst. | SpotifyMusicMetadata.kt: behandel lege of blanco URI’s als afwezig; test dat getCoverArt uitblijft tot een geldige URI verschijnt. |
| [#52](https://github.com/BimmerGestalt/AAIdrive/issues/52) | Bij geweigerde toegang logt het detailscherm de volledige URI van de meldingsbijlage. | DetailsView.kt: log alleen de foutklasse zonder URI of uitzonderingsbericht; behoud tekst en verberg de afbeelding. |
| [#42](https://github.com/BimmerGestalt/AAIdrive/issues/42) | Mapbox onderdrukt aanwijzingen buiten de route maar herberekent niet automatisch. | RouteProgress.kt en MapboxNavController.kt: onderscheid blijvende afwijking van ambiguïteit; begrens herberekeningen en behoud de route bij fouten. |
| [#9](https://github.com/BimmerGestalt/AAIdrive/issues/9) | Google Places hergebruikt een verbruikte zoeksessie totdat de tijdslimiet verstrijkt. | GMapsPlaceSearch.kt: vernieuw het token na detailopvraag; controleer twee opeenvolgende zoek- en keuzerondes in GMapsPlaceSearchTest.kt. |

## Testidee (54)

| Bron | Beoordeling | Mogelijke vervolgstap |
| --- | --- | --- |
| [#943](https://github.com/BimmerGestalt/AAIdrive/issues/943) | One UI 8.5 liet versie 1.4.3 crashen, de nightly startte wel. | NavHostActivity.kt: controleer koude start op S24 na installatie en upgrade, zonder autoverbinding. |
| [#930](https://github.com/BimmerGestalt/AAIdrive/issues/930) | Spotify blijft verbinden zonder toestemmingsvenster; gelijktijdige zichtbaarheid hielp ook hier. | PermissionsModelTest.kt: simuleer uitblijvende callback en late toestemming; wis de wachthint bij succes. |
| [#918](https://github.com/BimmerGestalt/AAIdrive/issues/918) | ID5 rapporteert de ruwe koers tegengesteld aan de Android-kaartrotatie. | CdsLocationProviderTest.kt: controleer dat 74,5313 graden op ID5 als Android-bearing 285,4687 geeft. |
| [#905](https://github.com/BimmerGestalt/AAIdrive/issues/905) | Android 16-bèta hielp destijds, huidige Pixel-opstart blijft onbevestigd. | WelcomeActivity.kt: controleer koude eerste start en herstart op Pixel 10 Pro zonder afsluiten. |
| [#895](https://github.com/BimmerGestalt/AAIdrive/issues/895) | USB werkte zonder Bluetooth op Samsung na keuze van My BMW. | ConnectionWizardTest.kt: controleer USB zonder Bluetooth vóór en na tunnelopbouw. |
| [#883](https://github.com/BimmerGestalt/AAIdrive/issues/883) | Gewone shuffle werkte, maar Smart Shuffle herstartte dezelfde volgorde. | SpotifyAppController.kt: vergelijk op ID6 de gekozen dashboardrij met het gespeelde nummer in beide modi. |
| [#859](https://github.com/BimmerGestalt/AAIdrive/issues/859) | Werkende afspeelknoppen bewijzen niet dat Spotify bibliotheektoegang heeft verleend. | PermissionsModel.kt: simuleer mislukte toestemming gevolgd door succes; controleer vinkje en verdwenen foutmelding. |
| [#840](https://github.com/BimmerGestalt/AAIdrive/issues/840) | Expliciete Spotify-toestemming ontbrak, maar de interface suggereert specifiek geblokkeerde achtergrondwerking. | PermissionsModelTest.kt: simuleer expliciete autorisatievraag en controleer herstel na succesvolle App Remote-verbinding. |
| [#824](https://github.com/BimmerGestalt/AAIdrive/issues/824) | Na opnieuw inloggen verscheen de Spotify-toestemmingsvraag pas veel later. | PermissionsModel.kt: controleer na heraanmelding dat App Remote en webtoegang afzonderlijk worden bijgewerkt. |
| [#823](https://github.com/BimmerGestalt/AAIdrive/issues/823) | Bij NBT beïnvloedde de aansluitvolgorde het herstel na loskoppelen van USB. | ConnectionRecoveryTest.kt: simuleer USB vóór en na iDrive-start en opnieuw aansluiten; controleer begrensde detectie zonder herstartlus. |
| [#813](https://github.com/BimmerGestalt/AAIdrive/issues/813) | Herstel vereiste gegevens wissen; verwijderde tijdelijke favorietenlijst verdient afzonderlijke dekking. | SpotifyMusicAppControllerTest.kt: simuleer verdwenen lijst bij bewaarde ID; overschrijf geen naamgenoot en publiceer geen ongeldige indices. |
| [#812](https://github.com/BimmerGestalt/AAIdrive/issues/812) | Na abrupt uitschakelen leek de geïnstalleerde MINI-app tijdelijk onvindbaar. | DependencyInfoModelTest.kt: simuleer eerst ontbrekende en daarna beschikbare MINI-service; controleer statusherstel zonder gegevenswissen. |
| [#777](https://github.com/BimmerGestalt/AAIdrive/issues/777) | Ontbrekende hoes bij bronwisseling verschilt van vertraagd binnenkomende albumkunst. | MusicAppTest.kt: wissel van Spotify met hoes naar BBC zonder afbeelding; controleer dat beide beeldformaten de oude hoes wissen. |
| [#771](https://github.com/BimmerGestalt/AAIdrive/issues/771) | Spotify-hoes verscheen pas na terugschakelen; vertraagde beeldlevering blijft relevant. | SpotifyMusicAppControllerTest.kt: lever hoes A na nummer B; controleer dat uitsluitend B zichtbaar blijft. |
| [#758](https://github.com/BimmerGestalt/AAIdrive/issues/758) | Bij schermuitschakeling liep audio door maar bevroren bediening en metadata. | BackgroundInterruptionDetection.kt: vergelijk stilstaand met scherm aan en uit of timeronderbreking, tunnelverlies en stilstaande metadata samenvallen. |
| [#748](https://github.com/BimmerGestalt/AAIdrive/issues/748) | Spotify zoeken herstelde na appwissel vanuit een parkeergarage zonder bereik. | SpotifyMusicAppControllerTest.kt: simuleer offline start en herverbinding; controleer bladeren zonder nieuwe toestemming. |
| [#723](https://github.com/BimmerGestalt/AAIdrive/issues/723) | ID4-snelkoppeling opende voertuiggegevens in plaats van de gekozen muziekapp. | MusicApp.kt: controleer geparkeerd op ID4 na voertuigdetails of de Spotify-snelkoppeling Audioplayer opent. |
| [#706](https://github.com/BimmerGestalt/AAIdrive/issues/706) | Samsung beperkte beide apps ondanks plaatsing op de uitzonderingslijst voor slaapstand. | ConnectionTipsModel.kt: controleer op vergrendelde S23 afzonderlijke batterijadviezen voor AAIdrive en My BMW. |
| [#694](https://github.com/BimmerGestalt/AAIdrive/issues/694) | Regionale installatie werd pas na de eerste schermopbouw herkend. | DependencyInfoModelTest.kt: simuleer late detectie van ROW bij Amerikaanse taalinstelling; installatieadvies moet verdwijnen. |
| [#687](https://github.com/BimmerGestalt/AAIdrive/issues/687) | Doelversie 36 en meldingspermissie staan ingesteld; weigering blijft een apart scenario. | MainService.kt: weiger POST_NOTIFICATIONS op Android 13 en controleer servicestart en verbindingsopbouw afzonderlijk. |
| [#662](https://github.com/BimmerGestalt/AAIdrive/issues/662) | De pauzedetector gebruikt systeemkloktijd; een kloksprong kan een pauze nabootsen. | BackgroundInterruptionDetectionTest.kt: simuleer een klokcorrectie zonder onderbreking en onderscheid die van een echte vertraagde callback. |
| [#632](https://github.com/BimmerGestalt/AAIdrive/issues/632) | NBTevo ID5 meldde ongebruikte beeldruimte, ook met gesplitst scherm. | MapAppMode.kt: vergelijk gemelde en zichtbare kaartafmetingen op NBTevo; behoud de EntryEvo-begrenzing. |
| [#594](https://github.com/BimmerGestalt/AAIdrive/issues/594) | Een laadpunt kan als navigatiedoel binnenkomen zonder volledige EV-routeondersteuning. | NavigationParserTest.kt: controleer een synthetische geo-intent met laadpuntnaam en behoud van beide coördinaten. |
| [#589](https://github.com/BimmerGestalt/AAIdrive/issues/589) | Losse installatiestatussen dekken een vertraagde My BMW-detectie na herstart onvoldoende. | DependencyInfoModelTest.kt: laat dezelfde instantie van onbekend naar My BMW geïnstalleerd gaan; installatieadvies moet verdwijnen. |
| [#580](https://github.com/BimmerGestalt/AAIdrive/issues/580) | Historische schermcorrectie moet samengaan met recentere beperkingen voor EntryEvo ID5. | MapConnectionGuardTest.kt: simuleer gemelde 800x480 en controleer veilige kaartbreedte zonder breedbeeldoptie. |
| [#538](https://github.com/BimmerGestalt/AAIdrive/issues/538) | Naast kaartafmetingen meldde de discussie vastlopers bij gelijktijdige muziekweergave op EntryEvo. | MapAppMode.kt: controleer stilstaand op EntryEvo_ID5 met muziek en smalle kaart of bediening blijft reageren. |
| [#514](https://github.com/BimmerGestalt/AAIdrive/issues/514) | Het tijdelijke iDrive-meldingencentrum en de AAIdrive-lijst hebben verschillende bewaartermijnen. | NotificationAppTest.kt: laat PopupAutoCloser aflopen en controleer dat de actieve telefoonmelding in de AAIdrive-lijst blijft. |
| [#507](https://github.com/BimmerGestalt/AAIdrive/issues/507) | ID4 kon na datumselectie nog een lege dagweergave tonen. | CalendarDayView.kt: controleer op ID4 één afspraak met correct pictogram en daarna twee overlappende afspraken. |
| [#465](https://github.com/BimmerGestalt/AAIdrive/issues/465) | Herverbinden en daarna de telefooninterface openen veroorzaakte een callbacklus. | MainService.kt: simuleer verbinden, loskoppelen, herverbinden en schermopening; controleer dat combinedCallback tot rust komt. |
| [#459](https://github.com/BimmerGestalt/AAIdrive/issues/459) | Amazon Music leverde ander hoesgedrag bij losse nummers dan bij afspeellijsten. | PlaybackView.kt: vergelijk hetzelfde nummer los en via playlist; controleer late hoes en verwijdering van vorige hoes. |
| [#458](https://github.com/BimmerGestalt/AAIdrive/issues/458) | Amazon-hoesweergave hing volgens de melding af van de initiële automodus. | PlaybackView.kt: vergelijk dezelfde afspeellijst met automodus vóór en na verbinden; controleer geleverde afbeelding en hertekening apart. |
| [#438](https://github.com/BimmerGestalt/AAIdrive/issues/438) | Na korte MINI-stop leek de tunnel actief terwijl appmodules ontbraken. | MainService.kt: hervat rond de afsluittermijn; controleer dat muziek en meldingen elk eenmaal starten. |
| [#407](https://github.com/BimmerGestalt/AAIdrive/issues/407) | Browserdetectie staat in het manifest, maar ontbrekende browsers verdienen regressiedekking. | SpotifyAuthorizationActivity.kt: controleer op API 30 met en zonder geschikte browser dat aanmelden niet crasht. |
| [#396](https://github.com/BimmerGestalt/AAIdrive/issues/396) | Sluiten van voertuiginformatie mag andere CDS-abonnees geen updates kosten. | CDSLiveData.kt: verwijder de schermobserver en controleer dat een tweede abonnee nieuwe meetwaarden ontvangt. |
| [#353](https://github.com/BimmerGestalt/AAIdrive/issues/353) | De shuffleknop deelt een navigatiedoel met Acties in de andere spelerweergave. | MusicAppTest.kt: activeer shuffle via RHMI in beide layouts; verwacht één omschakeling zonder overgang naar Acties. |
| [#330](https://github.com/BimmerGestalt/AAIdrive/issues/330) | Na radioselectie kon Spotify de Bluetooth-audiocontext niet altijd herwinnen. | AVContextTest.kt: wissel van Spotify naar radio en terug; controleer hernieuwde contextaanvraag vóór afspelen. |
| [#291](https://github.com/BimmerGestalt/AAIdrive/issues/291) | Opeenvolgende onbeschikbare nummers verschoven selectie op zowel middenscherm als instrumentenpaneel. | SpotifyMusicAppControllerTest.kt: controleer na drie onbeschikbare nummers dat de gekozen rij de juiste track start. |
| [#285](https://github.com/BimmerGestalt/AAIdrive/issues/285) | Google valideert sleutels; ontbrekende Spotify-configuratie verbergt ook bij installatie de bediening. | PermissionsModelTest.kt: onderscheid geïnstalleerde Spotify zonder clientconfiguratie van ontbrekende app; controleer uitleg zonder sleutelwaarden. |
| [#275](https://github.com/BimmerGestalt/AAIdrive/issues/275) | De Media-sneltoets kan dezelfde Spotify-ingang activeren als bewuste appkeuze. | ContextTrackerTest.kt: vergelijk snelle Media-terugkeer met expliciete Spotify-keuze na Simple Radio. |
| [#245](https://github.com/BimmerGestalt/AAIdrive/issues/245) | Bij uitgeschakeld scherm verschoof de positie zonder scherpe nieuwe kaarttegels. | GMapsController.kt: simuleer op de testbank beweging over een tegelgrens met scherm uit; controleer positie en tegelverversing afzonderlijk. |
| [#228](https://github.com/BimmerGestalt/AAIdrive/issues/228) | Voortijdig afgebroken voorlezen verdient controle bij wisselende meldingen en pop-ups. | ReadoutControllerTest.kt: controleer dat sluiten van een pop-up niet onbedoeld actieve spraak stopt. |
| [#214](https://github.com/BimmerGestalt/AAIdrive/issues/214) | Snel wisselen tijdens initialisatie kon een dubbele RHMI-aanmelding veroorzaken. | CarAppService.kt: blokkeer onCarStart, schakel uit en in; eis afsluiting vóór één nieuwe aanmelding. |
| [#195](https://github.com/BimmerGestalt/AAIdrive/issues/195) | Offline starten met geautoriseerde Spotify-webtoegang veroorzaakte eerder volledige verbindingsuitval. | SpotifyWebApiTest.kt: simuleer netwerkfout bij initialisatie; behoud autorisatie en laat later opnieuw verbinden. |
| [#173](https://github.com/BimmerGestalt/AAIdrive/issues/173) | Gelijktijdige Spotify-verbindingen waren problematisch; één gedeelde instantie hielp niet overtuigend. | SpotifyMusicAppControllerTest.kt: sluit een parallelle detectiesessie; actieve bediening moet verbonden blijven. |
| [#140](https://github.com/BimmerGestalt/AAIdrive/issues/140) | Tekstrichting en voorleestaal kunnen verschillen bij een emoji vooraan. | UnicodeCleaner.kt: controleer eindleestekens bij RTL-tekst en vergelijk geparkeerd de voorleestaal met en zonder beginemoji. |
| [#131](https://github.com/BimmerGestalt/AAIdrive/issues/131) | De fork verwerkt Google Maps-meldingen, maar dat garandeert geen actuele afslaggegevens. | NotificationParser.kt: simuleer opeenvolgende navigatiemeldingen met dezelfde sleutel; controleer vernieuwde afstand zonder extra pop-up. |
| [#110](https://github.com/BimmerGestalt/AAIdrive/issues/110) | Audioboekspeler verving bij afspelen de mediasessie; ook meldingstoegang kon ontbreken. | MusicSessions.kt: simuleer sessievervanging binnen hetzelfde pakket en controleer bediening via de nieuwe sessie. |
| [#96](https://github.com/BimmerGestalt/AAIdrive/issues/96) | Historisch ontbraken oudere podcastafleveringen en startte selectie de verkeerde aflevering. | SpotifyAppController.kt: simuleer meerdere podcastpagina’s en controleer selectie van een aflevering op de laatste pagina. |
| [#82](https://github.com/BimmerGestalt/AAIdrive/issues/82) | Automatische overname van Bluetooth-weergave kan concurreren met een expliciete appkeuze. | AVContextTest.kt: laat app A spelen, kies B en controleer dat vertraagde contextverlening B activeert. |
| [#71](https://github.com/BimmerGestalt/AAIdrive/issues/71) | Herverbinding na actieve audiocontext kon nieuwe afspeelbediening onbruikbaar maken. | AVContextTest.kt: simuleer verbreken en herverbinden; controleer dat alleen de nieuwe context afspeelcommando’s verwerkt. |
| [#50](https://github.com/BimmerGestalt/AAIdrive/issues/50) | De bestaande breedbeeldcontrole gebruikt 1280×480, niet het gemelde 1440×540-scherm. | FullImageViewTest.kt: simuleer 1440×540 en controleer dat beeldcomponent en opnamevenster dezelfde zichtbare afmetingen gebruiken. |
| [#20](https://github.com/BimmerGestalt/AAIdrive/issues/20) | Tijdelijk wisbare mediameldingen kunnen bij nummerwissels onbedoeld aandacht vragen. | NotificationUpdaterTest.kt: vervang wisbare MediaStyle direct door doorlopende melding; verwacht geen pop-up. |
| [#10](https://github.com/BimmerGestalt/AAIdrive/issues/10) | Historische Etch-vertraging trad op bij gelijktijdige focuswissels en spelerupdates. | RHMIApplicationEtchBackgroundTest.kt: vertraag een modelantwoord tijdens een focuswissel en controleer dat volgende updates niet blokkeren. |
| [#7](https://github.com/BimmerGestalt/AAIdrive/issues/7) | DetailsView verstuurt meldingstekst als één rij; regelafbreking blijft schermgebonden. | DetailsView.kt: controleer geparkeerd lange woorden en expliciete regeleinden op smalle schermen onder de tekstlimiet. |

## Aanwezig (122)

| Bron | Beoordeling |
| --- | --- |
| [#913](https://github.com/BimmerGestalt/AAIdrive/issues/913) | MapTestingFragment en MapTestingService bieden al een Mapbox-test zonder auto. |
| [#878](https://github.com/BimmerGestalt/AAIdrive/issues/878) | Bestaande audiotip verwijst bij ontbrekende USB-audio naar Bluetooth als muziekbron. |
| [#874](https://github.com/BimmerGestalt/AAIdrive/issues/874) | MusicAppMode ondersteunt geforceerde Spotify-layout zonder installatie op geschikte systemen. |
| [#864](https://github.com/BimmerGestalt/AAIdrive/issues/864) | NavIntentActivity verwerkt gedeelde Google Maps-bestemmingen tijdens een actieve autoverbinding. |
| [#849](https://github.com/BimmerGestalt/AAIdrive/issues/849) | De verbindingswizard adviseert voor MINI al toegang tot apparaten in de buurt. |
| [#830](https://github.com/BimmerGestalt/AAIdrive/issues/830) | Voor My BMW bestaan al machtigingsadvies en tips over achtergrondgebruik. |
| [#806](https://github.com/BimmerGestalt/AAIdrive/issues/806) | De muziekinstellingen adviseren achtergrondtoegang wanneer zichtbare apps niet starten. |
| [#805](https://github.com/BimmerGestalt/AAIdrive/issues/805) | De wizard controleert inmiddels meer dan alleen aanmelding bij My BMW. |
| [#790](https://github.com/BimmerGestalt/AAIdrive/issues/790) | Verbindingswizard wijst al op ontbrekende apparaattoegang voor My BMW. |
| [#789](https://github.com/BimmerGestalt/AAIdrive/issues/789) | Verbindingswizard wijst al op ontbrekende apparaatrechten van My BMW. |
| [#787](https://github.com/BimmerGestalt/AAIdrive/issues/787) | De wizard controleert al toegang tot apparaten in de buurt voor MINI. |
| [#780](https://github.com/BimmerGestalt/AAIdrive/issues/780) | Wizard behandelt ontbrekende Bluetooth Apps en rechten voor apparaten in de buurt. |
| [#776](https://github.com/BimmerGestalt/AAIdrive/issues/776) | Geforceerde Spotify-indeling maakte zijschermhoezen ook voor Yandex Music zichtbaar. |
| [#774](https://github.com/BimmerGestalt/AAIdrive/issues/774) | De MINI-wizard geeft al gerichte uitleg over de benodigde Bluetooth-toestemming. |
| [#765](https://github.com/BimmerGestalt/AAIdrive/issues/765) | De extra klimaatwaarden staan achter de geavanceerde voertuiginformatie. |
| [#760](https://github.com/BimmerGestalt/AAIdrive/issues/760) | CarInfoApp en CarDetailedView tonen voertuiggegevens rechtstreeks op het autoscherm. |
| [#759](https://github.com/BimmerGestalt/AAIdrive/issues/759) | MINI-machtigingen en achtergrondtoegang voor muziekapps komen al in de interface terug. |
| [#757](https://github.com/BimmerGestalt/AAIdrive/issues/757) | Wizard behandelt het Apps-profiel en achtergronduitvoering al als afzonderlijke stappen. |
| [#755](https://github.com/BimmerGestalt/AAIdrive/issues/755) | De verbindingswizard controleert My BMW-toegang tot apparaten in de buurt. |
| [#747](https://github.com/BimmerGestalt/AAIdrive/issues/747) | Extra voertuiggegevens staan achter de bestaande instelling voor geavanceerde opties. |
| [#704](https://github.com/BimmerGestalt/AAIdrive/issues/704) | Installatiedetectie van My BMW werd gecorrigeerd, los van de daadwerkelijke verbinding. |
| [#696](https://github.com/BimmerGestalt/AAIdrive/issues/696) | CarInfoApp en CarDetailedView bieden bestaande voorbeelden van een native voertuiginterface. |
| [#678](https://github.com/BimmerGestalt/AAIdrive/issues/678) | Batterijadvies voor My BMW bestaat al en hielp bij tunneluitval. |
| [#674](https://github.com/BimmerGestalt/AAIdrive/issues/674) | Bluetooth-toestemming en automatische start bij autoverbinding zijn al ingebouwd. |
| [#659](https://github.com/BimmerGestalt/AAIdrive/issues/659) | Vooruitkijken verschuift bewust het kaartbeeld; ID4 heeft inmiddels aparte koersconversie. |
| [#653](https://github.com/BimmerGestalt/AAIdrive/issues/653) | Gedetailleerde voertuigpagina’s en categorieën bestaan, geen volledig vrije indeling. |
| [#611](https://github.com/BimmerGestalt/AAIdrive/issues/611) | De README vermeldt Replaio FM Radio bij de muziekapps. |
| [#569](https://github.com/BimmerGestalt/AAIdrive/issues/569) | Mapbox gebruikt nabijheidsvoorkeur en sorteert uitsluitend POI-resultaten op afstand. |
| [#559](https://github.com/BimmerGestalt/AAIdrive/issues/559) | De bibliotheekingang blijft beschikbaar bij lege aanbevelingen van Spotify. |
| [#558](https://github.com/BimmerGestalt/AAIdrive/issues/558) | Spotify-hoofdmenu biedt bibliotheek en bladeren ook bij lege aanbevelingen. |
| [#556](https://github.com/BimmerGestalt/AAIdrive/issues/556) | Spotify-zoekresultaten starten albums en afspeellijsten rechtstreeks in plaats van doorbladeren. |
| [#549](https://github.com/BimmerGestalt/AAIdrive/issues/549) | De Spotify-hoofdlijst biedt al aparte ingangen voor bibliotheek en bladeren. |
| [#537](https://github.com/BimmerGestalt/AAIdrive/issues/537) | De kaartinstellingen tonen per build het Google- of Mapbox-logo. |
| [#534](https://github.com/BimmerGestalt/AAIdrive/issues/534) | TextScroller en bijbehorende tests ondersteunen al schuivende muziektitels. |
| [#527](https://github.com/BimmerGestalt/AAIdrive/issues/527) | SpotifyWebApi filtert niet-afspeelbare nummers en afleveringen uit opgehaalde afspeellijsten. |
| [#520](https://github.com/BimmerGestalt/AAIdrive/issues/520) | Gradle bevat al ProGuard-regels voor release en voor CI-builds. |
| [#509](https://github.com/BimmerGestalt/AAIdrive/issues/509) | Ontwikkelaarsgids beschrijft lokale IDriveConnectKit-kopieën en koppeling via Gradle. |
| [#508](https://github.com/BimmerGestalt/AAIdrive/issues/508) | CalendarProvider negeert kalenderzichtbaarheid en filtert detailarme afspraken alleen op verzoek. |
| [#502](https://github.com/BimmerGestalt/AAIdrive/issues/502) | MusicMetadata vergelijkt bitmapinhoud ook bij verder ongewijzigde gegevens van TIDAL. |
| [#500](https://github.com/BimmerGestalt/AAIdrive/issues/500) | De Media-knop opent bewust de actieve bron; de appwisselaar bestaat afzonderlijk. |
| [#491](https://github.com/BimmerGestalt/AAIdrive/issues/491) | SearchResultsView biedt naast kaartsuggesties al een volledige resultatenlijst. |
| [#490](https://github.com/BimmerGestalt/AAIdrive/issues/490) | Kaartmenu bevat al schakelaars voor kaartinstellingen, waaronder de verkeerslaag. |
| [#485](https://github.com/BimmerGestalt/AAIdrive/issues/485) | Bluetooth-rechten, verbindingsontvanger en foutafhandeling bij servicestart zijn al aanwezig. |
| [#468](https://github.com/BimmerGestalt/AAIdrive/issues/468) | Pop-ups sluiten na tien seconden; afzonderlijke apps zijn al dempbaar. |
| [#414](https://github.com/BimmerGestalt/AAIdrive/issues/414) | UnicodeCleaner zet bekende gezichtsuitdrukkingen al om naar eenvoudige tekstsymbolen. |
| [#406](https://github.com/BimmerGestalt/AAIdrive/issues/406) | MusicAppInfo retourneert null als Android de spelende app niet zichtbaar maakt. |
| [#403](https://github.com/BimmerGestalt/AAIdrive/issues/403) | BackgroundInterruptionDetection signaleert onderbrekingen; waarschuwingen voor achtergrondbeperkingen bestaan al. |
| [#398](https://github.com/BimmerGestalt/AAIdrive/issues/398) | Synchronisatie van favorieten en controles op afwijkende volgorde bestaan al. |
| [#393](https://github.com/BimmerGestalt/AAIdrive/issues/393) | NavIntentActivity verwerkt gedeelde navigatietekst al via het Android-deelmenu. |
| [#385](https://github.com/BimmerGestalt/AAIdrive/issues/385) | Herkenbare Spotify-startfouten hebben al een specifieke aanwijzing voor achtergrondtoegang. |
| [#365](https://github.com/BimmerGestalt/AAIdrive/issues/365) | De uitgebreide Spotify-layout kan ook andere muziekapps zoals Tidal tonen. |
| [#361](https://github.com/BimmerGestalt/AAIdrive/issues/361) | MusicApp herkent een favorietentoets afzonderlijk bij het activeren van Spotify. |
| [#352](https://github.com/BimmerGestalt/AAIdrive/issues/352) | Favorieten gebruiken inmiddels tijdelijke afspeellijsten met controles op afwijkende volgorde. |
| [#350](https://github.com/BimmerGestalt/AAIdrive/issues/350) | Gewijzigde vooruit- en terugbediening voor Pocket Casts werd destijds bevestigd. |
| [#327](https://github.com/BimmerGestalt/AAIdrive/issues/327) | Analyse staat standaard uit en heeft een eigen instelling in ondersteunde builds. |
| [#318](https://github.com/BimmerGestalt/AAIdrive/issues/318) | Bij verbindingsstop pauzeert de muziekservice alleen met actieve audiocontext. |
| [#286](https://github.com/BimmerGestalt/AAIdrive/issues/286) | MusicController begrenst afspeelpogingen als Spotify geen spelende toestand meldt. |
| [#279](https://github.com/BimmerGestalt/AAIdrive/issues/279) | Agendaweergaven en navigatie naar komende afspraken bestaan in de huidige fork. |
| [#278](https://github.com/BimmerGestalt/AAIdrive/issues/278) | De installatieknoppen gebruiken al de verwijzingen naar My BMW en MINI. |
| [#251](https://github.com/BimmerGestalt/AAIdrive/issues/251) | Alternatieve Spotify-indeling biedt uitgebreidere mediategels dan de klassieke Audioplayer. |
| [#247](https://github.com/BimmerGestalt/AAIdrive/issues/247) | De ID5-statusbalk laadt de widgetdatabase nu expliciet voor pop-ups. |
| [#239](https://github.com/BimmerGestalt/AAIdrive/issues/239) | My BMW wordt inmiddels ondersteund door afhankelijkheidsdetectie en verbindingswizard. |
| [#234](https://github.com/BimmerGestalt/AAIdrive/issues/234) | Automatische volumeverhoging controleert al de autoverbinding en aanwezige A2DP-uitgang. |
| [#233](https://github.com/BimmerGestalt/AAIdrive/issues/233) | Begrensde herhaling en herstel van gedeeltelijke offlinewachtrijen bestaan inmiddels. |
| [#182](https://github.com/BimmerGestalt/AAIdrive/issues/182) | De taalinstellingen ondersteunen al de keuze voor de voertuigtaal. |
| [#181](https://github.com/BimmerGestalt/AAIdrive/issues/181) | CustomAction vertaalt beide Spotify-spoelacties van vijftien seconden, inclusief regressiecontroles. |
| [#177](https://github.com/BimmerGestalt/AAIdrive/issues/177) | Addondetectie, servicekoppeling en afgeschermde voertuiggegevens zijn al beschikbaar. |
| [#175](https://github.com/BimmerGestalt/AAIdrive/issues/175) | Gedetailleerde voertuiggegevens bestaan al; vloeiende analoge meters zijn niet aangetoond. |
| [#166](https://github.com/BimmerGestalt/AAIdrive/issues/166) | Spotify-controller heeft inmiddels specifieke wachtrijlogica voor het afspelen van favorieten. |
| [#161](https://github.com/BimmerGestalt/AAIdrive/issues/161) | Spotify-albumhoezen in de ID6-deelweergave zijn destijds door de melder bevestigd. |
| [#150](https://github.com/BimmerGestalt/AAIdrive/issues/150) | AudioHmi ondersteunt globale albumkunst op geschikte systemen met audiocontext. |
| [#149](https://github.com/BimmerGestalt/AAIdrive/issues/149) | My BMW wordt herkend en de wizard waarschuwt voor dubbele companion-apps. |
| [#148](https://github.com/BimmerGestalt/AAIdrive/issues/148) | ID5PopupView en ID5StatusbarApp ondersteunen visuele meldingen naast het geluidssignaal. |
| [#143](https://github.com/BimmerGestalt/AAIdrive/issues/143) | De telefoontips beschrijven sneltoetsen voor de speler en wachtrij. |
| [#142](https://github.com/BimmerGestalt/AAIdrive/issues/142) | Muziektips en MIUI-instellingen helpen al bij geblokkeerde achtergrondstarts. |
| [#133](https://github.com/BimmerGestalt/AAIdrive/issues/133) | MusicAppService bevat al volumeverhoging voor muziek via de autoverbinding. |
| [#132](https://github.com/BimmerGestalt/AAIdrive/issues/132) | Hervatten via bestaande mediasessies is toegevoegd en destijds bevestigd voor YouTube Music. |
| [#129](https://github.com/BimmerGestalt/AAIdrive/issues/129) | Donatieverzoek en bijbehorende tests bestaan al in de telefooninterface. |
| [#123](https://github.com/BimmerGestalt/AAIdrive/issues/123) | De afspeelweergave ondersteunt kleine hoezen en de uitgebreide Spotify-layout. |
| [#122](https://github.com/BimmerGestalt/AAIdrive/issues/122) | MusicApp kan de RHMI-app bij een mislukte focusaanvraag opnieuw aanmaken. |
| [#111](https://github.com/BimmerGestalt/AAIdrive/issues/111) | Spotify-werkbalk toont een herhaalknop wanneer de speler die actie ondersteunt. |
| [#109](https://github.com/BimmerGestalt/AAIdrive/issues/109) | BrowsePageView toont beschikbare albumhoezen en gebruikt anders map- of muziekpictogrammen. |
| [#108](https://github.com/BimmerGestalt/AAIdrive/issues/108) | Spotify leest vervolgpagina’s en EnqueuedView levert wachtrijregels op aanvraag. |
| [#104](https://github.com/BimmerGestalt/AAIdrive/issues/104) | SpotifyWebApi biedt zoekopdrachten met afzonderlijke webautorisatie naast lokale bediening. |
| [#103](https://github.com/BimmerGestalt/AAIdrive/issues/103) | De muziekservice selecteert Spotify-resources en AudioHmi op ondersteunde systemen. |
| [#102](https://github.com/BimmerGestalt/AAIdrive/issues/102) | SpotifyApiErrorDialog toont de verbindingsfout met toelichting en hersteladvies. |
| [#99](https://github.com/BimmerGestalt/AAIdrive/issues/99) | ID5StatusbarApp en ID5PopupView ondersteunen meldingen op nieuwere headunits. |
| [#97](https://github.com/BimmerGestalt/AAIdrive/issues/97) | Zoekacties voor afspeelpositie zijn via het actiemenu beschikbaar zonder dashboardknoppen. |
| [#94](https://github.com/BimmerGestalt/AAIdrive/issues/94) | UnicodeCleaner verwerkt al titels in de muziekbrowser en wachtrij. |
| [#83](https://github.com/BimmerGestalt/AAIdrive/issues/83) | Bluetooth-status en verbindingswizard onderscheiden audiokoppeling van een actieve Apps-tunnel. |
| [#81](https://github.com/BimmerGestalt/AAIdrive/issues/81) | De telefooninterface heeft inmiddels introductieschermen en een aparte verbindingswizard. |
| [#79](https://github.com/BimmerGestalt/AAIdrive/issues/79) | De verbindingsstatus gebruikt de herkende chassiscode als voertuigaanduiding. |
| [#73](https://github.com/BimmerGestalt/AAIdrive/issues/73) | MusicAppMode bepaalt audiocontext al op basis van transport en USB-audioondersteuning. |
| [#72](https://github.com/BimmerGestalt/AAIdrive/issues/72) | De meldingenlijst toont de laatste tekstregel na verwijderen van eindwitruimte. |
| [#65](https://github.com/BimmerGestalt/AAIdrive/issues/65) | Een gemeenschappelijke controllerinterface ondersteunt zowel MediaSession als de Spotify-SDK. |
| [#64](https://github.com/BimmerGestalt/AAIdrive/issues/64) | NotificationParser verwerkt emoji in zowel meldingstitel als berichttekst via UnicodeCleaner. |
| [#62](https://github.com/BimmerGestalt/AAIdrive/issues/62) | Muzieksnelkoppelingen volgen de appselectie; Audioplayer blijft een afzonderlijke ingang. |
| [#60](https://github.com/BimmerGestalt/AAIdrive/issues/60) | Vegen verbergt muziekapps; de actief spelende app blijft bewust zichtbaar. |
| [#59](https://github.com/BimmerGestalt/AAIdrive/issues/59) | AudioHmi ondersteunt hoes en voortgang; klassieke indeling blijft beperkter. |
| [#55](https://github.com/BimmerGestalt/AAIdrive/issues/55) | Ondersteuningsinformatie, voertuigcapaciteiten en tunnelstatistieken zijn al beschikbaar in de telefooninterface. |
| [#51](https://github.com/BimmerGestalt/AAIdrive/issues/51) | MapAppMode verlaagt de beeldkwaliteit tijdelijk na interactie over Bluetooth en USB. |
| [#48](https://github.com/BimmerGestalt/AAIdrive/issues/48) | Google-kaartservice gebruikt CdsLocationProvider voor locatiegegevens uit de auto. |
| [#47](https://github.com/BimmerGestalt/AAIdrive/issues/47) | NotificationListView heeft een afzonderlijke instellingenlijst voor bediening vanuit de auto. |
| [#46](https://github.com/BimmerGestalt/AAIdrive/issues/46) | De navigatieontvanger verwerkt gedeelde kaartlinks en zoekopdrachten vanaf de telefoon. |
| [#43](https://github.com/BimmerGestalt/AAIdrive/issues/43) | Mapbox-variant bevat kaartprojectie, plaatszoeken en een eigen navigatiecontroller. |
| [#40](https://github.com/BimmerGestalt/AAIdrive/issues/40) | De muziekinterface toont al mogelijkheden en beperkingen per geïnstalleerde speler. |
| [#39](https://github.com/BimmerGestalt/AAIdrive/issues/39) | RHMIApplicationEtchBackground verstuurt gegevens en eigenschappen asynchroon via Apache Etch. |
| [#37](https://github.com/BimmerGestalt/AAIdrive/issues/37) | MusicAppInfo onderscheidt volledige bediening, bediening na starten en beschikbare zoekfuncties. |
| [#29](https://github.com/BimmerGestalt/AAIdrive/issues/29) | Voorlezen van meldingen heeft al eigen bediening en een ReadoutController. |
| [#28](https://github.com/BimmerGestalt/AAIdrive/issues/28) | MusicApp gebruikt gecachte RHMI-overdracht voor interfacebeschrijving, teksten en afbeeldingen. |
| [#25](https://github.com/BimmerGestalt/AAIdrive/issues/25) | MusicApp raadpleegt de actieve speler bij het kiezen van de beginapp. |
| [#22](https://github.com/BimmerGestalt/AAIdrive/issues/22) | Meldingsparser, pop-upbeheer, antwoordcontroller en detailweergave zijn inmiddels afzonderlijke onderdelen. |
| [#18](https://github.com/BimmerGestalt/AAIdrive/issues/18) | Assistenten zijn bereikbaar via iDrive met alternatieve Android-spraakintenties en melding. |
| [#16](https://github.com/BimmerGestalt/AAIdrive/issues/16) | De zoekinterface kan afspelen via playFromSearch zonder doorzoekbare mediabibliotheek. |
| [#15](https://github.com/BimmerGestalt/AAIdrive/issues/15) | De pop-upgeschiedenis onderscheidt gewijzigde berichttekst ook bij dezelfde meldingssleutel. |
| [#14](https://github.com/BimmerGestalt/AAIdrive/issues/14) | Gesimuleerde RHMI-interacties en MockBMWRemotingServer ondersteunen testen zonder fysieke auto. |
| [#12](https://github.com/BimmerGestalt/AAIdrive/issues/12) | MusicController herverbindt specifiek met YouTube wanneer metadata na sessiewisseling ontbreken. |
| [#6](https://github.com/BimmerGestalt/AAIdrive/issues/6) | De huidige service gebruikt CarProber naast ontvangst van verbindingsmeldingen. |
| [#5](https://github.com/BimmerGestalt/AAIdrive/issues/5) | De navigatiepagina ondersteunt plaatszoeken en automatische suggesties op de telefoon. |
| [#4](https://github.com/BimmerGestalt/AAIdrive/issues/4) | Het kaartmenu leest opgeslagen snelle bestemmingen uit de telefooninstellingen. |
| [#3](https://github.com/BimmerGestalt/AAIdrive/issues/3) | Antwoordscherm ondersteunt tekstinvoer, snelle antwoorden en suggesties uit Android-meldingen. |
| [#2](https://github.com/BimmerGestalt/AAIdrive/issues/2) | Actieve MediaSession-controllers bieden al basisbediening zonder toegang tot MediaBrowserService. |

## Extern (100)

| Bron | Beoordeling |
| --- | --- |
| [#948](https://github.com/BimmerGestalt/AAIdrive/issues/948) | Ontbrekende Apps-optie op Samsung vereist een werkende MINI-tunnel naast AAIdrive. |
| [#942](https://github.com/BimmerGestalt/AAIdrive/issues/942) | Herstel volgde op een andere MINI-versie, niet op wijziging van One UI. |
| [#941](https://github.com/BimmerGestalt/AAIdrive/issues/941) | MINI-update vers«redacted:secret-source»t de tunnel; vervolg onder 940 betreft dezelfde afhankelijkheid. |
| [#938](https://github.com/BimmerGestalt/AAIdrive/issues/938) | Versiebeheer van My BMW valt buiten de verantwoordelijkheid van AAIdrive. |
| [#936](https://github.com/BimmerGestalt/AAIdrive/issues/936) | Plexamp moet bibliotheektoegang via MediaBrowserService aan andere apps toestaan. |
| [#929](https://github.com/BimmerGestalt/AAIdrive/issues/929) | Een Android-intent naar Waze bewijst nog geen routeberekening of beeldprojectie. |
| [#928](https://github.com/BimmerGestalt/AAIdrive/issues/928) | Apps bleven verbonden; de Australische rijbeperking komt van BMW. |
| [#922](https://github.com/BimmerGestalt/AAIdrive/issues/922) | My BMW 5.11.3 herstelde de verbinding volgens meerdere reacties. |
| [#915](https://github.com/BimmerGestalt/AAIdrive/issues/915) | Automatisch starten van My BMW valt buiten de controle van AAIdrive. |
| [#912](https://github.com/BimmerGestalt/AAIdrive/issues/912) | Automatisch starten van AAIdrive garandeert geen Apps-verbinding via My BMW. |
| [#907](https://github.com/BimmerGestalt/AAIdrive/issues/907) | Supra Connect accepteerde hetzelfde toestel later weer zonder AAIdrive-wijziging. |
| [#904](https://github.com/BimmerGestalt/AAIdrive/issues/904) | Android regelt ontgrendeling bij lang indrukken van de stuurknop. |
| [#901](https://github.com/BimmerGestalt/AAIdrive/issues/901) | De radioapp moet bibliotheektoegang via haar MediaBrowserService toestaan. |
| [#898](https://github.com/BimmerGestalt/AAIdrive/issues/898) | Automatische activering van het Apps-profiel hangt mede van My BMW af. |
| [#893](https://github.com/BimmerGestalt/AAIdrive/issues/893) | Ontbrekende Apps-optie op F60 betreft de externe MINI-verbinding. |
| [#891](https://github.com/BimmerGestalt/AAIdrive/issues/891) | De melding betreft de ontbrekende tunnel in een specifieke MINI-appversie. |
| [#889](https://github.com/BimmerGestalt/AAIdrive/issues/889) | Andere MINI-versie herstelde Apps; duplicaat van eerdere verbindingsmeldingen. |
| [#887](https://github.com/BimmerGestalt/AAIdrive/issues/887) | MINI-versies en regio’s geven verschillende resultaten bij dezelfde Bluetooth-koppeling. |
| [#886](https://github.com/BimmerGestalt/AAIdrive/issues/886) | Gemelde Bluetooth-regressie hangt samen met MINI-versie 5.6 op ID5. |
| [#873](https://github.com/BimmerGestalt/AAIdrive/issues/873) | De Bluetooth-audiostream loopt rechtstreeks tussen telefoon en auto, buiten AAIdrive. |
| [#871](https://github.com/BimmerGestalt/AAIdrive/issues/871) | Ook gewone Bluetooth-audio vereiste herhaald verbinden op de Android-bèta. |
| [#867](https://github.com/BimmerGestalt/AAIdrive/issues/867) | Volledige Yandex-kaartweergave vereist meer dan een navigatieopdracht aan de telefoon. |
| [#857](https://github.com/BimmerGestalt/AAIdrive/issues/857) | De auto beperkt appbediening tijdens het rijden; behoud die veiligheidsgrens. |
| [#856](https://github.com/BimmerGestalt/AAIdrive/issues/856) | Mogelijke regionale rijbeperking van de auto moet gerespecteerd blijven. |
| [#832](https://github.com/BimmerGestalt/AAIdrive/issues/832) | Na de firmware-update herstelde vernieuwing van ConnectedDrive-diensten de Apps-optie. |
| [#815](https://github.com/BimmerGestalt/AAIdrive/issues/815) | De aparte spiegeladdon vraagt schermopnametoestemming via zijn eigen telefooninterface. |
| [#798](https://github.com/BimmerGestalt/AAIdrive/issues/798) | Geen bevestigde CDS-eigenschap voor roetfilterstatus, ook volgens forkstatus bij #870. |
| [#775](https://github.com/BimmerGestalt/AAIdrive/issues/775) | ID4 toont de verzonden afspeellijst niet op het instrumentenpaneel. |
| [#773](https://github.com/BimmerGestalt/AAIdrive/issues/773) | Voor iDrive 7 ontbreekt het vereiste BMW Apps-protocol. |
| [#768](https://github.com/BimmerGestalt/AAIdrive/issues/768) | De huidige koppeling toont geen ingebedde Waze-kaart in iDrive. |
| [#750](https://github.com/BimmerGestalt/AAIdrive/issues/750) | Geen ondersteunde HUD-interface aangetoond voor afslaggegevens van externe navigatieapps. |
| [#746](https://github.com/BimmerGestalt/AAIdrive/issues/746) | Een blokkade in de toestelinstellingen verhinderde dat Spotify kon starten. |
| [#744](https://github.com/BimmerGestalt/AAIdrive/issues/744) | Ontbrekende Apps-optie bij koppelen vereist controle van voertuigondersteuning en activering. |
| [#743](https://github.com/BimmerGestalt/AAIdrive/issues/743) | Bij actieve FM-bron beheert de autoradio zelf de weergegeven metadata. |
| [#740](https://github.com/BimmerGestalt/AAIdrive/issues/740) | WhatsApp stelt ontvangen spraakberichten niet aantoonbaar beschikbaar voor externe bediening. |
| [#726](https://github.com/BimmerGestalt/AAIdrive/issues/726) | Het vraagteken hoort bij een beperkt configureerbare BMW-knop op de titelpagina. |
| [#716](https://github.com/BimmerGestalt/AAIdrive/issues/716) | Een Flitsmeister-bestemming openen is iets anders dan de kaart in iDrive tonen. |
| [#713](https://github.com/BimmerGestalt/AAIdrive/issues/713) | Installatie van een andere voertuigapp beïnvloedde de verbinding reproduceerbaar. |
| [#708](https://github.com/BimmerGestalt/AAIdrive/issues/708) | Uitsluiting van Samsung-geheugenbeheer is een toestelspecifieke instelling voor beide apps. |
| [#686](https://github.com/BimmerGestalt/AAIdrive/issues/686) | Stabiliteitsadvies betreft Samsung-geheugenbeheer voor zowel AAIdrive als de MINI-app. |
| [#685](https://github.com/BimmerGestalt/AAIdrive/issues/685) | USB-bediening selecteert op ID4 niet vanzelf de Bluetooth-audiobron. |
| [#684](https://github.com/BimmerGestalt/AAIdrive/issues/684) | Samsung-achtergrondbeperkingen voor beide apps beïnvloedden de duur van de verbinding. |
| [#673](https://github.com/BimmerGestalt/AAIdrive/issues/673) | De gemelde uitval verdween na versoepeling van Samsung-achtergrondbeperkingen. |
| [#669](https://github.com/BimmerGestalt/AAIdrive/issues/669) | Het ontbrekende menulabel is een beperking van de beschikbare voertuiginterface. |
| [#667](https://github.com/BimmerGestalt/AAIdrive/issues/667) | Selectievinkje verandert correct; de auto bepaalt centrering van de HUD-lijst. |
| [#661](https://github.com/BimmerGestalt/AAIdrive/issues/661) | LDAC vereist wederzijdse codecsteun; AAIdrive onderhandelt niet over Bluetooth-audio. |
| [#654](https://github.com/BimmerGestalt/AAIdrive/issues/654) | Android en de afzonderlijke apps regelen audiouitvoer en onderbrekingen. |
| [#645](https://github.com/BimmerGestalt/AAIdrive/issues/645) | USB-ondersteuning en beschikbaarheid van Connected Apps verschillen per voertuiguitrusting. |
| [#639](https://github.com/BimmerGestalt/AAIdrive/issues/639) | Ontbrekende Apps na een reset vereist controle van voertuigconfiguratie en companion. |
| [#637](https://github.com/BimmerGestalt/AAIdrive/issues/637) | Beschikbaarheid van Bluetooth Apps hangt af van NBT en voertuigsoftware. |
| [#618](https://github.com/BimmerGestalt/AAIdrive/issues/618) | Emby bepaalt bij koude start zelf waar afspelen wordt hervat. |
| [#612](https://github.com/BimmerGestalt/AAIdrive/issues/612) | Offlinegebruik en niet-officiële Spotify-versies beperken toegang via de officiële SDK. |
| [#601](https://github.com/BimmerGestalt/AAIdrive/issues/601) | Bluetooth-audio op ID4 impliceert geen ondersteuning voor draadloze Connected Apps. |
| [#600](https://github.com/BimmerGestalt/AAIdrive/issues/600) | Podcast Addict bepaalt beschikbare spoelacties en de wachtrij van afleveringen. |
| [#597](https://github.com/BimmerGestalt/AAIdrive/issues/597) | Lege menuregels hangen samen met beperkt beschikbare BMW-teksten en pictogrammen. |
| [#578](https://github.com/BimmerGestalt/AAIdrive/issues/578) | Schermspiegeling heeft een eigen veiligheidslimiet; Android Auto bepaalt de appstart. |
| [#572](https://github.com/BimmerGestalt/AAIdrive/issues/572) | Kaart- en spiegelingslabels zijn gebonden aan bestaande BMW-appbronnen. |
| [#560](https://github.com/BimmerGestalt/AAIdrive/issues/560) | De melder herleidde het sluiten van Spotify tot een andere app. |
| [#554](https://github.com/BimmerGestalt/AAIdrive/issues/554) | Radarbot beheert zelf het Bluetooth-profiel waarmee waarschuwingen als oproep verschijnen. |
| [#542](https://github.com/BimmerGestalt/AAIdrive/issues/542) | Gemelde Alexa-storing betreft de ingebouwde BMW-functie, niet de AAIdrive-snelkoppeling. |
| [#523](https://github.com/BimmerGestalt/AAIdrive/issues/523) | Het wegvallen van ConnectedDrive na 3G-uitfasering betreft voertuigvoorzieningen van BMW. |
| [#522](https://github.com/BimmerGestalt/AAIdrive/issues/522) | Toegang tot de podcastcatalogus vereiste medewerking van de aanbieder. |
| [#521](https://github.com/BimmerGestalt/AAIdrive/issues/521) | Antwoorden op meldingen bestaan; vrije spraakdictatie vereist aanvullende transcriptieondersteuning. |
| [#504](https://github.com/BimmerGestalt/AAIdrive/issues/504) | Beëindigde ConnectedDrive-diensten kunnen voertuigactivering beperken, buiten de Android-app. |
| [#474](https://github.com/BimmerGestalt/AAIdrive/issues/474) | Lokale communicatie vereist geen 3G, voertuigautorisatie kan wel afhangen van diensten. |
| [#473](https://github.com/BimmerGestalt/AAIdrive/issues/473) | Ontbrekende labels hangen samen met vaste voertuigappgegevens, niet de gekozen taal. |
| [#471](https://github.com/BimmerGestalt/AAIdrive/issues/471) | Aanpassing van achtergrondbeheer verbeterde de stabiliteit op het betrokken toestel. |
| [#455](https://github.com/BimmerGestalt/AAIdrive/issues/455) | De headunit reserveert menuranden rondom de afzonderlijke spiegelingsapp. |
| [#447](https://github.com/BimmerGestalt/AAIdrive/issues/447) | De stuurwielklacht betreft BMW-schermspiegeling en niet de AAIdrive-addon. |
| [#435](https://github.com/BimmerGestalt/AAIdrive/issues/435) | Schermspiegeling behoort bij een aparte uitbreiding, niet de reguliere iDrive-bediening. |
| [#415](https://github.com/BimmerGestalt/AAIdrive/issues/415) | Tidal moet zelf doorzoekbare mediacontent of een ondersteunde koppeling aanbieden. |
| [#383](https://github.com/BimmerGestalt/AAIdrive/issues/383) | Bluetooth Apps op ID4 vereist voertuigondersteuning; USB is een afzonderlijke route. |
| [#363](https://github.com/BimmerGestalt/AAIdrive/issues/363) | SoundCloud werkte weer; Spotify-trackkeuze kan afhangen van abonnementsbeperkingen. |
| [#357](https://github.com/BimmerGestalt/AAIdrive/issues/357) | Aanpassing van achtergrondbeperkingen herstelde de stabiliteit volgens de melder. |
| [#354](https://github.com/BimmerGestalt/AAIdrive/issues/354) | Opnieuw installeren van de toenmalige ConnectedDrive-app herstelde het Apps-menu. |
| [#344](https://github.com/BimmerGestalt/AAIdrive/issues/344) | TuneIn kon na handmatig starten spelen; favorieten vereisen ondersteuning van TuneIn. |
| [#340](https://github.com/BimmerGestalt/AAIdrive/issues/340) | Externe VIN-decodering vraagt aparte privacyafweging en hoort eerder bij een uitbreiding. |
| [#336](https://github.com/BimmerGestalt/AAIdrive/issues/336) | De koude start wacht grotendeels op de Apps-verbinding van de companion. |
| [#310](https://github.com/BimmerGestalt/AAIdrive/issues/310) | Officiële Spotify-SDK vereist een ondersteunde app met geldige ondertekening. |
| [#306](https://github.com/BimmerGestalt/AAIdrive/issues/306) | Meerdere muziekbronnen delen dezelfde RHMI-app en daardoor de bronidentiteit op het HUD. |
| [#293](https://github.com/BimmerGestalt/AAIdrive/issues/293) | USB-ondersteuning op oudere voertuigen hangt mede af van My BMW. |
| [#274](https://github.com/BimmerGestalt/AAIdrive/issues/274) | Deezer gaf geen bibliotheektoegang via de standaard Android-media-interface. |
| [#270](https://github.com/BimmerGestalt/AAIdrive/issues/270) | Zoeken en favorieten vereisen bibliotheektoegang van SoundCloud en Amazon Music. |
| [#252](https://github.com/BimmerGestalt/AAIdrive/issues/252) | Uitval na langere tijd werd als duplicaat van tunnelverlies behandeld. |
| [#248](https://github.com/BimmerGestalt/AAIdrive/issues/248) | Hoofdlabels van ConnectedDrive-vermeldingen liggen vast in de ondertekende appgegevens. |
| [#220](https://github.com/BimmerGestalt/AAIdrive/issues/220) | De gemelde verbetering kwam door automatisch openen van BMW Connected. |
| [#208](https://github.com/BimmerGestalt/AAIdrive/issues/208) | Automatisch starten en zenders doorbladeren vereisen afzonderlijke ondersteuning vanuit iHeartRadio. |
| [#207](https://github.com/BimmerGestalt/AAIdrive/issues/207) | ID4 gebruikt gescheiden verbindingen voor Bluetooth-audio en USB-appbediening. |
| [#180](https://github.com/BimmerGestalt/AAIdrive/issues/180) | Places-aanvragen mislukten bij ontbrekende facturering; kaartweergave bewijst geen zoektoegang. |
| [#178](https://github.com/BimmerGestalt/AAIdrive/issues/178) | Pandora bood geen bibliotheektoegang via de gebruikelijke Android-media-interface. |
| [#84](https://github.com/BimmerGestalt/AAIdrive/issues/84) | Het gemelde CIC-systeem herkende de vereiste Android-verbinding niet. |
| [#77](https://github.com/BimmerGestalt/AAIdrive/issues/77) | Android-achtergrondbeperking verhinderde de servicemelding ondanks een actieve verbinding. |
| [#76](https://github.com/BimmerGestalt/AAIdrive/issues/76) | De headunit beperkt scrollen tijdens het rijden om veiligheidsredenen. |
| [#66](https://github.com/BimmerGestalt/AAIdrive/issues/66) | Activering van voertuigoptie 6NR vereist voertuigondersteuning buiten de Android-app. |
| [#63](https://github.com/BimmerGestalt/AAIdrive/issues/63) | ID4-clusterweergave via Bluetooth blijft afhankelijk van beschikbare audiocontext in de auto. |
| [#61](https://github.com/BimmerGestalt/AAIdrive/issues/61) | De fork kan navigatiemeldingen verwerken, maar integreert geen Waze-kaart. |
| [#58](https://github.com/BimmerGestalt/AAIdrive/issues/58) | Automatisch starten van Mi Music hangt af van aangeboden Android-mediafuncties. |
| [#53](https://github.com/BimmerGestalt/AAIdrive/issues/53) | Android registreert getoonde meldingen zonder daarmee betrouwbaar de meldingsled uit te schakelen. |
| [#35](https://github.com/BimmerGestalt/AAIdrive/issues/35) | Herstel van ingebouwde BMW-weerdiensten valt buiten de lokale appintegratie. |
| [#23](https://github.com/BimmerGestalt/AAIdrive/issues/23) | De vaste RHMI-werkbalk accepteert geen willekeurige pictogrammen van Android-meldingsacties. |

## Vervallen (61)

| Bron | Beoordeling |
| --- | --- |
| [#949](https://github.com/BimmerGestalt/AAIdrive/issues/949) | Bundelt bekende projectie-, waarschuwings- en verbindingsvragen zonder nieuwe diagnose. |
| [#921](https://github.com/BimmerGestalt/AAIdrive/issues/921) | Gepauzeerde muziekstart verdween na Android 16 zonder aantoonbare appwijziging. |
| [#920](https://github.com/BimmerGestalt/AAIdrive/issues/920) | Verbinding herstelde vanzelf zonder aantoonbare wijziging of reproduceerbare aanleiding. |
| [#908](https://github.com/BimmerGestalt/AAIdrive/issues/908) | De Pixel startte na de gemelde Android 16-correctie weer normaal. |
| [#902](https://github.com/BimmerGestalt/AAIdrive/issues/902) | Melder bevestigde werkende opvolger na opstartcrash in specifieke Android-bèta. |
| [#818](https://github.com/BimmerGestalt/AAIdrive/issues/818) | Apps-selectievak keerde vanzelf terug na de telefoonwissel, oorzaak onbekend. |
| [#782](https://github.com/BimmerGestalt/AAIdrive/issues/782) | Voertuigmenu verscheen alsnog op ID5; verband met meldingsrechten onbewezen. |
| [#779](https://github.com/BimmerGestalt/AAIdrive/issues/779) | De verbinding herstelde spontaan zonder aantoonbaar verband met MyBMW 4.3.0. |
| [#756](https://github.com/BimmerGestalt/AAIdrive/issues/756) | Na opnieuw verbinden werkte de aparte spiegelingsuitbreiding zonder verdere ingrepen. |
| [#739](https://github.com/BimmerGestalt/AAIdrive/issues/739) | Meescrollende liedteksten leiden af en een gelicentieerde tekstbron ontbreekt. |
| [#712](https://github.com/BimmerGestalt/AAIdrive/issues/712) | Geluid hersteld via ongespecificeerde instellingen; geen reproduceerbaar defect overgebleven. |
| [#698](https://github.com/BimmerGestalt/AAIdrive/issues/698) | De oude kapt-build werkte na wijziging van de lokale JDK. |
| [#663](https://github.com/BimmerGestalt/AAIdrive/issues/663) | Het herhaald verbinden verdween al met een toenmalige nightly. |
| [#638](https://github.com/BimmerGestalt/AAIdrive/issues/638) | De gemelde draadloze storing verdween na systeemupdates op betrokken telefoons. |
| [#625](https://github.com/BimmerGestalt/AAIdrive/issues/625) | Na een Spotify-update werkte de shuffleknop weer bij meerdere gebruikers. |
| [#615](https://github.com/BimmerGestalt/AAIdrive/issues/615) | Bluetooth Apps werkte na opnieuw koppelen van de omgebouwde headunit. |
| [#592](https://github.com/BimmerGestalt/AAIdrive/issues/592) | Herinstallatie van My BMW herstelde de verbinding na de Pixel-update. |
| [#591](https://github.com/BimmerGestalt/AAIdrive/issues/591) | Vastlopende muziekbediening bleek in een latere build niet meer reproduceerbaar. |
| [#574](https://github.com/BimmerGestalt/AAIdrive/issues/574) | Spotify-autorisatie werkte later zonder wijzigingen aan de eigen kaartbuild. |
| [#518](https://github.com/BimmerGestalt/AAIdrive/issues/518) | Na bijwerken werkte de verbinding weer; een kalenderoorzaak bleef onbewezen. |
| [#479](https://github.com/BimmerGestalt/AAIdrive/issues/479) | De melder bevestigde werkende kaartactivatie en zoom op ID6 na bijwerken. |
| [#477](https://github.com/BimmerGestalt/AAIdrive/issues/477) | Automatisch van tab wisselen kan een lopende telefoonhandeling onverwacht onderbreken. |
| [#463](https://github.com/BimmerGestalt/AAIdrive/issues/463) | Latere build opende Spotify weer; eerdere blokkade bleef onverklaard. |
| [#422](https://github.com/BimmerGestalt/AAIdrive/issues/422) | De oude Gradle-taak miste de extra buildvariant; opnieuw synchroniseren hielp. |
| [#382](https://github.com/BimmerGestalt/AAIdrive/issues/382) | Terugdraaien van één historische wijziging verhielp de gemelde buildcrash. |
| [#380](https://github.com/BimmerGestalt/AAIdrive/issues/380) | De historische Nougat-crash betrof een specifieke Java-tijdafhankelijkheid van de Spotify-client. |
| [#375](https://github.com/BimmerGestalt/AAIdrive/issues/375) | Installatieprobleem met historische Sentry-build werd volgens de melder opgelost. |
| [#366](https://github.com/BimmerGestalt/AAIdrive/issues/366) | Gemelde uitzonderingen bewezen geen interfacecrash en de klachten verdwenen later. |
| [#364](https://github.com/BimmerGestalt/AAIdrive/issues/364) | Verouderde albumkunst trad op met een aangepaste Spotify-client en verdween daarna. |
| [#343](https://github.com/BimmerGestalt/AAIdrive/issues/343) | De Spotify-SDK reageerde na een herstart weer op het autorisatieverzoek. |
| [#342](https://github.com/BimmerGestalt/AAIdrive/issues/342) | Accountblokkade werd uiteindelijk aan een andere downloadtoepassing toegeschreven. |
| [#332](https://github.com/BimmerGestalt/AAIdrive/issues/332) | De klacht dateert van vóór officiële USB-ondersteuning in My BMW. |
| [#322](https://github.com/BimmerGestalt/AAIdrive/issues/322) | Kortstondige uitval werd in latere builds niet meer gemeld door betrokkenen. |
| [#317](https://github.com/BimmerGestalt/AAIdrive/issues/317) | Herhaalde Spotify-autorisatie verdween zonder reproduceerbare wijziging aan AAIdrive. |
| [#313](https://github.com/BimmerGestalt/AAIdrive/issues/313) | Vraag over APK-keuze betrof een oude distributie met losse controlebestanden. |
| [#288](https://github.com/BimmerGestalt/AAIdrive/issues/288) | De oude uitfaseringsaankondiging betreft de overgang van Connected naar My BMW. |
| [#281](https://github.com/BimmerGestalt/AAIdrive/issues/281) | Historische Android 11-klacht betrof updates van de oude BMW Connected-app. |
| [#264](https://github.com/BimmerGestalt/AAIdrive/issues/264) | Latere terugmelding bevestigt werkende radioweergave zonder nieuw reproduceerbaar hoesprobleem. |
| [#256](https://github.com/BimmerGestalt/AAIdrive/issues/256) | Trage Spotify-bediening betrof een verouderde versie zonder actuele reproductie. |
| [#254](https://github.com/BimmerGestalt/AAIdrive/issues/254) | De historische SDK-update herstelde volgens de discussie toegang na opnieuw verbinden. |
| [#244](https://github.com/BimmerGestalt/AAIdrive/issues/244) | Meerdere terugmeldingen bevestigden stabielere verbindingen na de toenmalige wijziging. |
| [#226](https://github.com/BimmerGestalt/AAIdrive/issues/226) | Herhaalde webautorisatie na muziekverversing trad volgens de melder niet meer op. |
| [#213](https://github.com/BimmerGestalt/AAIdrive/issues/213) | De historische verhuizing naar de upstreamorganisatie is al voltooid. |
| [#212](https://github.com/BimmerGestalt/AAIdrive/issues/212) | De oorspronkelijke vraag over publicatie in Google Play is achterhaald. |
| [#210](https://github.com/BimmerGestalt/AAIdrive/issues/210) | De melder vond de APK zelf; geen installatieprobleem overgebleven. |
| [#197](https://github.com/BimmerGestalt/AAIdrive/issues/197) | De verbindingsstoring verdween; de latere vraag over berichten staat hier los van. |
| [#147](https://github.com/BimmerGestalt/AAIdrive/issues/147) | De eindeloos ladende muzieksnelkoppeling werd al in een eerdere ontwikkelbuild aangepakt. |
| [#130](https://github.com/BimmerGestalt/AAIdrive/issues/130) | De oude eigen build werkte later weer; actuele foutgegevens ontbreken. |
| [#124](https://github.com/BimmerGestalt/AAIdrive/issues/124) | Uitgeschakelde wachtrijknop kwam niet meer terug; geen consistent abonnementseffect vastgesteld. |
| [#105](https://github.com/BimmerGestalt/AAIdrive/issues/105) | Achtergebleven installatie bij ander Android-profiel verklaarde het lokale installatieprobleem. |
| [#93](https://github.com/BimmerGestalt/AAIdrive/issues/93) | Historische metadata-interferentie verdween volgens de discussie na wijzigingen bij Spotify. |
| [#91](https://github.com/BimmerGestalt/AAIdrive/issues/91) | De oude MINI Classic-app is geen vereiste meer voor verbinding. |
| [#85](https://github.com/BimmerGestalt/AAIdrive/issues/85) | Het oude Gradle-conflict betrof een achtergebleven Crashlytics-plugin uit eerdere builds. |
| [#78](https://github.com/BimmerGestalt/AAIdrive/issues/78) | ID5 ondersteunt inmiddels pop-ups, dus de instellingen blijven relevant. |
| [#70](https://github.com/BimmerGestalt/AAIdrive/issues/70) | De oude Spotify-versie is niet meer de enige route naar bibliotheektoegang. |
| [#68](https://github.com/BimmerGestalt/AAIdrive/issues/68) | Initialisatie van ontbrekende submodules verhielp het toenmalige lokale bouwprobleem. |
| [#45](https://github.com/BimmerGestalt/AAIdrive/issues/45) | De vastlopende Connected Classic-app is niet langer vereist voor deze configuratie. |
| [#44](https://github.com/BimmerGestalt/AAIdrive/issues/44) | Oude schermproblemen zijn afgesloten zonder nieuwe aanwijzingen voor huidige kaartversies. |
| [#31](https://github.com/BimmerGestalt/AAIdrive/issues/31) | Historisch importprobleem in Android Studio opgelost zonder resterende bouwfout. |
| [#27](https://github.com/BimmerGestalt/AAIdrive/issues/27) | Vertaalwerk loopt verder onder 377; dit verzoek bevat geen afzonderlijke wijziging. |
| [#11](https://github.com/BimmerGestalt/AAIdrive/issues/11) | Volgens de discussie vereiste audiotoegang geen exacte bepaling van het instantie-ID. |

## Onzeker (43)

| Bron | Beoordeling |
| --- | --- |
| [#914](https://github.com/BimmerGestalt/AAIdrive/issues/914) | My BMW actief bewijst geen Apps-tunnel; verbindingsstatus ontbreekt. |
| [#899](https://github.com/BimmerGestalt/AAIdrive/issues/899) | Spotify kon later vanzelf starten; de oorzaak bleef onbekend. |
| [#852](https://github.com/BimmerGestalt/AAIdrive/issues/852) | Wisselende Apps-status na Android-update zonder geïsoleerde oorzaak binnen AAIdrive. |
| [#851](https://github.com/BimmerGestalt/AAIdrive/issues/851) | Eén herstel na accuvervanging rechtvaardigt geen advies om accuklemmen los te maken. |
| [#826](https://github.com/BimmerGestalt/AAIdrive/issues/826) | Vertraging tussen bediening en geluid is niet per audiolaag gemeten. |
| [#822](https://github.com/BimmerGestalt/AAIdrive/issues/822) | Ontbrekende voertuiggegevens en uitval onderscheiden tunnelverlies niet van moduleproblemen. |
| [#817](https://github.com/BimmerGestalt/AAIdrive/issues/817) | Grijze menuopties en Waze-projectie zijn verschillende problemen zonder gezamenlijke diagnose. |
| [#799](https://github.com/BimmerGestalt/AAIdrive/issues/799) | Openbare discussie bevat geen stacktrace of bevestiging van verbeterde foutafhandeling. |
| [#794](https://github.com/BimmerGestalt/AAIdrive/issues/794) | Lege Spotify-lijsten zonder vastgestelde toestemmingsstatus bewijzen geen fout in paginering. |
| [#791](https://github.com/BimmerGestalt/AAIdrive/issues/791) | Zonder toestel, audiobron of verbindingsstatus is stilte niet te herleiden. |
| [#785](https://github.com/BimmerGestalt/AAIdrive/issues/785) | Gelijktijdige companionapps maken de beschreven USB-oplossing moeilijk reproduceerbaar. |
| [#770](https://github.com/BimmerGestalt/AAIdrive/issues/770) | Registratie van nieuwe auto bewijst geen actieve Apps-verbinding; verbindingsgegevens ontbreken. |
| [#761](https://github.com/BimmerGestalt/AAIdrive/issues/761) | Meerdere machtigingen en Bluetooth-instellingen tegelijk gewijzigd; noodzakelijke stap onbekend. |
| [#745](https://github.com/BimmerGestalt/AAIdrive/issues/745) | Dezelfde MINI werkte met een andere telefoon; profielstatus bleef onduidelijk. |
| [#722](https://github.com/BimmerGestalt/AAIdrive/issues/722) | De ID6-verbinding werkte uiteindelijk, zonder duidelijk reproduceerbare fout in AAIdrive. |
| [#693](https://github.com/BimmerGestalt/AAIdrive/issues/693) | Geluidsmelding verwijst alleen naar een ander dossier zonder eigen diagnose. |
| [#680](https://github.com/BimmerGestalt/AAIdrive/issues/680) | Categorieën bestaan, maar vrije veldkeuze ontbreekt en lijstklikken zijn niet annuleerbaar. |
| [#679](https://github.com/BimmerGestalt/AAIdrive/issues/679) | Werkende telefoonbediening verklaart de wisselende Spotify-uitval in iDrive onvoldoende. |
| [#660](https://github.com/BimmerGestalt/AAIdrive/issues/660) | Onscherpe Roon ARC-hoezen zonder vergelijking van bronbitmap en autoweergave. |
| [#631](https://github.com/BimmerGestalt/AAIdrive/issues/631) | Bevroren Spotify-bediening bij uitgeschakeld scherm identificeert de gepauzeerde app niet. |
| [#623](https://github.com/BimmerGestalt/AAIdrive/issues/623) | Na voertuigupdate verdwenen hoezen en verbinding; geen eenduidige Android-oorzaak vastgesteld. |
| [#621](https://github.com/BimmerGestalt/AAIdrive/issues/621) | Het koppelprobleem bij een tweede BMW mist reproduceerbare verbindingsgegevens. |
| [#620](https://github.com/BimmerGestalt/AAIdrive/issues/620) | Na de eerste koppeling ontbreekt bevestiging van een actieve Apps-tunnel. |
| [#609](https://github.com/BimmerGestalt/AAIdrive/issues/609) | Wisselende Spotify-bediening op MINI zonder vastgestelde oorzaak of betrouwbare reproductie. |
| [#602](https://github.com/BimmerGestalt/AAIdrive/issues/602) | Selectieproblemen verdwenen zonder bekende controllerwijziging; betrokken Spotify-context onvoldoende gespecificeerd. |
| [#596](https://github.com/BimmerGestalt/AAIdrive/issues/596) | Terugspringende mediakeuze en kaartbreedte hebben geen aangetoonde gezamenlijke oorzaak. |
| [#593](https://github.com/BimmerGestalt/AAIdrive/issues/593) | De vertraging na overslaan is niet gekoppeld aan een bewezen achtergrondpauze. |
| [#582](https://github.com/BimmerGestalt/AAIdrive/issues/582) | Verdwenen spelers zonder gelijktijdige tunnelstatus maken de uitval niet herleidbaar. |
| [#505](https://github.com/BimmerGestalt/AAIdrive/issues/505) | Stabieler bij weinig interactie, maar concrete fout en verbindingsstatus ontbreken. |
| [#451](https://github.com/BimmerGestalt/AAIdrive/issues/451) | De melding specificeert geen overgang, verwacht pictogram of betrokken iDrive-versie. |
| [#360](https://github.com/BimmerGestalt/AAIdrive/issues/360) | De melding bevat geen bruikbare fouttekst of reproduceerbare aanmeldstappen. |
| [#356](https://github.com/BimmerGestalt/AAIdrive/issues/356) | Verschillen tussen oude releasekandidaten isoleren geen huidige fout bij appwissels. |
| [#355](https://github.com/BimmerGestalt/AAIdrive/issues/355) | Ontgrendelvereiste verdween destijds; huidige achtergrondstart op vergrendelde telefoons blijft apparaatafhankelijk. |
| [#329](https://github.com/BimmerGestalt/AAIdrive/issues/329) | Afgebroken Spotify-aanmelding verklaart niet waarom handmatig starten soms nodig bleef. |
| [#323](https://github.com/BimmerGestalt/AAIdrive/issues/323) | Historische verbindingscrash kreeg een kandidaatwijziging zonder overtuigende bevestiging op hardware. |
| [#269](https://github.com/BimmerGestalt/AAIdrive/issues/269) | De historische crash kreeg een aanpassing, maar actuele reproductie ontbreekt. |
| [#202](https://github.com/BimmerGestalt/AAIdrive/issues/202) | De toestemmingsdialoog verscheen uiteindelijk; lokale netwerkblokkering bleef een vermoeden. |
| [#194](https://github.com/BimmerGestalt/AAIdrive/issues/194) | Weermeldingen zijn bruikbaar, maar een zelfstandige voorspelling vereist een gegevensbron. |
| [#137](https://github.com/BimmerGestalt/AAIdrive/issues/137) | Tidal-bediening herstelde, maar de eerste crash bleef onvoldoende verklaard. |
| [#67](https://github.com/BimmerGestalt/AAIdrive/issues/67) | Vastlopen verdween na herinschakelen, maar aanleiding en concrete fout ontbreken. |
| [#54](https://github.com/BimmerGestalt/AAIdrive/issues/54) | De discussie vermengt meldingsiconen, Bluetooth en Amazon-bediening zonder eenduidige oorzaak. |
| [#41](https://github.com/BimmerGestalt/AAIdrive/issues/41) | De WhatsApp-melding bevat geen reproductie, voorbeeldgegevens of informatie over onderdrukking. |
| [#36](https://github.com/BimmerGestalt/AAIdrive/issues/36) | Focusverlies, verbindingsuitval en crashes zijn zonder verdere gegevens niet te scheiden. |
