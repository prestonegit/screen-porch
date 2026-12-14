# Painted horizons

The porch and city landscapes are painted here, in `paint.html`, and shipped as images in
`app/src/main/assets/horizon`. The app crossfades between four paintings (morning, day, dusk, night)
and lights the windows itself (`ui/render/PaintedHorizon.kt`).

- Look at a scene: open `paint.html?scene=porch&time=dusk` (scene `porch|city`, time `morning|day|dusk|night`).
  It shows the scene with the Who's-watching screen over it.
- Export for the app: `?export=1` leaves the sky transparent and the windows unlit, and records the windows
  and beacons in `window.OUT`. `export.js` renders all eight and writes the PNGs and `porch.json` / `city.json`
  into the assets folder; then convert each PNG to WebP and delete the PNGs:

```bash
NODE_PATH=<dir with playwright> node design/horizon/export.js
cd app/src/main/assets/horizon && for f in *.png; do cwebp -quiet -q 88 -alpha_q 100 "$f" -o "${f%.png}.webp" && rm "$f"; done
```

The paintings start at design y 440 (`PAINT_TOP`); the sky above is the app's. Window and beacon positions
must be the same at every time of day: `export.js` stops with MISMATCH if they are not.
