// Narrow-viewport regression check for the workbench, measured in headless Chromium.
// Not part of `mvn verify` (no browser in CI); run locally against a started app:
//   java -jar target/app.jar &
//   node scripts/check-responsive.mjs [baseUrl]
// Requires playwright-core and a Chromium install (npx playwright-core install chromium).
import { chromium } from 'playwright-core';

const base = process.argv[2] || 'http://localhost:8080';
const widths = [320, 390, 768, 1024, 1280];
const skins = ['financial', 'health', 'manufacturing', 'doom', 'retail'];
const failures = [];
const unlockedOrder = ['financial', 'health', 'manufacturing', 'retail', 'doom'];
const konami = ['ArrowUp', 'ArrowUp', 'ArrowDown', 'ArrowDown',
  'ArrowLeft', 'ArrowRight', 'ArrowLeft', 'ArrowRight', 'b', 'a'];

async function optionValues(page) {
  return page.locator('#skin-select option').evaluateAll(options => options.map(option => option.value));
}

async function unlockWithFallback(page) {
  await page.locator('#bonus-unlock').focus();
  await page.keyboard.press('Enter');
}

async function verifyBonusUnlock(browser) {
  const page = await browser.newPage({ viewport: { width: 390, height: 844 } });
  await page.goto(`${base}/workbench`, { waitUntil: 'networkidle' });
  if ((await optionValues(page)).includes('doom')) throw new Error('DOOM is visible by default');

  for (const key of [...konami.slice(0, 9), 'b']) await page.keyboard.press(key);
  if ((await optionValues(page)).includes('doom')) throw new Error('Wrong sequence unlocked DOOM');
  for (const key of konami) await page.keyboard.press(key);
  if (JSON.stringify(await optionValues(page)) !== JSON.stringify(unlockedOrder)) {
    throw new Error(`Wrong option order after unlock: ${await optionValues(page)}`);
  }
  if (await page.locator('#skin-select').inputValue() !== 'doom') throw new Error('Unlock did not select DOOM');
  if (await page.locator('#doom-console').isHidden()) throw new Error('DOOM console not shown');
  if (!await page.locator('#bonus-toast').isVisible()) throw new Error('Unlock toast not visible');
  if (await page.locator('#bonus-toast').getAttribute('role') !== 'status') throw new Error('Toast is not a live status');
  if (!await page.evaluate(() => sessionStorage.getItem('workbench.doomUnlocked') === 'true')) {
    throw new Error('Unlock not stored for this browser session');
  }
  console.log('PASS hidden default, wrong-code reset, Konami unlock, last-option order, selection and accessible toast');

  await page.reload({ waitUntil: 'networkidle' });
  if (JSON.stringify(await optionValues(page)) !== JSON.stringify(unlockedOrder)) {
    throw new Error('Unlock did not survive same-session reload');
  }
  await page.close();

  const freshContext = await browser.newContext({ viewport: { width: 390, height: 844 } });
  const freshPage = await freshContext.newPage();
  await freshPage.goto(`${base}/workbench`, { waitUntil: 'networkidle' });
  if ((await optionValues(freshPage)).includes('doom')) throw new Error('Fresh browser session exposes DOOM');
  await unlockWithFallback(freshPage);
  if (JSON.stringify(await optionValues(freshPage)) !== JSON.stringify(unlockedOrder)
      || await freshPage.locator('#skin-select').inputValue() !== 'doom') {
    throw new Error('Accessible fallback did not unlock and select DOOM last');
  }
  await freshContext.close();
  console.log('PASS same-session persistence, fresh-session hiding and screen-reader keyboard fallback');
}

const browser = await chromium.launch();
try {
  for (const width of widths) {
    const page = await browser.newPage({ viewport: { width, height: 844 } });
    await page.goto(`${base}/workbench`, { waitUntil: 'networkidle' });
    if ((await optionValues(page)).includes('doom')) throw new Error('DOOM is visible by default');
    await unlockWithFallback(page);
    for (const skin of skins) {
      await page.selectOption('#skin-select', skin);
      const r = await page.evaluate(() => {
        const docW = document.documentElement.clientWidth;
        const overflowing = [];
        document.querySelectorAll('main *, .topbar *').forEach(el => {
          const b = el.getBoundingClientRect();
          if (b.width > 0 && (b.right > docW + 1 || b.left < -1)) {
            overflowing.push(`${el.tagName}.${el.className} right=${Math.round(b.right)}`);
          }
        });
        const r = {
          scrollW: document.documentElement.scrollWidth,
          bodyScroll: document.body.scrollWidth,
          overflowing,
          rings: document.querySelector('.canary-rings').getAttribute('data-state'),
          notReported: document.getElementById('passport-body').textContent.includes('not_reported'),
          company: document.getElementById('v-company').textContent,
          metrics: Array.from(document.querySelectorAll('#v-stats li'), el => el.textContent),
          feedVisible: !document.getElementById('v-feed-panel').hidden,
          feedItems: document.querySelectorAll('#v-feed li').length,
          feedEntries: Array.from(document.querySelectorAll('#v-feed li'), el => el.textContent),
          doomVisible: !document.getElementById('doom-console').hidden,
          industryVisible: !document.getElementById('vertical-hero').hidden
            && !document.getElementById('vertical-panels').hidden,
          doomSrc: document.getElementById('doom-frame').getAttribute('src'),
          doomTitle: document.getElementById('doom-frame').title,
          doomLink: document.getElementById('doom-open').getAttribute('href')
        };
        if (document.body.getAttribute('data-skin') === 'doom') {
          const frame = document.getElementById('doom-frame');
          const loading = document.getElementById('doom-loading');
          const error = document.getElementById('doom-error');
          const screen = document.getElementById('doom-screen');
          frame.dispatchEvent(new Event('error'));
          const errorShown = !error.hidden && loading.hidden && screen.getAttribute('aria-busy') === 'false';
          document.getElementById('doom-retry').click();
          const loadingShown = !loading.hidden && error.hidden && screen.getAttribute('aria-busy') === 'true';
          frame.dispatchEvent(new Event('load'));
          const loaded = loading.hidden && error.hidden && screen.getAttribute('aria-busy') === 'false';
          r.doomStates = errorShown && loadingShown && loaded;
          const title = document.getElementById('doom-title');
          const titleRange = document.createRange();
          titleRange.selectNodeContents(title);
          r.doomTitleLines = titleRange.getClientRects().length;
          r.doomTitleFontSize = parseFloat(getComputedStyle(title).fontSize);
          r.doomTitleWhiteSpace = getComputedStyle(title).whiteSpace;
        }
        return r;
      });
      const retailContentOk = skin !== 'retail' || width !== 390 || (
        r.company === 'Northstar Retail Group'
        && r.metrics.length === 3
        && r.metrics.some(metric => metric.includes('Same-day fulfillment'))
        && r.metrics.some(metric => metric.includes('Inventory accuracy'))
        && r.metrics.some(metric => metric.includes('Returns'))
        && r.feedVisible && r.feedItems === 3
      );
      const industryFeedOk = skin === 'doom'
        ? !r.feedVisible && r.feedItems === 0
        : r.feedVisible && r.feedItems === 3
          && r.feedEntries.every(entry => /^\d{2}:\d{2} - .+/.test(entry));
      const doomOk = skin === 'doom'
        ? r.doomVisible && !r.industryVisible && r.doomSrc === 'http://localhost:30666'
          && r.doomTitle === 'DOOM interactive game demo' && r.doomLink === 'http://localhost:30666' && r.doomStates
        : !r.doomVisible && r.industryVisible;
      const doomTitleOk = skin !== 'doom' || (width >= 1024
        ? r.doomTitleLines === 1 && r.doomTitleWhiteSpace === 'nowrap' && r.doomTitleFontSize >= 44
        : width <= 600 ? r.doomTitleLines > 1 && r.doomTitleWhiteSpace === 'normal' && r.doomTitleFontSize >= 43 : true);
      const ok = r.scrollW <= width && r.bodyScroll <= width && r.overflowing.length === 0
        && r.rings === 'stable' && r.notReported && doomOk && doomTitleOk && retailContentOk && industryFeedOk;
      if (!ok) { failures.push({ width, skin, ...r }); }
      console.log(`${ok ? 'PASS' : 'FAIL'} ${width}px ${skin} scrollW=${r.scrollW} overflow=[${r.overflowing.join('; ')}]`);
    }
    await page.close();
  }
  await verifyBonusUnlock(browser);
} finally {
  await browser.close();
}
if (failures.length) {
  console.error(`${failures.length} viewport check(s) failed`);
  process.exit(1);
}
console.log('All viewport and bonus-unlock checks passed: hidden default, Konami/fallback unlock, session-only persistence, five skins and no overflow.');
