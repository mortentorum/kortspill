import { useEffect, useRef, useState, type MouseEvent, type PointerEvent } from 'react';
import { Kortvisning, type Kort } from './Kortvisning';
import type { Handling, Send } from './rom';

type Kilde = { kort: Kort[]; posisjon?: number };
type Mål = { navn: string; handling: Handling };
type Kontrollvalg = {
  låst: boolean; send: Send; valgte: Kort[]; settValgte: (kort: Kort[]) => void;
  kortEtterTrykk: (kort: Kort) => Kort[];
  utspill?: (kort: Kort[], posisjon?: number) => Handling | undefined;
  bytt?: (mål: Element, kilde: Kilde) => Mål | undefined;
};
type Start = Kilde & { peker: number; x: number; y: number; drar: boolean };
type Visning = { x: number; y: number; kort: Kort[]; mål?: string };

export function brukKortkontroll({ låst, send, valgte, settValgte, kortEtterTrykk, utspill, bytt }: Kontrollvalg) {
  const forrigeTrykk = useRef<{ knapp: HTMLButtonElement; tid: number; trekk?: Handling } | null>(null);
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

  function finnMål(e: PointerEvent, kilde: Kilde): Mål | undefined {
    const { clientX: x, clientY: y } = e;
    const mål = document.elementFromPoint(x, y);
    if (!mål) return;
    if (bytt) return bytt(mål, kilde);
    const kast = e.currentTarget.closest('.spillebord')?.querySelector('.kast')?.getBoundingClientRect();
    if (!kast || x < kast.left - 10 || x > kast.right + 10 || y < kast.top - 14 || y > kast.bottom + 18) return;
    // Litt slingringsmonn på små skjermer, men aldri over trekkbunken eller motspillernes kort.
    if (mål.closest('.bunke:not(.kast), .motspiller, .bomsplass')) return;
    const handling = utspill?.(kilde.kort, kilde.posisjon);
    if (handling) return { navn: 'kast', handling };
  }

  function dobbelttrykk(e: MouseEvent<HTMLButtonElement>, kort: Kort[], posisjon?: number) {
    const forrige = forrigeTrykk.current;
    forrigeTrykk.current = null;
    if (!utspill || låst || e.detail === 0) return false;
    if (forrige?.knapp === e.currentTarget && e.timeStamp - forrige.tid <= 350) {
      // Et ufullstendig utspill blir stående som et enkelt valg.
      if (forrige.trekk) send(forrige.trekk);
      return true;
    }
    forrigeTrykk.current = { knapp: e.currentTarget, tid: e.timeStamp, trekk: utspill(kort, posisjon) };
    return false;
  }

  function erValgt(kort: Kort) {
    return valgte.some(k => k.id === kort.id);
  }

  function velg(e: MouseEvent<HTMLButtonElement>, kort: Kort) {
    const neste = kortEtterTrykk(kort);
    // Dobbelttrykk og drag på et valgt kort bruker gruppen fra før første trykk.
    if (!dobbelttrykk(e, erValgt(kort) ? valgte : neste)) settValgte(neste);
  }

  function avbryt() {
    start.current = null;
    vis(undefined);
  }
  useEffect(() => {
    if (låst) {
      avbryt();
      forrigeTrykk.current = null;
    }
  }, [låst]);

  function dra(e: PointerEvent<HTMLButtonElement>, valgt?: Kort, posisjon?: number) {
    if (låst || !e.isPrimary || e.button !== 0 || e.currentTarget.disabled) return;
    if (!utspill && !bytt) return;
    const kort = !valgt ? [] : bytt ? [valgt] : erValgt(valgt) ? valgte : kortEtterTrykk(valgt);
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
      forrigeTrykk.current = null;
    }
    vis({ x, y, kort: fra.kort, mål: finnMål(e, fra)?.navn });
  }
  function avslutt(e: PointerEvent) {
    const fra = start.current;
    if (!fra || fra.peker !== e.pointerId) return;
    avbryt();
    if (!fra.drar || låst || e.type !== 'pointerup') return;
    const trekk = finnMål(e, fra);
    if (trekk) send(trekk.handling);
  }
  // Enkelte nettlesere sender også et klikk etter at kortet er sluppet.
  function klikk(e: MouseEvent) {
    if (hoppOverKlikk.current && e.detail && (e.target as Element).closest('.kortvalg')) {
      e.stopPropagation();
      e.preventDefault();
    }
  }
  return { hånd, dra, velg, erValgt, dobbelttrykk, visning, hendelser: {
    onPointerMove: flytt, onPointerUp: avslutt, onPointerCancel: avslutt,
    onLostPointerCapture: avslutt, onClickCapture: klikk,
  } };
}

export function Håndkort({ kort, kontroll, fire, aktiv, kanVelges }: {
  kort: Kort[]; kontroll: ReturnType<typeof brukKortkontroll>; fire: boolean; aktiv: boolean;
  kanVelges: (kort: Kort) => boolean;
}) {
  if (!kort.length) return null;
  return <div className={'hånd' + (kort.length <= 3 ? ' vifte' : '') + (aktiv ? ' aktiv' : '')}
    aria-label="Din hånd" ref={kontroll.hånd}>
    {kort.map(k => <button className="kortvalg" key={k.id} data-kort={k.id}
      data-mål={kontroll.visning?.mål === k.id} onPointerDown={e => kontroll.dra(e, k)}
      disabled={!kanVelges(k)} aria-pressed={kontroll.erValgt(k)} onClick={e => kontroll.velg(e, k)}>
      <Kortvisning kort={k} fireFarger={fire} />
    </button>)}
  </div>;
}

export function Drakort({ visning, fire, bytte }: { visning: Visning; fire: boolean; bytte: boolean }) {
  const { x, y, kort, mål } = visning;
  return <div className="drakort" aria-hidden data-kast={!bytte} data-treff={!!mål} style={{ left: x, top: y }}>
    <Kortvisning kort={kort[0]} fireFarger={fire} />
    {kort.length > 1 && <b>×{kort.length}</b>}
  </div>;
}
