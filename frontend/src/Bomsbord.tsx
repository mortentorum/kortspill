import { useState } from 'react';
import { Ikon, MotspillersTur, Panel } from './Felles';
import { brukKortkontroll, Drakort, Håndkort } from './Kortkontroll';
import { Kortvisning, tegn, type Kort } from './Kortvisning';
import { kanBytte, kløverTre, muligeUtspill, pålagteKort, styrke, type Boms, type Bomsplass, type Rolle, type Verdi } from './boms';
import type { Bomsrom, Id, Send } from './rom';
import presidentmerke from './rollemerker/troner/president.svg';
import visepresidentmerke from './rollemerker/troner/visepresident.svg';
import visebomsmerke from './rollemerker/troner/viseboms.svg';
import bomsmerke from './rollemerker/troner/boms.svg';
import './boms.css';

const titler = {
  PRESIDENT: { ikon: presidentmerke, navn: 'President' },
  VISEPRESIDENT: { ikon: visepresidentmerke, navn: 'Visepresident' },
  NØYTRAL: { ikon: null, navn: 'Nøytral' },
  VISEBOMS: { ikon: visebomsmerke, navn: 'Viseboms' },
  BOMS: { ikon: bomsmerke, navn: 'Boms' },
};

type Borddata = { rom: Bomsrom; spill: Boms; send: Send; låst: boolean; fire: boolean };

function deltaker(rom: Bomsrom, plass: Id) {
  return rom.deltakere.find(d => d.plass.id === plass.id)!;
}

function navn(rom: Bomsrom, plass: Id) {
  return plass.id === rom.minPlass.id ? 'Du' : deltaker(rom, plass).navn;
}

function utspillstekst(sist: NonNullable<Boms['sisteUtspill']>) {
  return sist.verdi ? sist.kort.length + ' × ' + tegn[sist.verdi] : 'kløver 3';
}

function Giver() {
  return <span className="giver" title="Giver" aria-label="Giver">G</span>;
}

function Rollemerke({ rolle, medTekst = false }: { rolle: Rolle | null; medTekst?: boolean }) {
  if (!rolle) return null;
  const { ikon, navn } = titler[rolle];
  if (!ikon) return navn;
  return <span className="rollemerke">
    <img src={ikon} alt={medTekst ? '' : navn} title={medTekst ? undefined : navn} />
    {medTekst && navn}
  </span>;
}

function Resultater({ rom, spill }: Pick<Borddata, 'rom' | 'spill'>) {
  const roller: Rolle[] = spill.plasser.length < 4 ? ['PRESIDENT', 'BOMS'] :
    ['PRESIDENT', 'VISEPRESIDENT', 'VISEBOMS', 'BOMS'];
  const plasser = [...spill.plasser].sort((a,b) => (a.plassering ?? 0) - (b.plassering ?? 0));
  return <div className="bomstall">
    <table aria-label="Roller i partiet">
      <thead><tr><th>Spiller</th>{roller.map(r => <th key={r} scope="col"><Rollemerke rolle={r} /></th>)}</tr></thead>
      <tbody>{plasser.map(p => <tr key={p.plassId.id}>
        <th scope="row">{p.plassering && spill.fase === 'RUNDE_FERDIG' && p.plassering + '. '}
          {navn(rom, p.plassId)}{p.rolle && <small>{titler[p.rolle].navn}</small>}</th>
        {roller.map(r => <td key={r}>{p.resultat[r] ?? 0}</td>)}
      </tr>)}</tbody>
    </table>
    <div className="tegnforklaring">{roller.map(r => <Rollemerke key={r} rolle={r} medTekst />)}</div>
  </div>;
}

export function Runderesultat({ rom, spill, send, låst }: Omit<Borddata, 'fire'>) {
  const vert = rom.minPlass.id === rom.vert.id;
  const boms = spill.plasser.find(p => p.rolle === 'BOMS')!;
  const president = spill.plasser.find(p => p.rolle === 'PRESIDENT')!;
  const venter = rom.deltakere.find(d => !d.maskin && !d.tilkoblet);
  return <main className="midt"><div className="papir bomsresultat">
    <span className="etikett">♣ Boms · Runde {spill.runde}</span>
    <h1>{navn(rom, president.plassId)} vant!</h1>
    <p>{navn(rom, boms.plassId)} {spill.automatiskBoms ? 'ble boms med kløver 3 og ' : ''}deler ut og begynner neste runde.</p>
    {spill.sisteUtspill && <small>Siste utspill · {navn(rom, spill.sisteUtspill.plass)} la {utspillstekst(spill.sisteUtspill)}</small>}
    <Resultater rom={rom} spill={spill} />
    {venter && <p>Venter på {venter.navn} …</p>}
    {vert ? <>
      <button className="primær" disabled={låst || !!venter} onClick={() => send({ type: 'NESTE_RUNDE' })}>
        Neste runde <Ikon navn="pil" /></button>
      <button className="lenke" disabled={låst} onClick={() => send({ type: 'AVSLUTT' })}>Avslutt partiet</button>
    </> : <p>Venter på verten …</p>}
  </div></main>;
}

function Motspiller({ rom, spill, plass }: Pick<Borddata, 'rom' | 'spill'> & { plass: Bomsplass }) {
  const d = deltaker(rom, plass.plassId);
  const tur = !rom.pause && spill.påTur?.id === plass.plassId.id;
  const rolle = plass.plassering ? null : plass.rolle;
  const status = plass.plassering ? (spill.automatiskBoms?.id === plass.plassId.id ? 'Boms' : plass.plassering + '. plass') :
    !d.maskin && !d.tilkoblet ? 'Frakoblet' : spill.fase === 'KORTBYTTE' ? plass.venterPåBytte ? 'Velger kort' : 'Klar' :
      plass.passet ? 'Pass' : '';
  return <div className={'bomsplass' + (tur ? ' aktiv' : '') + (plass.passet || plass.plassering ? ' ute' : '')}>
    <div className="liten-vifte" aria-label={plass.antallPåHånden + ' kort'}>
      {plass.antallPåHånden > 0 && <><Kortvisning /><Kortvisning /><Kortvisning /><b>{plass.antallPåHånden}</b></>}
    </div>
    <div className="bomsnavn">
      {spill.giver.id === plass.plassId.id && <Giver />}
      {d.maskin && <Ikon navn="maskin" />}
      <strong title={d.navn}>{d.navn}</strong>
    </div>
    <small><Rollemerke rolle={rolle} /> {rolle === 'NØYTRAL' && status && '· '}{status}</small>
  </div>;
}

function Bunke({ rom, spill, fire }: Pick<Borddata, 'rom' | 'spill' | 'fire'>) {
  const topp = spill.topp;
  const sist = spill.sisteUtspill;
  const bytte = spill.bytte;
  const velger = spill.plasser.filter(p => p.venterPåBytte);
  const pass = rom.sisteTrekk?.type === 'PASS' && navn(rom, rom.sisteTrekk.plass);
  const forklaring = !sist ? 'Første utspill er fritt' : pass ? pass + ' passet' :
    spill.automatiskBoms?.id === sist.plass.id ? navn(rom, sist.plass) + ' ble boms med kløver 3' :
    navn(rom, sist.plass) + ' slo ut bunken med ' + utspillstekst(sist);
  return <div className="bomsbunke kast">
    {spill.fase === 'KORTBYTTE' ? <>
      <Ikon navn="folk" />
      <h2>Kortbytte</h2>
      <p>{bytte ? 'Gi ' + bytte.antall + ' kort til ' + navn(rom, bytte.mottaker) :
        'Venter på ' + (velger.length === 1 ? navn(rom, velger[0].plassId) : velger.length + ' spillere')}</p>
    </> : topp ? <>
      <p>{navn(rom, topp.plass)} la {utspillstekst(topp)}</p>
      <div className="utlagte" key={topp.kort[0].id}>
        {topp.kort.map(k => <Kortvisning key={k.id} kort={k} fireFarger={fire} />)}
      </div>
      <small>{pass ? pass + ' passet' : topp.likePåRad + ' på rad'}</small>
    </> : <>
      <span className="tom-bunke" aria-hidden>♣</span>
      <h2>Tomt bord</h2>
      <p>{forklaring}</p>
    </>}
  </div>;
}

function Hånd({ rom, spill, send, låst, fire }: Borddata) {
  const [valgteId, settValgteId] = useState(() => pålagteKort(spill).map(k => k.id));
  const valgte = spill.hånd.filter(k => valgteId.includes(k.id));
  const settValgte = (kort: Kort[]) => settValgteId(kort.map(k => k.id));
  const [joker, settJoker] = useState<Verdi>('TO');
  const egen = spill.plasser.find(p => p.plassId.id === rom.minPlass.id)!;
  const tur = spill.påTur?.id === rom.minPlass.id;
  const bytte = spill.bytte;
  const hånd = [...spill.hånd].sort((a, b) => styrke(a) - styrke(b));
  const mulige = muligeUtspill(spill, valgte).filter(v => v.antall === valgte.length);
  const bareJokere = mulige.length > 0 && valgte.every(k => k.verdi === 'JOKER');
  const tap = tur && hånd.length === 1 && valgte.some(kløverTre);
  const klar = bytte ? valgte.length === bytte.antall : mulige.length > 0;
  const aktiv = spill.påTur && deltaker(rom, spill.påTur);
  const tittel = rom.pause ? 'Pause' : bytte ? 'Velg kort' : spill.fase === 'KORTBYTTE' ? 'Du er klar' :
    tur ? 'Din tur' : aktiv && <MotspillersTur spiller={aktiv} />;
  const hjelp = rom.pause ? 'Verten kan fortsette spillet.' :
    bytte ? bytte.pålagt.length ? 'Gi dine høyeste kort · ' + bytte.pålagt.map(v => tegn[v]).join(' + ') :
      bytte.antall === 1 ? 'Velg ett kort.' : 'Velg to kort.' :
    spill.fase === 'KORTBYTTE' ? 'Kortene byttes når alle er klare.' :
    egen.plassering ? 'Du er ferdig · ' + egen.plassering + '. plass' : egen.passet ? 'Du har passet denne bunken.' :
    !tur ? 'Vent på tur.' : hånd.length === 1 && kløverTre(hånd[0]) ?
      'Spiller du kløver 3 som siste kort, blir du boms.' :
    valgte.some(kløverTre) ? 'Du får spille ut på nytt.' :
    !spill.utspill.length ? 'Ingen kort passer. Velg pass.' : !spill.topp ? 'Velg ett kort eller flere like.' :
    valgte.length && !klar ? 'Velg ' + (spill.topp.kort.length - valgte.length) + ' kort til av samme verdi.' :
    spill.utspill.every(v => v.verdi === null) ? 'Spill kløver 3 eller pass.' :
    'Legg ' + utspillstekst(spill.topp) + ' eller høyere' + (hånd.some(kløverTre) ? ', eller spill kløver 3.' : '.');

  function kortEtterTrykk(k: Kort) {
    if (valgte.includes(k)) return valgte.filter(v => v !== k);
    const flere = [...valgte, k];
    if (bytte) {
      if (kanBytte(bytte, flere)) return flere;
      const byttUt = valgte.findIndex(v => kanBytte(bytte, [...valgte.filter(a => a !== v), k]));
      return byttUt < 0 ? [k] : valgte.map((v,i) => i === byttUt ? k : v);
    }
    if (valgte.length && muligeUtspill(spill, flere).length) return flere;
    // Velg like kort innenfor antallet på bordet. Jokere legges til av spilleren selv.
    if (kløverTre(k) || k.verdi === 'JOKER') return [k];
    const like = hånd.filter(v => v !== k && v.verdi === k.verdi && !kløverTre(v));
    return [k, ...like].slice(0, spill.topp?.kort.length ?? 4);
  }

  function utspill(kort: Kort[]) {
    const bareJokere = kort.every(k => k.verdi === 'JOKER');
    if (!muligeUtspill(spill, kort).some(v => v.antall === kort.length && (!bareJokere || joker === v.verdi))) return;
    return { type: 'SPILL' as const, kort: kort.map(k => k.id), jokerverdi: bareJokere ? joker : undefined };
  }

  const kontroll = brukKortkontroll({ låst, send, valgte, settValgte, kortEtterTrykk, utspill: tur ? utspill : undefined });

  function bekreft() {
    const trekk = bytte ? { type: 'BYTT' as const, kort: valgte.map(k => k.id) } : utspill(valgte);
    if (trekk) send(trekk);
  }

  return <section className="håndsone bomshånd" {...kontroll.hendelser}>
    {kontroll.visning && <Drakort visning={kontroll.visning} bytte={false} fire={fire} />}
    <div className="bomstur" role="status">
      <h2>{tittel}</h2>
      <span>
        {spill.giver.id === rom.minPlass.id && <Giver />} {egen.rolle && <><Rollemerke rolle={egen.rolle} medTekst /> · </>}
        {hånd.length} kort
      </span>
      <p className={tap ? 'fare' : ''}>{hjelp}</p>
    </div>
    <Håndkort kort={hånd} kontroll={kontroll} aktiv={tur && !rom.pause} fire={fire}
      kanVelges={k => !låst && (bytte ? kanBytte(bytte, [k]) : muligeUtspill(spill, [k]).length > 0)} />
    {(tur || bytte) && <div className="handlinger">
      {bytte ? <button onClick={() => settValgte([])} disabled={!valgte.length || låst}>Fjern valg</button> :
        <button disabled={låst || !spill.topp} onClick={() => send({ type: 'PASS' })}>Pass</button>}
      {bareJokere && <label>Joker
        <select aria-label="Jokerverdi" value={joker} onChange={e => settJoker(e.target.value as Verdi)}>
          {mulige.map(v => <option key={v.verdi} value={v.verdi!}>{tegn[v.verdi!]}</option>)}
        </select>
      </label>}
      <button className="gull" disabled={låst || !klar} onClick={bekreft}>
        {bytte ? 'Gi ' + bytte.antall + ' kort' : tap ? 'Bli boms' : klar ? 'Spill ' + valgte.length + ' kort' : 'Spill kort'}
      </button>
    </div>}
  </section>;
}

export function Bomsbord(data: Borddata) {
  const { rom, spill } = data;
  const [resultat, visResultat] = useState(false);
  const egen = spill.plasser.findIndex(p => p.plassId.id === rom.minPlass.id);
  const andre = [...spill.plasser.slice(egen + 1), ...spill.plasser.slice(0, egen)];
  return <main className="spillebord bomsbord">
    <div className="bomsfilt">
      <header><span>♣ Boms · Runde {spill.runde}</span>
        <button className="lenke" onClick={() => visResultat(true)}>Resultater <Ikon navn="ned" /></button>
      </header>
      <div className="bomsplasser">
        {andre.map(p => <Motspiller key={p.plassId.id} rom={rom} spill={spill} plass={p} />)}
      </div>
      <Bunke rom={rom} spill={spill} fire={data.fire} />
    </div>
    <Hånd key={rom.steg} {...data} />
    {resultat && <Panel tittel="Resultater" lukk={() => visResultat(false)}><Resultater rom={rom} spill={spill} /></Panel>}
  </main>;
}
