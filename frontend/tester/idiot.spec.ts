import { expect, test, type Browser, type Page } from '@playwright/test';
import type { Idiotrom as Rom } from '../src/rom';

const navn = ['Kari', 'Ola', 'Et langt spillernavn', 'Lise', 'Per'];

async function side(nettleser: Browser, mobil: boolean) {
  const side = await nettleser.newPage({
    viewport: mobil ? { width: 390, height: 844 } : { width: 1366, height: 768 },
    isMobile: mobil, hasTouch: mobil,
  });
  const meldinger: Rom[] = [];
  side.on('websocket', forbindelse => {
    forbindelse.on('framereceived', ramme => meldinger.push(JSON.parse(ramme.payload.toString())));
  });
  return { side, meldinger, siste: () => meldinger.at(-1)! };
}

async function opprett(nettleser: Browser, antall: number, utenBytte = false) {
  const vert = await side(nettleser, false);
  await vert.side.goto('/spill/idiot');
  await vert.side.getByLabel('Ditt navn').fill(navn[0]);
  if (utenBytte) {
    await vert.side.locator('summary').click();
    await vert.side.getByRole('switch', {name: /Kortbytte/}).uncheck();
  }
  await vert.side.locator('form .primær').click();
  await vert.side.locator('.venterom').waitFor();
  const spillere = [vert];
  for (let i = 1; i < antall; i++) {
    const spiller = await side(nettleser, true);
    if (i % 2) {
      await spiller.side.goto(vert.side.url());
    } else {
      await spiller.side.goto('/spill/idiot');
      await spiller.side.getByText('Bli med', { exact: true }).tap();
      await spiller.side.getByLabel('Romkode').fill(vert.siste().kode);
    }
    await spiller.side.getByLabel('Ditt navn').fill(navn[i]);
    await spiller.side.locator('form .primær').tap();
    await spiller.side.locator('.venterom').waitFor();
    spillere.push(spiller);
  }
  if (antall === 5) {
    await vert.side.setViewportSize({ width: 320, height: 568 });
    await expect(vert.side.getByText('Start spillet')).toBeInViewport({ ratio: 1 });
    await kontrollerBredde(vert.side);
    await vert.side.setViewportSize({ width: 1366, height: 768 });
  }
  await vert.side.getByText('Start spillet').click();
  await Promise.all(spillere.map(s => s.side.locator('.spillebord').waitFor()));
  return spillere;
}

async function kontrollerBredde(side: Page) {
  expect(await side.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
}

test('Verten kan sette på pause, gi rollen videre og avslutte et parti', async ({ browser }) => {
  const [kari, ola] = await opprett(browser, 2);
  const åpne = (side: Page) => side.getByRole('button', { name: 'Rom og spillere' }).click();
  const før = ola.siste().spill!;
  await åpne(kari.side);
  await kari.side.getByText('Sett på pause').click();
  await expect(ola.side.getByRole('heading', { name: 'Pause' })).toBeVisible();
  await expect(ola.side.getByText('Jeg er klar')).toBeDisabled();
  await åpne(kari.side);
  await kari.side.getByText('Gi vertsrollen videre').click();
  await kari.side.getByLabel('Ny vert').selectOption({ label: 'Ola' });
  await kari.side.getByText('Gi fra deg vertsrollen').click();
  await expect(ola.side.getByText(/Fortsett fra/)).toBeVisible();
  await åpne(ola.side);
  await ola.side.getByText('Fortsett spillet').click();
  await expect(kari.side.getByText('Jeg er klar')).toBeEnabled();
  expect(ola.siste().spill).toEqual(før);
  await åpne(ola.side);
  await ola.side.getByText('Avslutt partiet').click();
  await ola.side.getByText('Bekreft avslutning').click();
  await ola.side.getByText('Start spillet').click();
  await kari.side.getByText('Jeg er klar').waitFor();
  expect(kari.siste().spill!.giver).not.toEqual(før.giver);
  await Promise.all([kari.side.close(), ola.side.close()]);
});

test('Et fullt bord tar inn en ny telefon uten å røpe hånden på ventelisten', async ({ browser }) => {
  const spillere = await opprett(browser, 5);
  const [vert, ola] = spillere;
  const ny = await side(browser, true);
  await vert.side.getByRole('button', { name: 'Chat' }).click();
  await vert.side.getByLabel('Melding', { exact: true }).fill('Privat melding');
  await vert.side.getByRole('button', { name: 'Send melding' }).click();
  await expect(vert.side.getByRole('log')).toContainText('Privat melding');
  await ny.side.goto(vert.side.url());
  await ny.side.getByLabel('Ditt navn').fill('Ola');
  await ny.side.locator('form .primær').tap();
  await ny.side.getByText('Venter på plass').waitFor();
  const før = ola.siste();
  expect(JSON.stringify(ny.meldinger)).not.toContain('Privat melding');
  expect(JSON.stringify(ny.meldinger)).not.toContain(før.spill!.hånd[0].id);
  await vert.side.setViewportSize({ width: 320, height: 568 });
  await vert.side.getByRole('button', { name: 'Lukk' }).click();
  await vert.side.getByRole('button', { name: 'Rom og spillere' }).click();
  await vert.side.locator('.rad').filter({ hasText: 'Ola' }).getByText('Bytt spiller').click();
  await vert.side.getByLabel(/Hvem overtar/).selectOption({ index: 1 });
  await kontrollerBredde(vert.side);
  await vert.side.getByText('Bekreft bytte').click();
  await ny.side.locator('.spillebord').waitFor();
  await ola.side.getByText('Venter på plass').waitFor();
  expect(ny.siste().spill).toEqual(før.spill);
  expect(ny.siste().minPlass).toEqual(før.minPlass);
  expect(ola.siste().meldinger).toHaveLength(0);
  const antall = ola.meldinger.length;
  await ny.side.getByText('Jeg er klar').tap();
  await expect(ny.side.getByText('Du er klar')).toBeVisible();
  expect(ola.meldinger).toHaveLength(antall);
  await ola.side.reload();
  await ola.side.getByText('Venter på plass').waitFor();
  expect(ola.siste().spill).toBeNull();
  await Promise.all([...spillere, ny].map(s => s.side.close()));
});

test('Chat på mobil og datamaskin bevarer kortvalg, tur og meldinger', async ({ browser }) => {
  const [vert, gjest] = await opprett(browser, 2);
  const mobil = gjest.side;
  await mobil.setViewportSize({ width: 320, height: 568 });
  await mobil.locator('.hånd button').first().tap();
  const steg = gjest.siste().steg;
  await vert.side.getByRole('button', { name: 'Chat' }).click();
  await expect(vert.side.locator('aside')).toBeVisible();
  await vert.side.getByLabel('Melding', { exact: true }).fill('<b>Hei!</b>');
  await vert.side.getByRole('button', { name: 'Send melding' }).click();
  await mobil.getByRole('button', { name: 'Chat, ny melding' }).tap();
  await expect(mobil.getByRole('dialog')).toContainText('<b>Hei!</b>');
  await mobil.setViewportSize({ width: 844, height: 390 });
  await mobil.getByLabel('Melding', { exact: true }).fill('Hei tilbake');
  await mobil.getByRole('button', { name: 'Send melding' }).tap();
  await expect(vert.side.getByRole('log')).toContainText('Hei tilbake');
  await mobil.getByRole('button', { name: 'Lukk' }).tap();
  await expect(mobil.locator('.hånd [aria-pressed=true]')).toHaveCount(1);
  expect(gjest.siste().steg).toBe(steg);
  await kontrollerBredde(mobil);
  await kontrollerBredde(vert.side);
  await mobil.reload();
  await mobil.getByRole('button', { name: 'Chat' }).tap();
  await expect(mobil.locator('.romchat__melding')).toHaveCount(2);
  await Promise.all([mobil.close(), vert.side.close()]);
});

test('Fem spillere ser alle åpne bordkort på mobil, nettbrett og datamaskin', async ({ browser }) => {
  const spillere = await opprett(browser, 5);
  const mobil = spillere[1].side;
  await mobil.evaluate(() => document.fonts.ready);
  await expect(mobil.getByText('Dine bordkort')).toBeVisible();
  await expect(mobil.getByText('Din hånd · 3')).toBeVisible();
  await expect(mobil.locator('.motspiller strong')).toHaveText([...navn.slice(2), navn[0]]);
  await expect(mobil.locator('.motspiller .håndtall')).toHaveText(['3', '3', '3', '3']);
  for (const [width, height] of [[320,568],[390,844],[430,932],[568,320],[844,390],[768,1024],[1366,768],[1920,1080],[2560,1440]]) {
    await mobil.setViewportSize({ width, height });
    await kontrollerBredde(mobil);
    await expect(mobil.locator('.motspiller .kort--forside')).toHaveCount(12);
    const [venstre, oppeVenstre, oppeHøyre, høyre, trekk, kast, eget, hånd] =
      await mobil.locator('.motspiller .bordkort, .bunker .bunke, .egenplass .bordkort, .hånd').evaluateAll(felt =>
        felt.map(f => {
          const { left, right, top, bottom } = f.getBoundingClientRect();
          return { left, right, top, bottom };
        }));
    expect(venstre.right).toBeLessThan(trekk.left);
    expect(kast.right).toBeLessThan(høyre.left);
    expect(oppeVenstre.right).toBeLessThan(oppeHøyre.left);
    expect(oppeVenstre.bottom).toBeLessThan(venstre.top);
    expect(oppeHøyre.bottom).toBeLessThan(høyre.top);
    expect(kast.bottom).toBeLessThan(eget.top);
    expect(eget.bottom <= hånd.top || eget.right <= hånd.left).toBe(true);
    await expect(mobil.locator('.handlinger')).toBeInViewport({ ratio: 1 });
    const høyde = await mobil.evaluate(() => document.documentElement.scrollHeight);
    expect(høyde, 'Skjerm ' + width + ' × ' + height).toBeLessThanOrEqual(height + 1);
  }
  await mobil.setViewportSize({ width: 390, height: 844 });
  const bordkort = mobil.locator('.egenplass button');
  const åpne = spillere[1].siste().spill!.plasser[1].åpne;
  await bordkort.first().dragTo(bordkort.last());
  await expect.poll(() => spillere[0].siste().spill!.plasser[1].åpne).toEqual({
    1: åpne[3], 2: åpne[2], 3: åpne[1],
  });
  await mobil.getByRole('button', {name: 'Fire kortfarger'}).tap();
  await expect(mobil.getByRole('button', {name: 'Fire kortfarger'})).toHaveAttribute('aria-pressed', 'true');
  await mobil.getByRole('button', {name: 'Regler'}).tap();
  await expect(mobil.getByRole('dialog')).toContainText('Hvem begynner?');
  await expect(mobil.getByRole('row', { name: /Spill videre på toer Av som standard/ })).toBeVisible();
  await mobil.getByRole('button', {name: 'Lukk'}).tap();
  await mobil.locator('.hånd button').first().tap();
  await mobil.locator('.egenplass button').first().tap();
  await mobil.getByRole('button', { name: 'Bytt kort' }).tap();
  await expect(mobil.locator('.kortvalg[aria-pressed=true]')).toHaveCount(0);
  await Promise.all(spillere.map(s => s.side.close()));
});

test('Spill et helt parti, koble til igjen og bytt giver i samme rom', async ({ browser }) => {
  const spillere = await opprett(browser, 2);
  const [vert, gjest] = spillere;
  const giver = vert.siste().spill!.giver;
  const opprinnelig = gjest.siste().spill!;
  await gjest.side.reload();
  await gjest.side.locator('.spillebord').waitFor();
  expect(gjest.siste().spill).toEqual(opprinnelig);
  for (const spiller of spillere) {
    const motstander = spiller === vert ? gjest : vert;
    const json = JSON.stringify(spiller.siste());
    for (const kort of motstander.siste().spill!.hånd) expect(json).not.toContain(kort.id);
    expect(json.match(/"verdi":/g)).toHaveLength(9);
    expect(spiller.siste().spill!.plasser.every(p => p.skjultePosisjoner.join() === '1,2,3')).toBe(true);
  }
  await vert.side.getByText('Jeg er klar').focus();
  await vert.side.keyboard.press('Enter');
  await gjest.side.getByText('Jeg er klar').tap();
  await expect(vert.side.getByText('Spill kort')).toBeVisible();
  const første = spillere.find(s => s.siste().minPlass.id !== giver.id)!;
  expect(vert.siste().spill!.påTur).toEqual(første.siste().minPlass);
  const annen = første === vert ? gjest : vert;
  const hånd = første.siste().spill!.hånd;
  await første.side.goto('about:blank');
  await expect(annen.side.locator('.turtekst')).toContainText('Venter på');
  await første.side.goto(annen.side.url());
  await første.side.locator('.spillebord').waitFor();
  expect(første.siste().spill!.hånd).toEqual(hånd);
  expect(første.siste().spill!.påTur).toEqual(første.siste().minPlass);
  await spillFerdig(spillere);
  await expect(gjest.side.getByText('Partiet er over')).toBeVisible();
  expect(vert.siste().spill!.plasseringer).toHaveLength(2);
  const ekstra = await side(browser, true);
  await ekstra.side.goto(vert.side.url());
  await ekstra.side.getByLabel('Ditt navn').fill('Per');
  await ekstra.side.locator('form .primær').tap();
  await vert.side.getByRole('checkbox', { name: /Per/ }).check();
  await vert.side.getByText('Spill igjen').click();
  await ekstra.side.locator('.spillebord').waitFor();
  expect(ekstra.siste().spill!.plasser).toHaveLength(3);
  const givernummer = opprinnelig.plasser.findIndex(p => p.plassId.id === giver.id);
  expect(ekstra.siste().spill!.giver).toEqual(ekstra.siste().spill!.plasser[givernummer + 1].plassId);
  await ekstra.side.close();
  await gjest.side.getByText('Jeg er klar').waitFor();
  expect(gjest.siste().spill!.giver).not.toEqual(giver);
  await Promise.all(spillere.map(s => s.side.close()));
});

async function spillFerdig(spillere: Awaited<ReturnType<typeof opprett>>) {
  const [vert] = spillere;
  for (let i = 0; i < 1000; i++) {
    const spill = vert.siste().spill!;
    const medKort = spill.plasser.filter(p =>
      p.antallPåHånden || Object.keys(p.åpne).length || p.skjultePosisjoner.length);
    expect(spill.fase).toBe(medKort.length === 1 ? 'FERDIG' : 'SPILL');
    if (spill.fase === 'FERDIG') break;
    const aktiv = spillere.find(s => s.siste().minPlass.id === spill.påTur?.id)!;
    const indeks = medKort.findIndex(p => p.plassId.id === spill.påTur?.id);
    const neste = medKort[(indeks + 1) % medKort.length];
    const navn = aktiv.siste().deltakere.find(d => d.plass.id === neste.plassId.id)!.navn;
    await expect(aktiv.side.locator('.neste strong')).toHaveText(navn);
    const før = aktiv.siste().versjon;
    const valg = aktiv.siste().spill!.valg;
    const side = aktiv.side;
    if (valg.kanSnu.length === 1) {
      await side.getByRole('button', { name: 'Skjult kort ' + valg.kanSnu[0] }).dblclick();
    } else if (valg.spillbareKort.length || valg.kanSnu.length) {
      await side.locator('.eget .kortvalg:enabled').first().click();
      await side.locator('.handlinger .gull').click();
    } else {
      await side.getByRole('button', {name: valg.kanSjanse ? 'Sjanse' : 'Ta inn'}).click();
    }
    await expect.poll(() => Math.min(...spillere.map(s => s.siste().versjon)), {intervals:[10,20,50]}).toBeGreaterThan(før);
  }
  for (const spiller of spillere) {
    await expect(spiller.side.getByText('Partiet er over')).toBeVisible();
    const rom = spiller.siste();
    const vinner = rom.spill!.plasseringer[0];
    const hvem = vinner.id === rom.minPlass.id ? 'Du' : rom.deltakere.find(d => d.plass.id === vinner.id)!.navn;
    await expect(spiller.side.getByRole('heading', { name: hvem + ' vant!' })).toBeInViewport();
    expect(spiller.siste().spill!.plasseringer).toEqual(vert.siste().spill!.plasseringer);
  }
}

for (const antall of [3,4,5]) {
  test('Fullfør et parti med ' + antall + ' spillere', async ({browser}) => {
    const spillere = await opprett(browser, antall, true);
    await spillFerdig(spillere);
    const vert = spillere[0].side;
    await vert.getByRole('button', { name: 'Bytt spill' }).click();
    await expect(vert.getByRole('dialog')).toContainText('Resultatet fra Idiot blir slettet.');
    await vert.getByRole('button', { name: 'Bytt til Boms' }).click();
    for (const { side } of spillere) {
      await expect(side.locator('.romspill')).toContainText('Boms');
      await expect(side.locator('.sluttresultat')).toHaveCount(0);
    }
    await Promise.all(spillere.map(s => s.side.close()));
  });
}

test('Spill videre på toer er av som standard og kan velges for rommet', async ({ page }) => {
  await page.goto('/spill/idiot');
  const valg = page.locator('.regelvalg');
  await expect(valg.locator('summary')).toContainText('Standard');
  await valg.locator('summary').click();
  const toer = valg.getByRole('switch', { name: /Spill videre på toer/ });
  await expect(toer).not.toBeChecked();
  await toer.check();
  await expect(valg.locator('summary')).toContainText('Tilpasset');
  await page.getByLabel('Ditt navn').fill('Kari');
  await page.locator('form .primær').click();
  await page.locator('.venterom').waitFor();
  await valg.locator('summary').click();
  await expect(toer).toBeChecked();
});

test('Regelteksten kan åpnes uten rom', async ({ page }) => {
  await page.goto('/spilleregler');
  await page.getByText('Idiot · 2–5 spillere').click();
  await expect(page.getByRole('heading', { name: 'Hvem deler ut?' })).toBeVisible();
  await page.reload();
  await expect(page.getByText('spilleren til venstre for giveren', {exact:true})).toBeVisible();
  const husregler = page.getByRole('table').filter({ has: page.getByRole('columnheader', { name: 'Husregel' }) });
  await expect(husregler.locator('tbody tr')).toHaveCount(5);
  await expect(husregler.getByRole('row', { name: /Spill videre på toer/ })).toContainText('Av som standard');
});

test('En stor hånd ruller uavhengig av bordet og de andre spillerne', async ({browser}) => {
  const spillere = await opprett(browser, 2, true);
  const [vert, gjest] = spillere;
  await gjest.side.setViewportSize({width: 320, height: 568});
  for (let i = 0; i < 80 && gjest.siste().spill!.hånd.length < 21; i++) {
    const aktiv = spillere.find(s => s.siste().minPlass.id === vert.siste().spill!.påTur?.id)!;
    const før = aktiv.siste().versjon;
    if ((aktiv === gjest && gjest.siste().spill!.valg.kanTaInn) || !aktiv.siste().spill!.valg.spillbareKort.length) {
      await aktiv.side.getByText('Ta inn', {exact:true}).click();
    } else {
      await aktiv.side.locator('.hånd button:enabled').first().click();
      await aktiv.side.locator('.handlinger .gull').click();
    }
    await expect.poll(() => Math.min(...spillere.map(s => s.siste().versjon)), {intervals:[10,20]}).toBeGreaterThan(før);
  }
  const hånd = gjest.side.locator('.hånd');
  expect(await hånd.locator('button').count()).toBeGreaterThan(20);
  await kontrollerBredde(gjest.side);
  await hånd.locator('button').last().scrollIntoViewIfNeeded();
  await expect(hånd.locator('button').last()).toBeInViewport();
  await expect(gjest.side.locator('.handlinger')).toBeInViewport();
  await Promise.all(spillere.map(s => s.side.close()));
});

test('To rom med tre og fire spillere har egne turer og husregler', async ({browser}) => {
  const [tre, fire] = await Promise.all([opprett(browser, 3), opprett(browser, 4, true)]);
  const før = tre[0].siste();
  expect(før.spill!.fase).toBe('KORTBYTTE');
  expect(fire[0].siste().spill!.fase).toBe('SPILL');
  const aktiv = fire.find(s => s.siste().spill!.påTur?.id === s.siste().minPlass.id)!;
  await aktiv.side.getByText('Sjanse', {exact:true}).click();
  await expect.poll(() => fire[0].siste().spill!.antallITrekkbunken).toBe(15);
  expect(tre[0].siste()).toEqual(før);
  await Promise.all([...tre, ...fire].map(s => s.side.close()));
});

test('Et inaktivt rom kan beholdes, et utløpt rom gir vei til forsiden uten nye forsøk', async ({ browser }) => {
  const [vert, gjest] = await opprett(browser, 2);
  const side = gjest.side;
  let forsøk = 0;
  await side.routeWebSocket('**/spill', nett => {
    forsøk++;
    nett.send(JSON.stringify({ ...gjest.siste(), fristMs: Date.now() + 300000 }));
    nett.onMessage(async melding => {
      if (JSON.parse(melding.toString()).type === 'BEHOLD') await nett.close({ code: 4404 });
    });
  });
  await side.reload();
  await side.getByText('Behold rommet').tap();
  await expect(side.getByText('Rommet finnes ikke lenger.')).toBeVisible();
  await side.clock.install();
  await side.clock.fastForward(10_000);
  expect(forsøk).toBe(1);
  await side.getByText('Til forsiden').tap();
  await expect(side.getByRole('link', { name: 'Spill Idiot' })).toBeVisible();
  await Promise.all([side.close(), vert.side.close()]);
});

test('Et trekk som forsvinner på nettet sendes på nytt med samme ID', async ({browser}) => {
  const spillere = await opprett(browser, 2, true);
  const aktiv = spillere.find(s => s.siste().spill!.påTur?.id === s.siste().minPlass.id)!;
  const annen = spillere.find(s => s !== aktiv)!;
  const forsøk: string[] = [];
  await aktiv.side.routeWebSocket('**/spill', nett => {
    const server = nett.connectToServer();
    nett.onMessage(async melding => {
      forsøk.push(JSON.parse(melding.toString()).id);
      if (forsøk.length === 1) {
        await nett.close({code: 4000, reason: 'Simulert nettbrudd'});
        await server.close();
      } else server.send(melding);
    });
  });
  await aktiv.side.reload();
  await aktiv.side.getByText('Sjanse', {exact:true}).click();
  await expect.poll(() => annen.siste().spill!.antallITrekkbunken).toBe(33);
  await expect(aktiv.side.getByText('Trekk · 33')).toBeVisible();
  expect(forsøk).toHaveLength(2);
  expect(forsøk[0]).toBe(forsøk[1]);
  await Promise.all(spillere.map(s => s.side.close()));
});

test('Én spiller kan fylle bordet med maskiner og spille fra mobilen', async ({ browser }) => {
  const vert = await side(browser, true);
  const mobil = vert.side;
  await mobil.setViewportSize({ width: 320, height: 568 });
  await mobil.goto('/spill/idiot');
  await mobil.getByLabel('Ditt navn').fill('Kari');
  await mobil.locator('form .primær').tap();
  const leggTil = mobil.getByRole('button', { name: 'Legg til maskinspiller' });
  await leggTil.tap();
  await mobil.getByRole('button', { name: 'Fjern Anna' }).tap();
  await expect(mobil.getByText('Start spillet')).toBeDisabled();
  for (let i = 0; i < 4; i++) await leggTil.tap();
  await expect(leggTil).toHaveCount(0);
  await expect(mobil.getByText('Ved bordet · 5 av 5')).toBeVisible();
  await kontrollerBredde(mobil);
  await expect(mobil.getByText('Start spillet')).toBeInViewport({ ratio: 1 });
  await mobil.getByText('Start spillet').tap();
  await expect(mobil.getByRole('img', { name: 'Maskinspiller' })).toHaveCount(4);
  await expect(mobil.getByText('Frakoblet')).toHaveCount(0);
  await mobil.getByText('Jeg er klar').tap();
  await expect(mobil.getByText('Spill kort')).toBeVisible();
  const meg = vert.siste().minPlass.id;
  // Hvis verten begynner, gir vi turen videre. En tier kan gi en ekstra tur.
  const maskinHarSpilt = () => vert.meldinger.some(r => r.sisteTrekk && r.sisteTrekk.plass.id !== meg);
  while (!maskinHarSpilt() && vert.siste().spill!.påTur?.id === meg) {
    const før = vert.siste().versjon;
    await mobil.getByText('Sjanse', { exact: true }).tap();
    await expect.poll(() => vert.siste().versjon).toBeGreaterThan(før);
  }
  await expect.poll(maskinHarSpilt).toBe(true);
  await kontrollerBredde(mobil);
  await mobil.getByRole('button', { name: 'Rom og spillere' }).tap();
  await expect(mobil.getByText('Gi vertsrollen videre')).toHaveCount(0);
  await mobil.close();
});
