import { useEffect, useRef, useState, type MouseEvent, type PointerEvent } from 'react';
import { Kortvisning, type Kort } from './Kortvisning';
import type { Handling, Send } from './rom';

type Kilde = { kort: Kort[]; posisjon?: number };
type Start = Kilde & { peker: number; x: number; y: number; drar: boolean };
type Visning = { x: number; y: number; kort: Kort[]; mål?: string };

function finnMål(e: PointerEvent, kilde: Kilde, bytte: boolean): { navn: string; handling: Handling } | undefined {
  const { clientX: x, clientY: y } = e;
  const { kort, posisjon } = kilde;
  if (!bytte) {
    const bord = e.currentTarget.closest('.spillebord');
    const kast = bord?.querySelector('.kast')?.getBoundingClientRect();
    if (!kast || x < kast.left - 10 || x > kast.right + 10 || y < kast.top - 14 || y > kast.bottom + 18) return;
    // Litt slingringsmonn på små skjermer, men aldri over trekkbunken eller motspillernes kort.
    if (document.elementFromPoint(x, y)?.closest('.bunke:not(.kast), .motspiller')) return;
    return { navn: 'kast', handling: posisjon && !kort.length ?
      { type: 'SNU', posisjon } : { type: 'SPILL', kort: kort.map(k => k.id) } };
  }
  const mål = document.elementFromPoint(x, y)?.closest<HTMLButtonElement>('.eget .kortvalg:enabled');
  if (!mål || !kort.length) return;
  const til = Number(mål.dataset.plass);
  if (til && til !== posisjon) {
    return { navn: String(til), handling: {
      type: posisjon ? 'FLYTT_BORDKORT' : 'BYTT', kort: [kort[0].id], posisjon: til,
    } };
  }
  if (posisjon && mål.dataset.kort) {
    return { navn: mål.dataset.kort, handling: { type: 'BYTT', kort: [mål.dataset.kort], posisjon } };
  }
}

export function brukKortdrag(låst: boolean, bytte: boolean, send: Send, avbrytTrykk: () => void) {
  const start = useRef<Start | null>(null);
  const hoppOverKlikk = useRef(false);
  const [visning, vis] = useState<Visning>();
  const hånd = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const rad = hånd.current;
    if (!rad) return;
    const størrelse = new ResizeObserver(() => {
      rad.classList.toggle('rullbar', rad.scrollWidth > rad.clientWidth);
    });
    størrelse.observe(rad);
    return () => størrelse.disconnect();
  }, []);

  function avbryt() {
    start.current = null;
    vis(undefined);
  }
  useEffect(() => {
    if (låst) avbryt();
  }, [låst]);

  function begynn(e: PointerEvent<HTMLButtonElement>, kort: Kort[], posisjon?: number) {
    if (låst || !e.isPrimary || e.button !== 0 || e.currentTarget.disabled) return;
    hoppOverKlikk.current = false;
    e.currentTarget.setPointerCapture(e.pointerId);
    start.current = { peker: e.pointerId, x: e.clientX, y: e.clientY, kort, posisjon, drar: false };
  }
  function flytt(e: PointerEvent) {
    const fra = start.current;
    if (!fra || fra.peker !== e.pointerId || låst) return;
    const { clientX: x, clientY: y } = e;
    if (!fra.drar) {
      if (Math.hypot(x - fra.x, y - fra.y) < 9) return;
      fra.drar = true;
      hoppOverKlikk.current = true;
      avbrytTrykk();
    }
    vis({ x, y, kort: fra.kort, mål: finnMål(e, fra, bytte)?.navn });
  }
  function avslutt(e: PointerEvent) {
    const fra = start.current;
    if (!fra || fra.peker !== e.pointerId) return;
    avbryt();
    if (!fra.drar || låst || e.type !== 'pointerup') return;
    const trekk = finnMål(e, fra, bytte);
    if (trekk) send(trekk.handling);
  }
  // Enkelte nettlesere sender også et klikk etter at kortet er sluppet.
  function klikk(e: MouseEvent) {
    if (hoppOverKlikk.current && e.detail && (e.target as Element).closest('.kortvalg')) {
      e.stopPropagation();
      e.preventDefault();
    }
  }
  return { hånd, begynn, visning, hendelser: {
    onPointerMove: flytt, onPointerUp: avslutt, onPointerCancel: avslutt,
    onLostPointerCapture: avslutt, onClickCapture: klikk,
  } };
}

export function Drakort({ visning, fire, bytte }: { visning: Visning; fire: boolean; bytte: boolean }) {
  const { x, y, kort, mål } = visning;
  return <div className="drakort" aria-hidden data-kast={!bytte} data-treff={!!mål} style={{ left: x, top: y }}>
    <Kortvisning kort={kort[0]} fireFarger={fire} />
    {kort.length > 1 && <b>×{kort.length}</b>}
  </div>;
}
