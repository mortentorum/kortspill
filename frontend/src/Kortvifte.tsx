/** Toeren, esset og tieren går igjen i reglene for Idiot. */
export function Kortvifte() {
  return <svg className="kortvifte" viewBox="0 0 460 300" aria-hidden>
    <defs>
      <linearGradient id="papir" x2=".8" y2="1">
        <stop stopColor="#fffef5"/><stop offset="1" stopColor="#eadfc4"/>
      </linearGradient>
      <g id="ark"><rect x="-75" y="-108" width="150" height="216" rx="11" fill="url(#papir)"/>
        <rect x="-70" y="-103" width="140" height="206" rx="8" stroke="#c9aa72" fill="none"/></g>
      <path id="spar" d="M0-45C-10-30-43-14-43 9C-43 31-19 38-5 19Q-7 36-19 43H19Q7 36 5 19C19 38 43 31 43 9C43-14 10-30 0-45Z"/>
      <path id="hjerte" d="M0 41C-10 27-43 9-43-15C-43-40-14-48 0-27C14-48 43-40 43-15C43 9 10 27 0 41Z"/>
      <g id="kløver"><circle cy="-22" r="21"/><circle cx="-21" cy="9" r="21"/>
        <circle cx="21" cy="9" r="21"/><path d="M-4 0Q-3 34-18 42H18Q3 34 4 0Z"/></g>
      <path id="glimt" d="M0-16Q1-1 11 0Q1 1 0 16Q-1 1-11 0Q-1-1 0-16Z"/>
      <g id="merke"><text x="-54" y="-73">A</text><use href="#spar" transform="translate(-54 -56) scale(.22)"/></g>
      <g id="pynt"><path d="M-42-73Q0-88 42-73M-36-69Q0-81 36-69" fill="none" stroke="#bc934a"/>
        <use href="#glimt" transform="translate(0 -78) scale(.48)" fill="#bc934a"/></g>
    </defs>
    <g fill="#ecc477">
      {[[49,118,1],[93,49,.55],[145,35,.37],[319,36,.55],[408,94,.76],[427,148,.35],[25,178,.4]].map(([x,y,s]) =>
        <use key={x} href="#glimt" transform={'translate('+x+' '+y+') scale('+s+')'}/>)}
    </g>
    <g fontFamily="Georgia,serif" fontSize="32" fontWeight="bold" textAnchor="middle" fill="#13392f">
      <g className="viftekort" transform="translate(160 172) rotate(-24)">
        <use href="#ark"/><text x="-54" y="-73">2</text>
        <use href="#kløver" transform="translate(-54 -56) scale(.22)"/>
        <use href="#kløver" transform="translate(0 -47) scale(.55)"/>
        <use href="#kløver" transform="translate(0 47) scale(-.55)"/>
        <g transform="rotate(180)"><text x="-54" y="-73">2</text><use href="#kløver" transform="translate(-54 -56) scale(.22)"/></g>
      </g>
      <g className="viftekort" fill="#b3332b" transform="translate(300 172) rotate(24)">
        <use href="#ark"/><text x="50" y="-73" fontSize="29" letterSpacing="-2">10</text>
        <use href="#hjerte" transform="translate(50 -56) scale(.22)"/>
        {[-66,-22,22,66].flatMap(y => [-23,23].map(x =>
          <use key={x+','+y} href="#hjerte" transform={'translate('+x+' '+y+') scale('+(y>0?-.31:.31)+')'}/>))}
        <use href="#hjerte" transform="translate(0 -44) scale(.31)"/>
        <use href="#hjerte" transform="translate(0 44) scale(-.31)"/>
      </g>
      <g className="viftekort" transform="translate(230 135)">
        <use href="#ark"/><use href="#merke"/><use href="#merke" transform="rotate(180)"/>
        <use href="#pynt"/><use href="#pynt" transform="rotate(180)"/>
        <ellipse rx="56" ry="63" fill="none" stroke="#c7a466" strokeDasharray="1 4" strokeWidth="2"/>
        <use href="#spar" transform="scale(1.12)" />
        <use href="#spar" transform="scale(.92)" stroke="#d8b269" fill="none" strokeWidth="1.3"/>
        <g fill="#e4ba69"><use href="#glimt" transform="scale(1.3)"/>
          <use href="#glimt" transform="translate(22 10) scale(.42)"/>
          <use href="#glimt" transform="translate(-22 10) scale(.42)"/></g>
      </g>
    </g>
  </svg>;
}
