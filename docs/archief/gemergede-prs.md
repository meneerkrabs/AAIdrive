# Gemergede PR’s (233)

[Terug naar de beoordeling](README.md) · Eerste selectie op basis van de fork bij `894171fc`. Een voorstel of testidee is geen bewezen fout. De nummers verwijzen naar de oorspronkelijke bronnen.

## Voorstel (10)

| Bron | Beoordeling | Mogelijke vervolgstap |
| --- | --- | --- |
| [#858](https://github.com/BimmerGestalt/AAIdrive/pull/858) | Zonder parkeerremsignaal wacht combine; stilstand kan bovendien parkeerrem suggereren. | CDSMetrics.kt en CarDetailedInfo.kt: begin met onbekende parkeerremstatus, toon remcontact direct en behandel 16 niet als bevestigde parkeerrem. |
| [#665](https://github.com/BimmerGestalt/AAIdrive/pull/665) | Kompasgrenzen 302,5° en 347,5° verschuiven zowel richtingstekst als pijlen. | CDSMetrics.kt: gebruik gedeelde sectorgrenzen 292,5° en 337,5°; controleer 300° als noordwest en 340° als noord. |
| [#478](https://github.com/BimmerGestalt/AAIdrive/pull/478) | De wachtrij gebruikt de Web API, maar Bladeren gebruikt alleen App Remote. | SpotifyAppController.kt: gebruik getPlaylistSongs ook voor gewone playlistmappen, behoud afspeelbare rijen en App Remote als terugval; simuleer 437 tegenover 350 nummers. |
| [#461](https://github.com/BimmerGestalt/AAIdrive/pull/461) | De Play-variant beperkt pakketzichtbaarheid; appnaam en meldingsicoon kunnen beide ontbreken. | NotificationParser.kt en PhoneAppResources.kt: gebruik bij ontbrekende naam en onleesbaar pictogram een neutraal lokaal label en icoon zonder extra pakketrechten. |
| [#400](https://github.com/BimmerGestalt/AAIdrive/pull/400) | Artiestenlijsten missen de volgordecontrole die favorieten bij hergebruik wel krijgen. | SpotifyAppController.kt: vergelijk alle track-URI’s bij naamtreffer en ongewijzigde bron; gebruik bij afwijking App Remote zonder de lijst te overschrijven. |
| [#335](https://github.com/BimmerGestalt/AAIdrive/pull/335) | Wisselen van voorgelezen melding blokkeert de aanroepende thread een halve seconde. | ReadoutInteractions.kt: vervang Thread.sleep door annuleerbaar uitstel; controleer dat Terug of een nieuwere selectie de wachtende voorlezing stopt. |
| [#263](https://github.com/BimmerGestalt/AAIdrive/pull/263) | Spotify verbergt en herkent tijdelijke lijsten nog op titel alleen. | SpotifyAppController.kt: koppel verbergen en speciale wachtrijen aan opgeslagen URI’s; laat gelijknamige gebruikerslijsten met andere URI zichtbaar en normaal afspeelbaar. |
| [#187](https://github.com/BimmerGestalt/AAIdrive/pull/187) | AppAuth kiest vrij een browser, maar ontbrekende browsers blijven onafgevangen. | SpotifyAuthorizationActivity.kt: vang ActivityNotFoundException bij intentopbouw en starten af; meld de ontbrekende browser en retourneer AUTHORIZATION_FAILED. |
| [#128](https://github.com/BimmerGestalt/AAIdrive/pull/128) | Een late rijaanvraag kan na wachtrijverkorting buiten de lijst vallen. | EnqueuedView.kt: valideer venstergrenzen vóór beide subList-aanroepen; negeer oude rijverzoeken na verkorting of leegmaken. |
| [#113](https://github.com/BimmerGestalt/AAIdrive/pull/113) | Crowdin mist de afzonderlijke forkbestanden voor navigatie, diagnostiek en assistentteksten. | crowdin.yml: voeg drive.xml, diagnostics.xml en other2.xml expliciet toe en controleer lokaal de doelpaden zonder Nederlandse vertalingen te overschrijven. |

## Testidee (16)

| Bron | Beoordeling | Mogelijke vervolgstap |
| --- | --- | --- |
| [#931](https://github.com/BimmerGestalt/AAIdrive/pull/931) | GPS-labels gebruiken zes decimalen maar de decimaalscheiding verschilt per taal. | CarDetailedInfo.kt: controleer negatieve voorbeeldcoördinaten met zes decimalen, komma in nl-NL, punt in en-US en gradenteken. |
| [#925](https://github.com/BimmerGestalt/AAIdrive/pull/925) | Mapbox gebruikt android-ndk27, maar de uiteindelijke APK bepaalt de compatibiliteit. | app/build.gradle: controleer bibliotheekuitlijning en open de kaart op Android met 16 KiB-pagina’s. |
| [#866](https://github.com/BimmerGestalt/AAIdrive/pull/866) | Het brandstofniveau wacht via combine op het eerste motorgegeven. | CarDetailedInfo.kt: lever niveau en eenheid zonder ENGINE.INFO; verwacht generiek label, daarna diesel bij code 6. |
| [#710](https://github.com/BimmerGestalt/AAIdrive/pull/710) | CarDetailedView wist de tabel expliciet, maar GPS-snelheid kan uitblijven. | CarInfoAppTest.kt: wissel van GPS naar Sport en terug zonder snelheidssample; controleer dat beide onderste sportwaarden verdwijnen. |
| [#579](https://github.com/BimmerGestalt/AAIdrive/pull/579) | Spotify filtert onspeelbare nummers terwijl paginering ruwe posities gebruikt. | SpotifyWebApiTest.kt: plaats onspeelbare nummers rond een paginagrens; controleer vervolgpositie en volgorde van speelbare nummers. |
| [#575](https://github.com/BimmerGestalt/AAIdrive/pull/575) | Vaste stappen van drie UTF-16-eenheden kunnen samengestelde tekens splitsen. | TextScrollerTest.kt: plaats een surrogaatpaar over de eerste stapgrens; verwacht nooit een los surrogaat. |
| [#567](https://github.com/BimmerGestalt/AAIdrive/pull/567) | Zoekgeschiedenis wordt rechtstreeks uit JSON geladen zonder controle op geldigheid. | SearchInputView.kt: simuleer beschadigde en te lange geschiedenis; verwacht bruikbare zoekinvoer en maximaal acht geldige suggesties uit de historie. |
| [#419](https://github.com/BimmerGestalt/AAIdrive/pull/419) | Spotify schrijft in blokken; een latere schrijffout kan gedeeltelijke wijzigingen achterlaten. | SpotifyWebApiTest.kt: laat na honderd nummers de volgende toevoeging mislukken; verwacht geen succes en geen verdere blokken. |
| [#409](https://github.com/BimmerGestalt/AAIdrive/pull/409) | MINI ID5 zonder XL kan bij randvullende kaartweergave hoeken verliezen. | MapAppMode.kt: controleer op een geparkeerde MINI ID5 zonder XL of kaartlabels met en zonder zijbalk zichtbaar blijven. |
| [#229](https://github.com/BimmerGestalt/AAIdrive/pull/229) | Een bestaande Spotify-client slaat na verkenning ook de zoekbaarheidsupdate over. | SpotifyWebApi.kt: initialiseer eerst met isProbing=true en daarna normaal; verwacht één client en zichtbare zoekfunctie. |
| [#219](https://github.com/BimmerGestalt/AAIdrive/pull/219) | De artiestenterugval verwijdert nog de eerste rij bij gelijke context-URI. | SpotifyMusicAppControllerTest.kt: controleer dat een actieve afspeellijst bovenaan Bladeren zichtbaar blijft en alleen de artiestenweergave de shuffleknop weglaat. |
| [#139](https://github.com/BimmerGestalt/AAIdrive/pull/139) | Een ontbrekend actiepictogram mag de overige mediabediening niet verstoren. | CustomAction.kt: simuleer een onvindbaar pictogram; verwacht behoud van actienaam en opdracht zonder afbeelding. |
| [#136](https://github.com/BimmerGestalt/AAIdrive/pull/136) | Geneste bladerpagina’s en vertraagde albumhoezen delen herbruikbare iDrive-schermen. | MusicAppTest.kt: open drie niveaus, ga terug en lever de laatste hoes vertraagd; controleer bovenliggende selectie en pictogram. |
| [#118](https://github.com/BimmerGestalt/AAIdrive/pull/118) | Bij wegvallende ondersteuning schakelt PlaybackView herhalen uit zonder de knop te verbergen. | MusicAppTest.kt: wissel van ondersteunde naar niet-ondersteunde speler en terug; controleer zichtbaarheid, bediening en tooltip van Herhalen. |
| [#101](https://github.com/BimmerGestalt/AAIdrive/pull/101) | Gelijke of ontbrekende wachtrij-ID’s kunnen meerdere regels tegelijk markeren. | EnqueuedView.kt: test dubbele en ontbrekende queueId; verwacht hoogstens één vinkje en geen automatische focus bij twijfel. |
| [#32](https://github.com/BimmerGestalt/AAIdrive/pull/32) | Android Oreo valt nog binnen het ondersteunde bereik van MainService. | MainService.kt: controleer op API 26 bij verbindingsstart zonder tunnel of de voorgrondmelding tijdig verschijnt. |

## Aanwezig (199)

| Bron | Beoordeling |
| --- | --- |
| [#947](https://github.com/BimmerGestalt/AAIdrive/pull/947) | Alleen winkelteksten in Duits, Pools, Russisch en Zweeds ingekort. |
| [#924](https://github.com/BimmerGestalt/AAIdrive/pull/924) | Poolse meldingsrechten en Toyota-installatiehulp zijn al opgenomen in de fork. |
| [#919](https://github.com/BimmerGestalt/AAIdrive/pull/919) | Russische appteksten bijgewerkt zonder wijzigingen aan de bediening. |
| [#916](https://github.com/BimmerGestalt/AAIdrive/pull/916) | BMW- en MINI-installatieteksten zijn al bijgewerkt in vier talen. |
| [#906](https://github.com/BimmerGestalt/AAIdrive/pull/906) | Italiaanse appvertaling en drie winkelvertalingen zitten in de geschiedenis. |
| [#894](https://github.com/BimmerGestalt/AAIdrive/pull/894) | Duitse, Russische en Zweedse installatiehulp kreeg later nog revisie 916. |
| [#888](https://github.com/BimmerGestalt/AAIdrive/pull/888) | Russische teksten voor zowel app als winkel bijgewerkt. |
| [#879](https://github.com/BimmerGestalt/AAIdrive/pull/879) | Alleen Duitse, Russische en Zweedse winkelteksten zijn gewijzigd. |
| [#876](https://github.com/BimmerGestalt/AAIdrive/pull/876) | Turkse appteksten en winkelbeschrijving zijn beide al opgenomen. |
| [#875](https://github.com/BimmerGestalt/AAIdrive/pull/875) | Turkse vertaling toegevoegd met bijbehorende keuzeteksten voor Android. |
| [#868](https://github.com/BimmerGestalt/AAIdrive/pull/868) | Vertalingen voor benzine en diesel zijn in drie talen opgenomen. |
| [#863](https://github.com/BimmerGestalt/AAIdrive/pull/863) | CarDetailedInfo hergebruikt de labelopmaak; deze opschoning verandert geen voertuiggegevens. |
| [#862](https://github.com/BimmerGestalt/AAIdrive/pull/862) | Zweedse appvertaling bijgewerkt zonder wijzigingen aan de voertuiglogica. |
| [#861](https://github.com/BimmerGestalt/AAIdrive/pull/861) | Duitse en Russische teksten voor navigatie en verbruikseenheden zijn geïntegreerd. |
| [#848](https://github.com/BimmerGestalt/AAIdrive/pull/848) | De drie historische README-linkcorrecties zitten in de forkgeschiedenis. |
| [#847](https://github.com/BimmerGestalt/AAIdrive/pull/847) | Stuurhoek en versnelling gebruiken richtingpijlen en absolute waarden rond nul. |
| [#846](https://github.com/BimmerGestalt/AAIdrive/pull/846) | Gradle gebruikt bij lokale wijzigingen de bouwtijd voor COMMIT_TIME. |
| [#842](https://github.com/BimmerGestalt/AAIdrive/pull/842) | Duitse appteksten aangepast zonder wijzigingen aan de schermlogica. |
| [#827](https://github.com/BimmerGestalt/AAIdrive/pull/827) | Duitse en Russische taalbestanden zijn in de fork opgenomen. |
| [#811](https://github.com/BimmerGestalt/AAIdrive/pull/811) | Nederlandse appteksten plus Duitse en Russische winkelteksten bijgewerkt. |
| [#810](https://github.com/BimmerGestalt/AAIdrive/pull/810) | De Toyota-installatiehulp is al vertaald in negen appvarianten. |
| [#809](https://github.com/BimmerGestalt/AAIdrive/pull/809) | Italiaanse vertalingen van app en winkel zijn beide bijgewerkt. |
| [#808](https://github.com/BimmerGestalt/AAIdrive/pull/808) | ID5StatusbarApp laadt de aanvullende tekstbron voor statusbalklabels al. |
| [#807](https://github.com/BimmerGestalt/AAIdrive/pull/807) | De Sentry-variant vangt uitzonderingen bij het versturen van gebeurtenissen af. |
| [#803](https://github.com/BimmerGestalt/AAIdrive/pull/803) | Zweedse assistentrechten en afsluittekst zijn naast winkelteksten al verwerkt. |
| [#802](https://github.com/BimmerGestalt/AAIdrive/pull/802) | CarInfoApp kiest al tussen het MINI-pictogram en het algemene voertuigpictogram. |
| [#800](https://github.com/BimmerGestalt/AAIdrive/pull/800) | De Russische uitleg over schermvullende assistentmeldingen is al geïntegreerd. |
| [#764](https://github.com/BimmerGestalt/AAIdrive/pull/764) | Zweedse appteksten en winkelbeschrijvingen in meerdere talen bijgewerkt. |
| [#736](https://github.com/BimmerGestalt/AAIdrive/pull/736) | De feitelijke merge wijzigt zes vertalingen, geen verbindingscode of muziekinstellingen. |
| [#735](https://github.com/BimmerGestalt/AAIdrive/pull/735) | Spaanse appvertaling bijgewerkt zonder wijziging van de programmatuur. |
| [#731](https://github.com/BimmerGestalt/AAIdrive/pull/731) | Vertaalde labels voor sportweergave, koppel en GPS zijn al samengevoegd. |
| [#730](https://github.com/BimmerGestalt/AAIdrive/pull/730) | Spaanse tekstcorrecties zijn opgenomen en later opnieuw bijgewerkt. |
| [#725](https://github.com/BimmerGestalt/AAIdrive/pull/725) | Spaanse kalenderteksten voor komende afspraken en lege lijsten zijn opgenomen. |
| [#720](https://github.com/BimmerGestalt/AAIdrive/pull/720) | Roemeense appteksten zijn bijgewerkt zonder aanvullende gedragswijziging. |
| [#719](https://github.com/BimmerGestalt/AAIdrive/pull/719) | Spaanse uitleg over meldingsrechten en het kalendermenu is al verwerkt. |
| [#715](https://github.com/BimmerGestalt/AAIdrive/pull/715) | Poolse appvertaling aangepast zonder wijzigingen aan de schermen. |
| [#714](https://github.com/BimmerGestalt/AAIdrive/pull/714) | Vertalingen van sport-, GPS- en klimaatpagina’s staan in de forkgeschiedenis. |
| [#711](https://github.com/BimmerGestalt/AAIdrive/pull/711) | De basiscategorie bevat al een sportweergave met voertuiggegevens. |
| [#703](https://github.com/BimmerGestalt/AAIdrive/pull/703) | Lokale Crowdin-commit 7cece396 komt overeen qua bestanden en wijzigingsaantallen. |
| [#701](https://github.com/BimmerGestalt/AAIdrive/pull/701) | De gedragscode staat al in CODE_OF_CONDUCT.md in de projectmap. |
| [#697](https://github.com/BimmerGestalt/AAIdrive/pull/697) | Vereenvoudigd Chinese teksten voor CDS-rechten en afsluiten zijn geïntegreerd. |
| [#692](https://github.com/BimmerGestalt/AAIdrive/pull/692) | Duitse appvertaling opgenomen en in latere taalrondes bijgewerkt. |
| [#691](https://github.com/BimmerGestalt/AAIdrive/pull/691) | Duitse labels voor rijgegevens en hulpaccu zijn al opgenomen. |
| [#688](https://github.com/BimmerGestalt/AAIdrive/pull/688) | Italiaanse, Roemeense, Russische en Zweedse appteksten zijn bijgewerkt. |
| [#683](https://github.com/BimmerGestalt/AAIdrive/pull/683) | Zweedse labels voor binnen- en buitentemperatuur zijn al verwerkt. |
| [#681](https://github.com/BimmerGestalt/AAIdrive/pull/681) | Zweedse appteksten opgenomen en later verder aangevuld via Crowdin. |
| [#677](https://github.com/BimmerGestalt/AAIdrive/pull/677) | Vertalingen van motor- en olietemperatuurlabels zijn in zes talen verwerkt. |
| [#656](https://github.com/BimmerGestalt/AAIdrive/pull/656) | Alleen winkelvertalingen bijgewerkt, waaronder Nederlands, Frans en Portugees. |
| [#655](https://github.com/BimmerGestalt/AAIdrive/pull/655) | Italiaanse Toyota-installatieteksten zijn al in de app opgenomen. |
| [#648](https://github.com/BimmerGestalt/AAIdrive/pull/648) | Portugese vertaling van app en winkel is al opgenomen. |
| [#647](https://github.com/BimmerGestalt/AAIdrive/pull/647) | De ongebruikte Travis-configuratie en bijbehorende Gradle-hulp zijn al verwijderd. |
| [#646](https://github.com/BimmerGestalt/AAIdrive/pull/646) | De historische badgecorrectie betreft alleen de bouwstatus in README.md. |
| [#642](https://github.com/BimmerGestalt/AAIdrive/pull/642) | Teksten voor afsluiten, meldingsrechten en Toyota-installatie zijn al geïntegreerd. |
| [#630](https://github.com/BimmerGestalt/AAIdrive/pull/630) | Zes appvertalingen bijgewerkt, waaronder Duits, Hongaars en Roemeens. |
| [#598](https://github.com/BimmerGestalt/AAIdrive/pull/598) | Portugese kaartinstellingen en uitleg over Bluetooth zijn al opgenomen. |
| [#576](https://github.com/BimmerGestalt/AAIdrive/pull/576) | De Roemeense waarschuwing voor breedbeeldproblemen is al bijgewerkt. |
| [#568](https://github.com/BimmerGestalt/AAIdrive/pull/568) | Roemeense teksten melden ontbrekende breedbeeldondersteuning en mogelijke vastlopers al. |
| [#566](https://github.com/BimmerGestalt/AAIdrive/pull/566) | Italiaanse en Zweedse breedbeeldwaarschuwingen zijn verwerkt, zonder wijziging van schermgedrag. |
| [#565](https://github.com/BimmerGestalt/AAIdrive/pull/565) | Duitse, Italiaanse, Nederlandse en Russische appvertalingen zijn opgenomen. |
| [#561](https://github.com/BimmerGestalt/AAIdrive/pull/561) | Duitse teksten voor snelbestemmingen en ongeldige kaartsleutels zijn geïntegreerd. |
| [#557](https://github.com/BimmerGestalt/AAIdrive/pull/557) | Meerdere appvertalingen plus Franse en Nederlandse winkelteksten bijgewerkt. |
| [#555](https://github.com/BimmerGestalt/AAIdrive/pull/555) | De Zweedse bestemmingslabels voor kaart en snelkeuze zijn opgenomen. |
| [#552](https://github.com/BimmerGestalt/AAIdrive/pull/552) | Appteksten bijgewerkt voor Hongaars, Italiaans, Pools, Roemeens en Russisch. |
| [#550](https://github.com/BimmerGestalt/AAIdrive/pull/550) | Vertalingen voor kaartfouten en Spotify-bibliotheek omvatten ook het Nederlands. |
| [#548](https://github.com/BimmerGestalt/AAIdrive/pull/548) | Zeven appvertalingen en de Roemeense winkeltekst zijn bijgewerkt. |
| [#546](https://github.com/BimmerGestalt/AAIdrive/pull/546) | Duitse Bluetooth-uitleg voor kaarten en bijbehorende winkelteksten zijn geïntegreerd. |
| [#545](https://github.com/BimmerGestalt/AAIdrive/pull/545) | Italiaanse appteksten en Zweedse winkelteksten zijn al opgenomen. |
| [#541](https://github.com/BimmerGestalt/AAIdrive/pull/541) | Nederlandse Bluetooth-kaarthulp is samen met andere app- en winkelteksten verwerkt. |
| [#535](https://github.com/BimmerGestalt/AAIdrive/pull/535) | Acht appvertalingen bijgewerkt, waaronder Nederlands, Pools en Zweeds. |
| [#531](https://github.com/BimmerGestalt/AAIdrive/pull/531) | Navigatiestatus en routeherberekening kregen al vertalingen in zes talen. |
| [#526](https://github.com/BimmerGestalt/AAIdrive/pull/526) | Brede vertaalronde omvat onder andere vereenvoudigd Chinees, Hebreeuws en Japans. |
| [#519](https://github.com/BimmerGestalt/AAIdrive/pull/519) | Italiaanse teksten voor kalenderkeuze en lege kalenderlijsten zijn opgenomen. |
| [#515](https://github.com/BimmerGestalt/AAIdrive/pull/515) | Nederlandse appvertaling bijgewerkt zonder wijzigingen aan Android- of voertuiglogica. |
| [#513](https://github.com/BimmerGestalt/AAIdrive/pull/513) | Portugese en Roemeense kalenderbeschrijvingen zijn in app en winkel verwerkt. |
| [#506](https://github.com/BimmerGestalt/AAIdrive/pull/506) | Appteksten en winkelteksten bijgewerkt voor onder andere Duits en Italiaans. |
| [#503](https://github.com/BimmerGestalt/AAIdrive/pull/503) | Kalenderlijsten en komende afspraken kregen al teksten in vijf talen. |
| [#487](https://github.com/BimmerGestalt/AAIdrive/pull/487) | Zes appvertalingen bijgewerkt, waaronder Nederlands, Italiaans en Russisch. |
| [#486](https://github.com/BimmerGestalt/AAIdrive/pull/486) | De Duitse kalenderuitleg en afspraakdetails zijn al vertaald. |
| [#480](https://github.com/BimmerGestalt/AAIdrive/pull/480) | Vertaalronde bevat ook een eerder samengevoegde wijziging aan CalendarDayView. |
| [#476](https://github.com/BimmerGestalt/AAIdrive/pull/476) | Hongaarse, Italiaanse, Poolse, Roemeense en Zweedse appteksten bijgewerkt. |
| [#472](https://github.com/BimmerGestalt/AAIdrive/pull/472) | Installatiehulp voor beide automerken en kalenderdetails zijn al vertaald. |
| [#470](https://github.com/BimmerGestalt/AAIdrive/pull/470) | Italiaanse appteksten en bijbehorende winkelvertaling zijn al opgenomen. |
| [#466](https://github.com/BimmerGestalt/AAIdrive/pull/466) | Vertaalde kalendermenu’s en activeringsteksten zijn opgenomen, onder meer in Hindi. |
| [#462](https://github.com/BimmerGestalt/AAIdrive/pull/462) | Zeven appvertalingen bijgewerkt, waaronder Duits, Nederlands en Zweeds. |
| [#457](https://github.com/BimmerGestalt/AAIdrive/pull/457) | Alleen de Italiaanse winkelomschrijving veranderde, niet de app zelf. |
| [#450](https://github.com/BimmerGestalt/AAIdrive/pull/450) | Winkelslogans in Duits, Hebreeuws en Zweeds zijn al samengevoegd. |
| [#444](https://github.com/BimmerGestalt/AAIdrive/pull/444) | Hongaarse en Nederlandse appteksten zijn naast meerdere winkelvertalingen geïntegreerd. |
| [#443](https://github.com/BimmerGestalt/AAIdrive/pull/443) | Zes appvertalingen bijgewerkt, waaronder Hongaars, Pools en Russisch. |
| [#442](https://github.com/BimmerGestalt/AAIdrive/pull/442) | Teksten over gestopte achtergrondprocessen en Android-beperkingen zijn al vertaald. |
| [#439](https://github.com/BimmerGestalt/AAIdrive/pull/439) | Hongaarse, Italiaanse en Zweedse appteksten zijn reeds opgenomen. |
| [#433](https://github.com/BimmerGestalt/AAIdrive/pull/433) | De Spaanse eenheid voor hoogte boven zeeniveau is al verwerkt. |
| [#431](https://github.com/BimmerGestalt/AAIdrive/pull/431) | Spaanse vertaalwijziging opgenomen en later verder bijgewerkt via Crowdin. |
| [#427](https://github.com/BimmerGestalt/AAIdrive/pull/427) | Duitse teksten voor CDS-rechten, audiolay-out en uitbreidingen zijn geïntegreerd. |
| [#418](https://github.com/BimmerGestalt/AAIdrive/pull/418) | Vertalingen van audiolay-out, uitbreidingen en analyseopties zijn al opgenomen. |
| [#416](https://github.com/BimmerGestalt/AAIdrive/pull/416) | Zes appvertalingen bijgewerkt, waaronder Hongaars, Nederlands en Zweeds. |
| [#413](https://github.com/BimmerGestalt/AAIdrive/pull/413) | Russische uitleg over gebruiksstatistieken en activering is al verwerkt. |
| [#412](https://github.com/BimmerGestalt/AAIdrive/pull/412) | Portugese appteksten opgenomen zonder aanpassing aan de bedieningslogica. |
| [#408](https://github.com/BimmerGestalt/AAIdrive/pull/408) | Italiaanse, Nederlandse, Poolse en Zweedse appteksten zijn opgenomen. |
| [#402](https://github.com/BimmerGestalt/AAIdrive/pull/402) | Spaanse en Poolse teksten voor CDS-rechten en assistentmeldingen zijn opgenomen. |
| [#399](https://github.com/BimmerGestalt/AAIdrive/pull/399) | Vertalingen voor CDS-rechten en geweigerde Spotify-toestemming zijn al verwerkt. |
| [#381](https://github.com/BimmerGestalt/AAIdrive/pull/381) | Zeven vertalingen van appteksten bijgewerkt, waaronder Nederlands en Pools. |
| [#379](https://github.com/BimmerGestalt/AAIdrive/pull/379) | Italiaanse en Zweedse teksten beschrijven tijdelijke afspeellijsten en CDS-rechten. |
| [#378](https://github.com/BimmerGestalt/AAIdrive/pull/378) | Spaanse appteksten opgenomen en in volgende vertaalrondes herzien. |
| [#374](https://github.com/BimmerGestalt/AAIdrive/pull/374) | De tijdelijke afspeellijst kreeg al vier vertalingen, waaronder Nederlands. |
| [#372](https://github.com/BimmerGestalt/AAIdrive/pull/372) | Hongaarse, Italiaanse, Nederlandse en Russische appteksten zijn bijgewerkt. |
| [#359](https://github.com/BimmerGestalt/AAIdrive/pull/359) | Hongaarse en Italiaanse teksten voor Spotify-weergave en USB-vereisten zijn geïntegreerd. |
| [#351](https://github.com/BimmerGestalt/AAIdrive/pull/351) | Vereenvoudigd Chinese en Russische appvertalingen zijn beide opgenomen. |
| [#349](https://github.com/BimmerGestalt/AAIdrive/pull/349) | Hongaarse teksten voor voorlezen en navigatieoverdracht zijn al opgenomen. |
| [#341](https://github.com/BimmerGestalt/AAIdrive/pull/341) | Japanse en Nederlandse appteksten bijgewerkt zonder wijziging aan zoeklogica. |
| [#339](https://github.com/BimmerGestalt/AAIdrive/pull/339) | Uitleg over achtergrondtoestemming is al in zeven talen verwerkt. |
| [#337](https://github.com/BimmerGestalt/AAIdrive/pull/337) | Vijf appvertalingen aangepast, waaronder Hongaars, Nederlands en Russisch. |
| [#324](https://github.com/BimmerGestalt/AAIdrive/pull/324) | Hongaarse en Russische tekstwijzigingen zijn in de fork opgenomen. |
| [#319](https://github.com/BimmerGestalt/AAIdrive/pull/319) | Franse en Hongaarse labels voor meldingskanalen zijn al geïntegreerd. |
| [#314](https://github.com/BimmerGestalt/AAIdrive/pull/314) | Hongaarse en Poolse appteksten zijn via Crowdin bijgewerkt. |
| [#312](https://github.com/BimmerGestalt/AAIdrive/pull/312) | Vertaalde raamaanduidingen voor bestuurder en passagier zijn al opgenomen. |
| [#311](https://github.com/BimmerGestalt/AAIdrive/pull/311) | De fork filtert al op titel, artiest, ondertitel en album. |
| [#309](https://github.com/BimmerGestalt/AAIdrive/pull/309) | Hongaarse teksten voor assistentkanaal, compatibiliteit en USB-status zijn geïntegreerd. |
| [#302](https://github.com/BimmerGestalt/AAIdrive/pull/302) | Hongaarse appvertaling opgenomen zonder veranderingen aan de schermlogica. |
| [#301](https://github.com/BimmerGestalt/AAIdrive/pull/301) | Italiaanse en Russische installatieknoppen en hoogte-eenheden zijn al verwerkt. |
| [#300](https://github.com/BimmerGestalt/AAIdrive/pull/300) | Zes taalbestanden bijgewerkt, waaronder Duits, Nederlands en Pools. |
| [#299](https://github.com/BimmerGestalt/AAIdrive/pull/299) | Vertalingen van installatieknoppen en de volgende stap zijn geïntegreerd. |
| [#298](https://github.com/BimmerGestalt/AAIdrive/pull/298) | Russische en Zweedse tekstwijzigingen zijn in de fork opgenomen. |
| [#297](https://github.com/BimmerGestalt/AAIdrive/pull/297) | Duitse welkomstteksten en de voertuiggegevenspagina zijn al bijgewerkt. |
| [#296](https://github.com/BimmerGestalt/AAIdrive/pull/296) | Meertalige appupdate omvat ook Esperanto, Japans en Nederlands. |
| [#277](https://github.com/BimmerGestalt/AAIdrive/pull/277) | Poolse appnaam en teksten voor meldingstoegang zijn al verwerkt. |
| [#273](https://github.com/BimmerGestalt/AAIdrive/pull/273) | De kleine Bluetooth-correctie in BtStatus zit in de lokale geschiedenis. |
| [#272](https://github.com/BimmerGestalt/AAIdrive/pull/272) | De Italiaanse Bluetooth-tip staat al in de vertaalgeschiedenis. |
| [#266](https://github.com/BimmerGestalt/AAIdrive/pull/266) | Brede appvertaling omvat onder meer Esperanto, Portugees en Zweeds. |
| [#262](https://github.com/BimmerGestalt/AAIdrive/pull/262) | Nederlandse en Russische appteksten zijn via Crowdin bijgewerkt. |
| [#261](https://github.com/BimmerGestalt/AAIdrive/pull/261) | Italiaanse en Zweedse assistenttips en installatiehulp zijn al geïntegreerd. |
| [#258](https://github.com/BimmerGestalt/AAIdrive/pull/258) | Italiaanse appteksten aangepast en later opnieuw bijgewerkt via Crowdin. |
| [#257](https://github.com/BimmerGestalt/AAIdrive/pull/257) | Duitse installatiehulp voor BMW Connected en MINI Connected is opgenomen. |
| [#250](https://github.com/BimmerGestalt/AAIdrive/pull/250) | Russische appvertaling opgenomen zonder veranderingen aan de bediening. |
| [#249](https://github.com/BimmerGestalt/AAIdrive/pull/249) | Italiaanse en Zweedse waarschuwingen voor appconflicten en USB-vereisten zijn verwerkt. |
| [#243](https://github.com/BimmerGestalt/AAIdrive/pull/243) | Russische tekstcorrecties zijn in latere vertaalrondes verder bijgewerkt. |
| [#242](https://github.com/BimmerGestalt/AAIdrive/pull/242) | Spaanse labels voor verbindingsmeldingen en Spotify-kanalen zijn al opgenomen. |
| [#237](https://github.com/BimmerGestalt/AAIdrive/pull/237) | Italiaanse taalupdate opgenomen zonder bijkomende aanpassingen aan voertuigfuncties. |
| [#236](https://github.com/BimmerGestalt/AAIdrive/pull/236) | Russische benamingen voor assistent- en verbindingskanalen zijn al verwerkt. |
| [#235](https://github.com/BimmerGestalt/AAIdrive/pull/235) | Roemeense appvertaling opgenomen en in latere vertaalrondes bijgewerkt. |
| [#230](https://github.com/BimmerGestalt/AAIdrive/pull/230) | Vertalingen van het meldingscentrum en bevestigingslabel zijn al geïntegreerd. |
| [#218](https://github.com/BimmerGestalt/AAIdrive/pull/218) | Italiaanse appvertaling is opgenomen en later meermaals bijgewerkt. |
| [#215](https://github.com/BimmerGestalt/AAIdrive/pull/215) | Spotify-autorisatie en volledige zoekresultaten kregen al Nederlandse en andere vertalingen. |
| [#211](https://github.com/BimmerGestalt/AAIdrive/pull/211) | Nederlandse appteksten zijn via deze vroege vertaalronde bijgewerkt. |
| [#209](https://github.com/BimmerGestalt/AAIdrive/pull/209) | Italiaanse en Nederlandse uitleg over meldingsrechten en sms-toegang is geïntegreerd. |
| [#206](https://github.com/BimmerGestalt/AAIdrive/pull/206) | Duitse en Zweedse appvertalingen zijn in de geschiedenis opgenomen. |
| [#203](https://github.com/BimmerGestalt/AAIdrive/pull/203) | Zweedse teksten voor adreszoeken en mislukte navigatieoverdracht zijn opgenomen. |
| [#201](https://github.com/BimmerGestalt/AAIdrive/pull/201) | Duitse en Italiaanse appteksten zijn samen via Crowdin bijgewerkt. |
| [#200](https://github.com/BimmerGestalt/AAIdrive/pull/200) | BrowsePageModel en afzonderlijke invoerschermen voor zoeken en filteren bestaan al. |
| [#199](https://github.com/BimmerGestalt/AAIdrive/pull/199) | Spotify-zoekfunctie is aanwezig, inclusief suggesties en volledige resultaten in iDrive. |
| [#198](https://github.com/BimmerGestalt/AAIdrive/pull/198) | Vertalingen voor standaardantwoorden en de toevoegknop zijn al verwerkt. |
| [#196](https://github.com/BimmerGestalt/AAIdrive/pull/196) | SpotifyWebApi vangt algemene fouten af en geeft annulering van API-aanroepen door. |
| [#193](https://github.com/BimmerGestalt/AAIdrive/pull/193) | Duitse en Zweedse uitleg over achtergrondmuziekrechten is al opgenomen. |
| [#192](https://github.com/BimmerGestalt/AAIdrive/pull/192) | Italiaanse en Zweedse appteksten zijn in deze vertaalronde bijgewerkt. |
| [#190](https://github.com/BimmerGestalt/AAIdrive/pull/190) | Duitse en Italiaanse labels voor spraakondersteuning en voertuigtaal zijn verwerkt. |
| [#189](https://github.com/BimmerGestalt/AAIdrive/pull/189) | Zweedse appvertaling opgenomen zonder wijziging aan de programmatuur. |
| [#188](https://github.com/BimmerGestalt/AAIdrive/pull/188) | Het Italiaanse label voor de assistentpagina is al geïntegreerd. |
| [#186](https://github.com/BimmerGestalt/AAIdrive/pull/186) | Meldingskanalen kregen al vertalingen in elf talen, waaronder Esperanto. |
| [#185](https://github.com/BimmerGestalt/AAIdrive/pull/185) | Zweedse vertaalwijziging is opgenomen en later verder bijgewerkt. |
| [#184](https://github.com/BimmerGestalt/AAIdrive/pull/184) | Zweedse appnaam en omschrijvingen van meldingstoegang zijn al opgenomen. |
| [#179](https://github.com/BimmerGestalt/AAIdrive/pull/179) | Duitse appteksten zijn opgenomen en later via Crowdin herzien. |
| [#176](https://github.com/BimmerGestalt/AAIdrive/pull/176) | De Duitse tekst over voertuigfuncties is al verwerkt. |
| [#174](https://github.com/BimmerGestalt/AAIdrive/pull/174) | Duitse en Italiaanse appvertalingen zijn in de fork opgenomen. |
| [#172](https://github.com/BimmerGestalt/AAIdrive/pull/172) | Teksten over Spotify-bediening en audiocontext zijn in vier talen verwerkt. |
| [#170](https://github.com/BimmerGestalt/AAIdrive/pull/170) | Meerdere appvertalingen bijgewerkt, waaronder Esperanto, Frans en Nederlands. |
| [#167](https://github.com/BimmerGestalt/AAIdrive/pull/167) | De Android-navigatie gebruikt al DrawerLayout met een uitschuifbare NavigationView. |
| [#165](https://github.com/BimmerGestalt/AAIdrive/pull/165) | Spotify Web API en terugval op App Remote bestaan al. |
| [#164](https://github.com/BimmerGestalt/AAIdrive/pull/164) | Databinding staat aan en de telefooninterface gebruikt afzonderlijke weergavemodellen. |
| [#162](https://github.com/BimmerGestalt/AAIdrive/pull/162) | Italiaanse appvertaling opgenomen en later via Crowdin uitgebreid. |
| [#160](https://github.com/BimmerGestalt/AAIdrive/pull/160) | Poolse vertalingen voor appnaam en meldingsrechten zijn later opnieuw bijgewerkt. |
| [#158](https://github.com/BimmerGestalt/AAIdrive/pull/158) | Duitse appvertaling bijgewerkt zonder verandering van het appgedrag. |
| [#157](https://github.com/BimmerGestalt/AAIdrive/pull/157) | De Italiaanse optie voor omgekeerde kaartzoom is al vertaald. |
| [#156](https://github.com/BimmerGestalt/AAIdrive/pull/156) | GenericMusicAppControllerTest bevat al tests voor aangepaste media-acties. |
| [#155](https://github.com/BimmerGestalt/AAIdrive/pull/155) | Het algemene Italiaanse foutlabel is al in de app verwerkt. |
| [#146](https://github.com/BimmerGestalt/AAIdrive/pull/146) | Italiaanse teksten voor voorlezen en terugspoelen zijn al geïntegreerd. |
| [#144](https://github.com/BimmerGestalt/AAIdrive/pull/144) | Duitse en Italiaanse tekstwijzigingen zijn opgenomen in de app. |
| [#141](https://github.com/BimmerGestalt/AAIdrive/pull/141) | Russische omschrijvingen van meldingsrechten zijn al in de fork opgenomen. |
| [#127](https://github.com/BimmerGestalt/AAIdrive/pull/127) | AudioHmiState gebruikt geen appLogoModel; de oudere weergave behoudt het logo. |
| [#126](https://github.com/BimmerGestalt/AAIdrive/pull/126) | Meertalige appupdate omvat onder andere Spaans, Frans en Nederlands. |
| [#125](https://github.com/BimmerGestalt/AAIdrive/pull/125) | external.gradle haalt RHMI-bronnen al uit afzonderlijk aangeleverde officiële APK’s. |
| [#121](https://github.com/BimmerGestalt/AAIdrive/pull/121) | PlaybackView maakt album-, artiest- en nootpictogrammen al grijs voor AudioHmi. |
| [#116](https://github.com/BimmerGestalt/AAIdrive/pull/116) | Brede appvertaling bevat onder andere Esperanto, Nederlands en Roemeens. |
| [#107](https://github.com/BimmerGestalt/AAIdrive/pull/107) | PlaybackView werkt de shuffleknop al bij tijdens het hertekenen. |
| [#106](https://github.com/BimmerGestalt/AAIdrive/pull/106) | Portugese omschrijvingen van meldingstoegang zijn al bijgewerkt in de forkgeschiedenis. |
| [#100](https://github.com/BimmerGestalt/AAIdrive/pull/100) | Roemeense knoppen voor vooruit- en terugspoelen zijn al vertaald. |
| [#98](https://github.com/BimmerGestalt/AAIdrive/pull/98) | Ontbrekende Spaanse appteksten aangevuld en later via Crowdin bijgewerkt. |
| [#95](https://github.com/BimmerGestalt/AAIdrive/pull/95) | De Italiaanse taalbestanden zijn aanwezig en later verder aangevuld. |
| [#90](https://github.com/BimmerGestalt/AAIdrive/pull/90) | Franse appvertaling aangevuld na de oorspronkelijke introductie van Frans. |
| [#89](https://github.com/BimmerGestalt/AAIdrive/pull/89) | Poolse taalcorrecties voor meldingsrechten zijn opgenomen en later herzien. |
| [#88](https://github.com/BimmerGestalt/AAIdrive/pull/88) | De bestaande Poolse appvertaling is met deze wijziging bijgewerkt. |
| [#87](https://github.com/BimmerGestalt/AAIdrive/pull/87) | Roemeense installatiehulp voor ontbrekende beveiligingsdienst en Bluetooth-status is geïntegreerd. |
| [#86](https://github.com/BimmerGestalt/AAIdrive/pull/86) | Duitse appvertaling bijgewerkt met aangepaste benaming voor Bluetooth-audio. |
| [#80](https://github.com/BimmerGestalt/AAIdrive/pull/80) | ChassisCodes.kt herkent BMW- en MINI-codes en normaliseert afwijkende scheidingstekens. |
| [#74](https://github.com/BimmerGestalt/AAIdrive/pull/74) | Roemeense interfacevertaling is aanwezig in de Android-taalmap values-ro. |
| [#49](https://github.com/BimmerGestalt/AAIdrive/pull/49) | De Duitse basisvertaling is opgenomen en kreeg meerdere vervolgupdates. |
| [#38](https://github.com/BimmerGestalt/AAIdrive/pull/38) | Poolse interfacevertaling is aanwezig in de Android-taalmap values-pl. |
| [#34](https://github.com/BimmerGestalt/AAIdrive/pull/34) | Het Portugese taalbestand bestaat en kreeg later aanvullende vertalingen. |
| [#30](https://github.com/BimmerGestalt/AAIdrive/pull/30) | Spaanse basisvertalingen zijn opgenomen en later uitgebreid met installatiehulp. |
| [#26](https://github.com/BimmerGestalt/AAIdrive/pull/26) | CustomAction vertaalt bekende Spotify-opdrachten al naar leesbare actienamen. |
| [#1](https://github.com/BimmerGestalt/AAIdrive/pull/1) | Franse interfacevertaling is aanwezig in de Android-taalmap values-fr. |

## Vervallen (7)

| Bron | Beoordeling |
| --- | --- |
| [#881](https://github.com/BimmerGestalt/AAIdrive/pull/881) | Alleen Zweedse releaseopmerkingen voor een eerdere Play Store-versie. |
| [#839](https://github.com/BimmerGestalt/AAIdrive/pull/839) | Historische releaseteksten in vier winkeltalen veranderen de Android-app niet. |
| [#819](https://github.com/BimmerGestalt/AAIdrive/pull/819) | Download-artifact 4.1.7 staat in gearchiveerde upstreamworkflows, niet de actieve forkworkflow. |
| [#664](https://github.com/BimmerGestalt/AAIdrive/pull/664) | Roemeense releaseopmerkingen horen bij een eerdere winkelversie van de app. |
| [#446](https://github.com/BimmerGestalt/AAIdrive/pull/446) | De historische Hebreeuwse regiomap iw-rIL ontbreekt nu; values-he blijft aanwezig. |
| [#153](https://github.com/BimmerGestalt/AAIdrive/pull/153) | De historische MapService ontbreekt; MapAppTest bouwt MapAppMode inmiddels expliciet. |
| [#19](https://github.com/BimmerGestalt/AAIdrive/pull/19) | De Travis-correctie voor pull requests verviel bij verwijdering van Travis. |

## Onzeker (1)

| Bron | Beoordeling |
| --- | --- |
| [#702](https://github.com/BimmerGestalt/AAIdrive/pull/702) | Mergecommit ontbreekt lokaal; alleen verwijderingen in zeven winkelvertalingen gemeld. |
