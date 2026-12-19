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

const browser = await chromium.launch();
try {
  for (const width of widths) {
    const page = await browser.newPage({ viewport: { width, height: 844 } });
    await page.goto(`${base}/workbench`, { waitUntil: 'networkidle' });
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
          unsigned: document.getElementById('passport-body').textContent.includes('unsigned'),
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
        && r.rings === 'stable' && r.unsigned && doomOk && doomTitleOk && retailContentOk && industryFeedOk;
      if (!ok) { failures.push({ width, skin, ...r }); }
      console.log(`${ok ? 'PASS' : 'FAIL'} ${width}px ${skin} scrollW=${r.scrollW} overflow=[${r.overflowing.join('; ')}]`);
    }
    await page.close();
  }
} finally {
  await browser.close();
}
if (failures.length) {
  console.error(`${failures.length} viewport check(s) failed`);
  process.exit(1);
}
console.log('All viewport checks passed: five skins, three timed sample-feed entries per industry, DOOM iframe states, responsive titles, no horizontal overflow.');
