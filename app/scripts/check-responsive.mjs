// Narrow-viewport regression check for the workbench, measured in headless Chromium.
// Not part of `mvn verify` (no browser in CI); run locally against a started app:
//   java -jar target/app.jar &
//   node scripts/check-responsive.mjs [baseUrl]
// Requires playwright-core and a Chromium install (npx playwright-core install chromium).
import { chromium } from 'playwright-core';

const base = process.argv[2] || 'http://localhost:8080';
const widths = [320, 390, 768, 1280];
const skins = ['financial', 'health', 'manufacturing'];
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
        return {
          scrollW: document.documentElement.scrollWidth,
          bodyScroll: document.body.scrollWidth,
          overflowing,
          rings: document.querySelector('.canary-rings').getAttribute('data-state'),
          unsigned: document.getElementById('passport-body').textContent.includes('unsigned')
        };
      });
      const ok = r.scrollW <= width && r.bodyScroll <= width && r.overflowing.length === 0
        && r.rings === 'stable' && r.unsigned;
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
console.log('All viewport checks passed: no horizontal overflow at 320/390/768/1280px.');
