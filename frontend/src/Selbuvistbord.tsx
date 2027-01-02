import { useState } from 'react';
import { Giver, Ikon, MotspillersTur, Panel } from './Felles';
import { brukKortkontroll, Drakort, Håndkort } from './Kortkontroll';
import { Kortvisning, type Kort } from './Kortvisning';
import type { Id, Selbuvistrom, Send } from './rom';
import type { Selbuvist, Selbuplass } from './selbuvist';
import './selbuvist.css';

type Borddata = { rom: Selbuvistrom; spill: Selbuvist; send: Send; låst: boolean; fire: boolean };
type Runde = Pick<Borddata, 'rom' | 'spill'>;

function deltaker(rom: Selbuvistrom, plass: Id) {
  return rom.deltakere.find(d => d.plass.id === plass.id)!;
}

function navn(rom: Selbuvistrom, plass: Id) {
  return plass.id === rom.minPlass.id ? 'Du' : deltaker(rom, plass).navn;
}

function Stikkort({ rom, kort, fire }: { rom: Selbuvistrom; kort: Selbuvist['stikk']; fire: boolean }) {
  return <div className="selbukort">{kort.map((u, i) => <div key={u.kort.id}>
    {i === 0 && <span className="utspillsmerke">Utspill</span>}
    <Kortvisning kort={u.kort} fireFarger={fire} skala={0.7} />
    <span title={navn(rom, u.plass)}>{navn(rom, u.plass)}</span>
  </div>)}</div>;
}

function Poeng({ rom, spill, runde }: Runde & { runde: number }) {
  const rekkefølge = spill.plasser.map(p => ({
    ...p, sum: p.resultater.slice(0, runde).reduce((s, r) => s + r.poeng, 0),
  })).sort((a,b) => b.sum - a.sum);
  return <table className="selbupoeng" aria-label={'Poeng i runde ' + runde}>
    <thead><tr><th>Spiller</th><th>Meldt</th><th>Tatt</th><th>Poeng</th><th>Sum</th></tr></thead>
    <tbody>{rekkefølge.map(p => {
      const resultat = p.resultater[runde - 1];
      return <tr key={p.plassId.id}>
        <th scope="row">{navn(rom, p.plassId)}</th>
        <td>{resultat?.meldt ?? p.meldt ?? '–'}</td><td>{resultat?.tatt ?? p.tatt}</td>
        <td>{resultat?.poeng ?? '–'}</td><td>{p.sum}</td>
      </tr>;
    })}</tbody>
  </table>;
}

function Poengark({ rom, spill }: Runde) {
  return <div className="selbuark">{Array.from({ length: spill.runde }, (_, i) => {
    const runde = spill.runde - i;
    return <section key={runde}>
      <h3>Runde {runde}</h3>
      <Poeng rom={rom} spill={spill} runde={runde} />
    </section>;
  })}</div>;
}

export function Selburesultat({ rom, spill, fire }: Runde & { fire: boolean }) {
  const [åpent, vis] = useState(false);
  const vinnere = spill.vinnere.map(id => navn(rom, id));
  return <div className="selburesultat">
    {vinnere.length > 0 && <h2>{vinnere.length === 1 ? vinnere[0] + ' vant!' :
      'Uavgjort · ' + vinnere.join(', ')}</h2>}
    {spill.sisteVinner && <p>{navn(rom, spill.sisteVinner)} tok siste stikk.</p>}
    <Stikkort rom={rom} kort={spill.sisteStikk} fire={fire} />
    <Poeng rom={rom} spill={spill} runde={spill.runde} />
    {spill.runde > 1 && <button className="lenke" onClick={() => vis(true)}>Alle runder <Ikon navn="ned" /></button>}
    {åpent && <Panel tittel="Poengoversikt" lukk={() => vis(false)}><Poengark rom={rom} spill={spill} /></Panel>}
  </div>;
}

function Rundeslutt({ rom, spill, låst, send, fire }: Borddata) {
  const venter = rom.deltakere.find(d => !d.maskin && !d.tilkoblet);
  return <main className="midt"><div className="papir selbuslutt">
    <span className="etikett">Selbuvist · {spill.runde} av {spill.regler.runder}</span>
    <h1>Runden er over</h1>
    <Selburesultat rom={rom} spill={spill} fire={fire} />
    {venter && <p>Venter på {venter.navn} …</p>}
    {rom.minPlass.id === rom.vert.id ? <>
      <button className="primær" disabled={låst || !!venter} onClick={() => send({ type: 'NESTE_RUNDE' })}>
        Neste runde <Ikon navn="pil" /></button>
      <button className="lenke" disabled={låst} onClick={() => send({ type: 'AVSLUTT' })}>Avslutt partiet</button>
    </> : <p>Venter på verten …</p>}
  </div></main>;
}

function Motspiller({ rom, spill, plass, fire }: Runde & { plass: Selbuplass; fire: boolean }) {
  const d = deltaker(rom, plass.plassId);
  const tur = !rom.pause && spill.påTur?.id === plass.plassId.id;
  return <div className={'selbuplass' + (tur ? ' aktiv' : '')}>
    {spill.fase === 'MELDING' && <Kortvisning kort={plass.pannekort ?? undefined} fireFarger={fire} skala={0.7} />}
    <div>
      {spill.giver.id === plass.plassId.id && <Giver />}
      {d.maskin && <Ikon navn="maskin" />}
      <strong title={d.navn}>{d.navn}</strong>
    </div>
    {plass.meldt !== null && <small>Meldt {plass.meldt}<span className="skille"> · </span><span>Tatt {plass.tatt}</span></small>}
    {!d.maskin && !d.tilkoblet && <small>Frakoblet</small>}
  </div>;
}

function Stikk({ rom, spill, fire }: Runde & { fire: boolean }) {
  const melding = spill.fase === 'MELDING';
  const sist = !spill.stikk.length && spill.sisteVinner;
  const kort = sist ? spill.sisteStikk : spill.stikk;
  return <div className="selbumidt">
    <div className="selbutrumf">
      <small>Trumf</small>
      <Kortvisning kort={spill.trumfkort} fireFarger={fire} skala={0.7} />
      <strong>{spill.trumfkort.sort?.toLocaleLowerCase('nb')}</strong>
    </div>
    <div className="selbustikk kast">
      {melding ? <>
        <h2>{spill.påPanna ? 'Kortet på panna' : spill.kortPerSpiller + ' stikk'}</h2>
        <p>{spill.påPanna ? 'Du ser bare de andres kort.' : 'Budene vises når alle har meldt.'}</p>
      </> : kort.length ? <>
        <small>{sist ? navn(rom, sist) + ' tok stikket' : 'Stikk ' + (spill.plasser.reduce((s,p) => s + p.tatt, 0) + 1)
          + ' av ' + spill.kortPerSpiller}</small>
        <Stikkort rom={rom} kort={kort} fire={fire} />
      </> : <><h2>Første stikk</h2><p>{spill.påTur && navn(rom, spill.påTur)} spiller ut</p></>}
    </div>
  </div>;
}

function Hånd({ rom, spill, send, låst, fire }: Borddata) {
  const [bud, velgBud] = useState<number>();
  const [valgte, settValgte] = useState<Kort[]>([]);
  const egen = spill.plasser.find(p => p.plassId.id === rom.minPlass.id)!;
  const tur = spill.påTur?.id === rom.minPlass.id;
  const melder = spill.fase === 'MELDING';
  const kanMelde = melder && egen.meldt === null;
  const aktiv = spill.påTur && deltaker(rom, spill.påTur);
  function utspill(kort: Kort[]) {
    if (kort.length === 1 && spill.spillbareKort.includes(kort[0].id)) {
      return { type: 'SPILL' as const, kort: [kort[0].id] };
    }
  }
  const kontroll = brukKortkontroll({ låst, send, valgte, settValgte, utspill: tur ? utspill : undefined,
    kortEtterTrykk: k => valgte[0]?.id === k.id ? [] : [k] });
  const sort = spill.stikk[0]?.kort.sort;
  const sortnavn = sort?.toLocaleLowerCase('nb');
  const hjelp = rom.pause ? 'Verten kan fortsette spillet.' : kanMelde ? 'Hvor mange stikk tar du?' :
    melder ? 'Venter på de andre …' : !tur ? 'Vent på tur.' :
    !sort ? 'Spill hvilket kort du vil.' : spill.hånd.some(k => k.sort === sort) ? 'Følg ' + sortnavn + '.' :
    'Du har ingen ' + sortnavn + '. Spill hvilket kort du vil.';
  return <section className="håndsone selbuhånd" {...kontroll.hendelser}>
    {kontroll.visning && <Drakort visning={kontroll.visning} bytte={false} fire={fire} />}
    <div className="turtekst" role="status">
      <h2>{rom.pause ? 'Pause' : kanMelde ? 'Meld stikk' : melder ? 'Du har meldt ' + egen.meldt + ' stikk' :
        tur ? 'Din tur' : aktiv && <MotspillersTur spiller={aktiv} />}</h2>
      <div>{spill.giver.id === rom.minPlass.id && <Giver />} {!melder && <>Meldt {egen.meldt} · Tatt {egen.tatt}</>}</div>
      <span>{hjelp}</span>
    </div>
    {spill.påPanna ? <div className="pannekort"><Kortvisning /></div> :
      <Håndkort kort={spill.hånd} kontroll={kontroll} aktiv={tur && !rom.pause} fire={fire}
        kanVelges={k => !låst && spill.spillbareKort.includes(k.id)} />}
    {kanMelde && <>
      <div className="budvalg" role="group" aria-label="Antall stikk">
        {Array.from({ length: spill.kortPerSpiller + 1 }, (_, i) =>
          <button key={i} aria-pressed={bud === i} disabled={låst} onClick={() => velgBud(i)}>{i}</button>)}
      </div>
      <div className="handlinger">
        <button className="gull" disabled={låst || bud === undefined}
          onClick={() => bud !== undefined && send({ type: 'MELD', bud })}>
          {bud === undefined ? 'Bekreft bud' : 'Meld ' + bud + ' stikk'}
        </button>
      </div>
    </>}
    {tur && <div className="handlinger">
      <button className="gull" disabled={låst || !valgte.length} onClick={() => {
        const trekk = utspill(valgte);
        if (trekk) send(trekk);
      }}>Spill kort</button>
    </div>}
  </section>;
}

export function Selbuvistbord(data: Borddata) {
  const { rom, spill, fire } = data;
  const [panel, vis] = useState<'stikk' | 'poeng'>();
  if (spill.fase === 'RUNDE_FERDIG') return <Rundeslutt {...data} />;
  const egen = spill.plasser.findIndex(p => p.plassId.id === rom.minPlass.id);
  const andre = [...spill.plasser.slice(egen + 1), ...spill.plasser.slice(0, egen)];
  return <main className="spillebord selbubord">
    <div className={'selbufilt antall-' + andre.length}>
      <header><span>Selbuvist · {spill.runde} av {spill.regler.runder}</span>
        <button className="lenke" disabled={!spill.sisteVinner} onClick={() => vis('stikk')}>
          Siste stikk <Ikon navn="ned" />
        </button>
        <button className="lenke" onClick={() => vis('poeng')}>Poeng <Ikon navn="ned" /></button>
      </header>
      <div className="selbuplasser">
        {andre.map(p => <Motspiller key={p.plassId.id} rom={rom} spill={spill} plass={p} fire={fire} />)}
      </div>
      <Stikk rom={rom} spill={spill} fire={fire} />
    </div>
    <Hånd key={rom.steg} {...data} />
    {panel === 'stikk' && spill.sisteVinner && <Panel tittel="Siste stikk" lukk={() => vis(undefined)}>
      <div className="sistestikk">
        <Stikkort rom={rom} kort={spill.sisteStikk} fire={fire} />
        <strong>{navn(rom, spill.sisteVinner)} tok stikket.</strong>
      </div>
    </Panel>}
    {panel === 'poeng' && <Panel tittel="Poengoversikt" lukk={() => vis(undefined)}><Poengark rom={rom} spill={spill} /></Panel>}
  </main>;
}
