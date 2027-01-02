import type { Selbuvist, Selbuvistregler } from './selbuvist';
import type { Boms, Bomsregler, Verdi } from './boms';
import { useEffect, useRef, useState } from 'react';
import type { Chatmelding } from './Romchat';
import type { Kort } from './Kortvisning';

export const standard = { kortbytte: true, sjanse: true, frivilligOpptak: true, fireLike: true, spillViderePåToer: false };
export type Regler = typeof standard;
export type Id = { id: string };
export type Ventende = { deltakerId: string; navn: string };
export type Deltaker = Ventende & { plass: Id; tilkoblet: boolean; maskin: boolean };
export type Plass = {
  plassId: Id; klar: boolean; antallPåHånden: number;
  åpne: Record<number, Kort | undefined>; skjultePosisjoner: number[];
};
export type Spill = {
  fase: 'KORTBYTTE' | 'SPILL' | 'FERDIG'; giver: Id; påTur: Id | null; regler: Regler;
  hånd: Kort[]; plasser: Plass[]; plasseringer: Id[];
  antallITrekkbunken: number; antallIKastebunken: number; øversteKort: Kort | null; likePåRad: number;
  valg: { kanBytte: boolean; kanMeldeKlar: boolean; spillbareKort: string[]; bordkortTilOpptak: string[];
    kanSnu: number[]; kanSjanse: boolean; kanTaInn: boolean; måSpilleVidere: boolean };
};
type Fellesrom = {
  fristMs: number | null; pause: boolean; ventende: Ventende[]; minId: string; meldinger: Chatmelding[]; chatfeil: string | null;
  kode: string; versjon: number; steg: string; bekreftet: string | null; feil: string | null;
  vert: Id; minPlass: Id; deltakere: Deltaker[];
};
export type Bomsrom = Fellesrom & {
  spillId: 'boms'; regler: Bomsregler; spill: Boms | null;
  sisteTrekk: { plass: Id; type: 'SPILL' | 'PASS' } | null;
};
export type Selbuvistrom = Fellesrom & {
  spillId: 'selbuvist'; regler: Selbuvistregler; spill: Selbuvist | null; sisteTrekk: null;
};
export type Rom = Idiotrom | Bomsrom | Selbuvistrom;
export type SpillId = Rom['spillId'];
export type Idiotrom = Fellesrom & {
  spillId: 'idiot'; regler: Regler; spill: Spill | null;
  sisteTrekk: { plass: Id; type: string; kort: string[]; tokInn: boolean; fjernet: boolean } | null;
};
export type Handling =
  | { type: 'LEGG_TIL_MASKIN' }
  | { type: 'FJERN_MASKIN'; fra: string }
  | { type: 'GI_VERT'; til: string }
  | { type: 'BEHOLD' | 'PAUSE' | 'FORTSETT' | 'AVSLUTT' }
  | { type: 'BYTT_SPILLER'; fra: string; til: string }
  | { type: 'BYTT_SPILL'; spillId: SpillId }
  | { type: 'START'; nye: string[] }
  | { type: 'KLAR' | 'SJANSE' | 'TA_INN' }
  | { type: 'REGLER'; regler: Rom['regler'] }
  | { type: 'MELD'; bud: number }
  | { type: 'SPILL'; kort: string[]; jokerverdi?: Verdi }
  | { type: 'BYTT'; kort: string[]; posisjon?: number }
  | { type: 'NESTE_RUNDE' | 'PASS' }
  | { type: 'FLYTT_BORDKORT'; kort: string[]; posisjon: number }
  | { type: 'SNU'; posisjon: number };
export type Send = (handling: Handling) => void;

export async function adgang(kode: string, data?: { navn: string } | { navn: string; spillId: SpillId; regler: Rom['regler'] }) {
  const adresse = '/api/rom' + (kode ? '/' + encodeURIComponent(kode) : '');
  const forespørsel = data ? {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(data),
  } : {};
  for (let forsøk = 0; forsøk < 2; forsøk++) {
    const svar = await fetch(adresse, forespørsel);
    const resultat = await svar.json();
    if (!svar.ok) throw new Error(resultat.feil ?? 'Kunne ikke åpne rommet.');
    if (!resultat.bekreftØkt) return resultat as { kode: string; deltar: boolean; spillId: SpillId; basisadresse: string };
  }
  throw new Error('Nettleseren må tillate informasjonskapsler for at du skal kunne bli med.');
}

type Venteside = Pick<Rom, 'spillId' | 'kode' | 'versjon' | 'minId' | 'meldinger'> & {
  minPlass: null; steg: null; bekreftet: null; feil: null;
};

type Forespørsel = Handling & { id: string; steg: string };

export function brukRom(kode: string) {
  const [rom, settRom] = useState<Rom | Venteside>();
  const [feil, settFeil] = useState('');
  const [mistet, settMistet] = useState('');
  const [tilkoblet, settTilkoblet] = useState(false);
  const [venter, settVenter] = useState(false);
  const forbindelse = useRef<WebSocket | null>(null);
  const nøkkel = 'trekk-' + kode;
  useEffect(() => {
    let avsluttet = false;
    let forsøk = 0;
    let versjon = -1;
    let tid: number;
    function kobleTil() {
      const protokoll = location.protocol === 'https:' ? 'wss:' : 'ws:';
      const nett = new WebSocket(protokoll + '//' + location.host + '/api/rom/' + kode + '/spill');
      forbindelse.current = nett;
      let første = true;
      nett.onmessage = hendelse => {
        if (avsluttet) return;
        const neste = JSON.parse(hendelse.data) as Rom | Venteside;
        if (neste.versjon < versjon) return;
        versjon = neste.versjon;
        forsøk = 0;
        settTilkoblet(true);
        settRom(neste);
        settFeil(neste.feil ?? '');
        const lagret = sessionStorage.getItem(nøkkel);
        if (lagret) {
          const sendt = JSON.parse(lagret) as Forespørsel;
          if (sendt.id === neste.bekreftet || sendt.steg !== neste.steg || neste.feil) {
            sessionStorage.removeItem(nøkkel);
            settVenter(false);
          } else if (første) {
            settVenter(true);
            nett.send(lagret);
          }
        }
        første = false;
      };
      nett.onclose = hendelse => {
        if (avsluttet) return;
        settTilkoblet(false);
        if ([4403, 4404].includes(hendelse.code)) {
          sessionStorage.removeItem(nøkkel);
          settMistet(hendelse.code === 4404 ? 'Rommet finnes ikke lenger.' : 'Du har ikke tilgang til rommet.');
          return;
        }
        tid = window.setTimeout(kobleTil, Math.min(500 * 2 ** forsøk++, 8000));
      };
    }
    kobleTil();
    return () => {
      avsluttet = true;
      window.clearTimeout(tid);
      forbindelse.current?.close();
    };
  }, [kode, nøkkel]);

  const send: Send = handling => {
    const nett = forbindelse.current;
    if (!rom?.minPlass || !tilkoblet || nett?.readyState !== WebSocket.OPEN || sessionStorage.getItem(nøkkel)) return;
    const melding = JSON.stringify({ ...handling, id: crypto.randomUUID(), steg: rom.steg });
    sessionStorage.setItem(nøkkel, melding);
    settVenter(true);
    nett.send(melding);
  };
  function skriv(tekst: string) {
    const nett = forbindelse.current;
    if (!tilkoblet || nett?.readyState !== WebSocket.OPEN) return;
    const id = crypto.randomUUID();
    nett.send(JSON.stringify({ type: 'CHAT', id, tekst }));
    return id;
  }
  return { rom, send, skriv, tilkoblet, venter, feil, mistet };
}
