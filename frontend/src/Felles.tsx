import { useEffect, useRef, type ReactNode } from 'react';
import { marked } from 'marked';
import tekst from '../../docs/spilleregler/idiot.md?raw';
import boms from '../../docs/spilleregler/boms.md?raw';
import { standardBoms } from './boms';
import { standard, type Deltaker, type Rom, type SpillId } from './rom';
import selbuvist from '../../docs/spilleregler/selbuvist.md?raw';
import { lengder, standardSelbuvist } from './selbuvist';

const regeltekst = {
  selbuvist: marked.parse(selbuvist, { async: false }),
  idiot: marked.parse(tekst, { async: false }),
  boms: marked.parse(boms, { async: false }),
};
const stier = {
  chat: 'M5 4h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2h-9l-6 4v-4a2 2 0 0 1-1-2V6a2 2 0 0 1 2-2ZM8 9h8m-8 4h5',
  qr: 'M3 3h6v6H3zM15 3h6v6h-6zM3 15h6v6H3zM15 15h2v2h4v4h-2m-4 0h.1m6-8h.1',
  bok: 'M12 6c-3-2-6-2-10-1v14c4-1 7-1 10 1 3-2 6-2 10-1V5c-4-1-7-1-10 1v14',
  bue: 'M4 21Q6 8 20 4M12 2l8 2-2 8',
  pil: 'M4 12h16m-6-6 6 6-6 6',
  øye: 'M2 12Q12-3 22 12 12 27 2 12ZM15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z',
  lås: 'M5 10h14v11H5zM8 10V7a4 4 0 0 1 8 0v3M12 14v3',
  maskin: 'M12 3v4M6 7h12a3 3 0 0 1 3 3v7a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3v-7a3 3 0 0 1 3-3ZM8 12v2m8-2v2m-6 3h4',
  pluss: 'M5 12h14M12 5v14',
  kryss: 'm6 6 12 12M18 6 6 18',
  kopier: 'M9 9h12v12H9zM15 6V3H3v12h3',
  valgt: 'm4 12 5 5L20 6',
  regler: 'M3 7h4m4 0h10M3 17h10m4 0h4M9 4v6m6 4v6',
  ned: 'm6 9 6 6 6-6',
  folk: 'M14 20v-2a5 5 0 0 0-5-5H7a5 5 0 0 0-5 5v2M8 3a3.5 3.5 0 1 0 0 7 3.5 3.5 0 1 0 0-7M15 3a3.5 3.5 0 0 1 0 7m2 3q5 1 5 7',
  farge: 'M12 2a10 10 0 0 0 0 20c4 0-1-6 4-6h2c6 0 5-14-6-14ZM7 10v.8m4-4v.8m5 .2v.8',
  del: 'M12 15V2m-5 5 5-5 5 5M6 10H3v11h18V10h-3',
};
export function Ikon({ navn }: { navn: keyof typeof stier }) {
  return <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden><path d={stier[navn]} /></svg>;
}

export function Giver() {
  return <span className="giver" title="Giver" aria-label="Giver">G</span>;
}

export function MotspillersTur({ spiller }: { spiller: Deltaker }) {
  const { navn, maskin, tilkoblet } = spiller;
  if (!maskin && !tilkoblet) return <>Venter på <strong title={navn}>{navn}</strong></>;
  return <><strong title={navn}>{navn}{/[sxz]$/i.test(navn) ? '’' : 's'}</strong> tur</>;
}

export function Topp({ barn, visRegler }: { barn?: ReactNode; visRegler?: () => void }) {
  return <header className="topp">
    <a className="merke" href="/"><span aria-hidden>♠</span>Kortspill</a>
    <div className="verktøy">{barn}
      {visRegler ? <button className="lenke" aria-label="Regler" onClick={visRegler}><Ikon navn="bok" /><span>Regler</span></button> :
        <a className="lenke" href="/spilleregler"><Ikon navn="bok" /> Spilleregler</a>}
    </div>
  </header>;
}

const husregler = [
  ['kortbytte', 'Kortbytte før start', 'Bytt håndkort mot egne åpne bordkort.'],
  ['sjanse', 'Sjanse', 'Prøv kortet øverst i trekkbunken.'],
  ['frivilligOpptak', 'Frivillig opptak', 'Ta inn bunken selv om du kan spille.'],
  ['fireLike', 'Fire like', 'Fire like på rad fjerner bunken.'],
  ['spillViderePåToer', 'Spill videre på toer', 'Har du håndkort igjen, må du legge på toeren før du trekker.'],
] as const;

type Regeldata = { regler: Rom['regler']; endre?: (r: Rom['regler']) => void };

function Husregler({ regler, endre }: Regeldata) {
  function bryter(tittel: string, hjelp: string, på: boolean, velg: (på: boolean) => void) {
    return <label key={tittel}><span><strong>{tittel}</strong>{endre && <small>{hjelp}</small>}</span>
      {endre ? <input type="checkbox" role="switch" checked={på}
        onChange={e => velg(e.target.checked)} /> : <b>{på ? 'På' : 'Av'}</b>}
    </label>;
  }
  if ('runder' in regler) return <div className="husregler">
    <label><span><strong>Lengde</strong><small>{regler.runder} runder</small></span>
      {endre ? <select aria-label="Lengde" value={regler.runder}
        onChange={e => endre({ ...regler, runder: Number(e.target.value) as keyof typeof lengder })}>
        {Object.entries(lengder).map(([n, tekst]) => <option key={n} value={n}>{tekst}</option>)}
      </select> : <b>{lengder[regler.runder]}</b>}
    </label>
    {regler.runder !== 10 && bryter('Kortet på panna', 'Se bare de andres kort når du melder i siste runde.',
      regler.kortPåPanna, kortPåPanna => endre?.({ ...regler, kortPåPanna }))}
    {bryter('Høyeste bud starter', 'Slå av for å la spilleren til venstre for giveren begynne.',
      regler.høyesteBudStarter, høyesteBudStarter => endre?.({ ...regler, høyesteBudStarter }))}
  </div>;
  if ('jokere' in regler) return <div className="husregler">
    <label><span><strong>Antall jokere</strong>{endre && <small>Kan erstatte alle kort unntatt kløver 3.</small>}</span>
      {endre ? <select aria-label="Antall jokere" value={regler.jokere}
        onChange={e => endre({ ...regler, jokere: Number(e.target.value) })}>
        {[0,1,2,3].map(n => <option key={n}>{n}</option>)}</select> : <b>{regler.jokere}</b>}
    </label>
    {bryter('13 kort hver ved to eller tre spillere', 'Slå av for å dele ut hele stokken.', regler.trettenKort,
      trettenKort => endre?.({ ...regler, trettenKort }))}
    {bryter('Tre treere gir utslag', 'Tre treere på rad fjerner bunken.', regler.treTreere,
      treTreere => endre?.({ ...regler, treTreere }))}
  </div>;
  return <div className="husregler">{husregler.map(([navn, tittel, hjelp]) =>
    bryter(tittel, hjelp, regler[navn], på => endre?.({ ...regler, [navn]: på })))}</div>;
}

export function Regelvalg({ regler, endre }: Regeldata) {
  const tilpasset = 'runder' in regler ?
    regler.runder !== standardSelbuvist.runder || regler.kortPåPanna !== standardSelbuvist.kortPåPanna ||
      regler.høyesteBudStarter !== standardSelbuvist.høyesteBudStarter :
    'jokere' in regler ?
    regler.jokere !== standardBoms.jokere || regler.trettenKort !== standardBoms.trettenKort ||
      regler.treTreere !== standardBoms.treTreere :
    husregler.some(([navn]) => regler[navn] !== standard[navn]);
  return <details className="regelvalg"><summary><Ikon navn="regler" />Husregler
    <small>{tilpasset ? 'Tilpasset' : 'Standard'}</small><Ikon navn="ned" /></summary>
    <Husregler regler={regler} endre={endre} /></details>;
}

export function Regelside({ spillId, regler }: { spillId: SpillId; regler?: Rom['regler'] }) {
  return <article className="regeltekst">
    {regler && <details open><summary>Husregler ved dette bordet</summary><Husregler regler={regler} /></details>}
    <div dangerouslySetInnerHTML={{ __html: regeltekst[spillId] }} />
  </article>;
}

export function Panel({ tittel, children, lukk }: { tittel: string; children: ReactNode; lukk?: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const element = dialog.current!;
    element.showModal();
    return () => element.close();
  }, []);
  return <dialog ref={dialog} aria-label={tittel} onCancel={e => { if (lukk) lukk(); else e.preventDefault(); }}
    onClick={e => { if (e.target === dialog.current) lukk?.(); }}>
    <div><header><strong>{tittel}</strong>{lukk && <button className="lenke" aria-label="Lukk" onClick={lukk}>
      <Ikon navn="kryss" /></button>}</header>{children}</div>
  </dialog>;
}
