// Renders index.html frame by frame in headless Chrome (CDP over WebSocket, no npm deps).
// node render.mjs <outDir> [fps=30] [from=0] [to=end] [step=1]
import { spawn } from "child_process";
import fs from "fs";
const [out = "out", fps = 30, from = 0, to, step = 1] = process.argv.slice(2);
fs.mkdirSync(out, { recursive: true });
const here = new URL(".", import.meta.url).pathname;
const port = 9333 + Math.floor(Math.random() * 500);
const chrome = spawn("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome", [
  "--headless=new", `--remote-debugging-port=${port}`, "--allow-file-access-from-files", "--hide-scrollbars",
  "--window-size=1920,1080", "--force-device-scale-factor=1", `--user-data-dir=${here}.chrome`, `file://${here}${process.env.PAGE || "index.html"}`,
], { stdio: "ignore" });
const sleep = ms => new Promise(r => setTimeout(r, ms));
let page;
for (let i = 0; i < 50 && !page; i++) {
  await sleep(200);
  try { page = (await (await fetch(`http://127.0.0.1:${port}/json/list`)).json()).find(t => t.type === "page"); } catch {}
}
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise(r => ws.addEventListener("open", r, { once: true }));
let id = 0; const pending = new Map();
ws.addEventListener("message", e => { const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id); } });
const send = (method, params = {}) => new Promise(r => { const i = ++id; pending.set(i, r); ws.send(JSON.stringify({ id: i, method, params })); });
const evaluate = async expr => { const r = await send("Runtime.evaluate", { expression: expr, awaitPromise: true, returnByValue: true }); if (r.result?.exceptionDetails) throw new Error(JSON.stringify(r.result.exceptionDetails)); return r.result?.result?.value; };
await send("Emulation.setDeviceMetricsOverride", { width: 1920, height: 1080, deviceScaleFactor: 1, mobile: false });
for (let i = 0; i < 100 && !(await evaluate("!!window.READY && !!window.renderFrame")); i++) await sleep(100);
const dur = await evaluate("window.DURATION");
const end = to ? Number(to) : dur;
const t0 = Date.now();
let n = 0;
for (let f = Math.round(from * fps); f < Math.round(end * fps); f += Number(step)) {
  await evaluate(`renderFrame(${f / fps})`);
  if (process.env.EVAL) { console.log(f / fps, JSON.stringify(await evaluate(process.env.EVAL))); continue; }
  const shot = await send("Page.captureScreenshot", { format: "jpeg", quality: 93, captureBeyondViewport: false });
  fs.writeFileSync(`${out}/${String(f).padStart(5, "0")}.jpg`, Buffer.from(shot.result.data, "base64"));
  if (++n % 150 === 0) console.log(`frame ${f} (${((Date.now() - t0) / n).toFixed(0)} ms/frame)`);
}
console.log(`done ${n} frames, duration ${dur}s`);
ws.close(); chrome.kill();
