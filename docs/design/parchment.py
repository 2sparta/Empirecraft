# Procedural parchment for 9x6 menus: 176x222 GUI at (M,M) in a 256x256 texture, torn margin M around it.
import random, math, sys
from PIL import Image, ImageDraw, ImageFilter
M=10; W,H=176,222; random.seed(1847)
img=Image.new("RGBA",(256,256),(0,0,0,0))
# value noise
def noise(w,h,cell,seed):
    rnd=random.Random(seed); gw,gh=w//cell+2,h//cell+2
    g=[[rnd.random() for _ in range(gw)] for _ in range(gh)]
    out=[[0]*w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            fx,fy=x/cell,y/cell; ix,iy=int(fx),int(fy); tx,ty=fx-ix,fy-iy
            tx=tx*tx*(3-2*tx); ty=ty*ty*(3-2*ty)
            a=g[iy][ix]*(1-tx)+g[iy][ix+1]*tx; b=g[iy+1][ix]*(1-tx)+g[iy+1][ix+1]*tx
            out[y][x]=a*(1-ty)+b*ty
    return out
TW,TH=W+2*M,H+2*M
n1=noise(TW,TH,24,1); n2=noise(TW,TH,7,2); n3=noise(TW,TH,3,3)
# torn edge: distance threshold per side wobble
edge=noise(TW,TH,4,9)
px=img.load()
for y in range(TH):
    for x in range(TW):
        d=min(x,y,TW-1-x,TH-1-y)  # 0..
        lim=M*0.35+edge[y][x]*M*0.6
        inside = x>=M and y>=M and x<M+W and y<M+H
        if not inside and d<lim: continue
        v=0.55*n1[y][x]+0.3*n2[y][x]+0.15*n3[y][x]
        # darker towards the edges (aged)
        c=min(x-M+M, y, TW-1-x, TH-1-y)
        age=max(0.0,1.0-c/22.0)
        r=int(232-40*v-60*age); g=int(212-42*v-62*age); b=int(166-44*v-62*age)
        px[x,y]=(max(0,r),max(0,g),max(0,b),255)
d=ImageDraw.Draw(img)
ink=(92,62,34,255); ink2=(120,86,50,255)
# double ink frame inside the GUI
d.rectangle([M+3,M+3,M+W-4,M+H-4],outline=ink)
d.rectangle([M+5,M+5,M+W-6,M+H-6],outline=ink2)
# an ink flourish where the player's inventory used to be (not on the plain ledger sheet: --plain)
plain='--plain' in sys.argv
cx,cy=M+W//2,M+176
if not plain:
    d.line([cx-46,cy,cx-8,cy],fill=ink2); d.line([cx+8,cy,cx+46,cy],fill=ink2)
    d.polygon([(cx,cy-5),(cx+5,cy),(cx,cy+5),(cx-5,cy)],outline=ink,fill=ink2)
    d.ellipse([cx-50,cy-2,cx-46,cy+2],fill=ink); d.ellipse([cx+46,cy-2,cx+50,cy+2],fill=ink)
def slot(x,y):
    x+=M; y+=M
    for yy in range(y+1,y+17):
        for xx in range(x+1,x+17):
            r,g,b,a=px[xx,yy]; px[xx,yy]=(int(r*0.86),int(g*0.84),int(b*0.80),255)
    def mix(xx,yy,c,t):
        r,g,b,a=px[xx,yy]; px[xx,yy]=(int(r*(1-t)+c[0]*t),int(g*(1-t)+c[1]*t),int(b*(1-t)+c[2]*t),255)
    for i in range(17):
        mix(x+i,y,(90,60,32),0.7); mix(x,y+i,(90,60,32),0.7)
        mix(x+1+i,y+17,(245,232,200),0.6); mix(x+17,y+1+i,(245,232,200),0.6)
img.save(sys.argv[1])
prev=img.crop((0,0,TW,TH)).resize((TW*3,TH*3),Image.NEAREST); bg=Image.new("RGBA",prev.size,(40,40,40,255)); bg.alpha_composite(prev); bg.save(sys.argv[2])
