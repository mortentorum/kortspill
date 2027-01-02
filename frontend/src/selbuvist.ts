import type { Kort } from './Kortvisning';
import type { Id } from './rom';

export const lengder = { 10: '1–10', 19: '1–10–1', 20: '1–10–10–1' };
export type Selbuvistregler = { runder: keyof typeof lengder; kortPåPanna: boolean; høyesteBudStarter: boolean };
export const standardSelbuvist: Selbuvistregler = { runder: 20, kortPåPanna: true, høyesteBudStarter: true };

type Utspill = { plass: Id; kort: Kort };
export type Selbuplass = {
  plassId: Id; meldt: number | null; tatt: number; pannekort: Kort | null; sum: number;
  resultater: { meldt: number; tatt: number; poeng: number }[];
};
export type Selbuvist = {
  fase: 'MELDING' | 'SPILL' | 'RUNDE_FERDIG' | 'FERDIG'; giver: Id; påTur: Id | null;
  runde: number; kortPerSpiller: number; regler: Selbuvistregler; trumfkort: Kort; påPanna: boolean;
  plasser: Selbuplass[]; hånd: Kort[]; spillbareKort: string[];
  stikk: Utspill[]; sisteStikk: Utspill[]; sisteVinner: Id | null; vinnere: Id[];
};
