import { expect, test } from '@playwright/test';
import { standardBoms } from '../src/boms';
import { standard } from '../src/rom';

test('Spillregisteret tilbyr Idiot og Boms og rommet beholder spillvalget', async ({ page }) => {
  const oversikt = await page.request.get('/api/spill');
  expect(await oversikt.json()).toEqual([{
    spillId: 'idiot', navn: 'Idiot', minst: 2, maks: 5, maskinspillere: true, standardregler: standard,
  }, {
    spillId: 'boms', navn: 'Boms', minst: 2, maks: 5, maskinspillere: true, standardregler: standardBoms,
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
