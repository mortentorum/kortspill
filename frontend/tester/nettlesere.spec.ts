import { expect, test, webkit } from '@playwright/test';

test('WebKit beholder samme plass i et rom opprettet i Chromium', async ({ page, baseURL }) => {
  await page.goto('/spill/idiot');
  await page.getByLabel('Ditt navn').fill('Kari');
  await page.locator('form .primær').click();
  await page.locator('.venterom').waitFor();

  const nettleser = await webkit.launch();
  try {
    const gjest = await nettleser.newPage({ baseURL, isMobile: true, hasTouch: true,
      viewport: { width: 390, height: 844 } });
    await gjest.goto(page.url());
    await gjest.getByLabel('Ditt navn').fill('Ola');
    await gjest.locator('form .primær').click();
    await expect(page.getByText('Ved bordet · 2 av 5')).toBeVisible();
    await expect(gjest.locator('.venterom')).toBeVisible();
    const kapsler = await gjest.context().cookies(page.url());
    expect(kapsler.some(k => k.name === 'kortspill-okt' && k.httpOnly && k.sameSite === 'Lax')).toBe(true);
    await expect(page.getByText('Start spillet')).toBeEnabled();
    await gjest.reload();
    await expect(gjest.getByText('Ola (deg)')).toBeVisible();
    await expect(page.getByText('Ved bordet · 2 av 5')).toBeVisible();
    await page.getByText('Start spillet').click();
    await expect(gjest.getByText('Jeg er klar')).toBeVisible();
    await gjest.locator('.hånd button').first().tap();
    await gjest.getByRole('button', { name: 'Chat' }).tap();
    await gjest.getByLabel('Melding', { exact: true }).fill('Klar!');
    await gjest.getByRole('button', { name: 'Send melding' }).tap();
    await expect(gjest.getByRole('log')).toContainText('Klar!');
    await gjest.getByRole('button', { name: 'Lukk' }).tap();
    await expect(gjest.locator('.hånd [aria-pressed=true]')).toHaveCount(1);
    await gjest.getByText('Jeg er klar').tap();
    await page.getByText('Jeg er klar').click();
    await expect(gjest.getByText('Spill kort')).toBeVisible();
  } finally {
    await nettleser.close();
  }
});

test('Blokkerte informasjonskapsler etterlater ingen frakoblet plass', async ({ page, browser }) => {
  await page.goto('/spill/idiot');
  await page.getByLabel('Ditt navn').fill('Kari');
  await page.locator('form .primær').click();
  await page.locator('.venterom').waitFor();
  const gjest = await browser.newPage();
  await gjest.goto(page.url());
  await gjest.route('**/api/rom/*', async rute => {
    const svar = await rute.fetch();
    const hoder = svar.headers();
    delete hoder['set-cookie'];
    await gjest.context().clearCookies();
    await rute.fulfill({ status: svar.status(), headers: hoder, body: await svar.body() });
  });
  await gjest.getByLabel('Ditt navn').fill('Ola');
  await gjest.locator('form .primær').click();
  await expect(gjest.getByRole('alert')).toContainText('tillate informasjonskapsler');
  await expect(page.getByText('Ved bordet · 1 av 5')).toBeVisible();
  await gjest.close();
});
