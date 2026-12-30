import { useRef, useState, type MouseEvent } from 'react';
import { Ikon } from './Felles';
import { Kortvisning, type Kort } from './Kortvisning';
import type { Deltaker, Handling, Plass, Rom, Send, Spill } from './rom';
import './bord.css';

type Borddata = { rom: Rom; spill: Spill; send: Send; låst: boolean; fire: boolean };
type Korttrykk = MouseEvent<HTMLButtonElement>;

function kanVelges(valg: Spill['valg'], kort: Kort) {
  return valg.kanBytte || valg.spillbareKort.includes(kort.id) || valg.bordkortTilOpptak.includes(kort.id);
}

function Bordkort({ plass, fire, valgt = [], posisjon, valg, velg }: {
  plass: Plass; fire: boolean; valgt?: string[]; posisjon?: number;
  valg?: Spill['valg']; velg?: (e: Korttrykk, nr: number, kort?: Kort) => void;
}) {
  return <div className="bordkort">{[1,2,3].map(nr => {
    const kort = plass.åpne[nr];
    const bakside = plass.skjultePosisjoner.includes(nr);
    if (!kort && !bakside) return <span key={nr} className="tomplass" />;
    const merket = posisjon === nr || !!(kort && valgt.includes(kort.id));
    const lovlig = valg && (kort ? kanVelges(valg, kort) : valg.kanSnu.includes(nr));
    const innhold = <>
      {bakside && kort && <span className="under" aria-hidden><Kortvisning /></span>}
      <Kortvisning kort={kort} fireFarger={fire} skala={valg ? 1 : 0.65} />
    </>;
    return valg ? <button key={nr} className="kortvalg" aria-pressed={merket}
      aria-label={kort ? undefined : 'Skjult kort ' + nr} disabled={!lovlig}
      onClick={e => velg?.(e, nr, kort)}>{innhold}</button> :
      <span className="kortplass" key={nr}>{innhold}</span>;
  })}</div>;
}

function Navn({ deltaker, plass, spill, egen }: {
  deltaker: Deltaker; plass: Plass; spill: Spill; egen?: boolean;
}) {
  const ferdig = spill.plasseringer.findIndex(p => p.id === plass.plassId.id);
  return <div className="spillernavn">
    {plass.plassId.id === spill.giver.id && <span className="giver" title="Giver" aria-label="Giver">G</span>}
    {deltaker.maskin && <span className="maskin" role="img" aria-label="Maskinspiller" title="Maskinspiller"><Ikon navn="maskin" /></span>}
    <strong title={deltaker.navn}>{egen ? 'Du' : deltaker.navn}</strong>
    {!deltaker.maskin && !deltaker.tilkoblet ? <small>Frakoblet</small> : ferdig >= 0 ? <small>{ferdig+1}. plass</small> :
      spill.fase === 'KORTBYTTE' && plass.klar ? <small>✓ Klar</small> :
        <span className="håndtall" aria-label={plass.antallPåHånden+' på hånden'}>{plass.antallPåHånden}</span>}
  </div>;
}

export function sisteTrekk(rom: Rom) {
  const trekk = rom.sisteTrekk;
  if (!trekk) return '';
  const hvem = trekk.plass.id === rom.minPlass.id ? 'Du' : rom.deltakere.find(d => d.plass.id === trekk.plass.id)?.navn;
  if (trekk.type === 'TA_INN') return hvem + ' tok inn bunken';
  const verb = trekk.type === 'SNU' ? ' snudde ' : trekk.type === 'SJANSE' ? ' sjanset og trakk ' : ' la ';
  return hvem + verb + trekk.kort.join(' ') + (trekk.tokInn ? ' og tok inn bunken' : trekk.fjernet ? ' og fjernet bunken' : '');
}

const rang = ['TRE','FIRE','FEM','SEKS','SJU','ÅTTE','NI','KNEKT','DAME','KONGE','ESS','TO','TI'];

function EgetOmråde({ rom, spill, send, fire, låst, egen, beskjed }: Borddata & { egen: Plass; beskjed: string }) {
  const [valgt, settValgt] = useState<Kort[]>([]);
  const [posisjon, settPosisjon] = useState<number>();
  const forrigeTrykk = useRef<{ knapp: HTMLButtonElement; tid: number; trekk: Handling } | null>(null);
  const { valg } = spill;
  const bytte = spill.fase === 'KORTBYTTE';
  const kanBytte = valg.kanBytte && valgt.length === 1 && posisjon !== undefined;
  const hånd = [...spill.hånd].sort((a, b) => rang.indexOf(a.verdi) - rang.indexOf(b.verdi));
  const markert = valgt.map(k => k.id);
  const tarInn = markert.some(id => valg.bordkortTilOpptak.includes(id));
  const bareOpptak = !valg.spillbareKort.length && valg.bordkortTilOpptak.length > 0;
  function dobbelttrykk(e: Korttrykk, trekk: Handling) {
    const forrige = forrigeTrykk.current;
    forrigeTrykk.current = null;
    if (bytte || låst || e.detail === 0) return false;
    if (forrige?.knapp === e.currentTarget && e.timeStamp - forrige.tid <= 350) {
      send(forrige.trekk);
      return true;
    }
    forrigeTrykk.current = { knapp: e.currentTarget, tid: e.timeStamp, trekk };
    return false;
  }
  function kortEtterTrykk(kort: Kort) {
    if (markert.includes(kort.id)) return valgt.filter(k => k.id !== kort.id);
    if (bytte) return [kort];
    if (valgt[0]?.verdi === kort.verdi) return [...valgt, kort];
    const kilde = hånd.length ? hånd : Object.values(egen.åpne);
    return kilde.filter((k): k is Kort => k?.verdi === kort.verdi && kanVelges(valg, k));
  }
  function velg(e: Korttrykk, kort: Kort) {
    const neste = kortEtterTrykk(kort);
    // Ved dobbelttrykk på et valgt kort spiller vi utvalget fra før første trykk.
    const utspill = markert.includes(kort.id) ? markert : neste.map(k => k.id);
    if (!dobbelttrykk(e, { type: 'SPILL', kort: utspill })) settValgt(neste);
  }
  const velgBord = (e: Korttrykk, nr: number, kort?: Kort) => {
    if (!bytte && kort) velg(e, kort);
    else if (!dobbelttrykk(e, { type: 'SNU', posisjon: nr })) settPosisjon(posisjon === nr ? undefined : nr);
  };
  const hjelp = !valg.kanBytte ? beskjed : kanBytte ? 'Bekreft byttet eller velg andre kort' :
    valgt.length ? 'Velg et åpent kort å bytte med' : posisjon ? 'Velg et kort fra hånden' :
      'Velg et håndkort og et bordkort for å bytte';
  return <section className="eget" aria-label="Dine kort">
    <div className="turtekst" aria-live="polite">
      {rom.pause ? <><h2>Pause</h2><span>{rom.vert.id === rom.minPlass.id
        ? 'Fortsett fra «Rom og spillere»' : 'Venter på at verten fortsetter'}</span></> : <>
      <h2>{bytte ? egen.klar ? 'Du er klar' : 'Bytt kort' : beskjed}</h2>
      <span>{bytte ? hjelp : sisteTrekk(rom) || 'Trykk for å velge. Dobbelttrykk for å spille.'}</span></>}
    </div>
    <div className="egenplass" inert={rom.pause}>
      <Navn deltaker={rom.deltakere.find(d => d.plass.id === rom.minPlass.id)!} plass={egen} spill={spill} egen />
      <Bordkort plass={egen} fire={fire} valgt={markert} posisjon={posisjon} valg={valg} velg={velgBord} />
    </div>
    {hånd.length > 0 && <div className={'hånd' + (hånd.length > 6 ? ' mange' : '')} aria-label="Din hånd">
      {hånd.map(kort => <button className="kortvalg" key={kort.id}
        disabled={rom.pause || (!valg.kanBytte && !valg.spillbareKort.includes(kort.id))}
        aria-pressed={markert.includes(kort.id)} onClick={e => velg(e, kort)}>
        <Kortvisning kort={kort} fireFarger={fire} />
      </button>)}
    </div>}
    <div className="handlinger">
      {bytte ? <>
        <button disabled={!kanBytte || låst} onClick={() => posisjon && send({ type:'BYTT', kort: markert, posisjon })}>Bytt kort</button>
        <button className="gull" disabled={!valg.kanMeldeKlar || låst || kanBytte}
          onClick={() => send({ type: 'KLAR' })}>{egen.klar ? 'Klar ✓' : 'Jeg er klar'}</button>
      </> : <>
        <button disabled={!valg.kanTaInn || låst} onClick={() => send({ type: 'TA_INN' })}>
          {tarInn ? 'Bare bunken' : 'Ta inn'}
        </button>
        {spill.regler.sjanse && spill.antallITrekkbunken > 0 &&
          <button disabled={!valg.kanSjanse || låst} onClick={() => send({ type: 'SJANSE' })}>Sjanse</button>}
        {valg.kanSnu.length > 0 ? <button className="gull" disabled={!posisjon || låst}
          onClick={() => posisjon && send({ type: 'SNU', posisjon })}>Snu kort</button> :
          <button className="gull" disabled={!valgt.length || låst}
            onClick={() => send({ type: 'SPILL', kort: markert })}>
            {tarInn ? `Ta inn med ${valgt.length} kort` : bareOpptak ? 'Velg bordkort' : <>Spill {valgt.length || ''} kort</>}
          </button>}
      </>}
    </div>
  </section>;
}

export function Spillebord(data: Borddata) {
  const { rom, spill, fire } = data;
  const indeks = spill.plasser.findIndex(p => p.plassId.id === rom.minPlass.id);
  const andre = [...spill.plasser.slice(indeks+1), ...spill.plasser.slice(0, indeks)];
  const egen = spill.plasser[indeks];
  const tur = rom.deltakere.find(d => d.plass.id === spill.påTur?.id);
  const minTur = tur?.plass.id === rom.minPlass.id;
  const venter = rom.deltakere.filter((_, i) => !spill.plasser[i].klar);
  const { valg } = spill;
  const beskjed = spill.fase === 'KORTBYTTE' ? 'Venter på ' + venter.map(d => d.navn).join(', ') :
    !tur?.maskin && !tur?.tilkoblet ? 'Venter på ' + tur?.navn : !minTur ? tur.navn + ' har tur' :
    valg.kanSnu.length ? 'Velg et skjult kort' :
    !valg.spillbareKort.length ? valg.kanSjanse ? 'Ta inn eller ta sjansen' : 'Ta inn bunken' : 'Din tur';
  return <main className="spillebord">
    <section aria-label="Motspillere" className={'motspillere antall-' + andre.length}>
      {andre.map(p => <div key={p.plassId.id} className={'motspiller' + (tur?.plass.id === p.plassId.id ? ' aktiv' : '')}>
        <Navn deltaker={rom.deltakere.find(d => d.plass.id === p.plassId.id)!} plass={p} spill={spill} />
        <Bordkort plass={p} fire={fire} />
      </div>)}
    </section>
    <section className="bunker" aria-label="Bunkene">
      <div><span className={spill.antallITrekkbunken ? 'bunke stablet' : 'bunke tomplass'}>
        {spill.antallITrekkbunken > 0 && <Kortvisning />}</span>
        <span>Trekk · {spill.antallITrekkbunken}</span></div>
      <div><span key={JSON.stringify(rom.sisteTrekk)} className={'bunke kast' +
        (spill.øversteKort ? spill.antallIKastebunken > 1 ? ' stablet' : '' : ' tomplass')}>
        {spill.øversteKort && <Kortvisning kort={spill.øversteKort} fireFarger={fire} />}
        {spill.likePåRad > 1 && <b>{spill.likePåRad} like</b>}</span>
        <span>Kast · {spill.antallIKastebunken}</span></div>
    </section>
    <EgetOmråde key={rom.steg} {...data} egen={egen} beskjed={beskjed} />
  </main>;
}
