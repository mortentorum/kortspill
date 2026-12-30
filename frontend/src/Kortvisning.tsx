import './Kortvisning.css';

const symboler = { KLØVER: '♣', RUTER: '♦', HJERTER: '♥', SPAR: '♠' };
export const tegn = {
  TO: '2', TRE: '3', FIRE: '4', FEM: '5', SEKS: '6', SJU: '7', ÅTTE: '8',
  NI: '9', TI: '10', KNEKT: 'J', DAME: 'Q', KONGE: 'K', ESS: 'A',
};

type Sort = keyof typeof symboler;
export type Kort = { id: string } & (
  | { verdi: keyof typeof tegn; sort: Sort }
  | { verdi: 'JOKER'; sort: null }
);

interface Kortegenskaper {
  // En skjult plass får ingen opplysninger om kortet som ligger der.
  kort?: Kort;
  fireFarger?: boolean;
  skala?: number;
}

const toFarger = { KLØVER: 'svart', RUTER: 'rød', HJERTER: 'rød', SPAR: 'svart' };
const fireKortfarger = { ...toFarger, KLØVER: 'grønn', RUTER: 'blå' };

export function Kortvisning({ kort, fireFarger = false, skala = 1 }: Kortegenskaper) {
  const stil = { width: 52 * skala, height: 74 * skala, fontSize: 16 * skala };
  if (!kort) {
    return <span role="img" aria-label="Skjult kort" className="kort kort--bakside" style={stil} />;
  }
  if (kort.verdi === 'JOKER') {
    return (
      <span role="img" aria-label="Joker" className="kort kort--forside kort--svart" style={stil}>
        <span className="kort__hjørne kort__hjørne--øverst">★</span>
        <span className="kort__joker">Joker</span>
        <span className="kort__hjørne kort__hjørne--nederst">★</span>
      </span>
    );
  }

  const farge = (fireFarger ? fireKortfarger : toFarger)[kort.sort];
  const lite = skala < 0.72;
  const beskrivelse = (kort.sort + ' ' + kort.verdi).toLocaleLowerCase('nb');
  const merke = (
    <>
      <span className="kort__verdi">{tegn[kort.verdi]}</span>
      <span className="kort__sort">{symboler[kort.sort]}</span>
    </>
  );
  return (
    <span role="img" aria-label={beskrivelse} style={stil}
          className={`kort kort--forside kort--${farge}${lite ? ' kort--lite' : ''}`}>
      {!lite && <span className="kort__hjørne kort__hjørne--øverst">{merke}</span>}
      {!lite && <span className="kort__hjørne kort__hjørne--nederst">{merke}</span>}
      <span className="kort__midt">{lite ? merke : symboler[kort.sort]}</span>
    </span>
  );
}
