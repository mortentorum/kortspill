# Kortspill

Spill [Idiot](docs/spilleregler/idiot.md), [Boms](docs/spilleregler/boms.md) og [Selbuvist](docs/spilleregler/selbuvist.md) i nettleseren med 2–5 spillere. Opprett et rom uten konto, velg husregler og inviter venner med lenke, romkode eller QR-kode. Du kan spille alene mot maskiner eller la dem fylle ledige plasser.

[Kom i gang](#kjør-lokalt) · [Arkitektur](docs/arkitektur.md) · [Tester](#slik-testes-spillet) · [Egen server](#kjør-på-egen-server) · [Spilleveiledning](docs/spilleveiledning.md)

![Fem spillere i Idiot. Kari har lagt kløver åtte, og spilleren har valgt ruter knekt. Bare spillerens egen hånd er synlig.](docs/idiot.png)

## Slik er spillet laget

Spillereglene er skrevet i **Java**. **Quarkus** håndterer rom og forbindelser, og **React og TypeScript** viser bordet. Vite bygger nettklienten med de samme regeltekstene som ligger i [docs/spilleregler](docs/spilleregler). Maven pakker alt i én tjeneste.

### Følg et trekk gjennom koden

1. Spilleren velger ruter knekt som på bildet. [Kortkontrollen](frontend/src/Kortkontroll.tsx) håndterer mus, berøring og tastatur. Når spilleren bekrefter, sender [nettklienten](frontend/src/rom.ts) trekket over WebSocket. Meldingen har en unik handlings-ID og et steg som angir hvilken spillsituasjon trekket gjelder.
2. [Rommet](src/main/java/no/kortspill/rom/Rom.java) behandler én endring om gangen. Det sjekker hvem som styrer plassen og om steget fortsatt gjelder. [Idiot](src/main/java/no/kortspill/spill/idiot/Idiot.java) avgjør om kortet kan legges på bunken. [Boms](src/main/java/no/kortspill/spill/boms/Boms.java) har egne regler bak samme [grensesnitt mot rommet](src/main/java/no/kortspill/rom/Romspill.java).
3. Serveren lager én visning per plass. De andre ser knekten på bordet og hvor mange kort spilleren har igjen. Resten av hånden forblir privat. [Spillforbindelsen](src/main/java/no/kortspill/rom/Spillforbindelse.java) sender visningene uten å holde romlåsen mens den venter på nettet.

**Hva om forbindelsen brytes midt i trekket?** Fanen husker den ubekreftede handlingen. Ved gjenoppkobling kan den sende samme ID på nytt hvis steget fortsatt gjelder. Serveren gjenkjenner et allerede utført trekk. [En Playwright-test](frontend/tester/idiot.spec.ts) bryter forbindelsen og sjekker at nettleseren prøver igjen med samme ID.

Les mer om [plasser, økter og gjenoppkobling](docs/arkitektur.md#når-noen-faller-ut), [utformingen av kortbordet](docs/design.md) og [hvordan nye spill kan bruke de samme komponentene](docs/arkitektur.md#gjenbruk-i-nye-spill).

## Kjør lokalt

Bruk JDK 25, [Node.js 26.15.1](.node-version) og [npm 11.21.3](frontend/package.json). Maven Wrapper henter Maven ved første kjøring. Du trenger ingen database, GitHub-hemmeligheter eller VPS for å spille og teste lokalt.

Klon prosjektet med kommandoene under. Hvis du vil jobbe i din egen kopi, velger du **Fork** på GitHub og bruker kloneadressen fra din fork i første linje.

```sh
git clone https://github.com/mortentorum/kortspill.git
cd kortspill
(cd frontend && npm ci && npm run build)
./mvnw verify
java -Dquarkus.http.host=127.0.0.1 -jar target/quarkus-app/quarkus-run.jar
```

Åpne [localhost:8091](http://localhost:8091), velg spill og opprett et rom. Velg «Legg til maskinspiller» og «Start spillet». For å prøve to plasser selv kan du åpne invitasjonslenken i et privat vindu. Faner i samme nettleserøkt deler plass.

Kommandoene bruker et Unix-skall. I PowerShell kjører du npm-kommandoene hver for seg i `frontend/`, går tilbake til prosjektroten og bruker `.\mvnw.cmd verify`. Sett `QUARKUS_HTTP_PORT` hvis port 8091 er opptatt.

### Lokal utvikling

Stopp den pakkede tjenesten før du starter utviklingsmiljøet. Kjør `./mvnw quarkus:dev` eller `quarkus dev` fra prosjektroten og `npm run dev` i `frontend/` i en annen terminal. Åpne adressen Vite skriver ut. Vite videresender `/api` og WebSocket til port 8091.

## Slik testes spillet

| Hva testes? | Slik gjør vi det |
| --- | --- |
| Spilleregler | JUnit og AssertJ kontrollerer lovlige trekk, kortfordeling og resultater. Maskinspillere spiller hele partier i [Idiot](src/test/java/no/kortspill/spill/idiot/IdiotPartiTest.java), [Boms](src/test/java/no/kortspill/spill/boms/BomsPartiTest.java) og [Selbuvist](src/test/java/no/kortspill/spill/selbuvist/SelbuvistTest.java) med faste startverdier, 2–5 plasser og alle kombinasjoner av husregler. |
| Rom og tilgang | [Romtestene](src/test/java/no/kortspill/rom) sjekker blant annet at to faner ikke kan utføre samme trekk to ganger, og at den gamle spilleren mister tilgang når en ny overtar plassen. |
| Nettklient | `npm run build` kjører streng typekontroll av både nettklient og tester før Vite bygger siden. [Playwright](frontend/tester) prøver den pakkede tjenesten fra flere nettleserøkter. |

Kjør Java-testene alene med `./mvnw test` fra prosjektroten. Før nettlesertestene må du bygge nettklienten og kjøre `./mvnw verify` som vist [over](#kjør-lokalt). Gjenta begge byggesteg etter endringer i nettklienten.

### Nettlesertester

Kjør fra `frontend/`. Installer nettleserne første gang og etter oppgradering av Playwright.

```sh
npx playwright install chromium --only-shell
npx playwright install webkit
npm test
```

[Playwright-oppsettet](frontend/playwright.config.ts) starter og stopper en egen Quarkus-prosess på port 8092. La porten være ledig. Siden alle testspillerne bruker samme adresse, får testprosessen en grense på 500 adgangsforsøk per minutt. Standardgrensen er 120. Tjenesten på port 8091 kan kjøre samtidig.

De fleste testene kjører i Chromium. Utvalgte mobiltester prøver også WebKit. Testene følger blant annet [kortvalg og dra-og-slipp](frontend/tester/kortvalg.spec.ts), [kortbytte i Boms](frontend/tester/boms.spec.ts), [gjenoppkobling i WebKit](frontend/tester/nettlesere.spec.ts) og [spillbytte med samme chat og plasser](frontend/tester/spillregister.spec.ts). [Selbuvist-testene](frontend/tester/selbuvist.spec.ts) spiller alle 20 rundene og kontrollerer at bud og kort på panna bare sendes til dem som får se dem. Testene kontrollerer også selve WebSocket-meldingene for å se at motspillernes håndkort holdes skjult.

Kjør et mindre utvalg mens du utvikler.

```sh
npm test -- boms.spec.ts
npm test -- -g "Et trekk som forsvinner"
KORTSPILL_BASISADRESSE=https://spill.example npm test -- invitasjon
```

Den siste [testen](frontend/tester/invitasjon.spec.ts) leser pikslene i QR-koden og sammenligner adressen med den kopierte lenken. Den åpner ingen eksterne sider.

## Kjør på egen server

Kopier hele `target/quarkus-app/` fra bygget til en server med Java 25. Start fra den kopierte katalogen. Bytt ut eksempeladressen med ditt eget domene.

```sh
KORTSPILL_BASISADRESSE=https://spill.example \
  java -Dquarkus.http.host=127.0.0.1 -jar quarkus-run.jar
```

- La en mellomtjener på samme maskin ta imot HTTPS og videresende til `127.0.0.1:8091`. Behold opprinnelig `Host` med eventuell port og støtt WebSocket på `/api/rom/{kode}/spill` over WSS.
- Basisadressen styrer bare invitasjonslenker og QR-koder. Uten denne innstillingen brukes adressen i nettleseren. En telefon må kunne nå samme tjeneste som verten.
- Kjør én prosess. Rom, kort og chat ligger i minnet. **En omstart avslutter alle partier.**

Vil du publisere fra din egen fork, følger du [oppsettet for GitHub Actions og VPS](docs/deploy.md#første-oppsett). Arbeidsflyten startes manuelt fra `main`. Den bygger nettklienten og kjører Java-testene. Kjør Playwright lokalt før du committer kodeendringer. [Driftsveiledningen](docs/deploy.md) viser også hvordan du kontrollerer versjonen og ruller tilbake.

## Videre lesning

Se [utviklingsplanen](docs/utviklingsplan.md) for gjennomførte spilltester og [arbeidsreglene](AGENTS.md) for språkvalg og kontroller ved endringer.

Prosjektets egen kode har foreløpig ingen angitt lisens. Apache Maven Wrapper er distribuert under [Apache License 2.0](.mvn/wrapper/LICENSE). Se [opphavsmerknaden](.mvn/wrapper/NOTICE).
