// Dựng các sơ đồ Mermaid trong so-do/ thành PNG trong ../hinh/.
// Cách chạy: MERMAID_JS=<đường dẫn mermaid.min.js> node render_so_do.js
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const mermaidJs = process.env.MERMAID_JS;
const srcDir = path.join(__dirname, 'so-do');
const outDir = path.join(__dirname, '..', 'hinh');

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ deviceScaleFactor: 2, viewport: { width: 1400, height: 1000 } });
  await page.setContent('<html><body style="margin:0;background:#fff"><div id="c"></div></body></html>');
  await page.addScriptTag({ path: mermaidJs });
  await page.evaluate(() => mermaid.initialize({
    startOnLoad: false, theme: 'neutral', securityLevel: 'loose',
    fontFamily: 'Times New Roman, Liberation Serif, serif',
    themeVariables: { fontSize: '16px' },
    flowchart: { htmlLabels: true, curve: 'basis' },
    sequence: { useMaxWidth: false }, er: { useMaxWidth: false },
  }));
  for (const f of fs.readdirSync(srcDir).filter((x) => x.endsWith('.mmd')).sort()) {
    const code = fs.readFileSync(path.join(srcDir, f), 'utf8');
    const svg = await page.evaluate(async (c) => (await mermaid.render('g' + Date.now(), c)).svg, code);
    await page.evaluate((s) => {
      const el = document.getElementById('c');
      el.innerHTML = s;
      const svgEl = el.querySelector('svg');
      svgEl.style.maxWidth = 'none';
      const vb = svgEl.viewBox.baseVal;
      svgEl.setAttribute('width', vb.width);
      svgEl.setAttribute('height', vb.height);
    }, svg);
    const out = path.join(outDir, f.replace('.mmd', '.png'));
    await page.locator('#c svg').screenshot({ path: out, omitBackground: false });
    console.log('ok', out);
  }
  await browser.close();
})();
