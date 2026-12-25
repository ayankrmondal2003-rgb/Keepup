"""Makes the light pages in ../html from the dark ones in ../../html.  python light.py  (needs numpy, beautifulsoup4)"""
import re,os,sys,numpy as np
from bs4 import BeautifulSoup
HERE=os.path.dirname(os.path.abspath(__file__)); SRC=os.path.join(HERE,'../../html'); OUT=os.path.join(HERE,'../html')
M1=np.array([[.4122214708,.5363325363,.0514459929],[.2119034982,.6806995451,.1073969566],[.0883024619,.2817188376,.6299787005]])
M2=np.array([[.2104542553,.7936177850,-.0040720468],[1.9779984951,-2.4285922050,.4505937099],[.0259040371,.7827717662,-.8086757660]])
I1,I2=np.linalg.inv(M1),np.linalg.inv(M2)
def lch(c):
    c=np.array(c,float)/255; l=np.where(c<=.04045,c/12.92,((c+.055)/1.055)**2.4); a=M2@np.cbrt(M1@l); return a[0],np.hypot(a[1],a[2]),np.arctan2(a[2],a[1])
def rgb(L,C,h):
    for k in np.linspace(1,0,21):
        l=I1@((I2@np.array([L,C*k*np.cos(h),C*k*np.sin(h)]))**3)
        if l.min()>-.002 and l.max()<1.002: break
    l=np.clip(l,0,1); return tuple(int(round(x*255)) for x in np.where(l<=.0031308,l*12.92,1.055*l**(1/2.4)-.055))
X=[0,.15,.22,.265,.33,.46,.535,.64,.68,.83,.97,1]; Y=[.97,.965,.95,.925,.88,.80,.72,.62,.58,.46,.25,.24]
FIX={'0A0C0A':'F2F6F0','141714':'FFFFFF','101410':'F8FAF6','202720':'E7EEE5','181C18':'EDF2EB','405642':'C4DDC3','334334':'D8E8D6','9CA39C':'566258','C2C8C1':'444F46','F8F8F2':'3E5846','202B21':'EEF5EC','131B14':'F6FAF4','39473A':'E8F3E8','EEF6EE':'2B4B35','E4EFE3':'30543C','B3CCB3':'446D50','7D9D7F':'4F7A58','E6F1E5':'4E8359','A4C8A5':'4E8159','C2DEC3':'5F9469','9FC3A0':'4B7D56','729876':'3C6C48'}
FIX={tuple(int(k[i:i+2],16) for i in(0,2,4)):tuple(int(v[i:i+2],16) for i in(0,2,4)) for k,v in FIX.items()}
def inv(c):
    if c in FIX: return FIX[c]
    L,C,h=lch(c); return rgb(float(np.interp(L,X,Y)),C*1.12 if C>.02 else C,h)
def css(s,hide=False):
    accent='inset 0 1px 0 rgba(255,255,255,.45)' in s
    def rg(m):
        c=tuple(int(x) for x in m.group(1,2,3)); a=float(m.group(4))
        if c==(0,0,0): return 'rgba(24,48,32,%.3f)'%(a*.32)
        if c==(5,7,5): return m.group(0)                       # dim behind sheets
        if c in((236,247,236),(230,240,230)): return 'rgba(255,255,255,%s)'%m.group(4) if c[0]==236 else 'rgba(255,255,255,0)'
        if c==(255,255,255):
            if accent and a>=.4: return 'rgba(255,255,255,.22)'
            return 'rgba(38,88,54,%.3f)'%min(1,a*1.25)
        if c==(47,58,47): return 'rgba(255,255,255,.94)'
        if c==(20,25,20): return 'rgba(246,250,245,.97)'
        if c==(33,44,34): return 'rgba(230,240,228,%s)'%m.group(4)
        if c==(67,90,69): return 'rgba(203,225,202,%.2f)'%(a*1.3)
        if c==(35,46,36): return 'rgba(230,241,228,%.2f)'%(a*1.5)
        return 'rgba(%d,%d,%d,%s)'%(*inv(c),m.group(4))
    s=re.sub(r'rgba\((\d+),\s*(\d+),\s*(\d+),\s*([\d.]+)\)',rg,s)
    return re.sub(r'#([0-9A-Fa-f]{6})\b',lambda m:'#%02X%02X%02X'%inv(tuple(int(m.group(1)[i:i+2],16) for i in(0,2,4))),s)
def page(f):
    b=BeautifulSoup(open(f'{SRC}/{f}',encoding='utf-8').read(),'html.parser'); keep=set()
    for im in b.find_all('img'):
        if 'hourglass' in im['src']: continue
        for a in im.parents:
            st=a.get('style','') if a.attrs else ''
            if 'padding' in st or a.name=='main': break
            if 'overflow:hidden' in st: keep.add(id(a)); break
    def walk(n):
        for t in n.find_all(True,recursive=False):
            if id(t) in keep: continue
            st=t.get('style','')
            if 'radial-gradient(circle at 5% 14px' in st: t['style']='display:none'; continue
            if 'linear-gradient(145deg' in st: t['style']=re.sub(r'(box-shadow:[^;]*)',lambda m:css(m.group(1)),st); continue
            for k in('style','fill','stroke'):
                if t.get(k): t[k]=css(t[k])
            if t.name=='style': t.string=css(t.string)
            walk(t)
    walk(b); s=str(b).replace('../assets/','../../assets/').replace('opacity:.5;pointer-events','opacity:.22;pointer-events'); open(f'{OUT}/{f}','w',encoding='utf-8',newline='\n').write(s)
if __name__=='__main__':
    for f in sorted(os.listdir(SRC)):
        if not f.startswith('03'): page(f)
    print({k:'#%02X%02X%02X'%inv(tuple(int(k[i:i+2],16) for i in(0,2,4))) for k in('AAD6AE','F3F9F3','162319','E6F1E5','B6DDB7','293E2E')})
