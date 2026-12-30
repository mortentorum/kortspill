import { test, type Locator } from '@playwright/test';

export async function draMedFinger(fra: Locator, til: Locator, avbryt = false) {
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

export async function dobbelttrykk(kort: Locator) {
  const { x, y } = (await kort.boundingBox())!;
  // Trykk på samme sted mens kortet løftes.
  await kort.page().touchscreen.tap(x + 20, y + 30);
  await kort.page().touchscreen.tap(x + 20, y + 30);
}

export function brukMobil(nettlesertype: 'chromium' | 'webkit') {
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
}
