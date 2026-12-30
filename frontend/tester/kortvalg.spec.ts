import { expect, test, type Locator, type Page } from '@playwright/test';
import type { Kort } from '../src/Kortvisning';
import type { Handling, Idiotrom as Rom } from '../src/rom';

const sorter = ['KLØVER', 'RUTER', 'HJERTER', 'SPAR'] as const;
const storHånd: Kort[] = (['TRE', 'FIRE', 'FEM', 'SEKS', 'SJU'] as const).flatMap(verdi =>
  sorter.map(sort => ({ id: sort + verdi, sort, verdi })));

const femmere = storHånd.slice(9, 11);

async function visKort(side: Page, hånd: Kort[], åpne: Kort[] = [], situasjon: 'spill' | 'bytte' | 'to ess' | 'kombinert' = 'spill',
                       motspiller?: string) {
  const bytte = situasjon === 'bytte';
  const toEss = situasjon === 'to ess';
  const minPlass = { id: '1' };
  const annen = { id: '2' };
  const regler = { kortbytte: bytte, sjanse: true, frivilligOpptak: true, fireLike: true, spillViderePåToer: false };
  const skjulte = !hånd.length && !åpne.length;
  const rom: Rom = {
    kode: 'ABC123', spillId: 'idiot', minPlass, vert: minPlass, minId: 'kari', regler, versjon: 1, steg: 'steg',
    meldinger: [], ventende: [], pause: false, feil: null, chatfeil: null, fristMs: null,
    sisteTrekk: null, bekreftet: null,
    deltakere: [
      { plass: minPlass, deltakerId: 'kari', navn: 'Kari', tilkoblet: true, maskin: false },
      { plass: annen, deltakerId: 'ola', navn: motspiller ?? 'Ola', tilkoblet: true, maskin: false },
    ],
    spill: {
      fase: bytte ? 'KORTBYTTE' : 'SPILL', giver: annen, påTur: bytte ? null : motspiller ? annen : minPlass, regler,
      hånd, plasseringer: [], antallITrekkbunken: 0, antallIKastebunken: toEss ? 2 : 0,
      øversteKort: toEss ? { id: 'SPARESS', sort: 'SPAR', verdi: 'ESS' } : null, likePåRad: toEss ? 2 : 0,
      plasser: [
        { plassId: minPlass, klar: !bytte, antallPåHånden: hånd.length,
          åpne: Object.fromEntries(åpne.map((kort, i) => [i + (toEss ? 2 : 1), kort])), skjultePosisjoner: [1, 2, 3] },
        { plassId: annen, klar: !bytte, antallPåHånden: 3, åpne: {}, skjultePosisjoner: [1, 2, 3] },
      ],
      valg: { kanBytte: bytte, kanMeldeKlar: bytte, kanSjanse: false, kanTaInn: toEss, måSpilleVidere: false,
        bordkortTilOpptak: toEss ? åpne.map(k => k.id) : [],
        kanSnu: skjulte ? [1, 2, 3] : [], spillbareKort: bytte || toEss ? [] : (situasjon === 'kombinert' ? [...hånd, ...åpne] : hånd.length ? hånd : åpne).map(k => k.id) },
    },
  };
  const sendt: Handling[] = [];
  await side.route('**/api/rom/ABC123', rute => rute.fulfill({ json: { deltar: true } }));
  await side.routeWebSocket('**/spill', nett => {
    nett.onMessage(melding => sendt.push(JSON.parse(melding.toString())));
    nett.send(JSON.stringify(rom));
  });
  await side.goto('/rom/ABC123');
  await side.locator('.spillebord').waitFor();
  return sendt;
}

async function draMedFinger(fra: Locator, til: Locator, avbryt = false) {
  const økt = await fra.page().context().newCDPSession(fra.page());
  const a = (await fra.boundingBox())!;
  const b = (await til.boundingBox())!;
  const punkt = (andel: number) => ({
    x: (a.x + a.width / 2) * (1 - andel) + (b.x + b.width / 2) * andel,
    y: (a.y + a.height / 2) * (1 - andel) + (b.y + b.height / 2) * andel,
  });
  await økt.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [punkt(0)] });
  for (let i = 1; i <= 8; i++) {
    await økt.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [punkt(i / 8)] });
  }
  await økt.send('Input.dispatchTouchEvent', { type: avbryt ? 'touchCancel' : 'touchEnd', touchPoints: [] });
  await økt.detach();
}

test.describe('Kortvalg på mobil', () => {
  test.use({ isMobile: true, hasTouch: true, viewport: { width: 320, height: 568 } });

  for (const [navn, tekst] of [['Alfred', 'Alfreds tur'], ['Anders', 'Anders’ tur']]) {
    test(tekst + ' gir ramme bare rundt motspilleren', async ({ page }) => {
      await visKort(page, [], [], 'spill', navn);
      await expect(page.locator('.turtekst h2')).toHaveText(tekst);
      await expect(page.locator('.motspiller.aktiv')).toHaveCount(1);
      await expect(page.locator('.eget .aktiv')).toHaveCount(0);
    });
  }

  test('Sidelengs sveip ruller hånden, løft mot kast spiller kortene', async ({ page }) => {
    const sendt = await visKort(page, storHånd);
    const hånd = page.locator('.hånd');
    const kort = hånd.locator('button');
    // Vent på at treghetsrullingen er ferdig før vi måler hvor neste kort ligger.
    await hånd.evaluate(rad => rad.addEventListener('scrollend', () => rad.setAttribute('data-rullet', 'ja'), { once: true }));
    await draMedFinger(kort.nth(5), kort.nth(1));
    await expect(hånd).toHaveAttribute('data-rullet', 'ja');
    await expect.poll(() => hånd.evaluate(rad => rad.scrollLeft)).toBeGreaterThan(0);
    await expect(page.locator('[aria-pressed=true].kortvalg')).toHaveCount(0);
    expect(sendt).toHaveLength(0);
    await hånd.evaluate(rad => { rad.scrollLeft = 0; });
    await draMedFinger(kort.nth(3), page.locator('.kast'));
    await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: storHånd.slice(0, 4).map(k => k.id) }]);
  });

  test('Slipp utenfor kast og avbrutt drag lar valgt gruppe være i fred', async ({ page }) => {
    const sendt = await visKort(page, storHånd.slice(0, 3));
    const kort = page.locator('.hånd button');
    await kort.first().tap();
    await kort.last().tap();
    await draMedFinger(kort.first(), page.locator('.egenplass'));
    await draMedFinger(kort.first(), page.locator('.bunke:not(.kast)'));
    await draMedFinger(kort.first(), page.locator('.kast'), true);
    await expect(page.locator('.drakort')).toHaveCount(0);
    await expect(page.locator('.kortvalg[aria-pressed=true]')).toHaveCount(2);
    expect(sendt).toHaveLength(0);
    await draMedFinger(kort.first(), page.locator('.kast'));
    await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['KLØVERTRE', 'RUTERTRE'] }]);
  });

  test('Dra et skjult kort til kast sender bare posisjonen', async ({ page }) => {
    const sendt = await visKort(page, []);
    await draMedFinger(page.locator('.egenplass button').last(), page.locator('.kast'));
    await expect.poll(() => sendt).toMatchObject([{ type: 'SNU', posisjon: 3 }]);
    expect(sendt[0]).not.toHaveProperty('kort');
  });

  for (const vei of ['til bordet', 'til hånden', 'på bordet']) {
    test('Dra kort ' + vei + ' før start', async ({ page }) => {
      await page.setViewportSize({ width: 568, height: 320 });
      const sendt = await visKort(page, storHånd.slice(0, 3), storHånd.slice(4, 7), 'bytte');
      const hånd = page.locator('.hånd button').first();
      const bord = page.locator('.egenplass button');
      if (vei === 'på bordet') {
        await draMedFinger(bord.first(), bord.last());
        await expect.poll(() => sendt).toMatchObject([{ type: 'FLYTT_BORDKORT', kort: ['KLØVERFIRE'], posisjon: 3 }]);
      } else {
        if (vei === 'til hånden') await draMedFinger(bord.last(), hånd);
        else await draMedFinger(hånd, bord.last());
        await expect.poll(() => sendt).toMatchObject([{ type: 'BYTT', kort: ['KLØVERTRE'], posisjon: 3 }]);
      }
    });
  }

  test('Ett trykk velger alle like blant 20 kort, og hvert kort kan velges bort', async ({ page }) => {
    const sendt = await visKort(page, storHånd);
    await expect(page.locator('.hånd.aktiv')).toBeInViewport();
    const kort = page.locator('.hånd button');
    await kort.nth(8).tap();
    await expect(page.locator('.hånd [aria-pressed=true]')).toHaveCount(4);
    await kort.nth(9).tap();
    await expect(kort.nth(9)).toHaveAttribute('aria-pressed', 'false');
    await kort.nth(10).tap();
    await page.getByRole('button', { name: 'Spill 2 kort' }).tap();
    await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['KLØVERFEM', 'SPARFEM'] }]);
  });

  test('Bordkort krever alle de siste håndkortene, og kan velges bort enkeltvis', async ({ page }) => {
    const sendt = await visKort(page, storHånd.slice(0, 2), storHånd.slice(2, 4), 'kombinert');
    const hånd = page.locator('.hånd button');
    const bord = page.locator('.egenplass button');
    const valgt = page.locator('.kortvalg[aria-pressed=true]');
    await hånd.first().tap();
    await expect(valgt).toHaveCount(4);
    await hånd.last().tap();
    await expect(valgt).toHaveCount(1);
    await bord.first().tap();
    await expect(valgt).toHaveCount(3);
    await page.getByRole('button', { name: 'Spill 3 kort' }).tap();
    await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: storHånd.slice(0, 3).map(k => k.id) }]);
  });

  test('Ny verdi erstatter utvalget, også for åpne bordkort', async ({ page }) => {
    await visKort(page, [], [storHånd[0], storHånd[4], storHånd[1]]);
    const kort = page.locator('.egenplass button');
    await expect(page.locator('.egenplass.aktiv')).toBeInViewport();
    await kort.nth(1).tap();
    await kort.first().tap();
    await expect(kort.nth(1)).toHaveAttribute('aria-pressed', 'false');
    await expect(page.locator('.egenplass [aria-pressed=true]')).toHaveCount(2);
  });

  for (const antall of [0, 1, 2]) {
    test(`Ta inn to ess med ${antall} ${antall === 1 ? 'åpen femmer' : 'åpne femmere'}`, async ({ page }) => {
      const sendt = await visKort(page, [], femmere, 'to ess');
      await expect(page.getByRole('button', { name: 'Skjult kort 1' })).toBeDisabled();
      if (!antall) {
        await page.getByRole('button', { name: 'Ta inn', exact: true }).tap();
        await expect.poll(() => sendt).toMatchObject([{ type: 'TA_INN' }]);
        return;
      }
      const kort = page.locator('.egenplass button:enabled');
      await kort.first().tap();
      await expect(page.getByRole('button', { name: 'Bare bunken' })).toBeEnabled();
      if (antall === 1) await kort.nth(1).tap();
      const knapp = page.getByRole('button', { name: `Ta inn med ${antall} kort` });
      await expect(knapp).toBeInViewport();
      await knapp.tap();
      await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: femmere.slice(0, antall).map(k => k.id) }]);
    });
  }

  test('Bare bunken lar valgte femmere ligge på bordet', async ({ page }) => {
    const sendt = await visKort(page, [], femmere, 'to ess');
    await page.locator('.egenplass button').last().tap();
    await page.getByRole('button', { name: 'Bare bunken' }).tap();
    await expect.poll(() => sendt).toMatchObject([{ type: 'TA_INN' }]);
  });

  test('Kortbytte velger bare ett håndkort og én plass selv med like kort', async ({ page }) => {
    await visKort(page, storHånd.slice(0, 3), storHånd.slice(4, 7), 'bytte');
    const kort = page.locator('.hånd button');
    const [venstre, midten, høyre] = await kort.evaluateAll(knapper => knapper.map(k => k.getBoundingClientRect().y));
    expect(venstre).toBeGreaterThan(midten);
    expect(høyre).toBeGreaterThan(midten);
    await kort.first().tap();
    await page.setViewportSize({ width: 568, height: 320 });
    await expect(kort.first()).toHaveAttribute('aria-pressed', 'true');
    await page.locator('.egenplass button').first().tap();
    await expect(page.locator('.kortvalg[aria-pressed=true]')).toHaveCount(2);
    await expect(page.getByRole('button', { name: 'Bytt kort' })).toBeEnabled();
  });
});

test('Mus kan dra siste håndkort og like åpne kort til kast samtidig', async ({ page }) => {
  const sendt = await visKort(page, [storHånd[0]], storHånd.slice(1, 3), 'kombinert');
  await page.locator('.egenplass button').first().dragTo(page.locator('.kast'));
  await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: storHånd.slice(0, 3).map(k => k.id) }]);
});

test('Dobbeltklikk på et valgt bordkort spiller det tilpassede utvalget én gang', async ({ page }) => {
  const sendt = await visKort(page, [], storHånd.slice(0, 3));
  const kort = page.locator('.egenplass button');
  await kort.first().click();
  await kort.nth(1).click();
  await kort.last().dblclick();
  await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['KLØVERTRE', 'HJERTERTRE'] }]);
});

test('Raske tastetrykk velger og velger bort uten å spille', async ({ page }) => {
  const sendt = await visKort(page, [storHånd[0]]);
  const kort = page.locator('.hånd button');
  await kort.press('Enter');
  await kort.press('Enter');
  await expect(kort).toHaveAttribute('aria-pressed', 'false');
  expect(sendt).toHaveLength(0);
});

async function dobbelttrykk(kort: Locator) {
  const { x, y } = (await kort.boundingBox())!;
  // Trykk på samme sted mens kortet løftes.
  await kort.page().touchscreen.tap(x + 20, y + 30);
  await kort.page().touchscreen.tap(x + 20, y + 30);
}

for (const nettlesertype of ['chromium', 'webkit'] as const) {
  test.describe('Kortbevegelser i ' + nettlesertype, () => {
    test.use({
      page: async ({ playwright, baseURL }, bruk) => {
        const nettleser = await playwright[nettlesertype].launch();
        try {
          await bruk(await nettleser.newPage({ baseURL, isMobile: true, hasTouch: true,
            viewport: { width: 390, height: 844 } }));
        } finally {
          await nettleser.close();
        }
      },
    });

    test('Et åpent kort kan dras til kastebunken', async ({ page }) => {
      const sendt = await visKort(page, [], [storHånd[0]]);
      await page.locator('.egenplass button').first().dragTo(page.locator('.kast'));
      await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['KLØVERTRE'] }]);
    });

    test('To trykk på samme kort spiller alle like fra en stor hånd', async ({ page }) => {
      const sendt = await visKort(page, storHånd);
      await dobbelttrykk(page.locator('.hånd button').first());
      await expect.poll(() => sendt).toMatchObject([{
        type: 'SPILL', kort: ['KLØVERTRE', 'RUTERTRE', 'HJERTERTRE', 'SPARTRE'],
      }]);
    });

    test('Dobbelttrykk på en lav femmer tar med begge i opptaket', async ({ page }) => {
      const sendt = await visKort(page, [], femmere, 'to ess');
      await dobbelttrykk(page.locator('.egenplass button').last());
      await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['RUTERFEM', 'HJERTERFEM'] }]);
    });

    test('Dobbelttrykk på et skjult kort sender bare valgt posisjon', async ({ page }) => {
      const sendt = await visKort(page, []);
      await dobbelttrykk(page.getByRole('button', { name: 'Skjult kort 2' }));
      await expect.poll(() => sendt).toMatchObject([{ type: 'SNU', posisjon: 2 }]);
      expect(sendt[0]).not.toHaveProperty('kort');
    });
  });
}
