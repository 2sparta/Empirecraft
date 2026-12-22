# Preview of menu-art Ledger pages (recruits, village, list, long list): same coordinates as Ledger.pageLayout; text widths approximate.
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

base=img.copy()
def page(title, sub, headicon, body, nav, out):
    global img, d
    img = base.copy(); d = ImageDraw.Draw(img)
    k = max(.75, min(1.5, 118 / mcw(title)))
    text(title, 88 - mcw(title) * k / 2, 9 + (1.5 - k) * 4, INK, k)
    if headicon: icon(headicon, 12, 9); icon(headicon, 148, 9); text(sub, 88 - mcw(sub) / 2, 26, FADED)
    rule(38)
    n = len(body)
    for i, (ic, t, st) in enumerate(body):
        if n <= 10: x = 10 + (i % 2) * 82; y = 44 + (i // 2) * 23; w, h = 74, 20
        elif n <= 16: x = 10 + (i % 2) * 80; y = 44 + (i // 2) * 17; w, h = 76, 15
        elif n <= 24: x = 10 + (i % 3) * 53; y = 44 + (i // 3) * 17; w, h = 50, 15
        else: x = 11 + (i % 8) * 19 + (i % 8) // 2; y = 44 + (i // 8) * 20; w, h = 18, 18
        col = RED if st == 'u' else FADED if st == 'l' else INK
        fill(x + 1, y + 1, x + w - 1, y + h - 1, (48, 32, 16, 0x30) if st == 'l' else (96, 56, 24, 0x1e)); frame(x, y, w, h, col)
        if n <= 10: icon(ic, x + 3, y + 2); fitted(t, x + 21, y + 6, w - 23, 1, col)
        elif n <= 24: small_icon(ic, x + 2, y + 1.5); fitted(t, x + 16, y + 4, w - 18, .85, col, .6)
        else: icon(ic, x + 1, y + 1)
    if nav:
        rule(180); kk = len(nav); w = (156 - (kk - 1) * 3) // kk
        for i, (ic, t) in enumerate(nav):
            x = 10 + i * (w + 3)
            fill(x + 1, 186, x + w - 1, 199, (96, 56, 24, 0x1e)); frame(x, 185, w, 15, INK)
            if w < 44: small_icon(ic, x + (w - 12) / 2, 186.5)
            else: small_icon(ic, x + 2, 186.5); fitted(t, x + 16, 189, w - 18, .85, INK, .6)
    h = 'Підказка: наведіть на кнопку.'; text(h, 88 - mcw(h) * .75 / 2, 206, FADED, .75)
    img.save(out)
def small_icon(n, x, y):
    img.alpha_composite(Image.open(R + 'item/' + n + '.png').convert('RGBA').resize((12 * S, 12 * S), Image.NEAREST), (int(ox + x * S), int(oy + y * S)))
out = sys.argv[1] if len(sys.argv) > 1 else '.'
page('Рекрути', 'Армія: 4 / 20', 'garrison', [('recruitment', 'Рекрут', ''), ('garrison', 'Щитоносець', 'u'), ('help', 'Як найняти', '')], [('back', 'Назад')], out + '/recruits.png')
page('Село: ресурси й скрині', 'Село «Липове», рівень 2', 'map', [('wheat', 'Пшениця', ''), ('storage', 'Деревина', 'u'), ('storage', 'Камінь', ''),
     ('provisions', 'Риба', ''), ('storage', 'Скриня №1 (120 64 -40)', ''), ('storage', 'Скриня №2', ''), ('locked', 'Скриня №3 зникла', 'l'),
     ('storage', 'Скриня №4', ''), ('storage', 'Скриня №5', ''), ('storage', 'Скриня №6', ''), ('compass', 'Додати скриню', '')],
     [('back', 'Назад'), ('close', 'Закрити')], out + '/village.png')
page('Панель адміністратора', '', '', [(['parchment', 'confirm', 'reject', 'neutral'][i % 4], '', '') for i in range(30)],
     [('back', 'Назад'), ('close', 'Закрити'), ('refresh', 'Оновити'), ('next', 'Далі')], out + '/admin.png')
