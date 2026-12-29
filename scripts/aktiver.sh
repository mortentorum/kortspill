#!/usr/bin/env bash
# Kjøres av deploybrukeren på VPS-en. Standard inn er runnerens HTTPS-bekreftelse.
set -euo pipefail
umask 027

feil() { echo "$*" >&2; exit 1; }

cd /opt/kortspill
exec 9>.deploy.lock
flock -n 9 || feil "En annen aktivering pågår."
modus=${1:-}
utgave=${2:-}
[[ $utgave =~ ^[0-9a-f]{40}$ ]] || feil "Ugyldig commit-ID."
ny="releases/$utgave"
gammel=$(readlink current || true)
if [[ -n $gammel ]]; then
    [[ $gammel =~ ^releases/[0-9a-f]{40}$ && -f $gammel/.godkjent ]] || feil "Ukjent aktiv utgave."
elif [[ -e current ]]; then
    feil "current må være en symbolsk lenke."
fi

case $modus in
    ny)
        pakke="$(dirname "$0")/app"
        [[ -s $pakke/quarkus-run.jar && -d $pakke/lib ]] || feil "Ufullstendig utgave."
        if [[ ! -e $ny ]]; then
            chgrp -R kortspill "$pakke"
            chmod -R u=rwX,g=rX,o= "$pakke"
            mv -T "$pakke" "$ny"
        elif [[ ! -f $ny/.godkjent ]]; then
            feil "Utgaven finnes allerede uten godkjenning. Kontroller den på serveren."
        fi
        ;;
    tilbake)
        [[ -f $ny/.godkjent && -s $ny/quarkus-run.jar ]] || feil "Utgaven er ikke tilgjengelig for tilbakeføring."
        ;;
    *) feil "Ukjent handling." ;;
esac

velg_utgave() {
    ln -sfnT "$1" current.neste
    mv -Tf current.neste current
}

start_tjeneste() {
    sudo -n /usr/bin/systemctl restart kortspill.service || return 1
    local svar
    for ((forsok = 1; forsok <= 20; forsok++)); do
        if svar=$(curl -qfsS --max-time 1 http://127.0.0.1:8091/versjon.txt 2>/dev/null) &&
            [[ $svar == "$1" ]] && curl -qfsS --max-time 2 http://127.0.0.1:8091/ | grep -Fq 'id="rot"'; then
            return 0
        fi
        sleep 1
    done
    return 1
}

tilbakestill() {
    trap - EXIT HUP INT TERM
    if [[ -n $gammel ]]; then
        echo "Feil under aktivering. Gjenoppretter $gammel." >&2
        velg_utgave "$gammel"
        start_tjeneste "${gammel#releases/}" || feil "Tilbakeføring feilet. Kontroller tjenesten på VPS-en."
    else
        echo "Første publisering feilet. Fjerner den aktive lenken." >&2
        rm -f current
        # ConditionPathExists hindrer ny oppstart uten en aktiv utgave.
        sudo -n /usr/bin/systemctl restart kortspill.service || true
    fi
    if [[ ! -f $ny/.godkjent ]]; then rm -rf -- "$ny"; fi
    exit 1
}

if [[ $gammel != "$ny" ]]; then
    echo "Aktiverer $utgave. Forrige utgave var ${gammel:-ingen}."
    trap tilbakestill EXIT
    trap 'exit 1' HUP INT TERM
    velg_utgave "$ny"
    start_tjeneste "$utgave" || feil "Lokal oppstartskontroll feilet."
else
    echo "Utgaven er allerede aktiv. Hopper over omstart."
fi

read -r -t 90 bekreftet && [[ $bekreftet == "$utgave" ]] || feil "Mangler HTTPS-bekreftelse."
touch "$ny/.godkjent"
trap - EXIT HUP INT TERM
echo "Bekreftet $utgave lokalt og offentlig."

# Behold aktiv utgave og de fire sist aktiverte andre utgavene.
antall=0
while read -r tidspunkt katalog; do
    [[ -n $tidspunkt && $katalog =~ ^releases/[0-9a-f]{40}$ && $katalog != "$ny" ]] || continue
    antall=$((antall + 1))
    if (( antall > 4 )); then rm -rf -- "$katalog"; fi
done < <(find releases -mindepth 2 -maxdepth 2 -type f -name .godkjent -printf '%T@ %h\n' | sort -nr)
