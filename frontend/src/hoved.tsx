import { useEffect, useState } from 'react';
import { Invitasjon, Rompanel, Venteliste, visNavn } from './Rompanel';
import { createRoot } from 'react-dom/client';
import '@fontsource-variable/dm-sans';
import '@fontsource-variable/fraunces';
import { Ikon, Panel, Regelside, Regelvalg, Topp } from './Felles';
import { Romchat } from './Romchat';
import { Kortvifte, Selburose } from './Kortvifte';
import { sisteTrekk, Spillebord } from './Spillebord';
import { Bomsbord, Runderesultat } from './Bomsbord';
import { standardBoms } from './boms';
import { adgang, type SpillId, brukRom, standard, type Rom, type Send } from './rom';
import { Selbuvistbord, Selburesultat } from './Selbuvistbord';
import { standardSelbuvist } from './selbuvist';
import './stil.css';

const spillinfo = {
  idiot: { navn: 'Idiot', merke: '♠', standard, motiv: 'spar',
    beskrivelse: 'Bli kvitt kortene dine før vennene dine. Den siste som sitter igjen, blir idiot.' },
  boms: { navn: 'Boms', merke: '♣', standard: standardBoms, motiv: 'krone',
    beskrivelse: 'Bli president og få de beste kortene i neste runde. Pass deg for kløver 3!' },
  selbuvist: { navn: 'Selbuvist', merke: <svg width="1em" height="1em" viewBox="-56 -56 112 112" fill="currentColor" aria-hidden><Selburose /></svg>,
    standard: standardSelbuvist, motiv: 'selburose',
    beskrivelse: 'Meld hvor mange stikk du vil ta. Bare den som treffer nøyaktig, får poeng.' },
} as const satisfies { [S in SpillId]: {
  navn: string; merke: React.ReactNode; standard: Extract<Rom, { spillId: S }>['regler']; motiv: string; beskrivelse: string;
} };
const spillvalg = Object.keys(spillinfo) as SpillId[];

function Spillvalg() {
  const [spill, settSpill] = useState<{ spillId: SpillId; navn: string; minst: number; maks: number }[]>([]);
  const [feil, settFeil] = useState(false);
  const [kode, settKode] = useState('');
  useEffect(() => {
    fetch('/api/spill').then(svar => {
      if (!svar.ok) throw new Error();
      return svar.json();
    }).then(settSpill).catch(() => settFeil(true));
  }, []);
  return <><Topp /><main className="spillvalg">
    <h1>Velg spill</h1>
    {feil && <p role="alert">Kunne ikke hente spillene. <a href="/">Prøv igjen</a></p>}
    <div className="spilliste">{spill.map(({ spillId, navn, minst, maks }) =>
      <section key={spillId}>
        <a href={'/spill/' + spillId} aria-label={'Spill ' + navn}>
          <Kortvifte motiv={spillinfo[spillId].motiv} />
          <h2>{navn}</h2>
          <div className="antall"><Ikon navn="folk" /> {minst}–{maks} spillere</div>
          <p>{spillinfo[spillId].beskrivelse}</p>
        </a>
        <a href={'/spilleregler/' + spillId}>Regler for {navn}</a>
      </section>)}</div>
    <form onSubmit={e => { e.preventDefault(); location.assign('/rom/' + kode); }}>
      <label htmlFor="romkode">Har du en romkode?</label>
      <input id="romkode" value={kode} autoComplete="off" aria-label="Romkode" placeholder="Seks tegn"
        required pattern="[A-Z0-9]{6}" maxLength={6} onChange={e => settKode(e.target.value.trim().toUpperCase())} />
      <button disabled={kode.length !== 6}>Bli med <Ikon navn="pil" /></button>
    </form>
  </main></>;
}

function Forside({ valgt, invitasjon = '' }: { valgt: SpillId; invitasjon?: string }) {
  const [spillId, velgSpill] = useState(valgt);
  const [bliMed, settBliMed] = useState(Boolean(invitasjon));
  const [navn, settNavn] = useState('');
  const [kode, settKode] = useState(invitasjon);
  const [regelvalg, settRegelvalg] = useState<Partial<Record<SpillId, Rom['regler']>>>({});
  const regler = regelvalg[spillId] ?? spillinfo[spillId].standard;
  const [feil, settFeil] = useState('');
  const [venter, settVenter] = useState(false);
  const bytt = (valg: boolean) => { settBliMed(valg); settFeil(''); };
  return <><Topp /><main className="forside">
    <div className="introduksjon">
      <Kortvifte motiv={spillinfo[spillId].motiv} />
      <h1>{spillinfo[spillId].navn}</h1>
      <div className="antall"><Ikon navn="folk" /> 2–5 spillere</div>
      <p>{spillinfo[spillId].beskrivelse}</p>
    </div>
    <form className="papir inngang" onSubmit={async e => {
      e.preventDefault();
      if (venter) return;
      settVenter(true);
      try {
        const svar = bliMed ? await adgang(kode, { navn }) : await adgang('', { navn, spillId, regler });
        location.assign('/rom/' + svar.kode);
      } catch (e) {
        settFeil(e instanceof Error ? e.message : 'Kunne ikke åpne rommet.');
        settVenter(false);
      }
    }}>
      <h2>{invitasjon ? 'Du er invitert!' : 'Spill alene eller med venner'}</h2>
      {!invitasjon && <div className="faner">
        <button type="button" aria-pressed={!bliMed} onClick={() => bytt(false)}>Opprett rom</button>
        <button type="button" aria-pressed={bliMed} onClick={() => bytt(true)}>Bli med</button>
      </div>}
      {!bliMed && <label className="spillvelger">Bytt spill
        <select disabled={venter} value={spillId} onChange={e => {
          const neste = e.target.value as SpillId;
          history.replaceState(null, '', '/spill/' + neste);
          velgSpill(neste);
          settFeil('');
        }}>
          {spillvalg.map(id => <option key={id} value={id}>{spillinfo[id].navn}</option>)}
        </select></label>}
      <label className="felt">Ditt navn<input autoComplete="nickname" placeholder="Skriv navnet ditt"
        value={navn} required maxLength={24} onChange={e => settNavn(e.target.value)} /></label>
      {bliMed ? <label className="felt">Romkode<input value={kode} placeholder="Seks tegn"
        autoComplete="off" required minLength={6} maxLength={6} pattern="[A-Z0-9]{6}"
        onChange={e => settKode(e.target.value.trim().toUpperCase())} /></label>
        : <Regelvalg regler={regler} endre={valg => settRegelvalg({ ...regelvalg, [spillId]: valg })} />}
      {feil && <p role="alert">{feil}</p>}
      <button className="primær" disabled={venter || !navn.trim() || (bliMed && kode.length !== 6)}>
        {venter ? 'Åpner rommet …' : bliMed ? 'Bli med i rommet' : 'Opprett rom'} <Ikon navn="pil" />
      </button>
      <small>{bliMed ? 'Bruk koden du fikk fra verten.' : 'Inviter venner eller legg til maskinspillere i rommet.'}</small>
    </form>
  </main></>;
}


function Spillbytte({ rom, send, låst }: { rom: Rom; send: Send; låst: boolean }) {
  const [åpent, settÅpent] = useState(false);
  const lukk = () => settÅpent(false);
  return <>
    <button className="bytt-spill lenke" disabled={låst} aria-haspopup="dialog" onClick={() => settÅpent(true)}>
      Bytt spill <Ikon navn="ned" />
    </button>
    {åpent && <Panel tittel="Bytt spill" lukk={lukk}>
      <div className="spillbytte">
        <p>Alle beholder plassen sin. Romlenken, chatten og ventelisten følger med.</p>
        {rom.spill && <p>Resultatet fra {spillinfo[rom.spillId].navn} blir slettet.</p>}
        {spillvalg.filter(id => id !== rom.spillId).map(id =>
          <button key={id} className="primær" disabled={låst} onClick={() => {
            send({ type: 'BYTT_SPILL', spillId: id });
            lukk();
          }}>
            <Kortvifte motiv={spillinfo[id].motiv} /> Bytt til {spillinfo[id].navn} <Ikon navn="pil" />
          </button>)}
        <button className="lenke" onClick={lukk}>Avbryt</button>
      </div>
    </Panel>}
  </>;
}

function Venterom({ rom, send, låst, basisadresse, fire }: { fire: boolean; basisadresse: string; rom: Rom; send: Send; låst: boolean }) {
  const vert = rom.minPlass.id === rom.vert.id;
  const ferdig = rom.spill?.fase === 'FERDIG';
  const selbu = rom.spillId === 'selbuvist' && ferdig && rom.spill;
  const deltakere = rom.spillId === 'idiot' && ferdig ? rom.spill!.plasseringer.map(p => rom.deltakere.find(d => d.plass.id === p.id)!) : rom.deltakere;
  const [valgte, settValgte] = useState<string[]>([]);
  const nye = valgte.filter(id => rom.ventende.some(d => d.deltakerId === id)).slice(0, 5 - deltakere.length);
  const nok = deltakere.length + nye.length >= 2 && deltakere.every(d => d.maskin || d.tilkoblet);
  return <main className="midt"><div className="papir venterom">
    <div className="romspill">
      <span className="etikett" role="status">{spillinfo[rom.spillId].merke} {spillinfo[rom.spillId].navn}</span>
      {vert && <Spillbytte key={rom.spillId} rom={rom} send={send} låst={låst} />}
    </div>
    <h1>{ferdig ? 'Partiet er over' : 'Venterom'}</h1>
    {selbu ? <Selburesultat rom={rom} spill={selbu} fire={fire} /> :
      rom.spillId === 'idiot' && ferdig ? <div className="sluttresultat" role="status">
      <h2>{deltakere[0].plass.id === rom.minPlass.id ? 'Du' : deltakere[0].navn} vant!</h2>
      <p>{sisteTrekk(rom)}</p>
    </div> : <Invitasjon kode={rom.kode} basisadresse={basisadresse} />}
    <h3>{ferdig && !selbu ? 'Resultat' : 'Ved bordet · ' + deltakere.length + ' av 5'}</h3>
    <ol>{deltakere.map((d, i) => <li key={d.plass.id}>
      {ferdig && !selbu ? <b>{i+1}.</b> : d.maskin ? <Ikon navn="maskin" /> : <span className={'prikk' + (d.tilkoblet ? '' : ' borte')} />}
      <strong>{d.navn}{d.plass.id === rom.minPlass.id && ' (deg)'}</strong>
      {d.maskin ? <small>Maskin</small> : !d.tilkoblet && <small>Frakoblet</small>}
      {ferdig && !selbu ? i === deltakere.length - 1 && <b>Idiot</b> : d.plass.id === rom.vert.id && <small>Vert</small>}
      {vert && d.maskin && <button className="fjern-maskin" aria-label={'Fjern ' + d.navn} disabled={låst}
        onClick={() => send({ type: 'FJERN_MASKIN', fra: d.deltakerId })}><Ikon navn="kryss" /></button>}
    </li>)}</ol>
    {vert && deltakere.length < 5 && <button className="lenke legg-til-maskin"
      disabled={låst || deltakere.length + nye.length >= 5} onClick={() => send({ type: 'LEGG_TIL_MASKIN' })}>
      <Ikon navn="pluss" />Legg til maskinspiller</button>}
    {vert && rom.ventende.length > 0 && deltakere.length < 5 && <fieldset className="nye">
      <legend>Bli med i neste parti</legend>
      {rom.ventende.map(d => <label key={d.deltakerId}>
        <input type="checkbox" checked={nye.includes(d.deltakerId)}
          disabled={låst || (!nye.includes(d.deltakerId) && deltakere.length + nye.length >= 5)}
          onChange={e => settValgte(e.target.checked ? [...nye, d.deltakerId] : nye.filter(id => id !== d.deltakerId))} />
        {visNavn(d)}</label>)}
    </fieldset>}
    <Regelvalg regler={rom.regler} endre={vert && !låst ? regler => send({ type: 'REGLER', regler }) : undefined} />
    {vert ? <button className="primær" disabled={!nok || låst} onClick={() => send({ type: 'START', nye })}>
      {ferdig ? 'Spill igjen' : 'Start spillet'} <Ikon navn="pil" /></button> : <p>Venter på at verten starter …</p>}
    {vert && !nok && <small>{deltakere.length < 2 ? 'Du trenger minst én medspiller.' : 'Venter på at alle kobler seg til.'}</small>}
  </div></main>;
}

function Feilside({ melding }: { melding: string }) {
  return <><Topp /><main className="midt"><div className="papir"><h2>{melding}</h2>
    <a href="/" className="primær">Til forsiden</a></div></main></>;
}

function Bordside({ kode, basisadresse }: { kode: string; basisadresse: string }) {
  const {rom, send, skriv, tilkoblet, venter, mistet, feil} = brukRom(kode);
  const [panel, settPanel] = useState(false);
  const [chat, settChat] = useState(false);
  const [lest, settLest] = useState<string>();
  const [bred, settBred] = useState(() => matchMedia('(min-width: 1180px)').matches);
  useEffect(() => {
    const skjerm = matchMedia('(min-width: 1180px)');
    const endre = () => settBred(skjerm.matches);
    skjerm.addEventListener('change', endre);
    return () => skjerm.removeEventListener('change', endre);
  }, []);
  const siste = rom?.meldinger.at(-1);
  useEffect(() => { if (chat) settLest(siste?.id); }, [chat, siste?.id]);
  const [regler, settRegler] = useState(false);
  const [fire, settFire] = useState(() => localStorage.getItem('fireFarger') === 'ja');
  if (mistet) return <Feilside melding={mistet} />;
  if (!rom) return <main className="midt">Kobler til bordet …</main>;
  if (!rom.minPlass) return <><Topp /><Venteliste id={rom.minId} spill={spillinfo[rom.spillId].navn} tilkoblet={tilkoblet} /></>;
  const spiller = rom.spill && rom.spill.fase !== 'FERDIG' && rom.spill.fase !== 'RUNDE_FERDIG';
  const låst = !tilkoblet || venter;
  const ulest = siste && siste.avsenderId !== rom.minId && siste.id !== lest && !chat;
  const samtale = chat && <Romchat minId={rom.minId} meldinger={rom.meldinger} send={skriv}
    tilkoblet={tilkoblet} feil={rom.chatfeil} />;
  return <div className={spiller ? 'romside spillside' : 'romside'}>
    <Topp visRegler={() => settRegler(true)} barn={<>{spiller && <>
      <span className="bordkode">{kode}</span>
      <button className="lenke" aria-pressed={fire} title="Fire kortfarger" aria-label="Fire kortfarger"
        onClick={() => { localStorage.setItem('fireFarger', fire ? 'nei' : 'ja'); settFire(!fire); }}>
        <Ikon navn="farge" /></button></>}
      <button className={'lenke' + (rom.ventende.length ? ' ulest' : '')} aria-label="Rom og spillere"
        onClick={() => settPanel(true)}><Ikon navn="folk" /><span>Rom{rom.ventende.length > 0 && ' · ' + rom.ventende.length + ' venter'}</span></button>
      <button className={'lenke' + (ulest ? ' ulest' : '')} aria-label={ulest ? 'Chat, ny melding' : 'Chat'}
        aria-pressed={chat} onClick={() => settChat(!chat)}><Ikon navn="chat" /><span>Chat</span></button>
    </>} />
    {(!tilkoblet || feil) && <div className="varsel" role="alert">{!tilkoblet ? 'Nettbrudd. Kobler til igjen …' : feil}</div>}
    <div className={chat && bred ? 'med-chat' : ''}>
    {rom.spillId === 'selbuvist' && rom.spill && rom.spill.fase !== 'FERDIG' ?
      <Selbuvistbord key={rom.spill.runde} rom={rom} spill={rom.spill} send={send} låst={låst || rom.pause} fire={fire} /> :
      rom.spillId === 'boms' && rom.spill ? rom.spill.fase === 'RUNDE_FERDIG' ?
      <Runderesultat rom={rom} spill={rom.spill} send={send} låst={låst} /> :
      <Bomsbord rom={rom} spill={rom.spill} send={send} låst={låst || rom.pause} fire={fire} /> :
      rom.spillId === 'idiot' && rom.spill && spiller ? <Spillebord rom={rom} spill={rom.spill} send={send} låst={låst || rom.pause} fire={fire} /> :
      <Venterom fire={fire} basisadresse={basisadresse} rom={rom} send={send} låst={låst} />}
    {chat && (bred ? <aside className="sidechat">{samtale}</aside> :
      <Panel tittel="Romchat" lukk={() => settChat(false)}>{samtale}</Panel>)}
    </div>
    {panel && <Rompanel rom={rom} send={send} låst={låst} basisadresse={basisadresse} lukk={() => settPanel(false)} />}
    {regler && <Panel tittel="Spilleregler" lukk={() => settRegler(false)}>
      <Regelside spillId={rom.spillId} regler={rom.regler} /></Panel>}
    {rom.fristMs && <Panel tittel="Spiller dere fortsatt?">
      <div className="rompanel">
        <p>Rommet har stått ubrukt i to timer. Det lukkes kl. {new Date(rom.fristMs).toLocaleTimeString('nb-NO')}.</p>
        <button className="primær" disabled={låst} onClick={() => send({ type: 'BEHOLD' })}>Behold rommet</button>
        <a href="/">Til forsiden</a>
      </div>
    </Panel>}
  </div>;
}

function Romside({ kode }: { kode: string }) {
  const [status, settStatus] = useState<Awaited<ReturnType<typeof adgang>>>();
  const [feil, settFeil] = useState('');
  useEffect(() => {
    adgang(kode).then(settStatus).catch(e => settFeil(e.message));
  }, [kode]);
  if (feil) return <Feilside melding={feil} />;
  if (!status) return <main className="midt">Åpner rommet …</main>;
  return status.deltar ? <Bordside kode={kode} basisadresse={status.basisadresse} /> : <Forside valgt={status.spillId} invitasjon={kode} />;
}

function App() {
  const sti = location.pathname;
  const kode = sti.match(/^\/rom\/([a-z0-9]{6})$/i)?.[1];
  if (kode) return <Romside kode={kode.toUpperCase()} />;
  const valgt = spillvalg.find(id => sti === '/spill/' + id);
  if (valgt) return <Forside valgt={valgt} />;
  const regelside = spillvalg.find(id => sti === '/spilleregler/' + id);
  if (sti === '/spilleregler' || regelside) {
    return <><Topp /><main className="papir leseside">
      {regelside ? <Regelside spillId={regelside} /> : <><h1>Spilleregler</h1>
        {spillvalg.map(id => <a key={id} href={'/spilleregler/' + id} className="primær">
          {spillinfo[id].navn} · 2–5 spillere <Ikon navn="pil" /></a>)}</>}
      <a className="tilbake" href="/">← Til forsiden</a></main></>;
  }
  return <Spillvalg />;
}

createRoot(document.getElementById('rot')!).render(<App />);
