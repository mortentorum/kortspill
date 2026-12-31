# kortspill

Nettbaserte kortspill for vennegjenger. Målet er å kunne velge spill og husregler, dele en romkode eller en lenke og spille sammen uten konto.

Velg Idiot eller Boms på forsiden. Begge kan spilles alene mot maskiner eller med venner, med 2–5 plasser ved bordet. Velg husregler, opprett et rom og del romkode, lenke eller QR-kode. Rommene lever i serverminnet. Omstart avslutter alle partier.

## Bytt spill i samme rom

Verten kan velge «Bytt spill» øverst i venterommet eller på resultatsiden i Idiot. I Boms velger verten først «Avslutt partiet» etter en runde. Vil dere bytte midt i et parti, må verten avslutte det i «Rom og spillere». En pause beholder det pågående partiet.

Alle beholder romlenken, plassene, chatten og ventelisten. Maskinspillere blir med videre. Rommet husker husreglene for hvert spill. Når dere bytter, forsvinner det gamle resultatet og neste parti får en ny trekning av giver.

## Spill alene eller fyll ledige plasser

Opprett et rom og trykk «Legg til maskinspiller» én gang per ledig plass du vil fylle. Trykk «Start spillet» når dere er klare. Maskinene bytter kort og spiller selv. De ser bare sin egen hånd og det som er synlig for alle.

Verten kan fjerne en maskin med krysset ved navnet før start eller mellom partier. En venn på ventelisten kan overta en maskinplass underveis via «Rom og spillere» og «Bytt spiller».

## Ved bordet

- Åpne snakkeboblen for å chatte. Bare spillere med plass ser kortbordet og chatten.
- Åpne «Rom og spillere» med ikonet som viser to personer. Her kan alle hente en ny invitasjon. Verten kan sette spillet på pause, gi vertsrollen videre og avslutte partiet.
- Ved nettbrudd kommer du tilbake med samme nettleserøkt. På ny telefon åpner du romlenken på nytt. Be verten velge «Bytt spiller» på den gamle plassen og bekrefte navnet ditt fra ventelisten. Du beholder kortene og turen.
- Verten kan ta med ventende på ledige plasser ved neste parti. Etter 90 sekunder uten vert går rollen til neste tilkoblede spiller rundt bordet. Hvis alle faller ut, blir den første som kommer tilbake på en eksisterende plass, vert.

## Flere runder i Boms

Velg 0–3 jokere, om to eller tre spillere får 13 kort hver og om tre treere gir utslag. Standard er ingen jokere, 13 kort ved to eller tre spillere og vanlig utslag ved fire eller flere like på rad.

Etter hver runde ser dere plasseringene og hvor mange ganger hver spiller har fått hver tittel. Verten velger «Neste runde» for å beholde resultatene og gå til kortbyttet. Bomsen gir og begynner. Velg «Avslutt partiet» for å gå tilbake til venterommet, endre plasser eller husregler og begynne på nytt.

## Spilleregler og utvikling

- [Slik spiller du Idiot](docs/spilleregler/idiot.md) forklarer spillet med eksempler og husregler.
- [Boms (President)](docs/spilleregler/boms.md) forklarer blant annet kløver 3, jokere, roller og kortbytte.
- [Utviklingsplanen](docs/utviklingsplan.md) viser hva som er ferdig og hva som gjenstår med mobilbord og spillbytte.
- [Arkitekturen](docs/arkitektur.md) beskriver spillflyt, tilgang til kort, gjenoppkobling og teknologivalg.
- [Kortbordet](docs/design.md) viser hvordan du velger kort og hvordan bordet tilpasses små skjermer.

## Bygg og test

Bruk JDK 25 og Node.js 26.15.1 med npm 11.21.3. Maven Wrapper henter Maven ved første kjøring.

Kjør fra prosjektroten. Bygg nettklienten først slik at Maven pakker nettsiden og regelteksten sammen med Quarkus.

```sh
(cd frontend && npm ci && npm run build)
./mvnw verify
java -Dquarkus.http.host=127.0.0.1 -jar target/quarkus-app/quarkus-run.jar
```

Åpne [localhost:8091](http://localhost:8091). Prøv to plasser med et vanlig vindu og et privat vindu. Faner i samme nettleserøkt deler plass i rommet. Bruk `mvnw.cmd` i Windows. Porten kan endres med `QUARKUS_HTTP_PORT`. Utenfor lokal maskin må tjenesten ha HTTPS og WSS.

### Invitasjonslenker og QR-koder

Som standard bruker begge adressen i nettleseren. Sett `kortspill.basisadresse` i [application.properties](src/main/resources/application.properties) eller overstyr den ved oppstart med `KORTSPILL_BASISADRESSE=https://spill.example`. Bruk offentlig HTTPS-adresse uten sti. Nettleseren lager QR-koden lokalt. En telefon kan bare åpne invitasjonen hvis adressen leder til samme kjørende tjeneste. `localhost` på telefonen peker på telefonen selv.

Ved drift bak en mellomtjener må den videresende opprinnelig `Host` med eventuell port og støtte WebSocket på `/api/rom/{kode}/spill`. Bruk samme prosess for hele rommet. Endring av basisadressen påvirker bare invitasjoner. API-kall og spillforbindelser bruker adressen spilleren besøker.

### Lokal utvikling

Start Quarkus i utviklingsmodus fra prosjektroten med én av disse kommandoene.

- **Quarkus CLI.** `quarkus dev`
- **Maven.** `./mvnw quarkus:dev`

Start nettklienten med `npm run dev` fra `frontend/` i en egen terminal. Vite videresender `/api` med WebSocket til port 8091. Bygg nettklienten og kjør Maven på nytt før du tester den pakkede versjonen.

### Nettlesertester

Kjør Playwright lokalt før du committer kodeendringer. Bygg nettklienten og pakk tjenesten med `./mvnw verify` som vist over. Kjør deretter `npm test` fra `frontend/`. De to installasjonskommandoene trengs første gang og etter oppgradering av Playwright.

```sh
npx playwright install chromium --only-shell
npx playwright install webkit
npm test
```

Testene starter den pakkede tjenesten på lokal port 8092 med egne rom. Alle testspillerne bruker samme adresse, så Playwright setter `KORTSPILL_ADGANGSGRENSE=500` for denne prosessen. Standardgrensen er 120 adgangsforsøk per adresse per minutt. Den vanlige tjenesten på port 8091 kan kjøre samtidig. Testene dekker hele partier, kort på små skjermer, tilgang ved spillerbytte, pause, chat og avlesing av QR-koden. For å prøve en offentlig invitasjonsadresse lokalt kan du kjøre `KORTSPILL_BASISADRESSE=https://spill.example npm test -- invitasjon`. Testen leser av bildet i nettleseren uten å åpne lenken.

## Prosjektstruktur

- [Kortmodellen](src/main/java/no/kortspill/kort) støtter flere kortstokker og et valgfritt antall jokere. Kall `stokk()` før utdeling.
- [Spillmotoren for Idiot](src/main/java/no/kortspill/spill/idiot) håndterer utdeling, husregler, lovlige handlinger, personlige visninger og resultat.
- [Testene](src/test/java/no/kortspill) kontrollerer blant annet kortidentitet, skjulte opplysninger og hele partier med alle kombinasjoner av husregler.
- [Spillmotoren for Boms](src/main/java/no/kortspill/spill/boms) håndterer flere runder, kortbytte, jokere, plasseringer og resultatlisten.
- [Rom og nettkommunikasjon](src/main/java/no/kortspill/rom) håndterer plasser, økter og forbindelser.
- [Nettklienten](frontend/src) viser venterom, regler, spillebord og resultat.
- [Manuell publisering](docs/deploy.md) beskriver GitHub Actions, kontroll av versjon og tilbakeføring.
- [Arbeidsreglene](AGENTS.md) beskriver språkvalg og hva som skal kontrolleres ved endringer.

Apache Maven Wrapper er distribuert under [Apache License 2.0](.mvn/wrapper/LICENSE). Se [opphavsmerknaden](.mvn/wrapper/NOTICE).
