# Arbeid i kortspill

Les [arkitekturen](docs/arkitektur.md) før du endrer spillmodellen, rom eller nettklienten. Oppdater dokumentet når en arkitekturbeslutning endres.

## Språk og avgrensning

- Bruk norsk bokmål i grensesnitt, dokumentasjon, kommentarer, testnavn, feilmeldinger og navn vi velger selv. Behold navn som er gitt av eksterne verktøy og biblioteker.
- Skriv regelteksten slik at nye spillere kan skrive den ut og spille med en vanlig kortstokk uten tilgang til nettsiden. Bruk «giver» om den som deler ut, og beskriv rekkefølgen rundt bordet. Hold veiledning om knapper, menyer og rom utenfor regelteksten.
- Hold prosjektet selvstendig. Bygg og tester skal fungere fra en ren utsjekk.
- Koden kan bli offentlig. Hold personlige filstier, private adresser, nøkler, øktdata og lokale innstillinger utenfor Git.

## Spill og rom

- Skriv spillreglene i vanlig Java uten avhengigheter til Quarkus eller WebSocket. La hvert spill avgjøre rangering, handlinger, husregler og poeng.
- Skill mellom vert, giver og spiller på tur. Knytt giverrollen til en plass (`plassId`). La hvert spill avgjøre når giveren skifter og hvem som begynner.
- Serveren avgjør hva som er lov. Send bare data spilleren får se, også ved gjenoppkobling.
- Skill mellom plass, nettleserøkt og forbindelse. Et nettbrudd skal ikke koste noen et trekk.
- Behandle én endring om gangen per rom. Unngå å holde romlåsen mens du venter på nettverk eller lagring.

## Felles kortbord

- Les [designdokumentet](docs/design.md) før du lager eller endrer et bord. Ved nye spill, beskriv først hva som kan gjenbrukes fra [nettklienten](docs/arkitektur.md#gjenbruk-i-nye-spill) og hva spillereglene krever av egne løsninger.
- Bruk eksisterende komponenter og stiler for rom, paneler, knapper, kort og status. Trenger flere spill samme endring, gjør den på ett sted. Avgrens egne stiler til spillets bord.
- Gi samme handling samme kontroll og uttrykk i alle spill når reglene tillater det. Gjenbruk [kortkontrollen](frontend/src/Kortkontroll.tsx), håndviften, turteksten og gullrammen. Unngå egne kopier av trykk, dobbelttrykk, dra-og-slipp og siderulling.
- La hvert spill bestemme hvilke kort som velges sammen, hva som er et komplett trekk og hvor kort kan slippes. Behold valg med tastatur og en knapp for å bekrefte trekket.
- Beskriv nødvendige avvik og grunnen til dem i designdokumentet. Følg [sjekklisten for kortbord](docs/design.md#sjekkliste-for-kortbord) ved nye spill og endringer i felles kontroller. Prøv alle berørte spill.

## Kontroll ved endringer

- Før du committer kodeendringer, kjør `npm ci` og `npm run build` i `frontend/`, deretter `./mvnw verify` fra prosjektroten. Kjør til slutt [nettlesertestene](README.md#nettlesertester) lokalt med `npm test` i `frontend/` mot den pakkede tjenesten.
- Behold streng typekontroll. Bruk fast startverdi i tester som avhenger av kortrekkefølgen.
- Når du endrer spilleregler eller husregler, oppdater både testene og regelteksten i `docs/spilleregler/<spill>.md` i samme endring. Bruk samme regeltekst i repoet og på nettsiden.
- Beskriv hvilke kontroller som er kjørt. Hold låsefiler og versjonsvalg samordnet.
- Lag en egen lokal Git-commit etter hver liten, ferdig testet funksjon eller feilretting. Skriv en kort melding på norsk og ta bare med endringer som hører sammen.
