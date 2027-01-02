# kortspill – arkitektur

**`kortspill` er en norsk nettside for vennegjenger som vil spille kort uten å opprette konto.** Én serverprosess håndterer flere uavhengige rom samtidig. Serveren bruker Java, Quarkus, WebSockets Next og Maven. Nettklienten bruker React, TypeScript og Vite.

**Rommet holder gruppen samlet. Spillet bestemmer reglene.** Rommet håndterer invitasjoner, plasser, vert, tilkoblinger og chat. Hvert spill eier kortene, fasene, husreglene og resultatene. Derfor kan en spiller bytte telefon uten å miste hånden, makkeren eller poengene sine.

Første versjon lagrer alle partier i serverminnet. Spillerne kan koble seg til igjen så lenge rommet finnes. **Omstart av serverprosessen avslutter alle partier.** Tidsgrenser og rekkefølgen på spillene er foreløpige forslag.

Se [utviklingsplanen](utviklingsplan.md) for hva som er ferdig. Spillerne kan invitere med kode, lenke og QR-kode, bruke romchat og overta en plass fra ventelisten. Verten kan bytte spillere, sette partiet på pause og gi rollen videre.

## Språk og offentlig kildekode

Vi bruker norsk bokmål i hele prosjektet. Det gjelder brukergrensesnitt, spilleregler, meldinger, dokumentasjon, kommentarer, tester og navn vi selv velger i koden. Etablerte egennavn og navn som kreves av språk, biblioteker og protokoller, beholder original skrivemåte.

Prosjektet er offentlig på GitHub. En ren utsjekk skal kunne bygges, testes og kjøres lokalt uten tilgang til produksjonsmiljøet. Bruk oppdiktede spillere og adresser i eksempler, tester og skjermbilder. Hold private filstier, nøkler, øktdata og lokale innstillinger utenfor Git. Husk at også commit-historikken, taggene og loggene fra GitHub Actions er synlige.

**Bygg og drift er adskilt.** Byggejobben pakker nettklienten og serveren uten tilgang til VPS-nøkkelen. Bare publiseringsjobben bruker GitHub-miljøet `production`. Den leser SSH-opplysningene i aktiveringstrinnet. Spilladressen er offentlig og vises i GitHub. En fork som skal publisere, trenger [sitt eget miljø og sin egen nøkkel](deploy.md#første-oppsett).

## Teknologi og versjoner

Versjonsvalgene ble kontrollert 29. desember 2026. Java, Quarkus og Node.js følger utgaver med langtidsstøtte (LTS). De øvrige verktøyene følger stabile utgaver. Quarkus styrer versjonene på egne utvidelser og JUnit.

| Komponent | Valgt versjon | Bruk |
| --- | --- | --- |
| [Java](https://www.oracle.com/java/technologies/downloads/) | **25 LTS** | [Eclipse Temurin 25.0.5.1+2](https://github.com/adoptium/temurin25-binaries/releases/tag/jdk-25.0.5.1+2) lokalt og på serveren. |
| [Quarkus](https://quarkus.io/releases/) | **3.40.2.1 LTS** | Samme versjon for [plattformens avhengighetsliste og Maven-tillegg](https://quarkus.io/version/3.40/guides/maven-tooling/). WebSockets Next og REST Jackson følger plattformen. |
| [Apache Maven](https://maven.apache.org/download.cgi) | **3.10.3** | [Maven Wrapper 3.4.0](https://maven.apache.org/tools/wrapper/download.cgi) bruker samme Maven-versjon lokalt og ved automatisk bygging. |
| [Node.js](https://nodejs.org/en/download/archive/v26.15.1) | **26.15.1 LTS** | Bruk medfølgende npm 11.21.3 til utvikling og bygging av nettklienten. |
| [React og React DOM](https://github.com/react/react/releases/tag/v19.3.1) | **19.3.1** | Hold begge pakkene på samme versjon. |
| [TypeScript](https://registry.npmjs.org/typescript/latest) | **7.1.2** | Bruk streng typekontroll. |
| [Vite](https://registry.npmjs.org/vite/latest) | **8.4.6** | Bruk [@vitejs/plugin-react 6.4.0](https://github.com/vitejs/vite-plugin-react/releases). |
| [JUnit Jupiter](https://raw.githubusercontent.com/quarkusio/quarkus/3.40.2.1/bom/application/pom.xml) | **6.1.3** | Følger Quarkus via [quarkus-junit](https://quarkus.io/version/3.40/guides/getting-started-testing/). Bruk [AssertJ 3.27.7](https://github.com/assertj/assertj/releases) til testene. |

Kjør bygg og tester før oppgraderinger tas inn. [Quarkus 3.40 har støtte til 30. september 2027](https://quarkus.io/releases/). Vurder neste utgave med langtidsstøtte i god tid før det.

## Fra invitasjon til første trekk

1. Kari velger Idiot, skriver navnet sitt og ser et ferdig regelsett. Hun kan endre enkelte husregler før hun trykker «Opprett rom». Hun blir automatisk vert.

2. Forsiden viser ingen liste over rom. Kari deler romkoden `K7MT4P`, en lenke eller en QR-kode med vennene sine. Ola åpner lenken eller skriver koden på forsiden, velger navn og kommer inn i rommet.

3. Alle ser hvem som er med og hvilke regler som gjelder. Når spillet har nok deltakere, trykker Kari «Start». Da låses reglene og antall plasser for partiet. Verten kan fortsatt bytte hvem som sitter på en plass.

4. Etter partiet kan gruppen spille igjen i samme rom. Nye deltakere kan komme inn i rommet underveis og bli med i neste parti. Ingen trenger konto, passord eller app.

## Spillvalg

Forsiden henter Idiot, [Boms](spilleregler/boms.md) og [Selbuvist](spilleregler/selbuvist.md) fra `GET /api/spill`. Alle tre har 2–5 plasser og kan spilles med maskinspillere. Verten kan bytte spill mellom partiene.

**Forsiden viser spillene.** Hvert spill får en trykkbar logo, navn, spillertall, en kort beskrivelse og en lenke til reglene. Idiot beholder kortviften. Boms har kløver 3 med en gullkrone mellom en toer og en joker i samme stil. Selbuvist har et hjerter ess med selburose. Logoen åpner `/spill/<spillId>` med skjemaet for å opprette rom. «Bytt spill» lar spilleren velge på nytt i skjemaet og beholde navnet sitt og husreglene for hvert spill.

**Gjestene går rett til rommet.** Forsiden har ett felles felt for romkode. En invitasjonslenke hopper over spillvalget. Romstatus oppgir spillet før gjesten skriver inn navnet sitt.

### Bytte spill i samme rom

Rommet har et valgt spill. Hvert parti har ett fast spill og ett låst regelsett. Verten kan bytte spill i venterommet, etter et ferdig parti eller etter å ha avsluttet partiet. I Boms og Selbuvist kan verten avslutte partiet ved runderesultatet. En pause åpner ikke for spillbytte.

- **Godkjenning.** Verten sender `BYTT_SPILL` med ny `spillId`, handlings-ID og steg. Rommet kontrollerer alt under romlåsen. Bare `VENTER` og `FERDIG` tillater bytte. Et ukjent spill eller en gjentakelse av gjeldende spill gir en feilmelding. Ved avbrutt valg sender klienten ingenting.
- **Plasser.** Romkode, vert, chat, økter, plasser, maskiner og venteliste følger med. Rommet avviser byttet hvis bordet har for mange plasser eller det nye spillet mangler støtte for maskinene ved bordet. Før vi tilbyr et spill med lavere plassgrense, må verten kunne velge hvem som skal vente. Verten må selv ha plass.
- **Husregler.** Første gang rommet bytter til et spill, bruker det standardreglene. Når rommet forlater et spill, lager `nyttBordMedSammeRegler()` et tomt bord med siste gyldige regelvalg. Det oppbevares i rommets `andreSpill` til neste bytte tilbake. Giver, kort, siste trekk, roller og resultater følger ikke med.
- **Visninger.** Alle plasser får nye steg og personlige visninger på samme forbindelse. Gamle trekk og forsinkede maskinvalg har utløpte steg. Ventende får oppdatert spillnavn på ventesiden uten tilgang til chat, plasser eller kort.

### Fra spillvalg til spillebord

1. **Spilloversikt.** Hver spillmodul oppgir en stabil ID (`idiot`, `boms` eller `selbuvist`), navn, minste og største spillertall, støtte for maskinspillere og tilgjengelige husregler med standardverdier. Serveren samler de spillbare modulene i et register og leverer oversikten på `GET /api/spill`. «President» er et annet navn på Boms og bruker samme ID.
2. **Opprettelse.** Verten sender `navn`, `spillId` og `regler` til `POST /api/rom`. Serveren finner modulen og kontrollerer reglene før den reserverer rommet. Ukjent spill, feil type, ukjente husregler og verdier utenfor tillatt område gir en forklaring og ingen romkode. Ved innmelding sender gjesten bare navn. Romstatus og personlige visninger oppgir rommets `spillId`.
3. **Venterom.** Rommet bruker modulens grenser ved innmelding, valg fra ventelisten og start. Vis bare valg for maskiner når spillet har en strategi. Verten kan justere husreglene før start. Modulen kontrollerer valgene mot de faktiske plassene ved start og låser reglene for hele partiet.
4. **Spill.** Rommet behandler felles handlinger som pause og spillerbytte. Modulen tolker spilltrekk, kontrollerer dem og lager én personlig visning per plass. Nettklienten bruker `spillId` til å velge riktig bord, resultat og regeltekst. Ved gjenoppkobling brukes nøyaktig samme valg.

### Skillet mellom rom og spill

- `Spillregister` oppretter et `Romspill` første gang rommet velger et spill. Rommet har ett aktivt bord om gangen. `Idiotbord`, `Bomsbord` og `Selbuvistbord` tolker husregler og trekk, kaller hver sin spillmotor i vanlig Java og velger maskinstrategi. Rommet trenger å vite hvilke plasser som kan handle, hvilke steg som skal fornyes og om partiet er ferdig. Hvert spill bestemmer betydningen av et trekk.
- Behold invitasjon, venteliste, chat, økter, meldingskø og låsing felles. Alle spill bruker samme format for romkoder og samme adressesti, `/api/rom/{kode}/spill`. Rommets gjeldende spillvalg avgjør hvilken modul som godkjenner trekket.
- Boms og Selbuvist bruker `RUNDE_FERDIG` mellom rundene. Verten kan velge `NESTE_RUNDE` med samme plasser og regler eller `AVSLUTT` for å gå tilbake til venterommet. Ved kortbytte fornyes bare steget til spilleren som leverte sitt valg, frem til siste valg utløser det samlede byttet. Da får alle nye steg. `SPILL` sender kort-ID-er og `jokerverdi` når alle valgte kort er jokere. `PASS` og `BYTT` behandles i samme kø som maskinens trekk.
- I `frontend/src/rom.ts` avgjør `spillId` om klienten mottar `Idiotrom`, `Bomsrom` eller `Selbuvistrom`. De deler romdata og kortvisning, og har egne regler, spillervisninger og bord. Nettklienten leser `docs/spilleregler/<spillId>.md` ved bygging både for panelet ved bordet og for direkte besøk på `/spilleregler/<spillId>`.

### Gjenbruk i nye spill

Bygg et nytt bord av de felles delene nedenfor. Bruk [rådene for mobilbord i nye spill](design.md#mobilbord-i-nye-spill) når du plasserer motspillerne, kortene og statusen ved hver plass. Prøv bordet med [sjekklisten for kortbord](design.md#sjekkliste-for-kortbord).

| Del | Gjenbruk | Spillet bestemmer |
| --- | --- | --- |
| Rom og navigasjon | [Bordsiden](../frontend/src/hoved.tsx), [rompanelet](../frontend/src/Rompanel.tsx), [chatten](../frontend/src/Romchat.tsx) og [felles paneler og ikoner](../frontend/src/Felles.tsx) | Logo, beskrivelse, husregler, regeltekst og innholdet i hver spillfase |
| Kort og handlinger | [Kortvisning](../frontend/src/Kortvisning.tsx), [kortkontroll](../frontend/src/Kortkontroll.tsx) og turtekst i `Felles.tsx` | Sortering, utvalg, mål for drag og hvilke handlinger som kan bekreftes |
| Utseende | [Grunnstiler](../frontend/src/stil.css) og [bordstiler](../frontend/src/bord.css) | Plassering av motspillere, bunker og stikk, egne rollemerker og resultatvisning |

Når to spill bruker samme visning eller oppførsel, trekk den ut i en felles komponent eller funksjon før du kopierer den videre. Alle tre bord bruker givermerket i [Felles.tsx](../frontend/src/Felles.tsx). Spillet oppgir hvem som deler ut.

Oppslaget `spillinfo` i [hoved.tsx](../frontend/src/hoved.tsx) samler navn, beskrivelse, motiv til [kortviften](../frontend/src/Kortvifte.tsx) og standardvalg per `spillId`. Forsiden, skjemaet for å opprette rom og spillbyttet bruker samme oppslag. Serverens spillregister avgjør hvilke spill som er tilgjengelige.

### Felles kortkontroll i nettklienten

Spillene bruker samme kortvisning, turtekst og gullramme. [Kortkontroll.tsx](../frontend/src/Kortkontroll.tsx) samler håndkort, vifte, siderulling, dobbeltklikk, dobbelttrykk og dra-og-slipp. [Bordstilene](../frontend/src/bord.css) gir felles markering av kortvalg og slippsted. Endringer i disse modulene gjelder alle spill som bruker dem.

- Spillet gir kontrollen kortene, utvalget og funksjoner for valg og utspill. Det bestemmer gruppen ved første trykk, tar hensyn til serverens lovlige valg og kan avvise et ufullstendig trekk. Idiot kan også angi et mål for bytte mellom hånd og bord.
- Dobbelttrykk og drag bruker den valgte gruppen slik den var før første trykk. Et avbrutt drag beholder utvalget. Valg med tastatur og bekreftelsesknapp skal alltid fungere. Et nytt steg fra rommet avslutter pågående kortvalg.
- [Designet](design.md) beskriver forskjellene mellom spillene. Nettlesertestene deler berøringsbevegelser og kontrollerer hvilke trekk hvert spill faktisk sender.

## Når noen faller ut

**Vi venter som standard.** Når spillet trenger svar fra en frakoblet spiller, viser bordet «Venter på Ola» og setter eventuelle frister for ham på pause. De andre kan fortsatt chatte og gjøre det spillet tillater.

### Slik får Ola tilbake plassen

1. **Med samme økt** kommer Ola automatisk tilbake på plassen sin, også etter bytte av nettverk eller IP-adresse. Serveren sender ham den oppdaterte hånden og spillstatusen. Verten trenger ikke gjøre noe.

2. **Uten den gamle økten** bruker Ola den vanlige romkoden, lenken eller QR-koden og skriver samme navn eller et annet. Han kommer inn i rommet som ventende, selv om bordet er fullt. Verten ser for eksempel «Ola · frakoblet» ved bordet og «Ola · venter» i rommet.

3. **Verten velger «Bytt spiller»** på den gamle plassen og velger Ola fra ventelisten. Ola overtar hånden, turen, poengene og tidligere valg. Samme funksjon kan brukes hvis en venn skal spille videre for ham.

Bare spillere med plass får se spillet og chatten. Navnet er til visning. Hvis flere venter med samme navn, viser ventelisten et kort kjennetegn som spilleren kan oppgi til verten. Kjennetegnet gir ingen tilgang. Den som blir byttet ut, går til ventelisten i alle åpne faner. Verten kan velge ventende til ledige plasser ved neste start. Nye plasser legges sist i rekkefølgen før spillet velger giver.

### Hvem er vert?

Den som oppretter rommet, blir vert og kan gi rollen videre, bytte spillere, starte et parti, sette det på pause og avslutte det. Verten får samme innsyn i kortene som en vanlig spiller. I en pause kan deltakerne fortsatt chatte, og verten kan bytte spillere. Avslutter verten et pågående parti, går alle til venterommet uten resultat. Spillet avgjør hvem som blir neste giver.

Hvis verten faller ut og fortsatt er borte etter 90 sekunder, overtar neste tilkoblede spiller i seterekkefølge. Den nye verten beholder rollen når den gamle kommer tilbake.

Hvis hele bordet er frakoblet, blir den første som kommer tilbake med en gyldig økt for en av plassene, vert. Det gjelder så lenge rommet finnes. Ventende kan aldri bli vert i et pågående parti. Hvis ingen har en gyldig økt igjen, oppretter gruppen et nytt rom.

### Én spiller per plass

Hånd, tur og poeng følger en fast plassidentifikator (`plassId`). Ved spillerbytte sjekker serveren at verten fortsatt har rollen, at mottakeren venter i rommet og at plassen ikke har endret seg. Den flytter tilgangen i én operasjon. En gammel fane kan dermed verken gjøre trekk eller koble den nye spilleren fra.

Vertens rettigheter gjelder bare i eget rom. Tjenesten har ingen brukerkontoer, sentral administrasjon, varige resultatlister eller håndhistorikk.

## Hva hvert spill må kunne bestemme

Spillmodulen er vanlig Java uten avhengigheter til Quarkus eller WebSocket. Den validerer spillertall og regelvalg, deler ut kort, behandler handlinger og lager en visning for hver deltaker. Klienten får vite hvilke handlinger spilleren kan velge. Serveren kontrollerer alltid valget på nytt.

**Husregler finnes fra første spill.** Hver modul leverer et komplett standardsett, også når den ennå ikke har synlige valg. Nye valg beskrives med navn, forklaring, type, standardverdi og tillatte verdier. Et felles skjema kan vise dem under «Tilpass regler». Serveren kontrollerer kombinasjoner mot blant annet antall spillere. Ved start får partiet en låst kopi med regelversjon. Endringer gjelder neste parti.

- **[Idiot](https://www.kortspillguiden.no/spill/idiot/)** har håndkort, åpne bordkort og skjulte bordkort. Når Ola velger det midterste skjulte kortet, sender mobilen bare posisjonen. Selv Ola får først vite verdien når serveren snur kortet.

- **[Boms](spilleregler/boms.md)** bruker plasseringene fra forrige runde til å bestemme giver, kortbytte og første utspill. [Planen for Boms](utviklingsplan.md#omgang-3--spillvalg-og-boms) beskriver hvordan vi testet spillet.

- **[Selbuvist](spilleregler/selbuvist.md)** lar spillerne [melde stikk i skjul](#skjulte-bud-i-selbuvist). Verten kan velge antall runder innenfor det spillet tillater.

- **[Amerikaner](https://www.kortspilleren.no/regler/amerikaner/)** trenger meldinger, trumf og en makker som kan skifte fra runde til runde. Spillet avgjør når makkerens identitet blir synlig.

- **[Femkamp](https://norske-kortspill.no/spill/femkamp)** kan skifte mål og poengregler mellom delspill mens gruppen beholder ett felles poengskjema.

- **[Kontraktrummy (Contract Rummy)](https://www.pagat.com/rummy/ctrummy.html)** trenger to kortstokker, jokere og ulike kontrakter per runde. Liverpool er en mulig variant. Vi må avklare hvilke kontrakter og regler for å ta kort fra kastebunken gruppen bruker.

**To spar ess må kunne skilles fra hverandre.** Gi hvert fysisk kort en unik ID i partiet, også hver joker. Skill kortets identitet fra verdi og sort. Hvert spill bestemmer kortrekkefølge og hva en joker kan erstatte. Skjulte kort vises som antall eller posisjoner uten identifiserende kortdata.

**Hvem kan handle nå?** La spillet oppgi lovlige handlinger per plass. Et utspill kan kreve én bestemt spiller, mens en meldefase kan vente på flere. Rommet trenger dermed ingen felles regel om at alle spiller etter tur.

### Skjulte bud i Selbuvist

Hver spiller sender `MELD` med heltallet `bud` når spilleren er klar. Bare den som melder, får nytt steg mens andre fortsatt kan melde. Serveren lagrer godkjente bud per plass for denne runden og bekrefter budet til den som meldte. Så lenge minst én plass mangler et gyldig bud, skal ingen WebSocket-melding til en spiller inneholde andres bud, en foreløpig sum eller andre opplysninger som røper budene. Det gjelder også ved gjenoppkobling.

Maskinstrategien får bare den personlige visningen en menneskelig spiller på samme plass ville fått. Selv når maskinen melder sist, er alle andres bud skjult for strategien.

Når serveren godkjenner siste bud, avslutter den meldefasen og avgjør hvem som spiller ut. Først da får hver spiller alle budene samlet i sin neste personlige visning. Alle får nye steg. `SPILL` krever nøyaktig én kort-ID fra spillerens lovlige kort.

Med «Kortet på panna» inneholder [visningen](../src/main/java/no/kortspill/spill/selbuvist/Selbuvistvisning.java) de andres kort ved hver motspillers plass mens spillerne melder. Egen hånd og listen over spillbare kort er tomme. Etter siste bud ser hver spiller sitt eget kort og spiller det i tur som vanlig.

### Strategier for maskinspillere

Hvert spill kan ha flere strategier. I Idiot tar `Idiotstrategi` imot én personlig `Idiotvisning` og foreslår ett trekk. Strategien får aldri selve partiet, andres hender eller kortstokken. Spillmotoren kontrollerer også maskinens trekk. Den enkle strategien sparer sterke kort på bordet og spiller lave kort først. Vi kan prøve andre strategier med samme grensesnitt og sammenligne dem på faste utdelinger uten nettklient.

I Boms får `Bomsstrategi` én personlig `Bomsvisning` og velger et `Bomstrekk`. Den enkle strategien følger byttekravene, sparer jokere og prøver å bruke kløver 3 før den blir sittende igjen med kortet alene. [Partitestene](../src/test/java/no/kortspill/spill/boms/BomsPartiTest.java) lar maskinene styre alle plasser uten rom eller nettklient.

En maskin har en vanlig plass og en deltaker-ID, men ingen nettleserøkt eller forbindelse. Bare verten kan legge til og fjerne maskiner før start og mellom partier. Endrer verten antall maskiner etter et parti, går alle fra resultatet til venterommet. En ventende spiller kan overta en maskinplass med «Bytt spiller», også underveis. Maskiner kan være giver. Bare mennesker kan være vert.

Rommet planlegger høyst ett maskintrekk per plass og steg. Kortbytte kan foregå samtidig på flere plasser. Ventetiden og strategiens vurdering skjer utenfor romlåsen. Når forslaget kommer tilbake, sjekker rommet steget, hvem som styrer plassen og om partiet fortsatt pågår. Dermed kan et forsinket trekk aldri brukes etter pause, spillerbytte eller ny utdeling. Når alle mennesker ved bordet er frakoblet, venter maskinene. Maskintrekk forlenger ingen frister for inaktive rom.

### Giver og spillerekkefølge

**Verten styrer rommet. Giveren er den som deler ut kortene.** På nett utfører serveren selve utdelingen. Spillet knytter giverrollen til en plass (`plassId`) og bestemmer hvem som kan handle. Verten, giveren og spilleren på tur kan være tre forskjellige personer.

Plassene har en fast rekkefølge rundt bordet med klokken. Plassen til venstre for giveren er den neste i denne rekkefølgen, også når nettklienten viser hver spiller nederst på sin egen skjerm. Vis giveren med en liten brikke merket «G» ved plassen. Ved spillerbytte følger giverrollen plassen. Verken gjenoppkobling eller vertsskifte flytter brikken.

Hvert spill avgjør når giverrollen går videre og hvordan den påvirker meldinger og utspill. Et parti kan ha flere runder, og hver utdeling kan ha sin egen giver.

- I [Idiot](spilleregler/idiot.md) er det én utdeling per parti. Spillet trekker tilfeldig blant plassene ved første parti. Spilleren til venstre for giveren begynner etter eventuelt kortbytte. Ved nytt parti i samme rom går giverrollen én plass videre med klokken. Behold derfor forrige givers plass til neste giver er valgt. Fjernes giverens maskinplass mellom partier, bruker vi plassen rett før den som utgangspunkt når vi går ett steg videre.
- I [Boms](spilleregler/boms.md) trekker spillet første giver. Spilleren til venstre for giveren begynner og velger utspill fritt. Deretter er forrige rundes boms både giver og den som begynner etter kortbyttet. Utdelingen starter alltid til venstre, så giveren kan få ett kort mindre enn andre.
- I Selbuvist går giverrollen én plass videre med klokken etter hver runde. Ved likt høyeste bud avgjør utdelingsrekkefølgen hvem som begynner. Rekkefølgen budene kommer inn i, har ingen betydning.

## Poengskjema og romchat

**Spillet regner, felleskomponenten viser.** Når en runde er avgjort, beregner spillet resultatet og leverer en valgfri tabell med radnavn, kolonner for spillere eller lag, delresultater, summer og eventuell vinner. Registrer resultatet én gang per parti og runde, også når en spiller sender samme svar på nytt.

I Selbuvist lagrer spillet bud, vunne stikk og poeng per plass for hver ferdige runde. Etter siste runde får alle med høyeste sum plass på vinnerlisten. Femkamp kan bruke én rad per delspill. Rummy kan rangere laveste sum først. Idiot kan nøye seg med et sluttresultat. Spillene bestemmer selv hvordan summer, delte plasser og seiersvilkår beregnes.

I Boms har hver `plassId` én rad i [resultatlisten](utviklingsplan.md#resultatlisten-i-boms). Alle starter uten rolle. Etter hver fullførte runde viser vi plasseringene og teller hvor mange ganger hver plass har fått hver av de fire titlene. Nøytral vises bare i rundens resultat. «Neste runde» beholder tallene. Når verten avslutter partiet og starter på nytt fra venterommet, nullstilles de.

Skjemaet følger partiet gjennom pauser og bytte av enhet. Sluttresultatet er synlig til gruppen starter neste parti, går tilbake til venterommet eller bytter spill. Ingen historikk på tvers av rom.

**Chatten følger rommet.** Alle med plass kan skrive før, under og mellom partier. Bruk den samme WebSocket-forbindelsen som til spillet. Begrens hver melding til 300 tegn og behold de 100 siste meldingene i minnet. Serveren setter avsender og tidspunkt og tillater fem meldinger per deltaker på ti sekunder. Vis ren tekst, begrens meldingsfrekvensen og bruk meldings-ID for å unngå duplikater ved retur.

## Sanntid og drift

**Nettklient og regler.** Vite bygger React-applikasjonen og leser [reglene for Idiot](spilleregler/idiot.md), [reglene for Boms](spilleregler/boms.md) og [reglene for Selbuvist](spilleregler/selbuvist.md) fra repoet ved bygging. Maven tar med `frontend/dist/` når katalogen finnes. Quarkus leverer nettsiden, også ved direkte besøk på romlenker og regelsider. Java-testene kan kjøres fra en ren utsjekk før nettklienten bygges.

**Rom og økter.** `POST /api/rom` oppretter rom. På `/api/rom/{kode}` sjekker GET om økten deltar i rommet, og POST gir en ledig plass før første start eller setter spilleren på ventelisten. Uten økt får nettleseren først en informasjonskapsel og svaret `bekreftØkt`. Klienten gjentar forespørselen én gang. Serveren oppretter rommet eller reserverer plassen først når nettleseren sender kapselen tilbake. Slik unngår vi at en nettleser som blokkerer kapselen, opptar plasser. Er navnet allerede i bruk ved bordet, må den nye deltakeren vente på vertens godkjenning, også før start. Hver deltaker får en offentlig ID som er uavhengig av øktnøkkelen og plassen. Bare verten ser listen over tilkoblede ventende. En ventende får kun en venteside og mottar ingen løpende spilloppdateringer. Flere faner med samme økt kan følge samme plass. Plassen er tilkoblet så lenge minst én forbindelse er åpen.

**Trekk og bekreftelser.** Hver plass får et tilfeldig steg i den personlige visningen over `/api/rom/{kode}/spill`. Klienten sender steget tilbake sammen med en unik handlings-ID. Ved kortbytte endres bare steget til spilleren som handlet. Ved pause, fortsettelse, spillstart, nytt parti og hvert utspill endres alle steg, også ved ekstratur. Tilkoblinger endrer bare romversjonen. Dermed kan serveren avvise foreldede trekk selv om det er samme spillers tur igjen.

Nettleseren beholder en ubekreftet handling i fanens `sessionStorage`. Ved retur sender den handlingen på nytt hvis steget fortsatt er gyldig og handlingen mangler bekreftelse. Serveren bekrefter siste ID på nytt uten å gjenta handlingen. Eldre handlinger har utløpte steg. Hver forbindelse har en avgrenset sendekø som tømmes utenfor romlåsen.

**Tilgang.** Rommene har ingen offentlig oversikt. En tilfeldig øktnøkkel i en egen `HttpOnly`, `SameSite=Lax`-informasjonskapsel uten delt domene knytter nettleseren til plassene dens. Over HTTPS har kapselen alltid `Secure`, også bak en mellomtjener. Bare ved lokal testing over HTTP på `localhost`, `127.0.0.1` eller `[::1]` utelates `Secure` slik at WebKit kan sende kapselen tilbake. Serveren krever at `Origin` samsvarer med `Host`, kontrollerer romtilgang ved tilkobling og begrenser forsøk på å gjette romkoder og opprette rom.

**Adgangsgrense.** `kortspill.adgangsgrense` er som standard 120 per adresse per klokkeminutt. Telleren nullstilles ved minuttstart. Romoppslag, opprettelse, innmelding og åpning av WebSocket bruker samme kvote, også når de lykkes. Ved ny økt telles begge kallene som trengs for å bekrefte informasjonskapselen. En ny vert bruker normalt fire kall. En ny gjest som følger en invitasjonslenke, bruker fem. Fem slike spillere fra samme adresse bruker dermed 24 kall ved oppstart. Hvis alle forbindelsene kommer fra samme mellomtjeneradresse, deler spillerne kvoten også på tvers av rom.

**Meldinger under spill.** Trekk og chat går over en åpen WebSocket. Hver forbindelse tar imot inntil 40 tekstmeldinger per sekund. Chatten tillater i tillegg høyst fem meldinger fra samme avsender i løpet av ti sekunder. Ingen av disse meldingene bruker adgangskvoten.

**Spillflyt.** Klienten sender handlinger over WebSocket. Etter hver godkjente endring sender serveren straks en komplett, personlig visning til hver spiller ved bordet. Ved gjenoppkobling brukes samme melding. Klienten viser siste versjon og forkaster eldre svar. Klienten trenger ikke spørre etter oppdateringer med faste mellomrom.

**Samtidige trekk.** [Quarkus behandler normalt meldinger i rekkefølge per forbindelse](https://quarkus.io/guides/websockets-next-reference/). To spillere har hver sin forbindelse. Derfor behandler hvert rom én endring om gangen under en egen lås. Et parti Boms kan fortsette mens et annet bord behandler et trekk i Idiot. Serveren lager visningene under låsen og sender dem i rekkefølge uten å holde låsen mens den venter på nettet.

Bruk samme handlings-ID ved nye forsøk. Serveren husker behandlede handlinger per plass og knytter dem til riktig parti og tur eller meldefase. Et gammelt trekk kan aldri brukes i en ny runde. To spillere kan melde samtidig selv om den første meldingen endrer bordets versjonsnummer. Hold chat og tilkoblingsstatus adskilt fra turen, slik at en ny chatmelding aldri gjør et lovlig trekk ugyldig.

### Flere tjenester på samme server

`kortspill` kjører som en egen tjeneste med eget vertsnavn, egen logg og egen konfigurasjon. Lytteadresse og port kan endres uten ny bygging med [Quarkus’ miljøvariabler](https://quarkus.io/guides/all-config/) `QUARKUS_HTTP_HOST` og `QUARKUS_HTTP_PORT`.

La en mellomtjener håndtere HTTPS og WSS. Bruk relative API-adresser og nettleserens vertsnavn for spillforbindelsen. Invitasjonslenker og QR-koder bruker samme opphav med mindre `kortspill.basisadresse` er satt ved oppstart. Mellomtjeneren må støtte [oppgradering til WebSocket](https://nginx.org/en/docs/http/websocket.html). Bruk ping og pong for å oppdage brutte forbindelser. Tidsgrensen for inaktivitet må være lengre enn intervallet mellom disse meldingene.

**[Publisering](deploy.md).** Én manuell jobb fra `main` publiserer hele Quarkus-pakken med nettklienten og commit-ID-en. Før godkjenning må tjenesten svare lokalt og runneren må få samme versjon over HTTPS. Serveren prøver å gå tilbake til forrige utgave ved feil. En omstart avslutter pågående partier, også ved tilbakeføring.

Serveren sletter rommet etter 30 minutter uten tilkoblede spillere ved bordet. Ventende holder ikke rommet åpent. Etter to timer med åpne faner uten handling eller chat får spillerne fem minutter til å velge «Behold rommet». En handling eller melding fra en spiller nullstiller også fristen. Begrens antall rom, meldingsstørrelse og køer per forbindelse. Et utløpt eller tapt rom gir tydelig beskjed og valg om å opprette et nytt. Stopp automatiske nye tilkoblingsforsøk når rommet er borte.

## Mulig utvidelse for å gjenoppta partier etter omstart

Hold spilltilstanden uavhengig av nettverksforbindelser og database. Første versjon skriver ingen spilldata til disk. Ved en senere utvidelse kan rommet legge en uforanderlig kopi av siste tilstand i en avgrenset kø etter hver endring. En bakgrunnsjobb lagrer nyeste versjon per rom uten at spillerne må vente på disken.

For å gjenoppta et parti trengs regler, plasser i riktig rekkefølge, vert, giverens plass, kortstokk i riktig rekkefølge, hender, fase, innsendte valg, poeng og informasjon som hindrer dobbeltførte trekk. Ved eventuell lagring må serveren også kunne kjenne igjen gyldige økter etter omstart. Utelat aktive forbindelser, chat og håndhistorikk. Etter omstart står partiet på pause til spillerne har fått tilbake plassene sine.

En eldre skriving må aldri overskrive en nyere versjon eller gjenopplive et slettet rom. Ved krasj kan de siste trekkene gå tapt. Vis derfor tydelig hvilken runde og tur som ble gjenopprettet.

## Hvordan vi kontrollerer at arkitekturen fungerer

### Automatiske tester

Når nettet faller ut midt i et trekk, må både rommet og nettleseren håndtere det. Vi tester de to delene hver for seg og sammen.

- [RomTest](../src/test/java/no/kortspill/rom/RomTest.java) kontrollerer at bare riktig økt får tilbake hånden, og at to faner ikke kan utføre samme trekk to ganger.
- [Playwright-testen i Idiot](../frontend/tester/idiot.spec.ts) fanger opp den første meldingen før den når serveren og lukker WebSocket-forbindelsen. Når nettleseren kobler seg til igjen, sjekker testen at begge forsøkene har samme ID og at begge spillerne ser at det er trukket ett kort.

[Partitestene](../src/test/java/no/kortspill/spill) kjører uten nettverk. Maskinene spiller med faste utdelinger, og testene kontrollerer at alle kort fortsatt er med etter hvert trekk. Dermed kan vi gjenskape en feil i spillereglene uavhengig av nettleseren.

Se [testoppskriften](../README.md#slik-testes-spillet) for Java, Chromium og WebKit.

### Manuelle spilltester

1. **Spill et helt parti Idiot på mobil.** Opprett rom, inviter med kode, lenke og QR-kode, velg standardregler eller en husregel og bruk chat. To rom skal fungere samtidig. Kontroller de faktiske meldingene i nettleseren for å bekrefte at ingen mottar skjulte kort.

   Spill flere partier etter hverandre. Kontroller at giverrollen går én plass videre med klokken for hvert parti, og at spilleren til venstre for giveren alltid begynner.

2. **Test gjenoppkobling og spillerbytte.** Bytt nett midt i et trekk. Gå deretter inn fra en ny telefon med samme navn på et fullt bord. Sjekk at hånden først vises etter at verten har byttet spiller, at poengene er beholdt og at den gamle fanen ikke kan gjøre trekk. Test også vertsskifte og at en spiller med gyldig økt kan få i gang et tomt bord igjen. Sjekk at giverrollen blir på samme plass gjennom alle byttene.

3. **Prøv Boms og Idiot samtidig.** Bekreft at kortbytte, resultater og chat i Boms tåler gjenoppkobling. En pause i ett rom skal ikke påvirke det andre. Prøv begge spillene gjennom mellomtjeneren.

4. **Utvid én spillmodul om gangen.** Velg videre rekkefølge etter hva gruppen vil spille. Test to identiske kort og flere jokere i kortmodellen før Rummy. Avklar lokale regler med et eksempelparti per spill før poeng og lovlige handlinger låses.
