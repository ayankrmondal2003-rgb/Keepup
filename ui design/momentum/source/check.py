"""Checks every drawn screen: cut-off text, tap targets under 44, text under 12, missing pictures, weak contrast.

    python check.py                  every screen (run render.py first: contrast is measured on the pictures)
    python check.py 01 02_Ranks      only names that start like this

Expected leftovers: chart bubbles float outside their tube on purpose, and text that passes behind the
bottom bar, a sticky button or a dimmed background reads as low contrast.
"""
import html, json, os, re, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
import numpy as np
from PIL import Image
sys.dont_write_bytecode = True
from render import CHROME, LANES, ROOT

SCRIPT = r"""<script>window.addEventListener('load',async()=>{await document.fonts.ready;
const out={cut:[],small:[],tiny:[],missing:[],text:[],fonts:[...document.fonts].filter(f=>f.status==='loaded').map(f=>f.family+' '+f.weight)};
const seen=r=>r.width>0&&r.height>0&&r.bottom>0&&r.top<844&&r.right>0&&r.left<390;
document.querySelectorAll('a,button').forEach(e=>{const r=e.getBoundingClientRect();if(seen(r)&&(r.width<43.5||r.height<43.5))out.small.push([(e.getAttribute('aria-label')||e.textContent).trim().slice(0,30),Math.round(r.width),Math.round(r.height)]);});
document.querySelectorAll('img').forEach(e=>{if(!e.naturalWidth)out.missing.push(e.src)});
const walk=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);
while(walk.nextNode()){const n=walk.currentNode,e=n.parentElement;if(!n.textContent.trim()||['SCRIPT','STYLE'].includes(e.tagName)||e.closest('svg'))continue;
const g=document.createRange();g.selectNodeContents(n);const r=g.getBoundingClientRect();if(!seen(r))continue;
const c=getComputedStyle(e),t=n.textContent.trim().slice(0,46);
if(parseFloat(c.fontSize)<12)out.tiny.push([t,c.fontSize]);
if(r.right>390.5||r.left<-.5)out.cut.push([t,Math.round(r.left),Math.round(r.right)]);
for(let p=e;p&&p.tagName!=='MAIN'&&p.tagName!=='BODY';p=p.parentElement){const q=p.getBoundingClientRect(),s=getComputedStyle(p);
if((s.display!=='inline'&&s.position!=='static'&&(r.right>q.right+1||r.left<q.left-1||r.bottom>q.bottom+3||r.top<q.top-3))||(s.display.includes('flex')&&r.right>q.right+1)){out.cut.push([t,'outside its box']);break;}}
out.text.push([t,r.left,r.top,r.right,r.bottom,c.color,parseFloat(c.fontSize),+c.fontWeight,c.backgroundClip]);}
const d=document.createElement('pre');d.id='check';d.textContent=JSON.stringify(out);document.body.appendChild(d);});</script></body>"""


def luminance(rgb):
    c = np.asarray(rgb, float) / 255
    c = np.where(c <= .03928, c / 12.92, ((c + .055) / 1.055) ** 2.4)
    return .2126 * c[0] + .7152 * c[1] + .0722 * c[2]


def weak(found, picture):
    low = []
    for text, left, top, right, bottom, colour, size, weight, clip in found:
        area = picture[int(max(0, top * 2)):int(min(1688, bottom * 2)), int(max(0, left * 2)):int(min(780, right * 2))].reshape(-1, 3)
        if len(area) < 20 or clip == "text":
            continue
        parts = [float(v) for v in re.findall(r"[\d.]+", colour)]
        front, alpha = np.array(parts[:3]), parts[3] if len(parts) > 3 else 1
        grey = np.array([.2126, .7152, .0722])
        far = area[np.argsort(abs(area @ grey - front @ grey))[int(len(area) * .45):]]  # the pixels least like the text
        back = np.median(far, axis=0)
        a, b = luminance(front * alpha + back * (1 - alpha)), luminance(back)
        ratio = (max(a, b) + .05) / (min(a, b) + .05)
        if ratio < (3 if size >= 24 or (size >= 18.6 and weight >= 600) else 4.5):
            low.append([text, round(float(ratio), 1), f"{size:g}px", f"y {int(top)}"])
    return low


def check(name, profile):
    source = os.path.join(ROOT, "html", name + ".html")
    copy = os.path.join(profile, name + ".html")
    base = "file:///" + os.path.join(ROOT, "html").replace("\\", "/").replace(" ", "%20") + "/"
    with open(source, encoding="utf-8") as f, open(copy, "w", encoding="utf-8") as g:
        g.write(f.read().replace("<head>", f'<head><base href="{base}">').replace("</body>", SCRIPT))
    page = subprocess.run([CHROME, "--headless=new", "--hide-scrollbars", f"--user-data-dir={profile}/chrome", "--allow-file-access-from-files",
                           "--window-size=700,1000", "--virtual-time-budget=6000", "--dump-dom", "file:///" + copy.replace("\\", "/")],
                          capture_output=True, timeout=60).stdout.decode("utf-8", "ignore")
    found = json.loads(html.unescape(re.search(r'<pre id="check">(.*?)</pre>', page, re.S).group(1)))
    picture = np.asarray(Image.open(os.path.join(ROOT, "pictures", name + ".jpg")).convert("RGB")).astype(float)
    result = {k: found[k] for k in ("cut", "small", "tiny", "missing")}
    result["low contrast"] = weak(found["text"], picture)
    return name, found["fonts"], {k: v for k, v in result.items() if v}


def lane(names):
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profile:
        return [check(name, profile) for name in names]


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    pages = sorted(f[:-5] for f in os.listdir(os.path.join(ROOT, "html")) if f.endswith(".html"))
    wanted = [p for p in pages if not sys.argv[1:] or any(p.startswith(a) for a in sys.argv[1:])]
    with ThreadPoolExecutor(LANES) as pool:
        results = sorted(sum(pool.map(lane, [wanted[k::LANES] for k in range(LANES)]), []))
    print("fonts:", ", ".join(sorted({f for _, fonts, _ in results for f in fonts})))
    for name, _, problems in results:
        print(f"{name}: {json.dumps(problems, ensure_ascii=False) if problems else 'fine'}")
