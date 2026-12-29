#!/usr/bin/env bash
# Kjøres på runneren. Alle kontroller i denne filen skjer utenfor VPS-en.
set -euo pipefail
umask 077

feil() { echo "$*" >&2; exit 1; }

modus=${1:-}
utgave=${2:-}
[[ $modus == ny || $modus == tilbake ]] || feil "Velg ny eller tilbake."
[[ $utgave =~ ^[0-9a-f]{40}$ ]] || feil "Angi fullstendig commit-ID."
if [[ $modus == ny ]]; then
    [[ -s target/quarkus-app/quarkus-run.jar && -d target/quarkus-app/lib ]] || feil "Mangler Quarkus-pakken."
fi

: "${VPS_SSH_KEY:?Mangler privat deploynøkkel}"
: "${VPS_KNOWN_HOSTS:?Mangler kjent vertsnøkkel}"
[[ ${VPS_HOST:-} =~ ^[a-zA-Z0-9][a-zA-Z0-9.-]*$ ]] || feil "Ugyldig VPS_HOST."
[[ ${VPS_USER:-} =~ ^[a-z_][a-z0-9_-]*$ ]] || feil "Ugyldig VPS_USER."
[[ ${KORTSPILL_BASISADRESSE:-} =~ ^https://[a-zA-Z0-9.-]+(:[0-9]+)?$ ]] || feil "Angi offentlig HTTPS-adresse uten sti."
ssh_port=${VPS_SSH_PORT:-22}
[[ $ssh_port =~ ^[0-9]{1,5}$ ]] || feil "Ugyldig SSH-port."

arbeid=$(mktemp -d)
trap 'rm -rf -- "$arbeid"' EXIT
printf '%s\n' "$VPS_SSH_KEY" > "$arbeid/nokkel"
printf '%s\n' "$VPS_KNOWN_HOSTS" > "$arbeid/verter"
unset VPS_SSH_KEY VPS_KNOWN_HOSTS

cat > "$arbeid/config" <<SLUTT
Host kortspill-vps
    HostName $VPS_HOST
    User $VPS_USER
    Port $ssh_port
    IdentityFile "$arbeid/nokkel"
    UserKnownHostsFile "$arbeid/verter"
    GlobalKnownHostsFile /dev/null
    StrictHostKeyChecking yes
    UpdateHostKeys no
    IdentitiesOnly yes
    BatchMode yes
    ConnectTimeout 10
    ServerAliveInterval 10
    ServerAliveCountMax 3
SLUTT

fjern() { ssh -F "$arbeid/config" kortspill-vps "$@"; }
opplasting=$(fjern 'umask 027; mktemp -d /opt/kortspill/releases/.inn-XXXXXXXXXX')
[[ $opplasting =~ ^/opt/kortspill/releases/\.inn-[a-zA-Z0-9]{10}$ ]] || feil "Uventet opplastingskatalog."
trap 'fjern "rm -rf -- $opplasting" || true; rm -rf -- "$arbeid"' EXIT
fjern "cat > $opplasting/aktiver.sh" < scripts/aktiver.sh
if [[ $modus == ny ]]; then
    rsync -rlt -e "ssh -F $arbeid/config" target/quarkus-app/ "kortspill-vps:$opplasting/app/"
fi

# SSH-forbindelsen holdes åpen til runneren bekrefter riktig versjon over HTTPS.
bekreft_utgave() {
    local svar
    for ((forsok = 1; forsok <= 20; forsok++)); do
        if svar=$(curl -qfsS --max-time 3 "$KORTSPILL_BASISADRESSE/versjon.txt?utgave=$utgave&forsok=$forsok" 2>/dev/null) &&
            [[ $svar == "$utgave" ]]; then
            printf '%s\n' "$utgave"
            return 0
        fi
        sleep 1
    done
    feil "Fikk ikke bekreftet $utgave over HTTPS."
}

bekreft_utgave | fjern "bash $opplasting/aktiver.sh $modus $utgave"
