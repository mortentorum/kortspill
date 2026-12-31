import { brukMobil, dobbelttrykk, draMedFinger } from './kortbevegelser';
import { expect, test, type Page } from '@playwright/test';
import { kløverTre, standardBoms } from '../src/boms';
import type { Kort } from '../src/Kortvisning';
import type { Bomsrom, Handling } from '../src/rom';

function følgRom(side: Page) {
  const meldinger: Bomsrom[] = [];
  side.on('websocket', nett => nett.on('framereceived', ramme =>
    meldinger.push(JSON.parse(ramme.payload.toString()))));
  return () => meldinger.at(-1)!;
}

async function opprett(side: Page, navn: string) {
  await side.getByLabel('Ditt navn').fill(navn);
  await side.locator('form .primær').click();
  await side.locator('.venterom').waitFor();
}

async function spillRunde(side: Page, siste: () => Bomsrom) {
  for (let i = 0; i < 60; i++) {
    await expect.poll(() => siste().spill!.fase === 'RUNDE_FERDIG' ||
      siste().spill!.påTur?.id === siste().minPlass.id, { timeout: 15000 }).toBe(true);
    const { spill, steg } = siste();
    if (spill!.fase === 'RUNDE_FERDIG') return;
    const valg = spill!.utspill.find(v => v.verdi) ?? spill!.utspill[0];
    if (!valg) {
      await side.getByRole('button', { name: 'Pass', exact: true }).click();
    } else {
      const kort = spill!.hånd.filter(k => valg.verdi === null ? kløverTre(k) :
        !kløverTre(k) && (k.verdi === valg.verdi || k.verdi === 'JOKER'))
        .sort((a,b) => Number(a.verdi === 'JOKER') - Number(b.verdi === 'JOKER')).slice(0, valg.antall);
      for (const k of kort) {
        const knapp = side.locator('[data-kort="' + k.id + '"]');
        if (await knapp.getAttribute('aria-pressed') !== 'true') await knapp.click();
      }
      if (kort.every(k => k.verdi === 'JOKER')) await side.getByLabel('Jokerverdi').selectOption(valg.verdi!);
      await side.locator('.bomshånd .gull').click();
    }
    await expect.poll(() => siste().steg).not.toBe(steg);
    expect(siste().feil).toBeNull();
  }
  throw new Error('Runden ble ikke ferdig.');
}

test('Boms på mobil med husregler, maskin, to runder og hemmelig kortbytte', async ({ page }) => {
  const siste = følgRom(page);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/');
  await page.getByRole('link', { name: 'Spill Boms' }).click();
  await page.getByLabel('Ditt navn').fill('Kari');
  await page.locator('summary').click();
  await expect(page.getByLabel('Antall jokere')).toHaveValue('0');
  await expect(page.getByRole('switch', { name: /13 kort/ })).toBeChecked();
  await page.getByLabel('Antall jokere').selectOption('3');
  await page.getByLabel('Bytt spill').selectOption('idiot');
  await expect(page.getByRole('switch', { name: /Kortbytte/ })).toBeVisible();
  await page.getByLabel('Bytt spill').selectOption('boms');
  await expect(page.getByLabel('Ditt navn')).toHaveValue('Kari');
  await expect(page.getByLabel('Antall jokere')).toHaveValue('3');
  await page.locator('form .primær').click();
  await page.locator('.venterom summary').click();
  await page.getByRole('switch', { name: /Tre treere/ }).check();
  await page.getByText('Legg til maskinspiller').click();
  await page.getByText('Start spillet').click();
  await expect(page.locator('.bomshånd .kortvalg')).toHaveCount(13);
  expect(siste().spill!.regler).toEqual({ jokere: 3, trettenKort: true, treTreere: true });
  expect(siste().spill!.plasser[1]).not.toHaveProperty('hånd');
  await spillRunde(page, siste);
  await expect(page.locator('.bomstall td')).toHaveText(['1', '0', '0', '1']);
  const boms = siste().spill!.plasser.find(p => p.rolle === 'BOMS')!;
  await page.getByRole('button', { name: 'Neste runde' }).click();
  await expect(page.getByRole('heading', { name: 'Kortbytte' })).toBeVisible();
  const spill = siste().spill!;
  expect(spill.giver).toEqual(boms.plassId);
  const egenRolle = boms.plassId.id === siste().minPlass.id ? 'Boms' : 'President';
  await expect(page.locator('.bomstur .rollemerke')).toHaveText(egenRolle);
  await expect(page.locator('.bomsplass').getByRole('img', {
    name: egenRolle === 'Boms' ? 'President' : 'Boms',
  })).toBeVisible();
  expect(spill.bytte!.antall).toBe(2);
  if (spill.bytte!.pålagt.length) {
    await expect(page.locator('.kortvalg[aria-pressed=true]')).toHaveCount(2);
  } else {
    await page.locator('.kortvalg').nth(0).click();
    await page.locator('.kortvalg').nth(1).click();
  }
  const gitt = await page.locator('.kortvalg[aria-pressed=true]').evaluateAll(valg => valg.map(k => k.getAttribute('data-kort')));
  await page.getByText('Gi 2 kort', { exact: true }).click();
  await expect.poll(() => siste().spill!.fase).toBe('SPILL');
  expect(siste().spill!.hånd.some(k => gitt.includes(k.id))).toBe(false);
  await spillRunde(page, siste);
  await expect(page.locator('.bomsresultat')).toContainText('Runde 2');
  for (const rolle of ['PRESIDENT','BOMS'] as const) {
    expect(siste().spill!.plasser.reduce((sum, p) => sum + (p.resultat[rolle] ?? 0), 0)).toBe(2);
  }
  await page.getByText('Avslutt partiet').click();
  await page.getByText('Start spillet').click();
  await expect(page.locator('.bomsfilt')).toContainText('Runde 1');
  expect(siste().spill!.plasser.every(p => !p.rolle)).toBe(true);
});

test('Boms og Idiot samtidig med invitasjon, romkode, ny fane og gjenoppkobling', async ({ page, browser }) => {
  const siste = følgRom(page);
  await page.goto('/spill/boms');
  await opprett(page, 'Kari');
  const gjest = await browser.newPage();
  const idiot = await page.context().newPage();
  const fane = await page.context().newPage();
  try {
    await gjest.goto('/');
    await gjest.getByLabel('Romkode').fill(siste().kode.toLowerCase());
    await gjest.getByText('Bli med').click();
    await expect(gjest.getByRole('heading', { name: 'Boms' })).toBeVisible();
    await opprett(gjest, 'Ola');
    await page.locator('.venterom summary').click();
    await page.getByRole('switch', { name: /13 kort/ }).uncheck();
    await page.getByLabel('Antall jokere').selectOption('2');
    await page.getByText('Legg til maskinspiller').click();
    await page.getByText('Start spillet').click();
    await expect(gjest.locator('.bomshånd .kortvalg')).toHaveCount(18);
    await page.getByRole('button', { name: 'Rom og spillere' }).click();
    await page.getByText('Sett på pause').click();
    await expect(gjest.locator('.bomstur')).toContainText('Pause');
    await idiot.goto('/spill/idiot');
    await opprett(idiot, 'Kari');
    await idiot.getByText('Legg til maskinspiller').click();
    await idiot.getByText('Start spillet').click();
    await idiot.getByText('Jeg er klar').click();
    await expect(idiot.getByText('Spill kort')).toBeVisible();
    const hånd = siste().spill!.hånd;
    const iFane = følgRom(fane);
    await fane.goto(page.url());
    await expect(fane.locator('.bomstur')).toContainText('Pause');
    expect(iFane().spill!.hånd).toEqual(hånd);
    await page.reload();
    await expect(page.locator('.bomstur')).toContainText('Pause');
    expect(siste().spill!.hånd).toEqual(hånd);
    for (const [side, navn] of [[page, 'Boms'], [gjest, 'Boms'], [fane, 'Boms'], [idiot, 'Idiot']] as const) {
      await side.getByRole('button', { name: 'Regler', exact: true }).click();
      await expect(side.locator('dialog h1')).toHaveText(navn);
    }
  } finally {
    await Promise.all([gjest.close(), idiot.close(), fane.close()]);
  }
});

test('Fire maskiner ved bordet og fire roller i resultatlisten', async ({ page }) => {
  await page.goto('/');
  await page.getByText('Regler for Boms').click();
  await expect(page.locator('.regeltekst h1')).toHaveText('Boms');
  await page.goto('/spill/boms');
  await opprett(page, 'Kari');
  for (let i = 0; i < 4; i++) await page.getByText('Legg til maskinspiller').click();
  await page.getByText('Start spillet').click();
  await expect(page.locator('.bomsplass')).toHaveCount(4);
  await page.getByText('Resultater').click();
  const ikoner = page.locator('.bomstall th[scope=col] img');
  const roller = ['President', 'Visepresident', 'Viseboms', 'Boms'];
  await expect(ikoner).toHaveCount(roller.length);
  await expect(page.locator('.tegnforklaring .rollemerke')).toHaveText(roller);
  for (const [i, rolle] of roller.entries()) {
    await expect(ikoner.nth(i)).toHaveAccessibleName(rolle);
    await ikoner.nth(i).evaluate((bilde: HTMLImageElement) => bilde.decode());
  }
  await expect(page.locator('.bomstall tbody tr')).toHaveCount(5);
});

async function visBomsbord(page: Page) {
  const minPlass = { id: '1' };
  const annen = { id: '2' };
  const regler = { ...standardBoms, jokere: 1 };
  const rom: Bomsrom = {
    kode: 'ABC123', spillId: 'boms', minPlass, vert: minPlass, minId: 'kari', regler, versjon: 1, steg: 'steg',
    meldinger: [], ventende: [], pause: false, feil: null, chatfeil: null, fristMs: null, sisteTrekk: null, bekreftet: null,
    deltakere: [
      { plass: minPlass, deltakerId: 'kari', navn: 'Kari', tilkoblet: true, maskin: false },
      { plass: annen, deltakerId: 'ola', navn: 'Ola', tilkoblet: true, maskin: false },
    ],
    spill: {
      fase: 'SPILL', giver: annen, påTur: minPlass, regler, runde: 1, topp: null,
      sisteUtspill: null, automatiskBoms: null, bytte: null,
      hånd: [{ id: 'joker', sort: null, verdi: 'JOKER' }, { id: 'tre', sort: 'KLØVER', verdi: 'TRE' },
        { id: 'ess', sort: 'SPAR', verdi: 'ESS' }],
      plasser: [minPlass, annen].map(plassId => ({plassId, antallPåHånden: 3, passet: false, venterPåBytte: false,
        plassering: null, rolle: null, resultat: {} })),
      utspill: [{ verdi: null, antall: 1 }, { verdi: 'ESS', antall: 1 }, { verdi: 'TO', antall: 1 },
        { verdi: 'ESS', antall: 2 }],
    },
  };
  const sendt: Handling[] = [];
  let oppdater: () => void;
  await page.route('**/api/rom/ABC123', rute => rute.fulfill({ json: { deltar: true } }));
  await page.routeWebSocket('**/spill', nett => {
    nett.onMessage(melding => sendt.push(JSON.parse(melding.toString())));
    oppdater = () => nett.send(JSON.stringify(rom));
    oppdater();
  });
  await page.goto('/rom/ABC123');
  await page.locator('.bomstur').waitFor();
  return { rom, sendt, oppdater: () => {
    rom.versjon++;
    oppdater();
  } };
}

test('Boms viser hvem sin tur det er for maskin, venn og frakoblet spiller', async ({ page }) => {
  const { rom, oppdater } = await visBomsbord(page);
  const tittel = page.locator('.bomstur h2');
  await expect(tittel).toHaveText('Din tur');
  const spiller = rom.deltakere[1];
  rom.spill!.påTur = spiller.plass;
  rom.spill!.utspill = [];
  spiller.navn = 'Olga';
  spiller.maskin = true;
  spiller.tilkoblet = false;
  oppdater();
  await expect(tittel).toHaveText('Olgas tur');
  await expect(page.locator('.bomsplass.aktiv')).toContainText('Olga');
  await expect(page.getByText('På tur', { exact: true })).toHaveCount(0);
  await expect(page.locator('.hånd.aktiv')).toHaveCount(0);
  spiller.navn = 'Anders';
  spiller.maskin = false;
  spiller.tilkoblet = true;
  oppdater();
  await expect(tittel).toHaveText('Anders’ tur');
  spiller.tilkoblet = false;
  oppdater();
  await expect(tittel).toHaveText('Venter på Anders');
});

test('Kløver 3 gir bare tapsvarsel når kortet spilles sist', async ({ page }) => {
  const { rom, oppdater } = await visBomsbord(page);
  await page.locator('[data-kort=tre]').click();
  await expect(page.getByText('Spill 1 kort')).toBeEnabled();
  await expect(page.getByText('Du får spille ut på nytt.')).toBeVisible();
  rom.steg = 'siste';
  rom.spill!.hånd = rom.spill!.hånd.filter(k => k.id === 'tre');
  rom.spill!.utspill = [{ verdi: null, antall: 1 }];
  oppdater();
  await expect(page.locator('.kortvalg')).toHaveCount(1);
  await page.locator('[data-kort=tre]').click();
  await expect(page.getByText('Bli boms')).toBeVisible();
});

test('Joker alene får valgt verdi og kan også spilles i par med ess', async ({ page }) => {
  const { sendt, oppdater } = await visBomsbord(page);
  await page.locator('[data-kort=joker]').click();
  await expect(page.getByLabel('Jokerverdi')).toHaveValue('TO');
  await page.locator('[data-kort=ess]').click();
  await expect(page.getByLabel('Jokerverdi')).toHaveCount(0);
  await expect(page.getByText('Spill 2 kort')).toBeEnabled();
  oppdater();
  await page.locator('[data-kort=ess]').press('Enter');
  await page.getByLabel('Jokerverdi').selectOption('ESS');
  await page.locator('.bomshånd .gull').click();
  await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['joker'], jokerverdi: 'ESS' }]);
});

test('Dobbeltklikk spiller hele det valgte paret med joker én gang', async ({ page }) => {
  const { sendt } = await visBomsbord(page);
  await page.locator('[data-kort=ess]').click();
  await page.locator('[data-kort=joker]').click();
  await page.locator('[data-kort=ess]').dblclick();
  await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['joker', 'ess'] }]);
  expect(sendt[0]).not.toHaveProperty('jokerverdi');
});

test('Dra valgt joker med angitt verdi til tomt bord', async ({ page }) => {
  const { sendt } = await visBomsbord(page);
  const joker = page.locator('[data-kort=joker]');
  await joker.click();
  await page.getByLabel('Jokerverdi').selectOption('ESS');
  await joker.dragTo(page.locator('.bomsbunke'));
  await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['joker'], jokerverdi: 'ESS' }]);
});

test('Et ufullstendig par kan verken spilles med drag eller dobbeltklikk', async ({ page }) => {
  const { rom, oppdater, sendt } = await visBomsbord(page);
  rom.spill!.topp = { plass: rom.deltakere[1].plass, verdi: 'TI', likePåRad: 2,
    kort: [{ id: 'ti1', verdi: 'TI', sort: 'RUTER' }, { id: 'ti2', verdi: 'TI', sort: 'SPAR' }] };
  rom.spill!.utspill = [{ verdi: 'ESS', antall: 2 }, { verdi: null, antall: 1 }];
  oppdater();
  await expect(page.locator('.utlagte .kort')).toHaveCount(2);
  const ess = page.locator('[data-kort=ess]');
  await ess.dblclick();
  await expect(ess).toHaveAttribute('aria-pressed', 'true');
  await ess.dragTo(page.locator('.bomsbunke'));
  await expect(page.locator('.gull')).toBeDisabled();
  expect(sendt).toHaveLength(0);
  await page.locator('[data-kort=joker]').dragTo(page.locator('.bomsbunke'));
  await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['ess', 'joker'] }]);
});

test('Like kort velges samlet og kan velges bort enkeltvis i Boms', async ({ page }) => {
  const { rom, oppdater, sendt } = await visBomsbord(page);
  rom.spill!.hånd[0] = { id: 'ess2', sort: 'RUTER', verdi: 'ESS' };
  oppdater();
  const andre = page.locator('[data-kort=ess2]');
  await andre.click();
  await expect(page.locator('.hånd [aria-pressed=true]')).toHaveCount(2);
  await page.locator('[data-kort=ess]').click();
  await andre.dblclick();
  await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['ess2'] }]);
});

test.describe('Dra kort i Boms på mobil', () => {
  test.use({ isMobile: true, hasTouch: true, viewport: { width: 320, height: 568 } });

  test('Avbrutt drag beholder utvalget, og nytt drag spiller paret', async ({ page }) => {
    const { sendt } = await visBomsbord(page);
    const ess = page.locator('[data-kort=ess]');
    await ess.tap();
    await page.locator('[data-kort=joker]').tap();
    await draMedFinger(ess, page.locator('.bomsbunke'), true);
    await expect(page.locator('.kortvalg[aria-pressed=true]')).toHaveCount(2);
    expect(sendt).toHaveLength(0);
    await draMedFinger(ess, page.locator('.bomsbunke'));
    await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['joker', 'ess'] }]);
  });
});

const mobilskjermer = [{ width: 320, height: 568 }, { width: 844, height: 390 }];

async function sjekkMobilbord(side: Page) {
  await side.evaluate(() => document.fonts.ready);
  const { width, height } = side.viewportSize()!;
  const mål = await side.evaluate(() => {
    const område = (velger: string) => document.querySelector(velger)!.getBoundingClientRect();
    const plasser = område('.bomsplasser');
    const bunke = område('.bomsbunke');
    const hånd = område('.bomshånd');
    return {
      bredde: document.documentElement.scrollWidth, høyde: document.documentElement.scrollHeight,
      mellomrom: bunke.top - plasser.bottom,
      klaring: Math.max(hånd.top - bunke.bottom, hånd.left - Math.max(plasser.right, bunke.right)),
    };
  });
  expect(mål.bredde).toBeLessThanOrEqual(width);
  expect(mål.høyde).toBeLessThanOrEqual(height);
  expect(mål.mellomrom).toBeGreaterThanOrEqual(0);
  expect(mål.klaring).toBeGreaterThanOrEqual(0);
  await expect(side.getByText('Resultater')).toBeInViewport({ ratio: 1 });
  await expect(side.locator('.hånd')).toBeInViewport({ ratio: 1 });
}

for (const nettlesertype of ['chromium', 'webkit'] as const) {
  test.describe('Mobilbord i Boms i ' + nettlesertype, () => {
    brukMobil(nettlesertype);
    test('Tre kort ligger i vifte og dobbelttrykk spiller kløver 3', async ({ page }) => {
      const { sendt } = await visBomsbord(page);
      const tre = page.locator('.hånd.aktiv.vifte [data-kort=tre]');
      await expect(tre).toHaveCSS('rotate', '7deg');
      await dobbelttrykk(tre);
      await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['tre'] }]);
    });

    test('Fem plasser med lange navn, giver, pass, tur og tre kort i bunken', async ({ page }) => {
      const { rom, oppdater } = await visBomsbord(page);
      const spill = rom.spill!;
      const navn = ['Hanne Kristine Gundersen', 'Ole Andreas Fredriksen', 'Marianne Kristoffersen', 'Kristian Aleksandersen'];
      const roller = ['BOMS', 'PRESIDENT', 'VISEBOMS', 'NØYTRAL'] as const;
      rom.deltakere = [rom.deltakere[0], ...navn.map((navn, i) => ({
        ...rom.deltakere[1], navn, plass: { id: String(i + 2) }, deltakerId: 'spiller' + i,
      }))];
      spill.runde = 2;
      spill.plasser = rom.deltakere.map(({ plass }, i) => ({
        ...spill.plasser[0], plassId: plass, rolle: i ? roller[i - 1] : 'VISEPRESIDENT',
        antallPåHånden: 10 - i, passet: i >= 3,
      }));
      const kort = (verdi: Kort['verdi'], i: number): Kort => verdi === 'JOKER' ?
        { id: 'joker', verdi, sort: null } : { id: verdi + i, verdi, sort: i % 2 ? 'SPAR' : 'HJERTER' };
      spill.hånd = (['FIRE','FEM','SEKS','SJU','ÅTTE','TI','KNEKT','ESS','ESS','JOKER'] as const).map(kort);
      spill.topp = { plass: rom.deltakere[2].plass, verdi: 'NI', likePåRad: 3,
        kort: [kort('NI', 0), kort('NI', 1), { id: 'ni', verdi: 'NI', sort: 'RUTER' }] };
      rom.sisteTrekk = { plass: rom.deltakere[4].plass, type: 'PASS' };
      for (const skjerm of mobilskjermer) {
        await page.setViewportSize(skjerm);
        spill.påTur = spill.giver;
        spill.utspill = [];
        oppdater();
        await expect(page.locator('.bomsplass.aktiv .giver')).toBeVisible();
        await expect(page.locator('.bomsnavn strong')).toHaveText(navn);
        await expect(page.locator('.liten-vifte b')).toHaveText(['9', '8', '7', '6']);
        await expect(page.locator('.bomsplass small').filter({ hasText: 'Pass' })).toHaveCount(2);
        await sjekkMobilbord(page);
        // Chromium kan runde høyden på to tekstlinjer én piksel opp.
        const avkortet = await page.locator('.bomsnavn strong').evaluateAll(felt => felt
          .filter(f => f.scrollHeight > f.clientHeight + 1 || f.scrollWidth > f.clientWidth)
          .map(f => f.textContent));
        expect(avkortet).toEqual([]);
        spill.påTur = rom.minPlass;
        spill.utspill = [{ verdi: 'ESS', antall: 3 }];
        oppdater();
        await expect(page.locator('.utlagte .kort')).toHaveCount(3);
        await expect(page.locator('.handlinger')).toBeInViewport({ ratio: 1 });
        await sjekkMobilbord(page);
      }
      await page.setViewportSize(mobilskjermer[0]);
      spill.fase = 'KORTBYTTE';
      spill.topp = null;
      spill.påTur = null;
      spill.utspill = [];
      spill.plasser.forEach((plass, i) => {
        plass.passet = false;
        plass.venterPåBytte = i > 0 && plass.rolle !== 'NØYTRAL';
      });
      oppdater();
      await expect(page.locator('.bomsbunke')).toContainText('Venter på 3 spillere');
      await expect(page.locator('.bomsplass small').filter({ hasText: 'Velger kort' })).toHaveCount(3);
      await sjekkMobilbord(page);
    });

    test('Full utdeling med tre jokere gir en rullbar hånd på 28 kort', async ({ page }) => {
      const gjest = await page.context().browser()!.newPage({ isMobile: true, hasTouch: true });
      const vertensRom = følgRom(page);
      const gjestensRom = følgRom(gjest);
      await page.goto('/spill/boms');
      await page.locator('summary').click();
      await page.getByLabel('Antall jokere').selectOption('3');
      await page.getByRole('switch', { name: /13 kort/ }).uncheck();
      await opprett(page, 'Kari');
      await gjest.goto(page.url());
      await opprett(gjest, 'Ola');
      await page.getByText('Start spillet').click();
      for (const side of [page, gjest]) await side.locator('.bomshånd').waitFor();
      const hender = [vertensRom().spill!.hånd, gjestensRom().spill!.hånd];
      expect(hender.flat().filter(k => k.verdi === 'JOKER')).toHaveLength(3);
      const først = hender[0].length === 28 ? page : gjest;
      const hånd = først.locator('.hånd.aktiv');
      const kort = hånd.locator('.kortvalg');
      await expect(kort).toHaveCount(28);
      await expect(først.locator('.liten-vifte b')).toHaveText('27');
      for (const skjerm of mobilskjermer) {
        await først.setViewportSize(skjerm);
        await expect(hånd).toHaveClass(/rullbar/);
        await kort.first().scrollIntoViewIfNeeded();
        await expect(kort.first()).toBeInViewport();
        await kort.last().scrollIntoViewIfNeeded();
        await expect(kort.last()).toBeInViewport();
        expect(await hånd.evaluate(rad => rad.scrollLeft)).toBeGreaterThan(0);
        await sjekkMobilbord(først);
      }
      await kort.last().tap();
      await expect(kort.last()).toHaveAttribute('aria-pressed', 'true');
      await expect(først.locator('.handlinger')).toBeInViewport({ ratio: 1 });
      const antall = await hånd.locator('[aria-pressed=true]').count();
      await først.locator('.handlinger .gull').tap();
      await expect(først.locator('.bomshånd .kortvalg')).toHaveCount(28 - antall);
    });
  });
}
