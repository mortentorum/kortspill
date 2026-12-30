# Utviklingsplan for Idiot

Først skal en vennegjeng kunne spille et helt parti på mobil og datamaskin uten konto. Deretter bruker vi erfaringene fra spilltestene til å forbedre utseendet, samspillet rundt bordet og håndteringen av nettbrudd.

Spillmotoren følger [spillereglene for Idiot](spilleregler/idiot.md). [Arkitekturen](arkitektur.md) beskriver ansvarsdelingen mellom spill, rom og nettklient.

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
- GitHub Actions publiserte `aa8960e` til produksjon. Vi bekreftet versjonen over HTTPS og prøvde QR-invitasjon, gjenoppkobling og maskintrekk over WSS ved et bord med fem spillere.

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

## Kontroller underveis

Følg [arbeidsreglene](../AGENTS.md). Kjør `./mvnw verify` ved Java-endringer og `npm ci` etterfulgt av `npm run build` i `frontend/` ved endringer i nettklienten. Kryss av fullførte oppgaver og beskriv hvilke kontroller som er kjørt.

Andre spill, varig lagring og et felles poengskjema for flere runder kan vente til etter disse to omgangene.
