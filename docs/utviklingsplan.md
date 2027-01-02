# Utviklingsplan for kortspill

[Idiot](spilleregler/idiot.md), [Boms](spilleregler/boms.md) og [Selbuvist](spilleregler/selbuvist.md) kan spilles på mobil og datamaskin. Verten kan [bytte spill i samme rom](arkitektur.md#bytte-spill-i-samme-rom) mellom partiene. [Arkitekturen](arkitektur.md) beskriver ansvarsdelingen mellom spill, rom og nettklient.

## Omgang 1 – Første spillbare versjon

- [x] **1.1 Skriv regelteksten.** Forklar spillet for nye spillere, med eksempler og en oversikt over husreglene.
- [x] **1.2 Bygg spillmotoren i vanlig Java.** Test utdeling, kortbytte, turrekkefølge, utspill, opptak, spesialkort, overgangen til bordkort og avslutning. Spill gjennom hele partier med fast startverdi og kontroller at alle 52 kort kan gjøres rede for etter hvert trekk.
- [x] **1.3 Gjør husreglene valgbare.** La verten velge kortbytte, sjanse, frivillig opptak og fire like. Disse fire er på som standard. Verten kan også slå på «Spill videre på toer». Valider valgene på serveren og lås en versjon av reglene ved start.
- [x] **1.4 Lag en personlig visning for hver plass.** Vis egne håndkort, antall håndkort hos andre, åpne bordkort og egne lovlige handlinger. Bruk bare posisjoner for skjulte bordkort. Kontroller innholdet i de faktiske meldingene, også ved gjenoppkobling.
- [x] **1.5 Opprett rom i serverminnet.** Gi verten en kode og en invitasjonslenke. Skill mellom plass, nettleserøkt og forbindelse. La verten starte med 2–5 spillere og la flere rom spille uavhengig av hverandre.
- [x] **1.6 Koble til spillerne.** Bruk HTTP for å opprette og bli med i rom og WebSocket for trekk og oppdateringer. Kontroller tilgang og trekk på serveren. Behandle én endring om gangen per rom, send svar utenfor romlåsen og hindre at samme trekk utføres to ganger. Vent på en frakoblet spiller og gjenopprett plassen automatisk med samme økt.
- [x] **1.7 Gjør nettklienten kjørbar.** Bygg forside, venterom og regelsider. Vis valgte husregler før start. Bruk samme Markdown-fil i repoet, på nettsiden og ved bordet.
- [x] **1.8 Lag et spillebord for mobil og datamaskin.** Gjenbruk kortvisningen. Vis tur, bunker, bordkort og hånd tydelig. La spilleren endre kortvalget før utspillet bekreftes. Sørg for at berøring, mus og tastatur fungerer fra første spilltest.
- [x] **1.9 Vis sluttresultatet.** Vis rekkefølgen spillerne gikk ut i og hvem som ble idiot. Behold resultatet til verten starter et nytt parti i samme rom.
- [x] **1.10 Spill hele partier i separate nettleserøkter.** Gå gjennom sjekklisten nedenfor med mobilvisning og skrivebordsvisning ved samme bord. Følg opp med fysiske telefoner i 2.9.

**Testet lokalt.** [Java-testene](../src/test/java/no/kortspill) dekker 128 partier med alle 32 kombinasjoner av husregler for hvert spillertall fra 2 til 5. [Nettlesertestene](../frontend/tester/idiot.spec.ts) spiller hele partier i Chromium og kontrollerer WebSocket-meldinger, retur til bordet, avbrutte trekk og nye partier. På 320 × 568 havnet knappene først under skjermkanten. Etter justering av kortstørrelser og mellomrom var alle åpne kort og knappene synlige. [Designet](design.md) skal også prøves av spillere på egne enheter.

### Når er første omgang ferdig?

- [x] Spill med henholdsvis to, tre, fire og fem deltakere. Bli med både via kode og lenke.
- [x] Prøv standardreglene og test hvert husregelvalg både av og på. Kontroller at ulovlige trekk avvises uten å endre spillet.
- [x] Spill et helt parti med emulert mobil og skrivebordsvisning ved samme bord. Les reglene underveis uten å forlate partiet.
- [x] Sjekk at ingen mottar andres håndkort eller verdier og ID-er for skjulte kort, heller ikke verten.
- [x] Last siden på nytt og bryt nettet midt i et trekk. Kontroller at hånden er bevart og at trekket verken går tapt eller utføres to ganger.
- [x] Start et nytt parti i samme rom. Kontroller at gamle trekk avvises og at et annet rom kan spille videre uforstyrret.

### Én regeltekst per spill

Skriv reglene i `docs/spilleregler/<spill>.md` når spillet utvikles. La nettklienten lese filen ved bygging. Vis en åpen oversikt på `/spilleregler` og gi hvert spill en fast adresse, først `/spilleregler/idiot`. Ved bordet åpner «Spilleregler» et panel med den samme teksten. Vis i tillegg valgene for det pågående partiet fra serverens låste regelsett.

## Omgang 2 – Utseende, samspill og kvalitet

- [x] **2.1 Gå gjennom designet etter spilltestene.** Vurder lesbarhet, kontrast, kortstørrelse og hvordan spillerne oppfatter tur og lovlige valg. Prøv ut mørkegrønt, gulltoner og papirpreg fra dagens komponenter. Samle designvalgene i `docs/design.md`.
- [x] **2.2 Tilpass bordet til skjermen.** Prioriter stående mobilformat med handlingene innenfor tommelens rekkevidde. Gi store hender plass uten vannrett rulling av hele siden. Behold valget mellom to og fire kortfarger.
- [x] **2.3 Gjør trekk lette å følge.** Vis hvem som la ut, hva et skjult kort viste og hvor bunken ble av. Prøv korte animasjoner og kontroller at hendelsene også er forståelige uten bevegelse.
- [x] **2.4 Koble til romchatten.** Gjenbruk chatkomponenten. Vis chat ved siden av bordet på brede skjermer og i et panel på mobil. Begrens tilgang til spillere med plass, meldinger til 300 tegn og historikken til de siste 100 meldingene.
- [x] **2.5 Forenkle invitasjoner.** QR-invitasjon og delt lenke er testet og godkjent mellom telefoner. Playwright sammenligner QR-koden med den kopierte lenken.
- [x] **2.6 Legg til venteliste og spillerbytte.** La en ny økt vente uten innsyn. Kontroller at bare verten kan overføre plassen, og at den gamle fanen mister tilgang til trekk og oppdateringer.
- [x] **2.7 Håndter pause og vertsskifte.** Prøv manuell og automatisk overføring av vertsrollen, også når alle har vært frakoblet.
- [x] **2.8 Håndter lengre avbrudd.** Vis hvem bordet venter på. Rydd opp i forlatte rom, stopp nye tilkoblingsforsøk til tapte rom og gi spilleren en vei tilbake til forsiden.
- [x] **2.9 Gjennomfør testplanen nedenfor.** Bruk Playwright til repeterbare nettlesertester og suppler med fysiske telefoner.
- [x] **2.10 Kontroller drift og dokumentasjon.** Test HTTPS og WSS gjennom mellomtjeneren, også med endret intern port. Oppdater README og eventuelle endrede arkitekturbeslutninger. Kontroller bygg fra en ren utsjekk.
- [x] **2.11 Maskinspillere i Idiot.** Verten kan fylle ledige plasser fra én nettleser. Strategien kan byttes ut og prøves på faste utdelinger med alle kombinasjoner av husregler.

### Kontroller i omgang 2

- [Romtestene](../src/test/java/no/kortspill/rom/RomTest.java) kontrollerer tilgang etter spillerbytte, automatisk vertsskifte, pause og tidsfrister med en styrt klokke.
- [Nettlesertestene](../frontend/tester/idiot.spec.ts) prøver et fullt bord med en ekstra økt, nye deltakere mellom partier og chat med et valgt kort på mobil. [WebKit-testen](../frontend/tester/nettlesere.spec.ts) bruker berøring og 390 × 844 piksler. [Invitasjonstesten](../frontend/tester/invitasjon.spec.ts) leser pikslene i QR-koden.
- En lokal HTTPS-mellomtjener med midlertidig sertifikat videresendte til to ulike interne porter etter tur. Med fem spillere virket WSS, sikre informasjonskapsler, chat, gjenoppkobling og trekk på begge portene. En ren Git-kopi ble bygget med `npm ci`, `npm run build` og `./mvnw verify`. Alle 39 Java-tester og 16 nettlesertester (`npm test`) besto i den rene kopien.
- [Manuell publisering](deploy.md) er prøvd med en isolert Ubuntu-maskin, Caddy og systemd. Manuell tilbakeføring, feil versjon, uteblitt HTTPS-bekreftelse og lagring av fem utgaver er kontrollert.
- Vi publiserte Idiot med maskinspillere via GitHub Actions. Vi bekreftet versjonen over HTTPS og prøvde QR-invitasjon, gjenoppkobling og maskintrekk over WSS ved et bord med fem spillere.

### Testplan for mobil og datamaskin

**Første versjon er testet og godkjent.**

| Skjerm | Eksempler på bredde × høyde i CSS-piksler |
| --- | --- |
| Mobil, stående | 320 × 568, 390 × 844, 430 × 932 |
| Mobil, liggende | 844 × 390 |
| Nettbrett | 768 × 1024 |
| Bærbar og stasjonær datamaskin | 1366 × 768, 1920 × 1080, 2560 × 1440 |

#### Spillebord og kort

- [x] Spill med 2–5 spillere og lange navn.
- [x] Prøv hender med 1, 3, 10 og over 20 kort.
- [x] Velg flere like kort, ombestem deg og bekreft et utspill.
- [x] Følg overgangen fra tom trekkbunke til åpne og skjulte bordkort.
- [x] Prøv spillebordet i stående og liggende format.

#### Brukervennlighet, enheter og nettverk

- [x] Åpne og lukk reglene og chatten med kort valgt.
- [x] Skriv med skjermtastaturet og kontroller at bordet vises riktig når tastaturet lukkes.
- [x] Snu telefonen underveis og kontroller at kortvalg og tur bevares.
- [x] Kontroller at det er lett å skille en ferdig spiller fra en frakoblet spiller.
- [x] Spill på fysiske telefoner med Safari på iPhone og Chrome på Android.
- [x] Bytt mellom trådløst nett og mobilnett midt i et trekk.
- [x] Prøv mus og tastatur på datamaskin.

## Omgang 3 – Spillvalg og Boms

**Boms 1.0 er testet og godkjent i produksjon.** Punkt 3.1–3.7 er fullført. Taggen `boms-v1.0` peker på den godkjente versjonen.

Boms kan spilles i nettleseren med venner og maskinspillere. [Reglene](spilleregler/boms.md) tar utgangspunkt i [den norske varianten av Presidenten](https://no.wikipedia.org/wiki/Presidenten_%28kortspill%29#Norske_regler). Spilleren til venstre for giveren åpner første runde fritt. Fra andre runde deler bomsen ut og begynner.

### Rekkefølge

- [x] **3.1 Prøv reglene med en kortstokk.** Spill minst to runder med samme plasser. Prøv eksemplene nedenfor og før resultatlisten.
- [x] **3.2 Skill Idiot fra rommet.** Flytt spillavhengige valg ut av rommet og prøv spillregisteret med Idiot som eneste spill. Kjør dagens tester for rom, nettklient og maskiner.
- [x] **3.3 Lag Boms i vanlig Java.** Test utdeling, utspill, pass, utslag, plasseringer og kortbytte med eksemplene nedenfor.
- [x] **3.4 Lag en maskinspiller for Boms.** Prøv [maskinstrategien](#maskinspillere-i-boms) i hele partier uten nettklient. Bruk den samme strategien når vi kobler Boms til rommet i 3.5.
- [x] **3.5 Koble Boms til rom og nettklient.** Vis Boms i spillvalget når spillerne kan gjennomføre et helt parti. La verten spille alene mot én til fire maskiner eller fylle ledige plasser når venner er med. Prøv spillene i hvert sitt rom samtidig. Sjekk at en invitasjon, en ny fane og gjenoppkobling åpner riktig bord og riktig regeltekst.
- [x] **3.6 Prøv mobilbordet.** Start med fem plasser. Vurder seks hvis fem motspillere med lange navn, kortantall, pass, giver og tur er lesbare sammen med bunken, egen hånd og handlingene på 320 × 568 og 844 × 390. Prøv også en hånd med 28 kort ved to spillere, tre jokere og full utdeling.
- [x] **3.7 Bytt spill i samme rom.** Velg en logo på forsiden, bytt spill i skjemaet og opprett rom. Prøv Idiot → Boms → Idiot med samme lenke. Kontroller chat, plasser, venteliste og egne regelvalg for hvert spill. Avvis bytte under spill og pause. Kontroller at gamle trekk og resultater ikke følger med.

**Kontroll av 3.1 og 3.3.** [Regeltestene](../src/test/java/no/kortspill/spill/boms/BomsTest.java) bruker en digital kortstokk med faste utdelinger. I to sammenhengende runder blir Kari og Ola president og boms én gang hver. Testene dekker også eksemplene nedenfor, hemmelige bytter og avviste trekk. Alle 77 Java-tester og 46 nettlesertester besto.

**Kontroll av 3.2.** Nettklienten bygget med streng typekontroll. Alle 60 Java-tester og 46 nettlesertester besto. Fire nettlesertester måtte kjøres på nytt etter at mange lokale tilkoblinger traff grensen for forsøk per minutt.

**Kontroll av 3.4.** [Partitestene](../src/test/java/no/kortspill/spill/boms/BomsPartiTest.java) gjennomførte 128 runder med faste utdelinger. En egen lokal langtest med 100 runder per kombinasjon av spillertall og husregler gjennomførte 6 400 runder og 285 689 trekk uten å miste eller duplisere kort. Nettklienten bygget med `npm ci` og `npm run build`. Alle 83 Java-tester besto med `./mvnw verify`. Alle 46 nettlesertester besto med `npm test` fordelt på tre grupper mot den pakkede tjenesten.

**Kontroll av 3.5.** [Romtestene](../src/test/java/no/kortspill/rom/BomsromTest.java) dekker to runder med fire maskiner, pause og overtakelse av en maskinplass under kortbytte. [Nettlesertestene](../frontend/tester/boms.spec.ts) spiller to runder mot én maskin, starter et nytt parti og kontrollerer husregler, jokerverdi og resultatliste. De prøver også Boms og Idiot samtidig, med invitasjon, ny fane, gjenoppkobling og riktig regeltekst. Nettklienten bygget med `npm ci` og `npm run build`. Alle 86 Java-tester besto med `./mvnw verify`. Alle 50 nettlesertester besto samlet med `npm test` mot den pakkede tjenesten.

**Kontroll av 3.6.** [Mobiltestene](../frontend/tester/boms.spec.ts) bruker Chromium og WebKit på 320 × 568 og 844 × 390. Fire motspillere får to rader på smale bord. Vi prøvde lange navn, kortantall, pass, giver, tur, kortbytte og tre kort i bunken. Med to spillere, full utdeling og tre jokere fikk startspilleren 28 kort og giveren 27. Bare hånden rullet sidelengs, og startspilleren kunne spille fra enden av raden.

**Vi beholder fem plasser.** I en lokal prøve med en simulert sjette plass trengte motspillerne en tredje rad. På 320 × 568 havnet nederste del av knappene omtrent 25 piksler under skjermkanten når det var din tur. På 844 × 390 ble bordet også for høyt.

Nettklienten bygget med `npm ci` og `npm run build`. Alle 88 Java-tester besto med `./mvnw verify`, og alle 63 nettlesertester besto med `npm test` mot den pakkede tjenesten. Mobilskjermene var emulert.

**Kontroll av 3.7.** [Romtestene](../src/test/java/no/kortspill/rom) dekker vertstilgang, ugyldige valg, nye steg, forsinkede maskintrekk, pause og avslutning av Boms. [Nettlesertesten](../frontend/tester/spillregister.spec.ts) bytter fra Idiot til Boms og tilbake med en venn, en maskin og en ventende spiller. Den kontrollerer avbrutt valg, chat, plasser, husregler, gjenoppkobling og at den ventende kan bli med etter byttet. [Idiot-testene](../frontend/tester/idiot.spec.ts) prøver bytte fra sluttresultatet.

Nettklienten bygget med `npm ci` og `npm run build`. Alle 92 Java-tester besto med `./mvnw verify`, og alle 64 nettlesertester besto med `npm test` mot den pakkede tjenesten. Spillbyttet ble også prøvd med fem plasser i Chromium og WebKit på 320 × 568, 390 × 844 og 844 × 390.

### Maskinspillere i Boms

Strategien følger [samme mønster som i Idiot](arkitektur.md#strategier-for-maskinspillere). Den får bare spillerens personlige visning og foreslår ett trekk om gangen. Den kan bytte kort i alle roller, spille ut, velge jokerverdi og passe. Spillmotoren kontrollerer hvert trekk på samme måte som for mennesker.

- **Uten nettklient** spiller maskinene mot hverandre i minst to runder for hver av de 16 kombinasjonene av husregler med 2, 3, 4 og 5 spillere. Bruk faste startverdier slik at feil kan gjenskapes. La testen feile hvis spillet stopper opp eller et trekk avvises.
- **Etter hvert trekk** gjør testen rede for alle 52–55 kort, også dem som er lagt til side. Kontroller at hver plass får én plassering per runde, at resultatlisten oppdateres én gang og at bomsen deler ut og begynner etter riktig kortbytte i neste runde.
- **I rommet (3.5)** prøver vi pause og lar en venn overta en maskinplass mens et trekk er planlagt. Kontroller at maskinens forsinkede trekk forkastes og at vennen beholder hånden, rollen og turen.

### Slik går et parti Boms

Et parti består av så mange runder gruppen ønsker. Hver utdeling er én runde. En runde kan ha mange bunker. Etter hver runde viser vi plasseringene, rollene og resultatlisten.

- **Neste runde** beholder plasser og husregler. Forrige resultat bestemmer giver, kortbytte og hvem som begynner. Verten kan starte runden selv om en annen spiller er boms.
- **Nytt parti** starter med ny første giver, uten roller og kortbytte. Her kan verten endre husregler og antall plasser. Ved spillerbytte underveis i et parti følger rollen plassen.
- **Kortbytte** skjer samtidig. Serveren kontrollerer de pålagte kortene og lar spilleren velge mellom like høye kort. Alle velger fra sin opprinnelige hånd. Først når alle valg er levert, flytter serveren kortene samlet. Ved nettbrudd skal et bekreftet valg stå fast. Bare mottakeren og den som ga kortene, får vite hvilke kort som skiftet hånd.
- **Utspill** angir kortene og valgt verdi når utspillet bare består av jokere. Serveren holder rede på antall kort per utspill, siste verdi, antall like på rad og hvem som har passet. En joker beholder sin egen kort-ID. Alle ser hvilken verdi den fikk.
- **Når noen går ut**, beholder spillet siste utspillers plass, bunken og tidligere pass så lenge minst to er igjen og det ikke er utslag. De som fortsatt kan svare, får tur som vanlig. Hvis alle passer, nullstilles passene før spillet finner første gjenværende spiller med klokken etter den som gikk ut.
- **Automatisk boms** låser sisteplassen og fjerner bunken når en spiller legger kløver 3 som sitt siste kort. De andre spiller videre om de ledige plasseringene til én spiller gjenstår.

### Resultatlisten i Boms

Alle begynner uten rolle og med null i alle kolonner. Første runde teller så snart den er ferdig. Ved tre eller fem spillere får én spiller rollen nøytral i rundens resultat. Den har ingen egen teller. Ved to eller tre spillere viser vi bare president og boms i oversikten.

**Eksempel etter to runder med fem spillere.** I første runde var rekkefølgen Kari, Ola, Lise, Per og Mari. Tabellen følger plasseringene i andre runde. Tallene viser begge rundene samlet.

| Spiller | Rolle i runde 2 | President | Visepresident | Viseboms | Boms |
| --- | --- | ---: | ---: | ---: | ---: |
| Lise | President | 1 | 0 | 0 | 0 |
| Kari | Visepresident | 1 | 1 | 0 | 0 |
| Per | Nøytral | 0 | 0 | 1 | 0 |
| Mari | Viseboms | 0 | 0 | 1 | 1 |
| Ola | Boms | 0 | 1 | 0 | 1 |

Rollen står under navnet og [rollemerkene](design.md#rollemerker-i-boms) over tallene. Merkene har tilgjengelige navn og en kort tegnforklaring. Hver synlig tallkolonne skal summere til antall fullførte runder, også etter gjenoppkobling og spillerbytte. Det er ingen poengsum.

### Eksempler til spilltest

| Situasjon | Forventet resultat |
| --- | --- |
| Tre spillere med 13 kort hver. Giveren har ruter 3. | Spilleren til venstre for giveren begynner og kan for eksempel legge to sjuere. Ingen bytter kort i første runde. |
| Tre spillere. Kari går ut med to damer. Ola og Per har kort igjen. | Ola passer. Svarer Per med to konger, får Per begynne på tomt bord. Hvis begge passer på damene, begynner Ola, selv om han passet tidligere i bunken. |
| Kari går ut med to åttere på to åttere. To spillere er igjen. | Fire like fjerner bunken straks. Neste spiller etter Kari begynner fritt, selv om vedkommende har passet. |
| Ola legger tre konger. Kari svarer med én konge og to jokere. | Seks konger på rad gir utslag. Har Kari kort igjen, begynner hun på tomt bord. |
| Fem spillere uten jokere. Bomsen satt til høyre for forrige giver. | Bomsen deler ut. Fra venstre for bomsen blir antall kort 11, 11, 10, 10 og 10. Alle har like mange kort etter byttet som før. |
| Bomsen har kløver 3, to jokere, to toere og et ess. Visebomsen har en joker og et ess som de beste kortene. | Presidenten får begge toerne. Visepresidenten får esset fra visebomsen. Alle tre jokerne og kløver 3 blir hos dem som fikk dem utdelt. |
| En spiller svarer på en toer med en joker. | Jokeren må være en toer. Neste spiller kan svare med en toer hvis bunken fortsatt ligger. Mot et par kan du ikke bruke én joker i stedet for kløver 3. |
| To treere etterfølges av to treere, hvorav én er joker. | Fire like fjerner bunken også når «Tre treere gir utslag» er av. Tre enkeltstående treere på rad gir bare utslag med regelen på. |
| Fire spillere. Kari legger kløver 3 som siste kort. Ola går ut først, så Per. | Kari er boms, Ola president, Per visepresident og den siste spilleren viseboms. Kari deler ut og begynner neste runde. |
| Kari har kløver 3, et ess og en joker på tomt bord. | Kløver 3 gir nytt utspill. Kari vinner med et par ess. |
| To spillere. Én sitter igjen med kløver 3 og en femmer. Det ligger en firer på bordet. | Femmeren først gir mulighet til å passe hvis neste spiller svarer. Kløver 3 først gir ny bunke og seier med femmeren. |

## Omgang 4 – Selbuvist

[Selbuvist](spilleregler/selbuvist.md) kan spilles med 2–5 venner og maskinspillere. [Bordet](../frontend/src/Selbuvistbord.tsx) bruker rommet, givermerket, håndviften, kortkontrollen, turteksten og gullrammen fra [de andre bordene](arkitektur.md#gjenbruk-i-nye-spill). Det har en egen meldefase, plass til ett kort fra hver spiller i stikket og en poengoversikt for alle rundene. [Designet](design.md#selbuvist) beskriver logoen og hvordan budene vises.

### Kontroller i Selbuvist

- [x] [Spillmotoren](../src/test/java/no/kortspill/spill/selbuvist/SelbuvistTest.java) spiller hele partier med fast startverdi for alle spillertall og kombinasjoner av husregler. Testene kontrollerer blant annet sort, trumf, første utspill og poeng.
- [x] To like utdelinger med ulike bud fra de andre gir maskinen som melder sist, identiske opplysninger. Etter siste bud får også maskinen se alle budene.
- [x] [Nettlesertestene](../frontend/tester/selbuvist.spec.ts) kontrollerer WebSocket-meldingene til tre spillere som melder til ulike tider. Én kobler seg til igjen før siste bud. Ingen mottar andres bud før alle har meldt.
- [x] To nettleserøkter spiller 20 runder og starter et nytt parti. Hver spiller får de andres kort på panna uten å motta sitt eget kort før alle har meldt.
- [x] Prøv fem plasser, lange navn og ti kort i Chromium og WebKit ved 320 × 568, 844 × 390 og 1280 × 800. Kontroller bud, tur, spillbare kort, dobbelttrykk og dra-og-slipp.

### Kilder og regelvalg

- [KortRegler om Selbuvist](https://kortregler.no/selbuvist) lar den som melder høyest, begynne. [Bergen Spillfestival om bondebridge](https://www.bergenspillfestival.no/program/c65ef6583e43) gir første utspill til spilleren til venstre for giveren. Begge bruker et kort fra resten av stokken til å bestemme trumf.
- [Bondebridge på Wikipedia](https://no.wikipedia.org/wiki/Bondebridge) beskriver to runder med ti kort og en variant med kortet på panna. Vi bruker begge deler som standard. Summen av meldingene er alltid fri.
- [Norske kortspill](https://norske-kortspill.no/spill/bondebridge) og [Spillkort](https://spillkort.com/kortspill/bondebridge/) oppgir 2–5 spillere for bondebridge. Vi bruker samme regler for to som for tre til fem spillere.

## Kontroller underveis

Følg [arbeidsreglene](../AGENTS.md). Kjør `./mvnw verify` ved Java-endringer og `npm ci` etterfulgt av `npm run build` i `frontend/` ved endringer i nettklienten. Kryss av fullførte oppgaver og beskriv hvilke kontroller som er kjørt.

Varig lagring og et felles poengskjema for flere runder kan vente.
