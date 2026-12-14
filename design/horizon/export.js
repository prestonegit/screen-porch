const { chromium } = require('playwright'); const fs=require('fs');
(async () => {
  const b = await chromium.launch({ executablePath: process.env.CHROME || undefined });
  const p = await b.newPage({ viewport: { width: 1920, height: 1080 } });
  p.on('pageerror', e => console.log('ERR', e.message));
  fs.mkdirSync(`${__dirname}/../../app/src/main/assets/horizon`,{recursive:true});
  for (const s of ['porch','city']) { let first=null;
    for (const t of ['morning','day','dusk','night']) {
      await p.goto(`file://${__dirname}/paint.html?scene=${s}&time=${t}&export=1`);
      await p.waitForFunction(() => document.title === 'done', null, { timeout: 120000 });
      await p.screenshot({ path: `${__dirname}/../../app/src/main/assets/horizon/${s}_${t}.png`, omitBackground: true, clip:{x:0,y:440,width:1920,height:640} });
      const o = JSON.stringify(await p.evaluate(()=>window.OUT));
      if(first===null){ first=o; fs.writeFileSync(`${__dirname}/../../app/src/main/assets/horizon/${s}.json`, o); } else if(o!==first) { console.log('MISMATCH', s, t); process.exit(1); }
    }
  }
  await b.close();
})();
