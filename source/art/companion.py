"""Assemble the offline field book. Photos are untouched game captures, stored separately."""
from livery import *
def sites():
    for line in (DATA/'northwind.tsv').read_text(encoding='utf8').splitlines():
        if not line.strip() or line.startswith('#'):continue
        h,t,x,y,z,turn=map(int,line.split())
        offset=0 if h==0 else 34 if h>7 else (47,30,21)[t]
        dx,dz=[(0,1),(-1,0),(0,-1),(1,0)][turn]
        yield dict(name=CROWNS[h][-1][t],h=h,t=t,id=h*3+t,x=x,y=y,z=z,ax=x+offset*dx,az=z+offset*dz)
if __name__=='__main__':
    dest=ROOT/'guide';dest.mkdir(exist_ok=True)
    siteData=json.dumps(list(sites()),ensure_ascii=False,separators=(',',':'))
    houses=(DATA/'crowns.json').read_text(encoding='utf8')
    text=Path(__file__).with_suffix('.html').read_text(encoding='utf8')
    (dest/'index.html').write_text(text.replace('__SITES__',siteData).replace('__HOUSES__',houses),encoding='utf8')
