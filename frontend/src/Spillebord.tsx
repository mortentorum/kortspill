import { useRef, useState, type MouseEvent, type ReactNode } from 'react';
import { brukKortdrag, Drakort } from './Kortdrag';
import { Ikon } from './Felles';
import { Kortvisning, type Kort } from './Kortvisning';
import type { Deltaker, Handling, Plass, Idiotrom as Rom, Send, Spill } from './rom';
import './bord.css';

type Borddata = { rom: Rom; spill: Spill; send: Send; låst: boolean; fire: boolean };
type Korttrykk = MouseEvent<HTMLButtonElement>;

function kanVelges(valg: Spill['valg'], kort: Kort) {
  return valg.kanBytte || valg.spillbareKort.includes(kort.id) || valg.bordkortTilOpptak.includes(kort.id);
}

function Bordkort({ plass, fire, valgt = [], posisjon, valg, velg, dra, mål }: {
  plass: Plass; fire: boolean; valgt?: string[]; posisjon?: number;
  dra?: (e: React.PointerEvent<HTMLButtonElement>, kort?: Kort, nr?: number) => void; mål?: string;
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
      <Kortvisning kort={kort} fireFarger={fire} skala={0.65} />
    </>;
    return valg ? <button key={nr} className="kortvalg" data-plass={nr} data-mål={mål === String(nr)}
      onPointerDown={e => dra?.(e, kort, nr)} aria-pressed={merket}
      aria-label={kort ? undefined : 'Skjult kort ' + nr} disabled={!lovlig}
      onClick={e => velg?.(e, nr, kort)}>{innhold}</button> :
      <span className="kortplass" key={nr}>{innhold}</span>;
  })}</div>;
}

function Giver() {
  return <span className="giver" title="Giver" aria-label="Giver">G</span>;
}

function Navn({ deltaker, plass, spill }: { deltaker: Deltaker; plass: Plass; spill: Spill }) {
  const ferdig = spill.plasseringer.findIndex(p => p.id === plass.plassId.id);
  return <div className="spillernavn">
    {plass.plassId.id === spill.giver.id && <Giver />}
    {deltaker.maskin && <span className="maskin" role="img" aria-label="Maskinspiller" title="Maskinspiller"><Ikon navn="maskin" /></span>}
    <strong title={deltaker.navn}>{deltaker.navn}</strong>
    {!deltaker.maskin && !deltaker.tilkoblet ? <small>Frakoblet</small> : ferdig >= 0 ? <small>{ferdig+1}. plass</small> :
      spill.fase === 'KORTBYTTE' && plass.klar ? <small aria-label="Klar">✓<span> Klar</span></small> :
        <span className="håndtall" aria-label={plass.antallPåHånden + ' kort på hånden'}>
          <svg viewBox="0 0 24 20" aria-hidden>
            {[-25, 0, 25].map(vinkel => <rect key={vinkel} x="6.5" y="1" width="11" height="16" rx="2"
              transform={`rotate(${vinkel} 12 20)`} />)}
          </svg>{plass.antallPåHånden}
        </span>}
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

function EgetOmråde({ rom, spill, send, fire, låst, egen, beskjed, neste }: Borddata & {
  egen: Plass; beskjed: ReactNode; neste?: string;
}) {
  const [valgt, settValgt] = useState<Kort[]>([]);
  const [posisjon, settPosisjon] = useState<number>();
  const forrigeTrykk = useRef<{ knapp: HTMLButtonElement; tid: number; trekk: Handling } | null>(null);
  const { valg } = spill;
  const plassering = spill.plasseringer.findIndex(p => p.id === egen.plassId.id);
  const minTur = !rom.pause && spill.påTur?.id === egen.plassId.id;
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
    const fraHånden = (k: Kort) => hånd.some(h => h.id === k.id);
    const påHånden = fraHånden(kort);
    if (markert.includes(kort.id)) {
      return valgt.filter(k => k.id !== kort.id && (!påHånden || fraHånden(k)));
    }
    if (bytte) return [kort];
    if (valgt[0]?.verdi === kort.verdi) {
      if (påHånden || !hånd.length) return [...valgt, kort];
      return [...hånd, ...valgt.filter(k => !fraHånden(k)), kort];
    }
    return [...hånd, ...Object.values(egen.åpne)].filter((k): k is Kort => k?.verdi === kort.verdi && kanVelges(valg, k));
  }
  const drag = brukKortdrag(låst, bytte, send, () => { forrigeTrykk.current = null; });
  function dra(e: React.PointerEvent<HTMLButtonElement>, kort?: Kort, nr?: number) {
    const kortvalg = !kort ? [] : bytte ? [kort] : markert.includes(kort.id) ? valgt : kortEtterTrykk(kort);
    drag.begynn(e, kortvalg, nr);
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
      'Velg to kort eller dra dem for å bytte';
  return <section className="eget" aria-label="Dine kort" {...drag.hendelser}>
    {drag.visning && <Drakort visning={drag.visning} bytte={bytte} fire={fire} />}
    <div className={'egenplass' + (minTur && !hånd.length ? ' aktiv' : '')} inert={rom.pause}>
      <div className="korttittel">
        {egen.plassId.id === spill.giver.id && <Giver />}
        {Object.keys(egen.åpne).length > 0 && <Ikon navn="øye" />}Dine bordkort
        {plassering >= 0 && <small>{plassering + 1}. plass</small>}
      </div>
      <Bordkort plass={egen} fire={fire} valgt={markert} posisjon={posisjon} valg={valg} velg={velgBord}
        dra={dra} mål={drag.visning?.mål} />
    </div>
    <div className="håndsone">
      <div className="turtekst" aria-live="polite">
        {rom.pause ? <><h2>Pause</h2><span>{rom.vert.id === rom.minPlass.id
          ? 'Fortsett fra «Rom og spillere»' : 'Venter på at verten fortsetter'}</span></> : <>
          <h2>{bytte ? egen.klar ? 'Du er klar' : 'Bytt kort' : beskjed}</h2>
          {neste && <div className="neste" title={'Neste i spillerekkefølgen er ' + neste}>
            <Ikon navn="pil" />Deretter <strong>{neste}</strong>
          </div>}
          <span>{bytte ? hjelp : sisteTrekk(rom) || 'Velg, dobbelttrykk eller dra til kastebunken.'}</span>
        </>}
      </div>
      {hånd.length > 0 && <>
        <div className="korttittel"><Ikon navn="lås" />Din hånd · {hånd.length}</div>
        <div className={'hånd' + (hånd.length <= 3 ? ' vifte' : '') + (minTur ? ' aktiv' : '')} aria-label="Din hånd" ref={drag.hånd}>
          {hånd.map(kort => <button className="kortvalg" key={kort.id} data-kort={kort.id}
            data-mål={drag.visning?.mål === kort.id} onPointerDown={e => dra(e, kort)}
            disabled={rom.pause || (!valg.kanBytte && !valg.spillbareKort.includes(kort.id))}
            aria-pressed={markert.includes(kort.id)} onClick={e => velg(e, kort)}>
            <Kortvisning kort={kort} fireFarger={fire} />
          </button>)}
        </div>
      </>}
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
    </div>
  </section>;
}

// Rekkefølgen rundt bordet er fast, også når et utspill gir ekstratur.
function nesteISirkelen(rom: Rom, spill: Spill) {
  const aktive = rom.deltakere.filter(d => !spill.plasseringer.some(p => p.id === d.plass.id));
  const indeks = aktive.findIndex(d => d.plass.id === spill.påTur?.id);
  if (indeks < 0) return;
  const neste = aktive[(indeks + 1) % aktive.length];
  return neste.plass.id === rom.minPlass.id ? 'du' : neste.navn;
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
  const navn = <strong title={tur?.navn}>{tur?.navn}</strong>;
  const beskjed = spill.fase === 'KORTBYTTE' ?
    'Venter på ' + (venter.length === 1 ? venter[0].navn : venter.length + ' spillere') :
    !tur?.maskin && !tur?.tilkoblet ? <>Venter på {navn}</> : !minTur && tur ?
      <><strong title={tur.navn}>{tur.navn}{/[sxz]$/i.test(tur.navn) ? '’' : 's'}</strong> tur</> :
    valg.kanSnu.length ? 'Velg et skjult kort' : valg.måSpilleVidere ? 'Legg ut igjen' :
    !valg.spillbareKort.length ? valg.kanSjanse ? 'Ta inn eller ta sjansen' : 'Ta inn bunken' : 'Din tur';
  return <main className="spillebord">
    <section className={'motspillere antall-' + andre.length} aria-label="Motspillere med klokken">
      {andre.length >= 3 && <>
        <span className="bue venstre" aria-hidden><Ikon navn="bue" /><Ikon navn="bue" /></span>
        <span className="bue høyre" aria-hidden><Ikon navn="bue" /><Ikon navn="bue" /></span>
      </>}
      {andre.length % 2 === 0 && <span className="retning" aria-hidden><Ikon navn="pil" /></span>}
      {andre.map(p => <div key={p.plassId.id} className={'motspiller' + (!rom.pause && tur?.plass.id === p.plassId.id ? ' aktiv' : '')}>
        <Navn deltaker={rom.deltakere.find(d => d.plass.id === p.plassId.id)!} plass={p} spill={spill} />
        <Bordkort plass={p} fire={fire} />
      </div>)}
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
    </section>
    <EgetOmråde key={rom.steg} {...data} egen={egen} beskjed={beskjed} neste={nesteISirkelen(rom, spill)} />
  </main>;
}
