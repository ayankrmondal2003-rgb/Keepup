// Shared parts of the "Momentum" look for Stoic. 1 px = 1 dp.
export const C={base:'#0A0C0A',card:'#141714',sheet:'#101410',raised:'#202720',white:'#F3F9F3',soft:'#C2C8C1',muted:'#9CA39C',
 accent:'#AAD6AE',pale:'#E6F1E5',onAccent:'#162319',onPale:'#39473A',cam:'#D2E2D1',line:'rgba(255,255,255,.08)',rim:'rgba(180,212,181,.24)'};
export const FONT="Figtree,'Segoe UI',system-ui,sans-serif";
// tracking belongs to the size
const LS={86:-3,72:-2.5,56:-1.8,42:-1.2,38:-1,34:-.8,28:-.6,24:-.4,22:-.3};
export const tx=(s,l,w,c=C.white,x='')=>`margin:0;font-size:${s}px;line-height:${l}px;font-weight:${w};color:${c};${LS[s]?`letter-spacing:${LS[s]}px;`:'letter-spacing:0;'}${x}`;
export const num='font-variant-numeric:tabular-nums;';

// ---- icons: Stoic's own paths first (viewBox, paths), then new ones on a 24 grid ----
export const I={
 progress:[18,'M3 14.25H15M4.5 11.25V8.25M9 11.25V3.75M13.5 11.25V6'],
 ranks:[18,'M12 3.75A2.25 2.25 0 0 1 12 8.25M1.5 15V13.5A3.75 3.75 0 0 1 5.25 9.75H6.75A3.75 3.75 0 0 1 10.5 13.5V15M12.75 9.75A3.75 3.75 0 0 1 16.5 13.5V15M6 3A2.25 2.25 0 1 0 6 7.5A2.25 2.25 0 1 0 6 3Z'],
 studio:[18,'M3 7.5H15M6 3.75L8.25 7.5M10.5 3.75L12.75 7.5M3 3.75H15V14.25H3V3.75Z'],
 profile:[18,'M3 15.75V14.25A3.75 3.75 0 0 1 6.75 10.5H11.25A3.75 3.75 0 0 1 15 14.25V15.75M9 3A3 3 0 1 0 9 9A3 3 0 1 0 9 3Z'],
 flag:[18,'M4.5 15.75V2.25M4.5 3H13.5L11.25 6.375L13.5 9.75H4.5'],
 trophy:[18,'M5.25 2.25H12.75V6.75A3.75 3.75 0 0 1 5.25 6.75Z','M5.25 3.75H3.375V5.25A2.25 2.25 0 0 0 5.625 7.5M12.75 3.75H14.625V5.25A2.25 2.25 0 0 1 12.375 7.5','M9 10.5V13.5M6.375 13.5H11.625V15.75H6.375Z'],
 photo:[18,'M3 12.75L6.75 9L9.75 12L12 9.75L15 12.75M12 6H12.0075M2.25 3H15.75V15H2.25V3Z'],
 rain:[24,'M7 15a4 4 0 0 1 .5-8 5 5 0 0 1 9.5 1.5A3.5 3.5 0 0 1 17 15M8 18l-1 2M12 18l-1 2M16 18l-1 2'],
 silence:[24,'M5 9v6h4l5 4V5L9 9zM17 9l4 6M21 9l-4 6'],
 lofi:[24,'M3 14v-2a9 9 0 0 1 18 0v2M3 14h3v5H3zM18 14h3v5h-3z'],
 cafe:[24,'M4 8h13v6a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 10h2a2 2 0 0 1 0 4h-2M8 3v2M12 3v2'],
 pause:[28,'M10.5 5.833V22.167M17.5 5.833V22.167'], check:[24,'M5 12.5L10 17.5L19.5 7'], close:[24,'M6 6L18 18M18 6L6 18'],
 back:[24,'M15 5.5L8.5 12L15 18.5'], next:[24,'M9 5.5L15.5 12L9 18.5'], down:[24,'M6 9.5L12 15.5L18 9.5'], up:[24,'M6 14.5L12 8.5L18 14.5'],
 arrow:[24,'M7 17L17 7M8.5 7H17V15.5'], right:[24,'M4.5 12H19.5M13.5 6L19.5 12L13.5 18'], rise:[24,'M4 16.5L9.5 11L13 14.5L20 7.5M15 7.5H20V12.5'],
 plus:[24,'M12 5.5V18.5M5.5 12H18.5'], minus:[24,'M5.5 12H18.5'],
 flame:[24,'M12 21c3.9 0 6.5-2.6 6.5-6.2 0-3.3-1.9-5.2-3.4-7.1-1.200-1.500-1.800-2.900-1.700-4.700-2.600 1-4.300 3.300-4.200 6.200-1-.5-1.600-1.400-1.800-2.500-1.300 1.700-1.900 3.900-1.900 6.200C5.500 18.300 8.100 21 12 21Z','M12 21c1.700 0 2.900-1.200 2.900-2.900 0-1.700-1.200-2.600-2.100-4.100-1.700.9-3.700 2.200-3.700 4.200C9.100 19.800 10.300 21 12 21Z'],
 sliders:[24,'M4 8H10M16 8H20M13 5A3 3 0 1 0 13 11A3 3 0 1 0 13 5ZM4 16H8M14 16H20M11 13A3 3 0 1 0 11 19A3 3 0 1 0 11 13Z'],
 flip:[24,'M4 10A8 8 0 0 1 18.500 7M20 14A8 8 0 0 1 5.500 17M18.800 3.500V7.300H15M5.200 20.500V16.700H9'],
 moon:[24,'M19.500 14.200A7.800 7.800 0 1 1 9.800 4.500A6.200 6.200 0 0 0 19.500 14.200Z'], lock:[24,'M6.500 11H17.500V19.500H6.500ZM8.500 11V8A3.500 3.500 0 0 1 15.500 8V11'],
 dim:[24,'M12 8A4 4 0 1 0 12 16A4 4 0 1 0 12 8ZM12 3.500V4.500M12 19.500V20.500M3.500 12H4.500M19.500 12H20.500M6 6L6.700 6.700M17.300 17.300L18 18M6 18L6.700 17.300M17.300 6.700L18 6'],
 timer:[24,'M12 6.500A7 7 0 1 0 12 20.500A7 7 0 1 0 12 6.500ZM12 10V13.500L14.300 15M9.800 3.500H14.200'], clock:[24,'M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4ZM12 7.700V12L14.900 13.800'],
 share:[24,'M12 15.500V4M16.500 8L12 4L7.500 8M5 12.500V19.500H19V12.500'], gear:[24,'M12 9.100A2.900 2.900 0 1 0 12 14.900A2.900 2.900 0 1 0 12 9.100Z','M9.98 5.09L10.41 2.74L13.59 2.74L14.02 5.09L15.45 5.68L17.43 4.32L19.68 6.57L18.32 8.55L18.91 9.98L21.26 10.41L21.26 13.59L18.91 14.02L18.32 15.45L19.68 17.43L17.43 19.68L15.45 18.32L14.02 18.91L13.59 21.26L10.41 21.26L9.98 18.91L8.55 18.32L6.57 19.68L4.32 17.43L5.68 15.45L5.09 14.02L2.74 13.59L2.74 10.41L5.09 9.98L5.68 8.55L4.32 6.57L6.57 4.32L8.55 5.68Z'],
 more:[24,'M5.500 12H5.510M12 12H12.010M18.500 12H18.510'], book:[24,'M12 7C10 5.500 7 5 4 5.500V18.500C7 18 10 18.500 12 20C14 18.500 17 18 20 18.500V5.500C17 5 14 5.500 12 7ZM12 7V20'], calendar:[24,'M4.500 6.500H19.500V19.500H4.500ZM4.500 10.500H19.500M8.500 4V7.500M15.500 4V7.500'],
 bell:[24,'M6.500 16.500V11A5.500 5.500 0 0 1 17.500 11V16.500L19 18H5ZM10.300 20.500H13.700'], wave:[24,'M4 12V12.010M8 8.500V15.500M12 5V19M16 8.500V15.500M20 12V12.010'], download:[24,'M12 4V15.500M16.500 11.500L12 15.500L7.500 11.500M5 15V20H19V15'], target:[24,'M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4ZM12 8.500A3.500 3.500 0 1 0 12 15.500A3.500 3.500 0 1 0 12 8.500Z'], tag:[24,'M4.500 4.500H12L20 12.500L12.500 20L4.500 12ZM8.500 8.500H8.510'], camera:[24,'M4 8H7.500L9 5.500H15L16.500 8H20V18.500H4ZM12 9.700A3.300 3.300 0 1 0 12 16.300A3.300 3.300 0 1 0 12 9.700Z'], clip:[24,'M7.500 3.500H16.500V20.500H7.500ZM10.500 9.300V14.700L14.700 12Z'], chat:[24,'M4.500 19.500L5.800 15.700A8 8 0 1 1 8.600 18.500ZM9 10.500H15M9 13.500H13'],
 freeze:[24,'M12 3.500V20.500M4.600 7.750L19.400 16.250M19.400 7.750L4.600 16.250M9.500 4.800L12 7L14.500 4.800M9.500 19.200L12 17L14.500 19.200'],
 updown:[24,'M8 9.500L12 5.500L16 9.500M8 14.500L12 18.500L16 14.500'], pencil:[24,'M5 19L5.900 15.200L15.700 5.400L18.600 8.300L8.800 18.100Z'],
};
export const ic=(n,s=22,c='currentColor',w=1.6)=>{const [v,...p]=I[n];return `<svg aria-hidden="true" width="${s}" height="${s}" viewBox="0 0 ${v} ${v}" fill="none" stroke="${c}" stroke-width="${(w*v/s).toFixed(3)}" stroke-linecap="round" stroke-linejoin="round" style="display:block;flex:none">${p.map(d=>`<path d="${d}"></path>`).join('')}</svg>`;};
export const fillIc=(n,s,c)=>{const P={play:'M8 5.500L18.500 12L8 18.500Z',star:'M12 3.200L14.700 9L21 9.700L16.300 14L17.600 20.300L12 17.100L6.400 20.300L7.700 14L3 9.700L9.300 9Z'};return `<svg aria-hidden="true" width="${s}" height="${s}" viewBox="0 0 24 24" fill="${c}" stroke="${c}" stroke-width="1.600" stroke-linejoin="round" style="display:block;flex:none"><path d="${P[n]}"></path></svg>`;};
export const LOGO='#F8F8F2';
export const symbol=(h,c=LOGO)=>`<svg aria-hidden="true" width="${(h*60/64).toFixed(1)}" height="${h}" viewBox="0 0 60 64" fill="${c}" style="display:block;flex:none"><path d="M0 0H60V15H21L39 25L19 35L0 25V0Z"></path><path d="M60 64H0V49H39L21 39L41 29L60 39V64Z"></path></svg>`;

// Figma's lockup: symbol box 30 (drawing inset 16.67% / 14.44%), gap 5, "Stoic" Inter Medium 22, tracking -4.35%
export const logo=(box=30,size=22,gap=5)=>`<div role="img" aria-label="Stoic" style="display:flex;align-items:center;gap:${gap}px"><span style="display:flex;align-items:center;justify-content:center;width:${box}px;height:${box}px">${symbol((box*.7112).toFixed(1))}</span><span style="font-family:Inter,sans-serif;font-size:${size}px;line-height:${Math.round(size*1.087)}px;font-weight:500;letter-spacing:${(-size*.0435).toFixed(2)}px;color:${LOGO}">Stoic</span></div>`;

// ---- surfaces ----
export const glass=`background:rgba(12,21,13,.42);box-shadow:inset 0 0 0 1px rgba(198,221,198,.22),inset 0 6px 14px rgba(0,0,0,.28)`;
export const edge=(l=16,r=16,a=.8,pos='top')=>`<div aria-hidden="true" style="position:absolute;${pos}:0;left:${l}%;right:${r}%;height:1px;background:linear-gradient(90deg,rgba(236,247,236,0),rgba(236,247,236,${a}),rgba(236,247,236,0))"></div>`;
const dots=[[5,14,.7],[9,38,.45],[16,20,.5],[23,48,.35],[33,12,.5],[47,30,.35],[58,16,.6],[66,42,.4],[74,14,.55],[83,34,.6],[91,18,.5],[96,46,.35]];
export const specks=`<div aria-hidden="true" style="position:absolute;top:0;left:0;right:0;height:56px;pointer-events:none;background-image:${dots.map(([x,y,a])=>`radial-gradient(circle at ${x}% ${y}px,rgba(227,241,226,${a}) 0,rgba(227,241,226,${a}) .7px,transparent 1.300px)`).join(',')}"></div>`;
export const cardBg=`background:linear-gradient(180deg,rgba(67,90,69,.42) 0,rgba(35,46,36,.24) 38%,rgba(20,23,20,0) 78%),${C.card}`;
export const card=(inner,{p=18,r=24,tint=false,rim=false,x='',top=false}={})=>`<div style="position:relative;box-sizing:border-box;border-radius:${r}px;padding:${p}px;overflow:hidden;${tint?cardBg:`background:${C.card}`};box-shadow:inset 0 0 0 1px ${rim?C.rim:'rgba(255,255,255,.055)'};${x}">${top?edge()+specks:''}${inner}</div>`;
export const round=(inner,{s=48,label,href,bg=glass,x=''}={})=>href?`<a href="${href}" aria-label="${label}" style="display:flex;align-items:center;justify-content:center;width:${s}px;height:${s}px;border-radius:${s/2}px;flex:none;color:${C.white};${bg};${x}">${inner}</a>`:`<button type="button" aria-label="${label}" style="display:flex;align-items:center;justify-content:center;width:${s}px;height:${s}px;border-radius:${s/2}px;flex:none;border:0;padding:0;cursor:pointer;color:${C.white};${bg};${x}">${inner}</button>`;
export const accentBg=`background:linear-gradient(100deg,#9EC7A2 0%,#B1DBB3 58%,#AAD6AE 100%);box-shadow:inset 0 1px 0 rgba(255,255,255,.45),0 8px 26px rgba(170,214,174,.16)`;
export const btn=(label,{href,icon='',h=52,bg=accentBg,c=C.onAccent,x='',s=16,after=''}={})=>{const st=`display:flex;align-items:center;justify-content:center;gap:9px;box-sizing:border-box;height:${h}px;border-radius:${h/2}px;padding:0 22px;border:0;cursor:pointer;font-family:inherit;font-size:${s}px;line-height:20px;font-weight:600;color:${c};white-space:nowrap;${bg};${x}`;return href?`<a href="${href}" style="${st}">${icon}<span>${label}</span>${after}</a>`:`<button type="button" style="${st}">${icon}<span>${label}</span>${after}</button>`;};
export const darkBtn=`background:${C.raised};box-shadow:inset 0 0 0 1px rgba(255,255,255,.07)`;
export const tabs=(items,sel,{h=46,links=[]}={})=>`<div role="group" aria-label="Choose" style="display:grid;grid-template-columns:repeat(${items.length},minmax(0,1fr));gap:8px">${items.map((t,i)=>{const on=i===sel,st=`display:flex;align-items:center;justify-content:center;height:${h}px;border-radius:${h/2}px;border:0;padding:0;cursor:pointer;font-family:inherit;font-size:15px;line-height:20px;font-weight:${on?600:500};color:${on?C.onAccent:C.soft};${on?accentBg:'background:rgba(6,12,7,.44);box-shadow:inset 0 0 0 1px rgba(255,255,255,.06),inset 0 5px 12px rgba(0,0,0,.34)'}`;return links[i]?`<a href="${links[i]}" style="${st}">${t}</a>`:`<button type="button" aria-pressed="${on}" style="${st}">${t}</button>`;}).join('')}</div>`;
export const pill=(t,{c=C.soft,bg='rgba(255,255,255,.075)',h=30,s=13,w=500,x='',icon=''}={})=>`<span style="display:inline-flex;align-items:center;gap:6px;height:${h}px;padding:0 ${Math.round(h*.42)}px;border-radius:${h/2}px;background:${bg};${tx(s,s===12?16:17,w,c)};white-space:nowrap;flex:none;${num}${x}">${icon}${t}</span>`;
export const h2=(t,right='')=>`<div style="display:flex;align-items:center;justify-content:space-between;gap:12px;min-height:32px"><h2 style="${tx(22,27,500,C.white)}">${t}</h2>${right}</div>`;
export const textLink=(t,href='#',c=C.accent)=>`<a href="${href}" style="display:flex;align-items:center;min-height:44px;margin:-6px 0;${tx(14,19,500,c)}">${t}</a>`;
// glowing tube with a small tick and a hatched rest
export const tube=(pct,{h=30,glow=true}={})=>{const full=pct>=100;return `<div role="img" aria-label="${Math.round(pct)} percent" style="display:flex;align-items:center;gap:4px;height:${h}px">
<div style="box-sizing:border-box;width:${full?100:pct}%;min-width:${h}px;height:${h}px;border-radius:${h/2}px;background:linear-gradient(180deg,#A4C8A5,#C2DEC3 50%,#9FC3A0);box-shadow:inset 0 0 ${Math.round(h*.34)}px ${Math.max(1,Math.round(h*.09))}px #729876,inset 0 0 0 1px #7EA482${glow?',0 0 24px rgba(170,214,174,.22)':''}"></div>${full?'':`
<div style="width:4px;height:${Math.max(5,Math.round(h*.34))}px;border-radius:2px;background:${C.accent};flex:none"></div>
<div style="flex:1;height:${h}px;border-radius:${h/2}px;background:repeating-linear-gradient(104deg,rgba(230,238,230,.34) 0,rgba(230,238,230,.34) 1px,rgba(255,255,255,.035) 1.600px,rgba(255,255,255,.035) 5px);box-shadow:inset 0 0 0 1px rgba(255,255,255,.05)"></div>`}</div>`;};
export const seg=(n,on,{h=8,gap=5,c=C.accent,part=0}={})=>`<div aria-hidden="true" style="display:grid;grid-template-columns:repeat(${n},minmax(0,1fr));gap:${gap}px">${Array.from({length:n},(_,i)=>`<div style="height:${h}px;border-radius:${h/2}px;overflow:hidden;background:${i<on?c:'rgba(255,255,255,.12)'}">${i===on&&part?`<div style="height:${h}px;width:${part}%;border-radius:${h/2}px;background:${c}"></div>`:''}</div>`).join('')}</div>`;
const AV={J:['#E6F1E5','#AAD6AE'],M:['#CADBC9','#80A081'],L:['#ACBCB1','#597264'],P:['#CBD5C4','#818F73'],S:['#B2C4B9','#6B746F'],Z:['#CAD5CD','#738C7B'],A:['#D2DCD3','#869A88']};
export const avatar=(l,s=48,{ring='',x=''}={})=>`<div aria-hidden="true" style="display:flex;align-items:center;justify-content:center;width:${s}px;height:${s}px;border-radius:${s/2}px;flex:none;background:linear-gradient(145deg,${AV[l][0]},${AV[l][1]});${ring?`box-shadow:0 0 0 3px ${C.base},0 0 0 5px ${ring};`:''}${tx(Math.round(s*.4),Math.round(s*.5),600,C.onAccent)};${x}">${l}</div>`;

// ---- navigation: floating glass bar, Record raised in the middle ----
export const nav=(sel)=>{const it=[['progress','Progress','Main'],['ranks','Ranks','Ranks'],null,['studio','Studio','Studio'],['profile','Profile','Profile']];
 const cell=(x,i)=>!x?`<a href="Record.dc.html" style="position:relative;display:flex;flex-direction:column;align-items:center;justify-content:flex-end;padding-bottom:7px;${tx(12,16,600,C.white)}"><span aria-hidden="true" style="position:absolute;top:-25px;left:50%;margin-left:-29px;width:58px;height:58px;border-radius:29px;display:flex;align-items:center;justify-content:center;background:radial-gradient(circle at 50% 42%,#DBEFDB 0%,#B3DBB5 48%,#97C29C 100%);box-shadow:inset 0 0 0 1px rgba(255,255,255,.5),0 0 0 5px rgba(10,12,10,.55),0 8px 28px rgba(170,214,174,.34)"><span style="box-sizing:border-box;width:26px;height:26px;border-radius:13px;border:2.500px solid ${C.onAccent};display:flex;align-items:center;justify-content:center"><span style="width:11px;height:11px;border-radius:6px;background:${C.onAccent}"></span></span></span><span>Record</span></a>`
 :`<a href="${x[2]}.dc.html"${i===sel?' aria-current="page"':''} style="display:flex;flex-direction:column;align-items:center;justify-content:center;gap:3px;border-radius:28px;${i===sel?'background:linear-gradient(180deg,rgba(255,255,255,.17),rgba(255,255,255,.075));box-shadow:inset 0 1px 0 rgba(255,255,255,.2);':''}${tx(12,16,i===sel?600:500,i===sel?C.accent:C.cam)}">${ic(x[0],22,'currentColor',1.6)}<span>${x[1]}</span></a>`;
 return `<div aria-hidden="true" style="position:absolute;left:0;right:0;bottom:0;height:132px;pointer-events:none;background:linear-gradient(180deg,rgba(10,12,10,0),rgba(10,12,10,.8) 44%,#0A0C0A 78%)"></div>
<nav aria-label="Main" style="position:absolute;left:16px;right:16px;bottom:16px;height:66px;box-sizing:border-box;padding:5px;border-radius:33px;display:grid;grid-template-columns:repeat(2,minmax(0,1fr)) 72px repeat(2,minmax(0,1fr));background:linear-gradient(180deg,rgba(47,58,47,.93),rgba(20,25,20,.97));box-shadow:inset 0 0 0 1px rgba(255,255,255,.13),inset 0 1px 0 rgba(255,255,255,.24),0 16px 36px rgba(0,0,0,.6)">${it.map(cell).join('')}</nav>`;};

// ---- the screen: green light from the top left, fine grain, scrolling page, navigation ----
export const glowBg=`radial-gradient(150% 70% at 0% 0%,#405642 0%,#334334 24%,rgba(33,44,34,.86) 46%,rgba(18,30,19,.5) 64%,rgba(10,12,10,0) 86%),${C.base}`;
export const screen=(inner,{sel=-1,offset=0,bg=glowBg,scroll=true,h=844}={})=>`<div style="position:relative;width:390px;height:${h}px;overflow:hidden;background:${bg};color:${C.white};font-family:${FONT};font-size:15px;line-height:20px;-webkit-font-smoothing:antialiased">
<div class="grain" aria-hidden="true" style="position:absolute;inset:0;opacity:.5;pointer-events:none"></div>
<main style="position:absolute;inset:0;${scroll&&!offset?'overflow-y:auto;scrollbar-width:none':'overflow:hidden'}"><div style="${offset?`margin-top:-${offset}px`:''}">${inner}</div></main>
${sel>=0?nav(sel):''}</div>`;
