// Writes every screen as a plain page into ../html (1 px = 1 dp).
//   node build.mjs
// For the clickable design canvas:  node build.mjs canvas <output folder> <blobs.json>
// (blobs.json: {"hourglass.png": "<the canvas's address of that picture>", …})
import fs from 'fs'; import path from 'path'; import {fileURLToPath, pathToFileURL} from 'url';
const here = path.dirname(fileURLToPath(import.meta.url));
const [mode, out, blobFile] = process.argv.slice(2);
const all = {};
for (const f of fs.readdirSync(path.join(here, 'screens')).sort())
  Object.assign(all, (await import(pathToFileURL(path.join(here, 'screens', f)).href)).default);

const fonts = '<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Figtree:wght@400;500;600&amp;family=Inter:wght@500;600;700&amp;display=swap">';
const css = grain => `body{margin:0;background:#0A0C0A}a{color:inherit;text-decoration:none}a:hover{color:inherit}button:focus-visible,a:focus-visible{outline:2px solid #E6F1E5;outline-offset:2px}@keyframes pulse{0%,100%{opacity:1}50%{opacity:.35}}.pulse{animation:pulse 1.8s ease-in-out infinite}@media (prefers-reduced-motion:reduce){.pulse{animation:none}}.grain{background-image:url(${grain});background-size:160px 160px}`;
const PICTURE = /@([\w-]+\.\w+)/g, LINK = /([A-Za-z]+)\.dc\.html/g;

if (mode === 'canvas') {
  const blobs = JSON.parse(fs.readFileSync(blobFile));
  fs.mkdirSync(out, {recursive: true});
  for (const [id, s] of Object.entries(all)) {
    const body = s.html.replace(PICTURE, (m, n) => blobs[n]).replace(LINK, (m, n) => all[n] ? m : '#');
    fs.writeFileSync(path.join(out, id + '.dc.html'), `<!doctype html>\n<html lang="en">\n<head>\n<meta charset="utf-8">\n<title>${s.title}</title>\n<script src="./support.js"></script>\n</head>\n<body>\n<x-dc>\n<helmet>\n${fonts}\n<style>\n${css(blobs['grain.png'])}\n</style>\n</helmet>\n${body}\n</x-dc>\n<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":390,"height":844}}'>\nclass Component extends DCLogic {\nrenderVals() {\nreturn {};\n}\n}\n</script>\n</body>\n</html>\n`);
  }
} else {
  const html = path.join(here, '../html'); fs.mkdirSync(html, {recursive: true});
  for (const s of Object.values(all)) {
    const body = s.html.replace(PICTURE, '../assets/$1').replace(LINK, (m, n) => all[n] ? all[n].file + '.html' : '#');
    fs.writeFileSync(path.join(html, s.file + '.html'), `<!doctype html>\n<html lang="en">\n<head>\n<meta charset="utf-8">\n<meta name="viewport" content="width=390">\n<title>Stoic · ${s.title}</title>\n${fonts}\n<style>${css('../assets/grain.png')}</style>\n</head>\n<body>\n${body}\n</body>\n</html>\n`);
  }
}
console.log(Object.keys(all).length + ' screens written');
