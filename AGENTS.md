# Arbeid i kortspill

Les [arkitekturen](docs/arkitektur.md) før du endrer spillmodellen, rom eller nettklienten. Oppdater dokumentet når en arkitekturbeslutning endres.

## Språk og avgrensning

- Bruk norsk bokmål i grensesnitt, dokumentasjon, kommentarer, testnavn, feilmeldinger og navn vi velger selv. Behold navn som er gitt av eksterne verktøy og biblioteker.
- Hold prosjektet selvstendig. Bygg og tester skal fungere fra en ren utsjekk.
- Koden kan bli offentlig. Hold personlige filstier, private adresser, nøkler, øktdata og lokale innstillinger utenfor Git.

## Spill og rom

- Skriv spillreglene i vanlig Java uten avhengigheter til Quarkus eller WebSocket. La hvert spill avgjøre rangering, handlinger, husregler og poeng.
- Serveren avgjør hva som er lov. Send bare data spilleren får se, også ved gjenoppkobling.
- Skill mellom plass, nettleserøkt og forbindelse. Et nettbrudd skal ikke koste noen et trekk.
- Behandle én endring om gangen per rom. Unngå å holde romlåsen mens du venter på nettverk eller lagring.

## Kontroll ved endringer

- Kjør `./mvnw verify` for Java. Bruk fast startverdi i tester som avhenger av kortrekkefølgen.
- Kjør `npm ci` og `npm run build` i `frontend/` for nettklienten. Behold streng typekontroll.
- Legg ved tester for endrede regler og beskriv hvilke kontroller som er kjørt. Hold låsefiler og versjonsvalg samordnet.
