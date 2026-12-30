import { expect, test } from '@playwright/test';
import jsQR from 'jsqr';

test('QR-koden og den kopierte lenken peker til samme rom', async ({ page, context, baseURL }) => {
  await page.setViewportSize({ width: 320, height: 568 });
  await context.grantPermissions(['clipboard-read', 'clipboard-write']);
  await page.goto('/spill/idiot');
  await page.getByLabel('Ditt navn').fill('Kari');
  await page.locator('form .primær').click();
  await page.locator('.venterom').waitFor();
  const status = await page.request.get('/api' + new URL(page.url()).pathname);
  const basisadresse = (await status.json()).basisadresse || baseURL;
  const forventet = new URL(new URL(page.url()).pathname, basisadresse).href;
  await page.getByText('Kopier invitasjonslenke').click();
  await expect.poll(() => page.evaluate(() => navigator.clipboard.readText())).toBe(forventet);
  await page.getByText('Vis QR-kode').click();
  const bilde = await page.locator('canvas').evaluate((lerret: HTMLCanvasElement) => {
    const { width, height } = lerret;
    const piksler = lerret.getContext('2d')!.getImageData(0, 0, width, height);
    return { width, height, data: Array.from(piksler.data) };
  });
  expect(jsQR(new Uint8ClampedArray(bilde.data), bilde.width, bilde.height)?.data).toBe(forventet);
  await expect(page.locator('canvas')).toBeInViewport({ ratio: 1 });
  await page.keyboard.press('Escape');
  await expect(page.locator('.venterom')).toBeVisible();
});
