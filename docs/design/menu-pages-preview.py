# Preview of menu-art Ledger pages (country page, first set-up, cultures, a long list): same coordinates as Ledger.pageLayout; text widths approximate.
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

def small_icon(n, x, y):
    img.alpha_composite(Image.open(R + 'item/' + n + '.png').convert('RGBA').resize((12 * S, 12 * S), Image.NEAREST), (int(ox + x * S), int(oy + y * S)))

base = img.copy()
BODY, PITCH, SHOWN = 44, 22, 6
def cross(x=151, y=9):
    fill(x + 1, y + 1, x + 13, y + 13, (96, 56, 24, 0x1e)); frame(x, y, 14, 14, INK)
    for i in range(6): fill(x + 4 + i, y + 4 + i, x + 5 + i, y + 5 + i, INK + (255,)); fill(x + 9 - i, y + 4 + i, x + 10 - i, y + 5 + i, INK + (255,))
def box(x, y, w, h, urgent):
    col = RED if urgent else INK
    fill(x + 1, y + 1, x + w - 1, y + h - 1, (96, 56, 24, 0x1e)); frame(x, y, w, h, col); return col
def head(title, sub, headicon):
    global img, d
    img = base.copy(); d = ImageDraw.Draw(img)
    k = max(.75, min(1.5, 118 / mcw(title)))
    text(title, 88 - mcw(title) * k / 2, 9 + (1.5 - k) * 4, INK, k)
    if headicon: icon(headicon, 12, 9); text(sub, 88 - mcw(sub) / 2, 26, FADED)
    rule(38); cross()
def hint(h): text(h, 88 - mcw(h) * .75 / 2, 206, FADED, .75)
def row(i, ic, t, about, urgent=False, w=156):
    y = BODY + i * PITCH; col = box(10, y, w, 20, urgent)
    icon(ic, 13, y + 2); fitted(t, 32, y + (3 if about else 6), w - 25, 1, col)
    if about: fitted(about, 32, y + 12, w - 25, .65, FADED, .6)
def nav(buttons):
    rule(180); k = len(buttons); w = min(76, (156 - (k - 1) * 3) // k)
    for i, (ic, t) in enumerate(buttons):
        x = 10 + i * (w + 3); box(x, 185, w, 15, False); small_icon(ic, x + 2, 186.5); fitted(t, x + 16, 189, w - 18, .85, INK, .6)
def bar(n, columns):
    more = -(-n // columns) - SHOWN; h = SHOWN * PITCH - 3; thumb = max(12, h * SHOWN // (SHOWN + more))
    fill(164, BODY, 165, BODY + h, FADED + (255,)); fill(163, BODY, 166, BODY + thumb, INK + (255,))
out = sys.argv[1] if len(sys.argv) > 1 else '.'

head('Київська Русь', 'Ваш титул: Великий князь', 'crown')
for i, (ic, t, v) in enumerate([('ascend', 'Розвиток', '19,6 / +0,1'), ('people', 'Люди', '19 / +2,7'), ('garrison', 'Армія', '3 / 28'), ('wheat', 'Ополчення', '0 / 12')]):
    x, y = 10 + i % 2 * 82, 44 + i // 2 * 28
    fill(x + 1, y + 1, x + 73, y + 23, (96, 56, 24, 0x16)); frame(x, y, 74, 24, FADED); icon(ic, x + 3, y + 4); text(t, x + 21, y + 3, INK, .9); text(v, x + 21, y + 14, GREEN, .75)
rule(103)
town = [('castle', 'Будівлі'), ('document/holdings', 'Володіння'), ('recruitment', 'Рекрути'), ('provisions', 'Провізія'), ('document/residents', 'Жителі'),
        ('document/petition', 'Папери'), ('document/treaty', 'Дипломатія'), ('treaty', 'Феодальне меню'), ('settings', 'Налаштування держави')]
for i, (ic, t) in enumerate(town):
    x, y, w = 10 + i % 2 * 82, 109 + i // 2 * 19, 156 if i == 8 else 74
    col = box(x, y, w, 17, False); icon(ic, x + 3, y); fitted(t, x + 21, y + 4, w - 23, 1, col)
hint('Підказка: наведіть на кнопку.'); img.save(out + '/town.png')

head('Налаштування держави', 'Київська Русь', 'crown')
for i, r in enumerate([('state/culture_rus', 'Руська культура', 'Вишиті сорочки, свити, хутряні шапки'), ('state/religion_orthodox', "Православ'я", "Християнство східного обряду."),
        ('state/government_monarchy', 'Монархія', 'Править один володар, влада переходить спадкоємцю.'), ('document/seal', 'Печатка держави: намалюйте', 'Намалюйте знак своєї держави на воску.', True)]): row(i, *r)
nav([('back', 'Назад')]); hint('Підказка: наведіть на кнопку.'); img.save(out + '/setup.png')

head('Культура', 'Зараз: не обрано', 'help')
for i, r in enumerate([('rus', 'Руська', 'Вишиті сорочки, свити, хутряні шапки, кольчуги й шоломи.'), ('western', 'Західна лицарська', 'Гербові накидки, стьобані куртки, кольчужні капюшони.'), ('northern', 'Північна', 'Довгі бороди, хутряні плащі, обмотки,'),
        ('steppe', 'Степова', 'Халати навскіс, пояси-кушаки, хутряні шапки,'), ('eastern', 'Східна', 'Тюрбани, довгі шати, золота облямівка,'), ('eastern', 'Африканська', 'Яскраві ткані шати, намисто з бурштину')]): row(i, 'state/culture_' + r[0], r[1], r[2], w=151)
bar(9, 1); nav([('back', 'Назад')]); hint('Крутіть коліщатко: записів 9.'); img.save(out + '/culture.png')

head('Володіння', '', None)
for i in range(12):
    x, y = 10 + i % 2 * 76, BODY + i // 2 * PITCH; box(x, y, 74, 20, False); icon(['castle', 'town', 'wheat'][i % 3], x + 3, y + 2); fitted(['Київ', 'Вишгород', 'Село Липове'][i % 3], x + 21, y + 6, 51, 1, INK)
bar(30, 2); nav([('back', 'Назад'), ('next', 'Наступна')]); hint('Крутіть коліщатко: записів 30.'); img.save(out + '/list.png')

# ---- the bandits' pages: Ledger.bandLayout, the charred sheet and its palette ----
INK, FADED, GREEN, RED = (232, 213, 176), (164, 141, 108), (169, 191, 116), (240, 112, 60)
FILL = (255, 217, 160, 0x24)
base = Image.new('RGBA', img.size, (36, 40, 44, 255))
base.alpha_composite(Image.open(R + 'gui/ledger_dark.png').crop((0, 0, W + 2 * M, H + 2 * M)).resize(((W + 2 * M) * S, (H + 2 * M) * S), Image.NEAREST), (15 * S, 15 * S))
def box(x, y, w, h, urgent):
    col = RED if urgent else INK
    fill(x + 1, y + 1, x + w - 1, y + h - 1, FILL); frame(x, y, w, h, col); return col

head('Розбійники_Ватага', '', 'red_flag')
fitted('Отаман: Modzhakhed  ·  Осавул: Bot_Yurko', 10, 26, 156, 1, FADED)
for i, (ic, t, v) in enumerate([('people', 'Ватага', '5 / 8'), ('garrison', 'Головорізи', '7 / 42'), ('wheat', 'Люди', '19 / +2,7'), ('settlement/lair', 'Поразки', '0 / 2')]):
    x, y = 10 + i % 2 * 82, 44 + i // 2 * 28
    fill(x + 1, y + 1, x + 73, y + 23, FILL); frame(x, y, 74, 24, FADED); icon(ic, x + 3, y + 4); fitted(t, x + 21, y + 3, 51, 1, INK); text(v, x + 21, y + 14, GREEN, .75)
rule(103)
fill(11, 109, 165, 131, (128, 28, 8, 0x68)); frame(10, 108, 156, 24, RED); icon('garrison', 15, 112); text('Набіг', 37, 111, INK, 1.25)
fitted('Банда готова: оберіть державу й село.', 37, 123, 125, .7, FADED, .55)
for i, (ic, t) in enumerate([('building/loot_cache', 'Награбоване'), ('recruit/recruit', 'Головорізи'), ('title/ataman', 'Ватага'), ('settlement/lair', 'Лігво'), ('union', 'Клан'), ('provisions', 'Припаси'), ('quill', 'Мітка')]):
    x, y, w = 10 + i % 2 * 82, 135 + i // 2 * 18, 156 if i == 6 else 74
    col = box(x, y, w, 16, False); icon(ic, x + 3, y); fitted(t, x + 21, y + 4, w - 23, 1, col)
hint('Підказка: наведіть на кнопку.'); img.save(out + '/band.png')

head('Награбоване', 'Набігів: 4, вдалих: 3', 'building/loot_cache')
for i, r in enumerate([('settlement/village', 'Село «Вишгород»', 'Колода дуба ×36, Ячмінний хліб ×4, Бронзова монета ×12'), ('settlement/village', 'Село «Липове»', 'Шкіра ×5, Мотузка ×6, Срібна монета ×2'),
        ('reject', 'Село «Острів»: відбито', 'Захисники набрали 300 очок. · Держава: Київська Русь'), ('settlement/village', 'Село «Калинове»', 'Ячмінний хліб ×3, Смарагд ×1')]): row(i, *r)
nav([('back', 'Назад')]); hint('Підказка: наведіть на кнопку.'); img.save(out + '/band-loot.png')
