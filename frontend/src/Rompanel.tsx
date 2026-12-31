import { useState } from 'react';
import { QRCodeCanvas } from 'qrcode.react';
import { Ikon, Panel } from './Felles';
import type { Rom, Send, Ventende } from './rom';

export function Invitasjon({ kode, basisadresse }: { kode: string; basisadresse: string }) {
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
      {kopiert === lenke ? 'Kopiert!' : <span>Kopier <span className="lang">invitasjons</span>lenke</span>}</button>
    <button className="lenke" onClick={() => settVisKode(true)}><Ikon navn="qr" /><span><span className="lang">Vis </span>QR-kode</span></button>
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

function kjennetegn(id: string) {
  return id.slice(0, 5).toUpperCase();
}

export function visNavn(d: Ventende) {
  return d.navn + ' · ' + kjennetegn(d.deltakerId);
}

export function Venteliste({ id, spill, tilkoblet }: { id: string; spill: string; tilkoblet: boolean }) {
  return <main className="midt"><div className="papir">
    <span className="etikett" role="status">Venteliste · {spill}</span>
    <h1>Venter på plass</h1>
    <p>Verten kan gi deg en plass ved bordet. Hold denne siden åpen.</p>
    <p>Oppgi <strong>{kjennetegn(id)}</strong> til verten hvis flere har samme navn.</p>
    {!tilkoblet && <p role="alert">Kobler til igjen …</p>}
    <a href="/">Til forsiden</a>
  </div></main>;
}

type Valg = { rom: Rom; send: Send; låst: boolean; basisadresse: string; lukk: () => void };

export function Rompanel({ rom, send, låst, basisadresse, lukk }: Valg) {
  const [bekreft, settBekreft] = useState(false);
  const [nesteVert, settNesteVert] = useState('');
  const [fra, settFra] = useState('');
  const [til, settTil] = useState('');
  const vert = rom.vert.id === rom.minPlass.id;
  const spiller = rom.spill && rom.spill.fase !== 'FERDIG' && rom.spill.fase !== 'RUNDE_FERDIG';
  const muligeVerter = rom.deltakere.filter(d => d.tilkoblet && d.deltakerId !== rom.minId);
  const valgt = rom.deltakere.find(d => d.deltakerId === fra);
  const ny = rom.ventende.find(d => d.deltakerId === til);
  return <Panel tittel="Rom og spillere" lukk={lukk}>
    <div className="rompanel">
      {vert && spiller && <div className="styring">
        <button className="primær" disabled={låst} onClick={() => {
          send({ type: rom.pause ? 'FORTSETT' : 'PAUSE' }); lukk();
        }}>{rom.pause ? 'Fortsett spillet' : 'Sett på pause'}</button>
        <button className="lenke" onClick={() => settBekreft(!bekreft)}>{bekreft ? 'Angre' : 'Avslutt partiet'}</button>
        {bekreft && <>
          <p>Alle går tilbake til venterommet. Partiet kan ikke gjenopptas.</p>
          <button className="primær avslutt" disabled={låst} onClick={() => {
            send({ type: 'AVSLUTT' }); lukk();
          }}>Bekreft avslutning</button>
        </>}
      </div>}
      <h3>Ved bordet</h3>
      {rom.deltakere.map(d => <div key={d.plass.id} className="rad">
        <strong>{d.navn}{d.deltakerId === rom.minId && ' (deg)'}</strong>
        {d.maskin ? <small>Maskin</small> : !d.tilkoblet && <small>Frakoblet</small>}
        {d.plass.id === rom.vert.id ? <small>Vert</small> :
          vert && rom.ventende.length > 0 && <button className="lenke" aria-pressed={fra === d.deltakerId}
            onClick={() => { settFra(d.deltakerId); settTil(''); }}>Bytt spiller</button>}
      </div>)}
      {vert && rom.ventende.length > 0 && <>
        <h3>Venteliste · {rom.ventende.length}</h3>
        {valgt ? <>
          <label className="felt">Hvem overtar for {valgt.navn}?
            <select value={ny ? til : ''} onChange={e => settTil(e.target.value)}>
              <option value="">Velg spiller</option>
              {rom.ventende.map(d => <option key={d.deltakerId} value={d.deltakerId}>{visNavn(d)}</option>)}
            </select>
          </label>
          <small>Den som overtar, får tilgang til kortene og chatten.
            {!valgt.maskin && ' ' + valgt.navn + ' går til ventelisten.'}</small>
          <button className="primær" disabled={!ny || låst} onClick={() => {
            send({ type: 'BYTT_SPILLER', fra, til }); lukk();
          }}>Bekreft bytte</button>
        </> : <>
          <p>{rom.ventende.map(visNavn).join(', ')}</p>
          <small>Velg «Bytt spiller» ved plassen som skal overtas.</small>
        </>}
      </>}
      {vert && muligeVerter.length > 0 && <details className="vertsvalg">
        <summary>Gi vertsrollen videre</summary>
        <label className="felt">Ny vert
          <select value={nesteVert} onChange={e => settNesteVert(e.target.value)}>
            <option value="">Velg spiller</option>
            {muligeVerter.map(d => <option key={d.deltakerId} value={d.deltakerId}>{d.navn}</option>)}
          </select>
        </label>
        <button className="primær" disabled={låst || !muligeVerter.some(d => d.deltakerId === nesteVert)}
          onClick={() => { send({ type: 'GI_VERT', til: nesteVert }); lukk(); }}>Gi fra deg vertsrollen</button>
      </details>}
      <Invitasjon kode={rom.kode} basisadresse={basisadresse} />
    </div>
  </Panel>;
}
