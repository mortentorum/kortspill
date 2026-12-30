import type { Kort } from './Kortvisning';
import type { Id } from './rom';

export const standardBoms = { jokere: 0, trettenKort: true, treTreere: false };
export type Bomsregler = typeof standardBoms;
export type Verdi = Exclude<Kort['verdi'], 'JOKER'>;
export type Rolle = 'PRESIDENT' | 'VISEPRESIDENT' | 'NØYTRAL' | 'VISEBOMS' | 'BOMS';
export type Bomsplass = {
  plassId: Id; antallPåHånden: number; passet: boolean; venterPåBytte: boolean;
  plassering: number | null; rolle: Rolle | null; resultat: Partial<Record<Rolle, number>>;
};
type Utspill = { plass: Id; kort: Kort[]; verdi: Verdi | null; likePåRad: number };
export type Boms = {
  fase: 'SPILL' | 'KORTBYTTE' | 'RUNDE_FERDIG'; runde: number; giver: Id; påTur: Id | null;
  regler: Bomsregler; plasser: Bomsplass[]; hånd: Kort[]; topp: Utspill | null;
  sisteUtspill: Utspill | null; automatiskBoms: Id | null;
  bytte: { mottaker: Id; antall: number; pålagt: Verdi[] } | null;
  utspill: { verdi: Verdi | null; antall: number }[];
};

export const rang: Verdi[] = ['TRE','FIRE','FEM','SEKS','SJU','ÅTTE','NI','TI','KNEKT','DAME','KONGE','ESS','TO'];
export const kløverTre = (k: Kort) => k.sort === 'KLØVER' && k.verdi === 'TRE';
export const styrke = (k: Kort) => kløverTre(k) ? 14 : k.verdi === 'JOKER' ? 13 : rang.indexOf(k.verdi);

// En del av et lovlig utspill kan velges selv når det mangler kort i et par eller en trippel.
export function muligeUtspill(spill: Boms, kort: Kort[]) {
  if (kort.some(kløverTre)) return spill.utspill.filter(v => v.verdi === null && kort.length === 1);
  return spill.utspill.filter(v => v.verdi !== null && v.antall >= kort.length
    && kort.every(k => k.verdi === 'JOKER' || k.verdi === v.verdi));
}

export function kanBytte(bytte: NonNullable<Boms['bytte']>, kort: Kort[]) {
  if (kort.length > bytte.antall) return false;
  if (!bytte.pålagt.length) return true;
  const krav = [...bytte.pålagt];
  for (const k of kort) {
    if (kløverTre(k) || k.verdi === 'JOKER') return false;
    const indeks = krav.indexOf(k.verdi);
    if (indeks < 0) return false;
    krav.splice(indeks, 1);
  }
  return true;
}

export function pålagteKort(spill: Boms) {
  const hånd = [...spill.hånd];
  return spill.bytte?.pålagt.map(v => hånd.splice(hånd.findIndex(k => !kløverTre(k) && k.verdi === v), 1)[0]) ?? [];
}
