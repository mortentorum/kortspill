import { expect, test } from '@playwright/test';
import { standard } from '../src/rom';

test('Spillregisteret tilbyr bare Idiot og rommet beholder spillvalget', async ({ page }) => {
  const oversikt = await page.request.get('/api/spill');
  expect(await oversikt.json()).toEqual([{
    spillId: 'idiot', navn: 'Idiot', minst: 2, maks: 5, maskinspillere: true, standardregler: standard,
  }]);

  await page.goto('/');
  await page.getByLabel('Ditt navn').fill('Kari');
  await page.locator('form .primær').click();
  await page.locator('.venterom').waitFor();
  const status = await page.request.get('/api' + new URL(page.url()).pathname);
  expect(await status.json()).toMatchObject({ spillId: 'idiot', deltar: true });

  const svar = await page.request.post('/api/rom', {
    headers: { Origin: new URL(page.url()).origin },
    data: { navn: 'Kari', spillId: 'boms', regler: standard },
  });
  expect(svar.status()).toBe(400);
  expect(await svar.json()).toEqual({ feil: 'Velg et tilgjengelig spill.' });
});
