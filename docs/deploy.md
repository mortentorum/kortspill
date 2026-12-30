# Manuell publisering av kortspill

[Publiser kortspill](../.github/workflows/deploy-production.yml) kjøres i GitHub Actions. Det finnes ett miljø, `production`. En push eller tag starter ingen publisering.

## Publiser fra GitHub

1. Kontroller at serveren er klargjort og at ingen spiller. En omstart avslutter alle rom.
2. Velg **Actions → Publiser kortspill → Run workflow**.
3. Velg `main`, bekreft omstart og la feltet for tilbakeføring stå tomt.
4. Start jobben og følg trinnene for bygging, tester og aktivering. Sammendraget viser den aktive commit-ID-en.
5. Åpne `/versjon.txt` på den offentlige adressen. Kontroller at ID-en stemmer. Opprett et rom, skann QR-koden fra en annen enhet, start et parti og last siden på nytt for å prøve gjenoppkobling.

Jobben bygger nettklienten med Node-versjonen i [.node-version](../.node-version), legger commit-ID-en i `frontend/dist/versjon.txt` og kjører Java-testene med Maven og Java 25. Den samme jobben pakker tjenesten for publisering. Kjør [nettlesertestene i Chromium og WebKit](../README.md#nettlesertester) lokalt før du committer kodeendringer.

## Rull tilbake

Velg samme arbeidsflyt fra `main`. Fyll inn hele den 40 tegn lange commit-ID-en fra en tidligere vellykket publisering og bekreft omstart. Denne gangen bruker jobben den eksisterende utgaven på serveren og hopper over bygging. Tilbakeføring gjenoppretter programmet. Partier som var aktive før omstart, er tapt.

Serveren beholder aktiv utgave og de fire sist aktiverte andre utgavene. En utgave som allerede er aktiv, får fortsette uten omstart. Du kan se tilgjengelige utgaver på VPS-en med administratortilgang.

```sh
sudo readlink /opt/kortspill/current
sudo find /opt/kortspill/releases -name .godkjent -printf '%T+ %h\n' | sort -r
```

## Første oppsett

Klargjør serveren separat. Den trenger Java 25, Bash, rsync, curl, flock, systemd og en mellomtjener med HTTPS og WebSocket. Bruk én Quarkus-prosess. Eksempelet forutsetter at den lytter på `127.0.0.1:8091`, at det offentlige domenet er tillatt i Quarkus, og at `KORTSPILL_BASISADRESSE` er satt på serveren. Behold opprinnelig vertsnavn frem til applikasjonen.

Deploybrukeren må kunne skrive til `/opt/kortspill` og `/opt/kortspill/releases`, sette gruppen til `kortspill` og kjøre `sudo -n /usr/bin/systemctl restart kortspill.service`. Tjenestebrukeren skal kunne lese utgavene. Tjenesten starter `quarkus-run.jar` fra `/opt/kortspill/current`. Bruk `ConditionPathExists=/opt/kortspill/current/quarkus-run.jar` i systemd slik at en mislykket førstegangspublisering kan stoppe tjenesten ved å fjerne lenken.

Opprett miljøet `production` i **Settings → Environments**. Begrens publisering til grenen `main`. Legg inn disse fire miljøhemmelighetene og én miljøvariabel.

| Navn | Type | Verdi |
| --- | --- | --- |
| `VPS_HOST` | Hemmelighet | Vertsnavnet som brukes til SSH |
| `VPS_USER` | Hemmelighet | Egen bruker for publisering |
| `VPS_SSH_KEY` | Hemmelighet | Privat SSH-nøkkel for denne tjenesten |
| `VPS_KNOWN_HOSTS` | Hemmelighet | Verifisert vertsnøkkel i OpenSSH-format med samme navn som `VPS_HOST` |
| `KORTSPILL_BASISADRESSE` | Variabel | Offentlig adresse uten avsluttende skråstrek, for eksempel `https://spill.example` |

Legg den tilhørende offentlige deploynøkkelen i deploybrukerens `authorized_keys`. Kontroller serverens vertsnøkkel via en kjent kanal. Hvis serveren får ny nøkkel, må den kontrolleres på nytt før `VPS_KNOWN_HOSTS` oppdateres.

## Hva skjer ved feil?

[Runneren](../scripts/deploy.sh) laster opp hele `target/quarkus-app/` til en egen midlertidig katalog. [Aktiveringen på serveren](../scripts/aktiver.sh) låser publisering, lagrer utgaven under `releases/<commit>`, bytter lenken `current` atomisk og starter tjenesten på nytt.

Serveren kontrollerer forsiden og riktig versjon på lokal port. Runneren leser `/versjon.txt` fra den offentlige adressen over HTTPS og sender en bekreftelse tilbake over SSH. Først da godkjennes utgaven. Ved feil i oppstart eller manglende bekreftelse prøver serveren å gjenopprette forrige utgave og kontrollere den lokalt. Ved første publisering finnes ingen tidligere utgave.

Ved avbrudd eller mislykket tilbakeføring, kontroller aktiv lenke, tjenesteloggen og versjonen før neste forsøk. En ufullstendig utgave uten `.godkjent` kan kreve manuell opprydding.

```sh
systemctl status kortspill.service
sudo journalctl -u kortspill.service -n 50 --no-pager
curl -fsS http://127.0.0.1:8091/versjon.txt
```
