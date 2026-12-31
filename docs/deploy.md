# Manuell publisering av kortspill

[Publiser kortspill](../.github/workflows/deploy-production.yml) kjøres i GitHub Actions. Det finnes ett miljø, `production`. En push eller tag starter ingen publisering.

Har du laget en fork, begynner du med [første oppsett](#første-oppsett) i din egen kopi. For å [kjøre pakken direkte](../README.md#kjør-på-egen-server) trenger du bare Java på serveren og en mellomtjener for HTTPS og WSS.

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

### På serveren

Klargjør en Linux-server med Java 25, Bash, rsync, curl, flock, systemd og en mellomtjener med HTTPS og WebSocket. La mellomtjeneren håndtere ditt eget domene og videresende til `127.0.0.1:8091`. Behold opprinnelig `Host` med eventuell port og tillat oppgradering til WebSocket på `/api/rom/{kode}/spill`. Aktiveringsskriptet kontrollerer port 8091 lokalt.

Opprett en egen deploybruker og en tjenestebruker i gruppen `kortspill`. Deploybrukeren må kunne skrive til `/opt/kortspill` og `/opt/kortspill/releases`, sette gruppen til `kortspill` og kjøre `sudo -n /usr/bin/systemctl restart kortspill.service`. Gi bare sudo-tilgang til denne kommandoen. Tjenestebrukeren trenger lesetilgang til utgavene og tilgang til å gå inn i katalogene.

Eksempel på `/etc/systemd/system/kortspill.service` med tjenestebrukeren `kortspill`. Tilpass Java-stien og domenet. Ved en mislykket førstegangspublisering fjerner skriptet lenken `current`. Da hindrer `ConditionPathExists` ny oppstart.

```ini
[Unit]
Description=Kortspill
ConditionPathExists=/opt/kortspill/current/quarkus-run.jar

[Service]
User=kortspill
Group=kortspill
WorkingDirectory=/opt/kortspill/current
Environment=QUARKUS_HTTP_HOST=127.0.0.1
Environment=KORTSPILL_BASISADRESSE=https://spill.example
ExecStart=/usr/bin/java -jar quarkus-run.jar
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

Kjør `sudo systemctl daemon-reload` og `sudo systemctl enable kortspill.service`. Den første publiseringen oppretter lenken og starter tjenesten.

### I ditt eget GitHub-repo

Aktiver Actions i din fork. Opprett miljøet `production` i **Settings → Environments**. Velg **Selected branches and tags** og legg bare til grenen `main`. Opprett disse fire hemmelighetene og én variabel i miljøet.

| Navn | Type | Verdi |
| --- | --- | --- |
| `VPS_HOST` | Hemmelighet | Vertsnavnet som brukes til SSH |
| `VPS_USER` | Hemmelighet | Egen bruker for publisering |
| `VPS_SSH_KEY` | Hemmelighet | Privat SSH-nøkkel for denne tjenesten |
| `VPS_KNOWN_HOSTS` | Hemmelighet | Verifisert vertsnøkkel i OpenSSH-format med samme navn som `VPS_HOST` |
| `KORTSPILL_BASISADRESSE` | Variabel | Offentlig adresse uten avsluttende skråstrek, for eksempel `https://spill.example` |

Legg den tilhørende offentlige deploynøkkelen i deploybrukerens `authorized_keys`. Kontroller serverens vertsnøkkel via en kjent kanal. Hvis serveren får ny nøkkel, må den kontrolleres på nytt før `VPS_KNOWN_HOSTS` oppdateres.

Sett samme offentlige adresse i systemd og GitHub. Tjenesten bruker den til invitasjoner. GitHub viser den som miljøadresse og bruker den til å kontrollere utgaven over HTTPS. Hold private opplysninger ute av adressen, byggpakken og loggene.

Begrens hvem som kan endre `main`. Gå særlig gjennom endringer i [arbeidsflyten](../.github/workflows/deploy-production.yml) og [skriptene](../scripts) før de tas inn. Disse filene styrer hva som kjører med tilgang til serveren. Når oppsettet er klart, kan du [publisere fra GitHub](#publiser-fra-github).

## Hva skjer ved feil?

[Runneren](../scripts/deploy.sh) laster opp hele `target/quarkus-app/` til en egen midlertidig katalog. [Aktiveringen på serveren](../scripts/aktiver.sh) låser publisering, lagrer utgaven under `releases/<commit>`, bytter lenken `current` atomisk og starter tjenesten på nytt.

Serveren kontrollerer forsiden og riktig versjon på lokal port. Runneren leser `/versjon.txt` fra den offentlige adressen over HTTPS og sender en bekreftelse tilbake over SSH. Først da godkjennes utgaven. Ved feil i oppstart eller manglende bekreftelse prøver serveren å gjenopprette forrige utgave og kontrollere den lokalt. Ved første publisering finnes ingen tidligere utgave.

Ved avbrudd eller mislykket tilbakeføring, kontroller aktiv lenke, tjenesteloggen og versjonen før neste forsøk. En ufullstendig utgave uten `.godkjent` kan kreve manuell opprydding.

```sh
systemctl status kortspill.service
sudo journalctl -u kortspill.service -n 50 --no-pager
curl -fsS http://127.0.0.1:8091/versjon.txt
```
