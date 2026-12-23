# Preview of TownLedger: same coordinates as the Java code; text widths approximate Minecraft's 6 px glyphs.
from PIL import Image, ImageDraw, ImageFont
import os, sys
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../neoforge/town-menu-art/src/main/resources/assets/empirecraft_menu_art/textures/')+'/'
S=4; M=10; W,H=176,222
INK=(58,38,20); FADED=(125,99,71); GREEN=(62,94,34); RED=(142,43,28)
FONT='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
def mcw(s): return sum(4 if c==' ' else 2 if c in '.:,·!i|l' else 6 for c in s)
img=Image.new('RGBA',((W+2*M+30)*S,(H+2*M+30)*S),(36,40,44,255))
sheet=Image.open(R+'gui/ledger.png').crop((0,0,W+2*M,H+2*M)).resize(((W+2*M)*S,(H+2*M)*S),Image.NEAREST)
img.alpha_composite(sheet,(15*S,15*S)); ox=oy=(15+M)*S; d=ImageDraw.Draw(img)
def text(s,x,y,col,k=1.0):
    f=ImageFont.truetype(FONT,int(7.4*k*S)); w=d.textlength(s,font=f); target=mcw(s)*k*S
    # stretch to Minecraft's width
    tmp=Image.new('RGBA',(int(w)+4,int(10*k*S)+4)); ImageDraw.Draw(tmp).text((0,0),s,fill=col,font=f)
    tmp=tmp.resize((max(1,int(target)),tmp.height)); img.alpha_composite(tmp,(int(ox+x*S),int(oy+y*S)))
def fitted(s,x,y,width,scale,col,mn=.7):
    k=scale if mcw(s)*scale<=width else max(mn,min(scale,width/mcw(s)))
    while mcw(s)*k>width: s=s[:-2]+'…'
    text(s,x,y+(1-k/scale)*4*scale,col,k)
def fill(x0,y0,x1,y1,rgba): img.alpha_composite(Image.new('RGBA',((x1-x0)*S,(y1-y0)*S),rgba),(ox+x0*S,oy+y0*S))
def frame(x,y,w,h,c): d.rectangle([ox+x*S,oy+y*S,ox+(x+w)*S-1,oy+(y+h)*S-1],outline=c,width=S)
def icon(n,x,y): img.alpha_composite(Image.open(R+'item/'+n+'.png').convert('RGBA').resize((16*S,16*S),Image.NEAREST),(ox+x*S,oy+y*S))
def rule(y):
    fill(18,y,83,y+1,FADED+(255,)); fill(93,y,158,y+1,FADED+(255,)); fill(87,y-2,90,y+3,INK+(255,)); fill(86,y-1,91,y+2,INK+(255,))
icon('crown',12,9); icon('crown',148,9)
name='Тестова Русь'; k=1.5 if mcw(name)*1.5<=118 else 1
text(name,88-mcw(name)*k/2,9,INK,k)
sub='Жителів: 3  ·  Нація: Русь'; text(sub,88-mcw(sub)/2,26,FADED)
rule(38)
cards=[('ascend','Розвиток','3.5 (+0.1/добу)'),('people','Люди','12 (+1.3/добу)'),('garrison','Армія','4/20'),('wheat','Ополчення','0/6')]
for i,(ic,t,v) in enumerate(cards):
    x=10+(i%2)*82; y=44+(i//2)*28
    fill(x+1,y+1,x+73,y+23,(96,56,24,0x16)); frame(x,y,74,24,FADED); icon(ic,x+3,y+4)
    fitted(t,x+21,y+3,51,1,INK); fitted(v,x+21,y+14,51,.75,GREEN,.55)
rule(103)
btn=[('castle','Будівлі',0),('map','Села',0),('recruitment','Рекрути',1),('provisions','Провізія',0),('quill','Підпис',0),('treaty','Феодальне',0),('union','Дипломатія',0),('close','Закрити',0)]
for i,(ic,t,hov) in enumerate(btn):
    x=10+(i%2)*82; y=109+(i//2)*23
    fill(x+1,y+1,x+73,y+19,(96,56,24,0x40 if hov else 0x1e)); frame(x,y,74,20,INK); fill(x+2,y+20,x+74,y+21,(64,32,16,0x30))
    icon(ic,x+3,y+2); fitted(t,x+21,y+6,51,1,INK)
h='Підказка: наведіть на кнопку.'; text(h,88-mcw(h)*.75/2,206,FADED,.75)
img.save(sys.argv[1] if len(sys.argv)>1 else 'town-ledger-preview.png')
