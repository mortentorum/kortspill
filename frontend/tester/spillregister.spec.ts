import { standardSelbuvist } from '../src/selbuvist';
import { expect, test } from '@playwright/test';
import { standardBoms } from '../src/boms';
import { standard } from '../src/rom';

test('Spillregisteret tilbyr Idiot, Boms og Selbuvist og rommet beholder spillvalget', async ({ page }) => {
  const oversikt = await page.request.get('/api/spill');
  expect(await oversikt.json()).toEqual([{
    spillId: 'idiot', navn: 'Idiot', minst: 2, maks: 5, maskinspillere: true, standardregler: standard,
  }, {
    spillId: 'boms', navn: 'Boms', minst: 2, maks: 5, maskinspillere: true, standardregler: standardBoms,
  }, {
    spillId: 'selbuvist', navn: 'Selbuvist', minst: 2, maks: 5, maskinspillere: true, standardregler: standardSelbuvist,
  }]);

  await page.goto('/');
  await page.getByRole('link', { name: 'Spill Idiot' }).click();
  await page.getByLabel('Ditt navn').fill('Kari');
  await page.locator('form .primær').click();
  await page.locator('.venterom').waitFor();
  const status = await page.request.get('/api' + new URL(page.url()).pathname);
  expect(await status.json()).toMatchObject({ spillId: 'idiot', deltar: true });

  for (const regler of [standard, { ...standardBoms, jokere: 4 }]) {
    const ugyldig = await page.request.post('/api/rom', {
      headers: { Origin: new URL(page.url()).origin },
      data: { navn: 'Kari', spillId: 'boms', regler },
    });
    expect(ugyldig.status()).toBe(400);
    expect(await ugyldig.json()).not.toHaveProperty('kode');
  }

  const svar = await page.request.post('/api/rom', {
    headers: { Origin: new URL(page.url()).origin },
    data: { navn: 'Kari', spillId: 'ukjent', regler: standard },
  });
  expect(svar.status()).toBe(400);
  expect(await svar.json()).toEqual({ feil: 'Velg et tilgjengelig spill.' });
});

test('Samme lenke, plasser, venteliste og chat fra Idiot til Boms og tilbake', async ({ page, browser }) => {
  const gjest = await browser.newPage();
  const ventende = await browser.newPage();
  try {
    await page.setViewportSize({ width: 320, height: 568 });
    await page.goto('/');
    await page.getByRole('link', { name: 'Spill Boms' }).click();
    await page.getByLabel('Ditt navn').fill('Kari');
    await page.getByLabel('Bytt spill').selectOption('idiot');
    await page.locator('summary').click();
    await page.getByRole('switch', { name: /Spill videre på toer/ }).check();
    await page.locator('form .primær').click();
    await page.locator('.venterom').waitFor();
    const lenke = page.url();
    for (const side of [gjest, ventende]) {
      await side.goto(lenke);
      await side.getByLabel('Ditt navn').fill('Ola');
      await side.locator('form .primær').click();
      await side.getByText(side === gjest ? 'Venterom' : 'Venter på plass', { exact: true }).waitFor();
    }
    await expect(gjest.getByRole('button', { name: 'Bytt spill' })).toHaveCount(0);
    await page.getByText('Legg til maskinspiller').click();
    await expect(page.locator('.venterom li')).toHaveCount(3);
    const plasser = await page.locator('.venterom li').allTextContents();
    const velgOla = page.getByRole('checkbox', { name: /Ola/ });
    await velgOla.check();
    await gjest.getByRole('button', { name: 'Chat' }).click();
    await gjest.getByLabel('Melding', { exact: true }).fill('Klar for Boms?');
    await gjest.getByRole('button', { name: 'Send melding' }).click();
    await expect(gjest.getByRole('log')).toContainText('Klar for Boms?');
    const bytt = page.getByRole('button', { name: 'Bytt spill', exact: true });
    await bytt.click();
    await page.getByText('Avbryt').click();
    await expect(page.locator('.romspill')).toContainText('Idiot');
    const byttTil = async (navn: string) => {
      await bytt.click();
      await page.getByRole('button', { name: 'Bytt til ' + navn }).click();
      for (const side of [page, gjest]) {
        await expect(side.locator('.romspill')).toContainText(navn);
        await expect(side).toHaveURL(lenke);
      }
      await expect(ventende.getByText('Venteliste · ' + navn)).toBeVisible();
      await expect(ventende.getByText('Klar for Boms?')).toHaveCount(0);
      await expect(page.locator('.venterom li')).toHaveText(plasser);
      await expect(velgOla).toBeChecked();
      await expect(gjest.getByRole('log')).toContainText('Klar for Boms?');
    };
    await byttTil('Boms');
    await page.locator('.regelvalg summary').click();
    const jokere = page.getByLabel('Antall jokere');
    await expect(jokere).toHaveValue('0');
    await jokere.selectOption('3');
    await expect(jokere).toHaveValue('3');
    await byttTil('Idiot');
    await expect(page.getByRole('switch', { name: /Spill videre på toer/ })).toBeChecked();
    await byttTil('Boms');
    await expect(jokere).toHaveValue('3');
    await gjest.reload();
    await expect(gjest.locator('.romspill')).toContainText('Boms');
    const status = await gjest.request.get('/api' + new URL(lenke).pathname);
    expect(await status.json()).toMatchObject({ spillId: 'boms', deltar: true });
    await page.getByText('Start spillet').click();
    await expect(ventende.locator('.bomsbord')).toBeVisible();
    await expect(gjest.locator('.bomsplass')).toHaveCount(3);
    await page.getByRole('button', { name: 'Rom og spillere' }).click();
    await expect(bytt).toHaveCount(0);
    await page.getByText('Sett på pause').click();
    await expect(gjest.locator('.bomstur')).toContainText('Pause');
    await page.getByRole('button', { name: 'Rom og spillere' }).click();
    await expect(bytt).toHaveCount(0);
    await page.getByText('Avslutt partiet').click();
    await page.getByText('Bekreft avslutning').click();
    await bytt.click();
    await page.getByRole('button', { name: 'Bytt til Idiot' }).click();
    await page.getByText('Start spillet').click();
    for (const side of [page, gjest, ventende]) await expect(side.getByText('Jeg er klar')).toBeVisible();
  } finally {
    await Promise.all([gjest.close(), ventende.close()]);
  }
});
