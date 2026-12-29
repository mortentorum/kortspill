import { useEffect, useState } from 'react';
import { QRCodeCanvas } from 'qrcode.react';
import { createRoot } from 'react-dom/client';
import '@fontsource-variable/dm-sans';
import '@fontsource-variable/fraunces';
import { Ikon, Panel, Regelside, Regelvalg, Topp } from './Felles';
import { Romchat } from './Romchat';
import { Kortvifte } from './Kortvifte';
import { sisteTrekk, Spillebord } from './Spillebord';
import { adgang, brukRom, standard, type Rom, type Send } from './rom';
import './stil.css';

function Forside({ invitasjon = '' }: { invitasjon?: string }) {
  const [bliMed, settBliMed] = useState(Boolean(invitasjon));
  const [navn, settNavn] = useState('');
  const [kode, settKode] = useState(invitasjon);
  const [regler, settRegler] = useState(standard);
  const [feil, settFeil] = useState('');
  const [venter, settVenter] = useState(false);
  const bytt = (valg: boolean) => { settBliMed(valg); settFeil(''); };
  return <><Topp /><main className="forside">
    <div className="introduksjon">
      <Kortvifte />
      <h1>Idiot</h1>
      <div className="antall"><Ikon navn="folk" /> 2–5 spillere</div>
      <p>Bli kvitt kortene dine før vennene dine.<br />Den siste som sitter igjen, blir idiot.</p>
    </div>
    <form className="papir inngang" onSubmit={async e => {
      e.preventDefault();
      if (venter) return;
      settVenter(true);
      try {
        const svar = await adgang(bliMed ? kode : '', { navn, regler });
        location.assign('/rom/' + svar.kode);
      } catch (e) {
        settFeil(e instanceof Error ? e.message : 'Kunne ikke åpne rommet.');
        settVenter(false);
      }
    }}>
      <h2>{invitasjon ? 'Du er invitert!' : 'Spill med venner'}</h2>
      {!invitasjon && <div className="faner">
        <button type="button" aria-pressed={!bliMed} onClick={() => bytt(false)}>Opprett rom</button>
        <button type="button" aria-pressed={bliMed} onClick={() => bytt(true)}>Bli med</button>
      </div>}
      <label className="felt">Ditt navn<input autoComplete="nickname" placeholder="Skriv navnet ditt"
        value={navn} required maxLength={24} onChange={e => settNavn(e.target.value)} /></label>
      {bliMed ? <label className="felt">Romkode<input value={kode} placeholder="Seks tegn"
        autoComplete="off" required minLength={6} maxLength={6} pattern="[A-Z0-9]{6}"
        onChange={e => settKode(e.target.value.trim().toUpperCase())} /></label>
        : <Regelvalg regler={regler} endre={settRegler} />}
      {feil && <p role="alert">{feil}</p>}
      <button className="primær" disabled={venter || !navn.trim() || (bliMed && kode.length !== 6)}>
        {venter ? 'Åpner rommet …' : bliMed ? 'Bli med i rommet' : 'Opprett rom'} <Ikon navn="pil" />
      </button>
      <small>{bliMed ? 'Bruk koden du fikk fra verten.' : 'Del romkoden eller lenken med vennene dine.'}</small>
    </form>
  </main></>;
}

function Invitasjon({ kode, basisadresse }: { kode: string; basisadresse: string }) {
  const [kopiert, settKopiert] = useState('');
  const [visLenke, settVisLenke] = useState(false);
  const [visKode, settVisKode] = useState(false);
  const lenke = (basisadresse || location.origin) + '/rom/' + kode;
  async function kopier(verdi: string) {
    try {
      await navigator.clipboard.writeText(verdi);
      settKopiert(verdi);
      window.setTimeout(() => settKopiert(''), 1800);
    } catch { settVisLenke(true); }
  }
  return <div className="invitasjon">
    <span className="etikett">Romkode</span>
    <button className="kode" aria-label={'Kopier romkode ' + kode} onClick={() => kopier(kode)}>
      {kode}<Ikon navn={kopiert === kode ? 'valgt' : 'kopier'} /></button>
    <button className="lenke" onClick={() => kopier(lenke)}><Ikon navn="del" />
      {kopiert === lenke ? 'Lenken er kopiert' : 'Kopier invitasjonslenke'}</button>
    <button className="lenke" onClick={() => settVisKode(true)}><Ikon navn="qr" /> Vis QR-kode</button>
    {visKode && <Panel tittel="Inviter til rommet" lukk={() => settVisKode(false)}>
      <div className="qr">
        <QRCodeCanvas value={lenke} size={280} marginSize={4} level="M" role="img" aria-label="QR-kode til rommet" />
        <strong>{kode}</strong>
        <small>{lenke}</small>
      </div>
    </Panel>}
    {visLenke && <input aria-label="Invitasjonslenke" value={lenke} readOnly onFocus={e => e.target.select()} />}
  </div>;
}

function Venterom({ rom, send, låst, basisadresse }: { basisadresse: string; rom: Rom; send: Send; låst: boolean }) {
  const vert = rom.minPlass.id === rom.vert.id;
  const ferdig = rom.spill?.fase === 'FERDIG';
  const deltakere = ferdig ? rom.spill!.plasseringer.map(p => rom.deltakere.find(d => d.plass.id === p.id)!) : rom.deltakere;
  const nok = deltakere.length >= 2 && deltakere.every(d => d.tilkoblet);
  return <main className="midt"><div className="papir venterom">
    <span className="etikett">♠ &nbsp; Idiot</span>
    <h1>{ferdig ? 'Partiet er over' : 'Venterom'}</h1>
    {ferdig ? <p>{sisteTrekk(rom)}</p> : <Invitasjon kode={rom.kode} basisadresse={basisadresse} />}
    <h3>{ferdig ? 'Resultat' : 'Ved bordet · ' + deltakere.length + ' av 5'}</h3>
    <ol>{deltakere.map((d, i) => <li key={d.plass.id}>
      {ferdig ? <b>{i+1}.</b> : <span className={'prikk' + (d.tilkoblet ? '' : ' borte')} />}
      <strong>{d.navn}{d.plass.id === rom.minPlass.id && ' (deg)'}</strong>
      {!d.tilkoblet && <small>Frakoblet</small>}
      {ferdig ? i === deltakere.length - 1 && <b>Idiot</b> : d.plass.id === rom.vert.id && <small>Vert</small>}
    </li>)}</ol>
    <Regelvalg regler={rom.regler} endre={vert && !låst ? regler => send({ type: 'REGLER', regler }) : undefined} />
    {vert ? <button className="primær" disabled={!nok || låst} onClick={() => send({ type: 'START' })}>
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
  const spill = rom.spill;
  const spiller = spill && spill.fase !== 'FERDIG';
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
      <button className={'lenke' + (ulest ? ' ulest' : '')} aria-label={ulest ? 'Chat, ny melding' : 'Chat'}
        aria-pressed={chat} onClick={() => settChat(!chat)}><Ikon navn="chat" /><span>Chat</span></button>
    </>} />
    {(!tilkoblet || feil) && <div className="varsel" role="alert">{!tilkoblet ? 'Nettbrudd. Kobler til igjen …' : feil}</div>}
    <div className={chat && bred ? 'med-chat' : ''}>
    {spiller ? <Spillebord rom={rom} spill={spill} send={send} låst={låst} fire={fire} /> :
      <Venterom basisadresse={basisadresse} rom={rom} send={send} låst={låst} />}
    {chat && (bred ? <aside className="sidechat">{samtale}</aside> :
      <Panel tittel="Romchat" lukk={() => settChat(false)}>{samtale}</Panel>)}
    </div>
    {regler && <Panel tittel="Spilleregler" lukk={() => settRegler(false)}>
      <Regelside regler={spill?.regler ?? rom.regler} /></Panel>}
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
  return status.harPlass ? <Bordside kode={kode} basisadresse={status.basisadresse} /> : <Forside invitasjon={kode} />;
}

function App() {
  const sti = location.pathname;
  const kode = sti.match(/^\/rom\/([a-z0-9]{6})$/i)?.[1];
  if (kode) return <Romside kode={kode.toUpperCase()} />;
  if (sti === '/spilleregler' || sti === '/spilleregler/idiot') {
    return <><Topp /><main className="papir leseside">
      {sti === '/spilleregler' ? <><h1>Spilleregler</h1>
        <a href="/spilleregler/idiot" className="primær">Idiot · 2–5 spillere <Ikon navn="pil" /></a></> : <Regelside />}
      <a className="tilbake" href="/">← Til forsiden</a></main></>;
  }
  return <Forside />;
}

createRoot(document.getElementById('rot')!).render(<App />);
