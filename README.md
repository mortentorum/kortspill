# kortspill

Nettbaserte kortspill for vennegjenger. Målet er å kunne velge spill og husregler, dele en romkode eller en lenke og spille sammen uten konto.

Prosjektet har en kortmodell med tester og React-komponenter for kort og romchat. Spill, nettside og kommunikasjon mellom spillere er ennå ikke implementert.

[Les arkitekturen](docs/arkitektur.md) for spillflyt, tilgang til kort, gjenoppkobling og teknologivalg.

## Bygg og test

Bruk JDK 25 og Node.js 26.15.1 med npm 11.21.3. Maven Wrapper henter Maven ved første kjøring.

Kjør fra prosjektroten for å teste kortmodellen og bygge Quarkus-tjenesten.

```sh
./mvnw verify
```

Bruk `mvnw.cmd` i Windows. Standardporten er 8091 og kan endres med `QUARKUS_HTTP_PORT`.

Bygg nettkomponentene fra prosjektroten med følgende kommandoer.

```sh
cd frontend
npm ci
npm run build
```

Bygget kontrollerer typene og skriver JavaScript og stilark til `frontend/dist/`.

## Prosjektstruktur

- [Kortmodellen](src/main/java/no/kortspill/kort) støtter flere kortstokker og et valgfritt antall jokere. Kall `stokk()` før utdeling.
- [Testene](src/test/java/no/kortspill/kort) kontrollerer blant annet at to like kort har hver sin identitet.
- [Nettkomponentene](frontend/src) viser kort og meldinger. Et skjult kort vises uten kortdata.
- [Arbeidsreglene](AGENTS.md) beskriver språkvalg og hva som skal kontrolleres ved endringer.

Apache Maven Wrapper er distribuert under [Apache License 2.0](.mvn/wrapper/LICENSE). Se [opphavsmerknaden](.mvn/wrapper/NOTICE).
