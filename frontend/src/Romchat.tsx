import { useEffect, useRef, useState } from 'react';
import './Romchat.css';

export interface Chatmelding {
  id: string;
  avsenderId: string;
  navn: string;
  tekst: string;
  tidspunktMs: number;
}

interface Chategenskaper {
  meldinger: readonly Chatmelding[];
  minId: string;
  send: (tekst: string) => string | undefined;
  tilkoblet: boolean;
  feil: string | null;
}

const klokkeslett = new Intl.DateTimeFormat('nb-NO', { hour: '2-digit', minute: '2-digit' });

export function Romchat({ meldinger, minId, send, tilkoblet, feil }: Chategenskaper) {
  const [utkast, settUtkast] = useState('');
  const [sendt, settSendt] = useState<string>();
  const liste = useRef<HTMLDivElement>(null);
  const sisteId = meldinger.at(-1)?.id;

  useEffect(() => {
    if (liste.current) liste.current.scrollTop = liste.current.scrollHeight;
  }, [sisteId]);

  useEffect(() => {
    if (!sendt) return;
    if (meldinger.some(m => m.id === sendt)) {
      settUtkast('');
      settSendt(undefined);
    } else if (feil || !tilkoblet) settSendt(undefined);
  }, [sendt, meldinger, feil, tilkoblet]);

  function sendMelding() {
    const tekst = utkast.trim();
    if (!tekst || !tilkoblet || sendt) return;
    settSendt(send(tekst));
  }

  return (
    <section className="romchat" aria-label="Romchat">
      <div className="romchat__meldinger" ref={liste} role="log" aria-label="Meldinger">
        {meldinger.length === 0 && <p className="romchat__tom">Ingen meldinger ennå</p>}
        {meldinger.map(melding => {
          const min = melding.avsenderId === minId;
          return (
            <div key={melding.id} className={`romchat__melding${min ? ' romchat__melding--min' : ''}`}>
              <span className="romchat__avsender">{min ? 'Du' : melding.navn}</span>
              <span className="romchat__tekst">{melding.tekst}</span>
              <span className="romchat__tid">{klokkeslett.format(melding.tidspunktMs)}</span>
            </div>
          );
        })}
      </div>
      {(!tilkoblet || feil) && <p role="alert">{tilkoblet ? feil : 'Kobler til igjen …'}</p>}
      <form className="romchat__skjema" onSubmit={hendelse => {
        hendelse.preventDefault();
        sendMelding();
      }}>
        <input className="romchat__felt" value={utkast} readOnly={!!sendt} maxLength={300}
               aria-label="Melding" placeholder="Skriv en melding …" autoComplete="off"
               onChange={hendelse => settUtkast(hendelse.target.value)} />
        <button className="romchat__send" type="submit" aria-label="Send melding"
                disabled={!utkast.trim() || !tilkoblet || !!sendt}>↵</button>
      </form>
    </section>
  );
}
