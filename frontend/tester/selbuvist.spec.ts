import { expect, test, type Page } from '@playwright/test';
import { brukMobil, dobbelttrykk, draMedFinger } from './kortbevegelser';
import { standardSelbuvist } from '../src/selbuvist';
import type { Handling, Selbuvistrom } from '../src/rom';
import type { Kort } from '../src/Kortvisning';

function følg(side: Page) {
  const svar: Selbuvistrom[] = [];
  side.on('websocket', nett => nett.on('framereceived', ramme => svar.push(JSON.parse(ramme.payload.toString()))));
  return { side, svar, siste: () => svar.at(-1)! };
}

async function inn(side: Page, navn: string) {
  await side.getByLabel('Ditt navn').fill(navn);
  await side.locator('form .primær').click();
  await side.locator('.venterom').waitFor();
}

async function meld(side: Page, bud: number) {
  await side.getByRole('button', { name: String(bud), exact: true }).click();
  await side.getByRole('button', { name: 'Meld ' + bud + ' stikk' }).click();
}

test('Bud holdes skjult i alle meldinger frem til siste bud, også ved gjenoppkobling', async ({ browser, page }) => {
  const bord = [følg(page), følg(await browser.newPage()), følg(await browser.newPage())];
  try {
    await page.goto('/');
    await page.getByRole('link', { name: 'Spill Selbuvist' }).click();
    await inn(page, 'Kari');
    for (const [i, gjest] of bord.slice(1).entries()) {
      await gjest.side.goto(page.url());
      await inn(gjest.side, i === 0 ? 'Ola' : 'Per');
    }
    await page.getByText('Start spillet').click();
    await Promise.all(bord.map(p => p.side.locator('.budvalg').waitFor()));
    const start = bord[0].siste().spill!;
    const giver = start.plasser.findIndex(p => p.plassId.id === start.giver.id);
    const steg = bord[2].siste().steg;
    await meld(page, 1);
    await meld(bord[1].side, 0);
    await bord[1].side.getByText('Du har meldt 0 stikk').waitFor();
    await page.reload();
    await page.getByText('Du har meldt 1 stikk').waitFor();
    expect(bord[2].siste().steg).toBe(steg);
    await meld(bord[2].side, 0);
    for (const [i, p] of bord.entries()) {
      await expect.poll(() => p.siste().spill?.fase).toBe('SPILL');
      const før = p.svar.filter(r => r.spill?.fase === 'MELDING');
      expect(før.length).toBeGreaterThan(1);
      for (const r of før) {
        expect(r.sisteTrekk).toBeNull();
        expect(r.spill!.påTur).toBeNull();
        expect(r.spill!.plasser.filter((_, n) => n !== i).map(q => q.meldt)).toEqual([null, null]);
        expect(r.spill).not.toHaveProperty('sumBud');
      }
      expect(p.siste().spill!.plasser.map(q => q.meldt)).toEqual([1, 0, 0]);
      expect(p.siste().spill!.påTur).toEqual(bord[0].siste().minPlass);
      expect(p.siste().spill!.hånd).toHaveLength(1);
      for (const annen of bord.filter(a => a !== p)) {
        expect(JSON.stringify(p.svar)).not.toContain(annen.siste().spill!.hånd[0].id);
      }
    }
    await expect(page.locator('.selbuhånd .turtekst > span')).toHaveText('Spill hvilket kort du vil.');
    await page.locator('.kortvalg').press('Enter');
    await page.getByRole('button', { name: 'Spill kort' }).press('Enter');
    await bord[1].side.locator('.kortvalg:enabled').dblclick();
    await bord[2].side.locator('.kortvalg:enabled').click();
    await bord[2].side.getByText('Spill kort', { exact: true }).click();
    await expect(page.locator('.selbupoeng tbody tr')).toHaveCount(3);
    await page.getByText('Neste runde').click();
    await expect(page.locator('.kortvalg')).toHaveCount(2);
    expect(bord[0].siste().spill!.plasser.map(q => q.meldt)).toEqual([null, null, null]);
    expect(bord[0].siste().spill!.giver).toEqual(start.plasser[(giver + 1) % 3].plassId);
  } finally {
    await Promise.all(bord.slice(1).map(p => p.side.close()));
  }
});

test('Husregler, maskin og spillbytte med samme rom', async ({ page }) => {
  const { siste } = følg(page);
  await page.goto('/spilleregler/selbuvist');
  await expect(page.getByRole('heading', { name: 'Kortet på panna' })).toBeVisible();
  await page.goto('/spill/selbuvist');
  await page.locator('summary').click();
  await expect(page.getByLabel('Lengde')).toHaveValue('20');
  await page.getByLabel('Lengde').selectOption('10');
  await expect(page.getByRole('switch', { name: /Kortet på panna/ })).toHaveCount(0);
  await page.getByRole('switch', { name: /Høyeste bud/ }).uncheck();
  await inn(page, 'Kari');
  await page.getByText('Legg til maskinspiller').click();
  await page.getByText('Start spillet').click();
  await meld(page, 0);
  await page.locator('.kortvalg:enabled').dblclick();
  await page.getByText('Neste runde').click();
  await expect(page.locator('.kortvalg')).toHaveCount(2);
  await page.getByLabel('Rom og spillere').click();
  await page.getByText('Avslutt partiet', { exact: true }).click();
  await page.getByText('Bekreft avslutning').click();
  for (const navn of ['Idiot', 'Selbuvist']) {
    await page.getByRole('button', { name: 'Bytt spill' }).click();
    await page.getByText('Bytt til ' + navn).click();
    await expect(page.locator('.romspill')).toContainText(navn);
    await expect(page.locator('.selbubord')).toHaveCount(0);
  }
  expect(siste().regler).toEqual({ ...standardSelbuvist, runder: 10, høyesteBudStarter: false });
});

async function visBord(page: Page, { håndsort = 'SPAR', maskiner = false }: {
  håndsort?: 'SPAR' | 'HJERTER'; maskiner?: boolean;
} = {}) {
  const navn = maskiner ? ['Kari', 'Anna', 'Alfred', 'Olga'] :
    ['Kari', 'Ole Andreas Fredriksen', 'Hanne Kristine Gundersen', 'Marianne Kristoffersen', 'Kristian Aleksandersen'];
  const deltakere = navn.map((navn, i) => ({
    navn, plass: { id: String(i) }, deltakerId: String(i), maskin: maskiner && i > 0, tilkoblet: true,
  }));
  const minPlass = deltakere[0].plass;
  const hånd = (['TO','TRE','FIRE','FEM','SEKS','SJU','ÅTTE','TI','KNEKT','ESS'] as const)
    .map((verdi, i): Kort => ({ id: String(i), verdi, sort: håndsort }));
  const regler = standardSelbuvist;
  const rom: Selbuvistrom = {
    kode: 'ABC123', spillId: 'selbuvist', minPlass, vert: minPlass, minId: '0', regler, versjon: 1, steg: 'steg',
    meldinger: [], ventende: [], pause: false, feil: null, chatfeil: null, fristMs: null, sisteTrekk: null, bekreftet: null,
    deltakere, spill: {
      fase: 'MELDING', giver: deltakere[2].plass, påTur: null, regler, runde: 10, kortPerSpiller: 10,
      trumfkort: { id: 't', sort: 'RUTER', verdi: 'DAME' }, påPanna: false,
      plasser: deltakere.map(d => ({ plassId: d.plass, meldt: null, tatt: 0, pannekort: null, sum: 0, resultater: [] })),
      hånd, spillbareKort: [], stikk: [], sisteStikk: [], sisteVinner: null, vinnere: [],
    },
  };
  const sendt: Handling[] = [];
  let oppdater: () => void;
  await page.route('**/api/rom/ABC123', rute => rute.fulfill({ json: { deltar: true } }));
  await page.routeWebSocket('**/spill', nett => {
    nett.onMessage(m => sendt.push(JSON.parse(m.toString())));
    oppdater = () => nett.send(JSON.stringify(rom));
    oppdater();
  });
  await page.goto('/rom/ABC123');
  await page.locator('.budvalg').waitFor();
  return { sendt, spill: () => {
    const spill = rom.spill!;
    spill.fase = 'SPILL';
    spill.påTur = minPlass;
    spill.plasser.forEach(p => p.meldt = 2);
    spill.spillbareKort = hånd.map(k => k.id);
    spill.stikk = deltakere.slice(1).map((d, i) => ({
      plass: d.plass, kort: { id: 's' + i, verdi: 'KONGE', sort: (['SPAR','HJERTER','KLØVER','RUTER'] as const)[i] },
    }));
    rom.steg = 'spill';
    oppdater();
  } };
}

test('Hjelpen forklarer hvorfor spilleren kan kaste fritt når spar mangler', async ({ page }) => {
  const { spill } = await visBord(page, { håndsort: 'HJERTER' });
  spill();
  await expect(page.locator('.selbuhånd .turtekst')).toContainText('Du har ingen spar. Spill hvilket kort du vil.');
});

async function kontrollerPlasser(page: Page) {
  const { stikk, plasser, trumf } = await page.locator('.selbufilt').evaluate(bord => {
    function mål(element: Element) {
      const { left, right, top, bottom } = element.getBoundingClientRect();
      return { left, right, top, bottom };
    }
    return {
      stikk: mål(bord.querySelector('.selbustikk')!),
      plasser: Array.from(bord.querySelectorAll('.selbuplass'), mål),
      trumf: mål(bord.querySelector('.selbutrumf .kort')!),
    };
  });
  expect(plasser[0].right).toBeLessThan(stikk.left);
  expect(plasser.at(-1)!.left).toBeGreaterThan(stikk.right);
  for (const plass of plasser.slice(1, -1)) expect(plass.bottom).toBeLessThanOrEqual(stikk.top);
  if (plasser.length === 4) expect(plasser[1].right).toBeLessThan(plasser[2].left);
  expect(trumf.top).toBeGreaterThan(stikk.bottom);
}

for (const nettleser of ['chromium', 'webkit'] as const) {
  test.describe('Selbuvist på mobil i ' + nettleser, () => {
    brukMobil(nettleser);
    test('Tre maskinspillere sitter med klokken og har kortet over navnet', async ({ page }) => {
      await page.setViewportSize({ width: 393, height: 735 });
      const { spill } = await visBord(page, { maskiner: true });
      await page.evaluate(() => document.fonts.ready);
      await expect(page.locator('.selbuplass strong')).toHaveText(['Anna', 'Alfred', 'Olga']);
      await kontrollerPlasser(page);
      for (const plass of await page.locator('.selbuplass').all()) {
        const kort = (await plass.locator('.kort').boundingBox())!;
        const navn = (await plass.locator('div').boundingBox())!;
        expect(kort.y + kort.height).toBeLessThanOrEqual(navn.y);
        expect(kort.x + kort.width / 2).toBeCloseTo(navn.x + navn.width / 2, 0);
      }
      spill();
      await expect(page.locator('.selbuplass small')).toHaveCount(3);
      await kontrollerPlasser(page);
      await expect(page.getByRole('button', { name: 'Siste stikk' })).toBeDisabled();
      await expect(page.locator('.gull')).toBeInViewport({ ratio: 1 });
    });
    test('Fem spillere, ti kort og dobbelttrykk', async ({ page }) => {
      const { spill, sendt } = await visBord(page);
      async function kontrollerBord() {
        for (const [width, height] of [[320,568],[844,390],[1280,800]]) {
          await page.setViewportSize({ width, height });
          await page.evaluate(() => document.fonts.ready);
          const mål = await page.evaluate(() => [document.documentElement.scrollWidth, document.documentElement.scrollHeight]);
          expect(mål[0]).toBeLessThanOrEqual(width);
          expect(mål[1]).toBeLessThanOrEqual(height);
          if (width < 1000) await kontrollerPlasser(page);
          await expect(page.locator('.selbutrumf')).toBeInViewport({ ratio: 1 });
          await expect(page.locator('.gull')).toBeInViewport({ ratio: 1 });
        }
      }
      await kontrollerBord();
      await expect(page.getByText('Utspill', { exact: true })).toHaveCount(0);
      await page.getByLabel('Fire kortfarger').click();
      spill();
      await expect(page.locator('.selbukort .kort')).toHaveCount(4);
      await expect(page.getByText('Utspill', { exact: true })).toHaveCount(1);
      await expect(page.locator('.selbukort > div').first().getByText('Utspill')).toBeVisible();
      await expect(page.locator('.selbuhånd .turtekst')).toContainText('Følg spar.');
      await kontrollerBord();
      await page.setViewportSize({ width: 390, height: 844 });
      await dobbelttrykk(page.locator('.kortvalg').first());
      await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['0'] }]);
    });
    if (nettleser === 'chromium') test('Behold valg ved avbrutt drag og spill ett kort på stikket', async ({ page }) => {
      const { spill, sendt } = await visBord(page);
      spill();
      const kort = page.locator('.kortvalg:enabled').first();
      const stikk = page.locator('.selbustikk');
      await kort.tap();
      await draMedFinger(kort, stikk, true);
      await page.getByLabel('Regler', { exact: true }).click();
      await page.getByLabel('Lukk', { exact: true }).click();
      await expect(kort).toHaveAttribute('aria-pressed', 'true');
      expect(sendt).toHaveLength(0);
      await draMedFinger(kort, stikk);
      await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['0'] }]);
    });
  });
}

test('Et helt parti med to spillere, to tiere, kortet på panna og omspill', async ({ page, browser }) => {
  const bord = [følg(page), følg(await browser.newPage())];
  const gjest = bord[1].side;
  try {
    await page.goto('/spill/selbuvist');
    await inn(page, 'Kari');
    await gjest.goto(page.url());
    await inn(gjest, 'Ola');
    await page.getByText('Start spillet').click();
    for (let runde = 1; runde <= 20; runde++) {
      const antall = runde <= 10 ? runde : 21 - runde;
      for (const p of bord) {
        await p.side.locator('.budvalg').waitFor();
        await expect(p.side.getByRole('button', { name: 'Siste stikk' })).toBeDisabled();
        const spill = p.siste().spill!;
        expect(spill.runde).toBe(runde);
        expect(spill.kortPerSpiller).toBe(antall);
        expect(spill.hånd).toHaveLength(runde === 20 ? 0 : antall);
        if (runde === 20) {
          expect(spill.påPanna).toBe(true);
          expect(spill.spillbareKort).toEqual([]);
          expect(spill.plasser.find(q => q.plassId.id === p.siste().minPlass.id)!.pannekort).toBeNull();
          await expect(p.side.locator('.selbuplass .kort--forside')).toHaveCount(1);
          await expect(p.side.locator('.pannekort .kort--bakside')).toHaveCount(1);
        }
      }
      await Promise.all(bord.map(p => meld(p.side, 0)));
      for (const p of bord) {
        await p.side.locator('.selbuplass small').waitFor();
        if (runde === 20) {
          const kort = p.siste().spill!.hånd[0];
          const skjult = p.svar.filter(r => r.spill?.påPanna);
          expect(JSON.stringify(skjult)).not.toContain(kort.id);
          const andre = p.side === page ? bord[1] : bord[0];
          expect(andre.svar.find(r => r.spill?.påPanna)!.spill!.plasser.map(q => q.pannekort)).toContainEqual(kort);
        }
      }
      // Spill første lovlige kort på hver tur, uansett hvilken hånd som ble delt ut.
      await Promise.all(bord.map(async p => {
        for (let i = 0; i < antall; i++) {
          await p.side.locator('.kortvalg:enabled').first().evaluate((knapp: HTMLButtonElement) => knapp.click());
          if (runde === 2 && i === 1) {
            const rom = p.siste();
            const spill = rom.spill!;
            const vinner = rom.deltakere.find(d => d.plass.id === spill.sisteVinner!.id)!;
            const navn = vinner.plass.id === rom.minPlass.id ? 'Du' : vinner.navn;
            await p.side.getByRole('button', { name: 'Siste stikk' }).click();
            const panel = p.side.getByRole('dialog', { name: 'Siste stikk' });
            await expect(panel).toContainText(navn + ' tok stikket.');
            await expect(panel.locator('.selbukort > div').first().getByText('Utspill')).toBeVisible();
            const kort = await panel.locator('.kort').evaluateAll(kort => kort.map(k => k.getAttribute('aria-label')));
            expect(kort).toEqual(spill.sisteStikk.map(({ kort }) => (kort.sort + ' ' + kort.verdi).toLowerCase()));
            await p.side.keyboard.press('Escape');
            await expect(panel).toHaveCount(0);
            await expect(p.side.locator('.kortvalg[aria-pressed=true]')).toHaveCount(1);
          }
          await p.side.locator('.handlinger .gull:enabled').evaluate((knapp: HTMLButtonElement) => knapp.click());
        }
      }));
      await expect(page.locator('.selburesultat .selbukort .kort')).toHaveCount(2);
      await expect(page.locator('.selburesultat .utspillsmerke')).toHaveText('Utspill');
      if (runde < 20) await page.getByText('Neste runde').click();
    }
    await expect(page.getByText('Partiet er over')).toBeVisible();
    const slutt = bord[0].siste().spill!;
    expect(slutt.fase).toBe('FERDIG');
    expect(slutt.vinnere.length).toBeGreaterThan(0);
    await page.getByText('Alle runder').click();
    await expect(page.locator('.selbuark table')).toHaveCount(20);
    await page.keyboard.press('Escape');
    await page.getByText('Spill igjen').click();
    await page.locator('.budvalg').waitFor();
    expect(bord[0].siste().spill!.plasser.map(p => p.sum)).toEqual([0,0]);
  } finally {
    await gjest.close();
  }
});
