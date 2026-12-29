import { expect, test, type Locator, type Page } from '@playwright/test';
import type { Kort } from '../src/Kortvisning';
import type { Handling, Rom } from '../src/rom';

const sorter = ['KLØVER', 'RUTER', 'HJERTER', 'SPAR'] as const;
const storHånd: Kort[] = (['TRE', 'FIRE', 'FEM', 'SEKS', 'SJU'] as const).flatMap(verdi =>
  sorter.map(sort => ({ id: sort + verdi, sort, verdi })));

async function visKort(side: Page, hånd: Kort[], åpne: Kort[] = [], bytte = false) {
  const minPlass = { id: '1' };
  const annen = { id: '2' };
  const regler = { kortbytte: bytte, sjanse: true, frivilligOpptak: true, fireLike: true };
  const skjulte = !hånd.length && !åpne.length;
  const rom: Rom = {
    kode: 'ABC123', minPlass, vert: minPlass, minId: 'kari', regler, versjon: 1, steg: 'steg',
    meldinger: [], ventende: [], pause: false, feil: null, chatfeil: null, fristMs: null,
    sisteTrekk: null, bekreftet: null,
    deltakere: [
      { plass: minPlass, deltakerId: 'kari', navn: 'Kari', tilkoblet: true },
      { plass: annen, deltakerId: 'ola', navn: 'Ola', tilkoblet: true },
    ],
    spill: {
      fase: bytte ? 'KORTBYTTE' : 'SPILL', giver: annen, påTur: bytte ? null : minPlass, regler,
      hånd, plasseringer: [], antallITrekkbunken: 0, antallIKastebunken: 0, øversteKort: null, likePåRad: 0,
      plasser: [
        { plassId: minPlass, klar: !bytte, antallPåHånden: hånd.length,
          åpne: Object.fromEntries(åpne.map((kort, i) => [i + 1, kort])), skjultePosisjoner: [1, 2, 3] },
        { plassId: annen, klar: !bytte, antallPåHånden: 3, åpne: {}, skjultePosisjoner: [1, 2, 3] },
      ],
      valg: { kanBytte: bytte, kanMeldeKlar: bytte, kanSjanse: false, kanTaInn: false,
        kanSnu: skjulte ? [1, 2, 3] : [], spillbareKort: bytte ? [] : (hånd.length ? hånd : åpne).map(k => k.id) },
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

test.describe('Kortvalg på mobil', () => {
  test.use({ isMobile: true, hasTouch: true, viewport: { width: 320, height: 568 } });

  test('Ett trykk velger alle like blant 20 kort, og hvert kort kan velges bort', async ({ page }) => {
    const sendt = await visKort(page, storHånd);
    const kort = page.locator('.hånd button');
    await kort.nth(8).tap();
    await expect(page.locator('.hånd [aria-pressed=true]')).toHaveCount(4);
    await kort.nth(9).tap();
    await expect(kort.nth(9)).toHaveAttribute('aria-pressed', 'false');
    await kort.nth(10).tap();
    await page.getByRole('button', { name: 'Spill 2 kort' }).tap();
    await expect.poll(() => sendt).toMatchObject([{ type: 'SPILL', kort: ['KLØVERFEM', 'SPARFEM'] }]);
  });

  test('Ny verdi erstatter utvalget, også for åpne bordkort', async ({ page }) => {
    await visKort(page, [], [storHånd[0], storHånd[4], storHånd[1]]);
    const kort = page.locator('.egenplass button');
    await kort.nth(1).tap();
    await kort.first().tap();
    await expect(kort.nth(1)).toHaveAttribute('aria-pressed', 'false');
    await expect(page.locator('.egenplass [aria-pressed=true]')).toHaveCount(2);
  });

  test('Kortbytte velger bare ett håndkort og én plass selv med like kort', async ({ page }) => {
    await visKort(page, storHånd.slice(0, 3), storHånd.slice(4, 7), true);
    await page.locator('.hånd button').first().tap();
    await page.locator('.egenplass button').first().tap();
    await expect(page.locator('.kortvalg[aria-pressed=true]')).toHaveCount(2);
    await expect(page.getByRole('button', { name: 'Bytt kort' })).toBeEnabled();
  });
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
  test.describe('Dobbelttrykk i ' + nettlesertype, () => {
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

    test('To trykk på samme kort spiller alle like fra en stor hånd', async ({ page }) => {
      const sendt = await visKort(page, storHånd);
      await dobbelttrykk(page.locator('.hånd button').first());
      await expect.poll(() => sendt).toMatchObject([{
        type: 'SPILL', kort: ['KLØVERTRE', 'RUTERTRE', 'HJERTERTRE', 'SPARTRE'],
      }]);
    });

    test('Dobbelttrykk på et skjult kort sender bare valgt posisjon', async ({ page }) => {
      const sendt = await visKort(page, []);
      await dobbelttrykk(page.getByRole('button', { name: 'Skjult kort 2' }));
      await expect.poll(() => sendt).toMatchObject([{ type: 'SNU', posisjon: 2 }]);
      expect(sendt[0]).not.toHaveProperty('kort');
    });
  });
}
