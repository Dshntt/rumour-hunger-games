import json, os, random, zipfile, hashlib
from PIL import Image, ImageDraw, ImageFont
random.seed(7)
OUT='/home/claude/pack/RumourPack'
for d in ['assets/rumours/items','assets/rumours/models/item','assets/rumours/textures/item']:
    os.makedirs(f'{OUT}/{d}',exist_ok=True)
T=(0,0,0,0)
def C(h): h=h.lstrip('#'); return (int(h[0:2],16),int(h[2:4],16),int(h[4:6],16),255)
class S:
    def __init__(s): s.p={}
    def px(s,x,y,c):
        if 0<=x<16 and 0<=y<16: s.p[(x,y)]=c
    def line(s,a,b,c):
        (x0,y0),(x1,y1)=a,b; n=max(abs(x1-x0),abs(y1-y0))
        for i in range(n+1):
            t=i/n if n else 0
            s.px(round(x0+(x1-x0)*t),round(y0+(y1-y0)*t),c)
    def rect(s,x0,y0,x1,y1,c):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1): s.px(x,y,c)
    def disc(s,cx,cy,r,f):
        for x in range(16):
            for y in range(16):
                d=((x-cx)**2+(y-cy)**2)**.5
                if d<=r: s.px(x,y,f(x,y,d))
    def img(s,outline=C('#1a1420')):
        im=Image.new('RGBA',(16,16),T)
        for (x,y),c in s.p.items(): im.putpixel((x,y),c)
        res=im.copy()
        for x in range(16):
            for y in range(16):
                if im.getpixel((x,y))[3]==0:
                    for dx,dy in((1,0),(-1,0),(0,1),(0,-1)):
                        nx,ny=x+dx,y+dy
                        if 0<=nx<16 and 0<=ny<16 and im.getpixel((nx,ny))[3]>0: res.putpixel((x,y),outline); break
        return res
def blade(s,a,b,hi,mid,lo):
    (x0,y0),(x1,y1)=a,b; n=x1-x0
    for i in range(n+1):
        x,y=x0+i,y0-i
        s.px(x,y,mid); s.px(x,y-1,hi); s.px(x+1,y,lo)
def sword(hi,mid,lo,guard,grip,length=9,gem=None,extra=()):
    s=S(); x0,y0=5,10; blade(s,(x0,y0),(x0+length,y0-length),hi,mid,lo)
    s.px(x0+length+1,y0-length-1,hi)
    for k in range(-2,3): s.px(4+k,11+k,guard)
    s.px(4,11,gem or guard)
    s.line((3,12),(1,14),grip); s.px(0,15,guard)
    for e in extra: s.px(*e)
    return s
def handle(s,a,b,c1,c2):
    s.line(a,b,c1); s.line((a[0]+1,a[1]),(b[0]+1,b[1]),c2)
def staff(head,glow,cradle,spark=()):
    s=S(); handle(s,(1,15),(10,6),C('#7a5230'),C('#5a3a20'))
    for dx,dy in ((0,0),(1,0),(0,1)): pass
    s.line((9,8),(12,5),cradle); s.line((10,8),(13,5),cradle)
    s.disc(12,3,2.6,lambda x,y,d: glow if d<1.4 else head)
    for e in spark: s.px(*e)
    return s
img={}
# swords
img['ember_blade']=sword(C('#ffe27a'),C('#ff9a1f'),C('#c2410c'),C('#6b3b12'),C('#3b2a1a'),9,C('#ff5a1f'),[(13,0,C('#ffd23f')),(15,2,C('#ff7a1f')),(14,3,C('#ffd23f')),(12,0,C('#ff7a1f'))])
img['vampire_dagger']=sword(C('#e0415a'),C('#8f1230'),C('#4a0a1a'),C('#2a1a22'),C('#3b0d1a'),6,C('#ff2a4a'),[(10,6,C('#ff2a4a')),(9,7,C('#ff2a4a'))])
img['venom_dagger']=sword(C('#b6f27a'),C('#4fa83a'),C('#256b24'),C('#4a3a1a'),C('#2d3a1a'),6,C('#9cff3a'),[(9,9,C('#9cff3a')),(11,5,C('#9cff3a')),(10,10,C('#9cff3a'))])
img['shadow_blade']=sword(C('#b08cff'),C('#5a2db0'),C('#241040'),C('#1a1228'),C('#251a3a'),10,C('#d8b8ff'),[(13,1,C('#d8b8ff')),(9,5,C('#2a1050')),(7,7,C('#2a1050'))])
# axes
def axe(h1,h2,h3,rune=None):
    s=S(); handle(s,(2,14),(10,6),C('#7a5230'),C('#5a3a20'))
    mask=['..XXXX','.XXXXXX','XXXXXXX','XXXXXX.','.XXXX..','..XX...']
    for j,row in enumerate(mask):
        for i,ch in enumerate(row):
            if ch=='X':
                x,y=8+i,1+j
                s.px(x,y,h1 if j<2 else h2 if j<4 else h3)
    if rune: 
        for e in rune: s.px(*e)
    return s
img['frost_axe']=axe(C('#e8fbff'),C('#7fd0f0'),C('#3a8fc0'),[(11,3,C('#ffffff')),(12,2,C('#ffffff')),(10,2,C('#ffffff'))])
img['berserker_axe']=axe(C('#ff8a6a'),C('#b81d1d'),C('#5a0a0a'),[(11,3,C('#ffd23f')),(12,3,C('#ffd23f')),(11,2,C('#ffd23f'))])
# staffs
img['thunder_staff']=staff(C('#ffd23f'),C('#fff7b0'),C('#8a6a1a'),[(15,1,C('#fff7b0')),(9,2,C('#fff7b0')),(14,6,C('#ffd23f')),(10,0,C('#ffd23f'))])
img['life_staff']=staff(C('#ff6fb0'),C('#ffd0e8'),C('#d4a017'),[(15,2,C('#ffd0e8')),(9,3,C('#ff9ac8')),(12,0,C('#ffd0e8'))])
# hammer
def hammer():
    s=S(); handle(s,(1,15),(10,6),C('#7a5230'),C('#5a3a20'))
    for x in range(7,15):
        for y in range(0,7):
            c=C('#9aa0a8') if y<2 else C('#6b7078') if y<5 else C('#3e4248')
            if x in(7,14): c=C('#2a2d33')
            s.px(x,y,c)
    s.rect(9,1,12,5,C('#3a1f6b')); s.rect(10,2,11,4,C('#7a4ad8'))
    return s
img['gravity_hammer']=hammer()
# ASCII sprites
def ascii_img(rows,pal):
    s=S()
    for y,r in enumerate(rows):
        for x,ch in enumerate(r):
            if ch in pal: s.px(x,y,pal[ch])
    return s
bow_rows=['...........1....','.........11.2...','........1..2....','.......1....2...','......1.....2...','.....1......2...','....1.......2...','....1.......2...','....1.......2...','....1.......2...','.....1......2...','......1.....2...','.......1....2...','........1..2....','.........11.2...','...........1....']
bowp={'1':C('#c2410c'),'2':C('#e8e0d0')}
b=ascii_img(bow_rows,bowp)
for e in [(3,3,C('#ffd23f')),(2,5,C('#ff7a1f')),(2,10,C('#ff7a1f')),(3,12,C('#ffd23f')),(5,2,C('#ff4a1f')),(5,13,C('#ff4a1f'))]: b.px(*e)
b.line((1,8),(14,8),C('#6b4a2a')); b.px(1,7,C('#ffd23f')); b.px(1,9,C('#ff7a1f')); b.px(15,8,C('#aaaaaa'))
img['phoenix_bow']=b
boots=['................','................','................','....XXXX........','....XYYX........','....XYYX........','....XYYX........','....XYYX........','....XYYXXXX.....','....XYYYYYYX....','...XYYYYYYYYX...','...XZZZZZZZZX...','...XZZZZZZZZX...','................','................','................']
hb=ascii_img(boots,{'X':C('#9a9aa0'),'Y':C('#f4f4f4'),'Z':C('#d4a017')})
for e in [(1,5,C('#ffffff')),(0,4,C('#dfe8ff')),(1,3,C('#ffffff')),(2,6,C('#dfe8ff')),(2,4,C('#ffffff')),(3,5,C('#dfe8ff'))]: hb.px(*e)
img['hermes_boots']=hb
chest=['................','..XXXX....XXXX..','..XYYXX..XXYYX..','..XYYYXXXXYYYX..','..XYYYYYYYYYYX..','...XYYYYYYYYX...','..XXYYYZZYYYXX..','..XYYYZGGZYYYX..','..XYYYZGGZYYYX..','..XYYYYZZYYYYX..','...XYYYYYYYYX...','...XYYYYYYYYX...','...XYYYYYYYYX...','...XXXXXXXXXX...','................','................']
gc=ascii_img(chest,{'X':C('#3a6b3a'),'Y':C('#c8ccd0'),'Z':C('#4fa83a'),'G':C('#d4a017')})
img['guardian_chestplate']=gc
# grapple
g=S(); handle(g,(1,15),(9,7),C('#7a5230'),C('#5a3a20'))
g.line((10,6),(13,3),C('#bfbfbf')); g.line((13,3),(13,0),C('#d4a017'))
g.px(14,0,C('#d4a017')); g.px(15,1,C('#d4a017')); g.px(15,2,C('#d4a017')); g.px(14,3,C('#d4a017'))
g.line((10,8),(14,12),C('#e8e0d0')); g.px(14,13,C('#bfbfbf')); g.px(13,14,C('#bfbfbf')); g.px(12,14,C('#bfbfbf'))
img['grapple_hook']=g
# orb icon
o=S(); o.disc(8,8,6.2,lambda x,y,d: C('#0b0a1f') if d<2.5 else C('#2a1a6b') if d<4.2 else C('#2fb5c9') if d<5.2 else C('#7fe8f0'))
for e in [(6,5,C('#ffffff')),(5,6,C('#bfeeff')),(10,10,C('#7a4ad8')),(9,9,C('#7a4ad8'))]: o.px(*e)
img['void_orb']=o

for k,v in img.items(): v.img().save(f'{OUT}/assets/rumours/textures/item/{k}.png')

# ---- 3D element models ----
def noise(base,var,name):
    im=Image.new('RGBA',(16,16))
    for x in range(16):
        for y in range(16):
            d=random.randint(-var,var); im.putpixel((x,y),tuple(max(0,min(255,c+d)) for c in base)+(255,))
    im.save(f'{OUT}/assets/rumours/textures/item/{name}.png')
noise((110,114,122),18,'hammer_head'); noise((122,82,48),14,'hammer_handle'); noise((60,30,110),20,'hammer_rune')
noise((255,120,190),25,'crystal'); noise((212,160,23),14,'gold_band')
im=Image.new('RGBA',(16,16))
for x in range(16):
    for y in range(16):
        d=((x-8)**2+(y-8)**2)**.5
        c=(10,8,30) if d<4 else (42,26,107) if d<7 else (47,181,201)
        if (x+y)%5==0: c=(127,232,240)
        im.putpixel((x,y),c+(255,))
im.save(f'{OUT}/assets/rumours/textures/item/void_core.png')
def faces(tex):
    return {f:{"uv":[0,0,16,16],"texture":"#"+tex} for f in ['north','south','east','west','up','down']}
def box(a,b,tex,rot=None):
    e={"from":a,"to":b,"faces":faces(tex)}
    if rot: e["rotation"]={"origin":[8,8,8],"axis":"z","angle":rot}
    return e
HAND={"thirdperson_righthand":{"rotation":[0,-90,55],"translation":[0,4,0.5],"scale":[0.85,0.85,0.85]},
"thirdperson_lefthand":{"rotation":[0,90,-55],"translation":[0,4,0.5],"scale":[0.85,0.85,0.85]},
"firstperson_righthand":{"rotation":[0,-90,25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
"firstperson_lefthand":{"rotation":[0,90,-25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
"ground":{"translation":[0,2,0],"scale":[0.5,0.5,0.5]},"fixed":{"scale":[0.9,0.9,0.9]}}
R=-45
models={}
models['gravity_hammer']={"textures":{"head":"rumours:item/hammer_head","handle":"rumours:item/hammer_handle","rune":"rumours:item/hammer_rune","particle":"rumours:item/hammer_head"},
 "elements":[box([7.2,-3,7],[8.8,13,9],"handle",R),box([2.5,11,5],[13.5,17,11],"head",R),box([2.5,11,5],[4.2,17,11],"rune",R),box([11.8,11,5],[13.5,17,11],"rune",R),box([6,17,6.5],[10,19,9.5],"rune",R),box([6,-5,6.5],[10,-3,9.5],"rune",R)],
 "display":HAND,"gui_light":"front"}
models['life_staff']={"textures":{"rod":"rumours:item/hammer_handle","gold":"rumours:item/gold_band","gem":"rumours:item/crystal","particle":"rumours:item/crystal"},
 "elements":[box([7.2,-4,7.2],[8.8,14,8.8],"rod",R),box([6,10,6],[10,12,10],"gold",R),box([6.2,12,6.2],[9.8,18,9.8],"gem",R),box([7,18,7],[9,20,9],"gem",R),box([5.5,12,7.5],[6.2,16,8.5],"gold",R),box([9.8,12,7.5],[10.5,16,8.5],"gold",R)],
 "display":HAND,"gui_light":"front"}
cube=[(5,5,5),(11,11,11)]
els=[{"from":[5,5,5],"to":[11,11,11],"faces":faces("core")}]
for ax in range(3):
    for sgn in (-1,1):
        a=[6.5,6.5,6.5]; b=[9.5,9.5,9.5]
        if sgn<0: a[ax]=1.5; b[ax]=4.5
        else: a[ax]=11.5; b[ax]=14.5
        els.append({"from":a,"to":b,"faces":faces("core")})
models['void_orb']={"textures":{"core":"rumours:item/void_core","particle":"rumours:item/void_core"},"elements":els,
 "display":{"gui":{"rotation":[30,45,0],"scale":[0.95,0.95,0.95]},"thirdperson_righthand":{"rotation":[0,0,0],"translation":[0,3,1],"scale":[0.5,0.5,0.5]},"thirdperson_lefthand":{"rotation":[0,0,0],"translation":[0,3,1],"scale":[0.5,0.5,0.5]},"firstperson_righthand":{"rotation":[0,45,0],"translation":[0,2.5,0],"scale":[0.5,0.5,0.5]},"firstperson_lefthand":{"rotation":[0,45,0],"translation":[0,2.5,0],"scale":[0.5,0.5,0.5]},"ground":{"translation":[0,3,0],"scale":[0.5,0.5,0.5]},"fixed":{"scale":[0.8,0.8,0.8]}}}
ids=list(img.keys())
for i in ids:
    if i in models:
        m=models[i]
    else:
        m={"parent":"minecraft:item/handheld","textures":{"layer0":f"rumours:item/{i}"}}
    json.dump(m,open(f'{OUT}/assets/rumours/models/item/{i}.json','w'),indent=1)
    json.dump({"model":{"type":"minecraft:model","model":f"rumours:item/{i}"}},open(f'{OUT}/assets/rumours/items/{i}.json','w'),indent=1)
json.dump({"pack":{"description":"§cRUMOUR §7Hunger Games\n§8legendary weapons","min_format":[75,0],"max_format":[75,999]}},open(f'{OUT}/pack.mcmeta','w'),indent=1)
# icon + zip (deterministic)
pk=Image.new('RGBA',(64,64),(20,14,28,255)); pk.paste(img['ember_blade'].img().resize((48,48),Image.NEAREST),(8,8),img['ember_blade'].img().resize((48,48),Image.NEAREST)); pk.save(f'{OUT}/pack.png')
os.makedirs('/home/claude/pack/out',exist_ok=True)
zp='/home/claude/pack/out/RumourPack.zip'
with zipfile.ZipFile(zp,'w',zipfile.ZIP_DEFLATED) as z:
    for root,_,fs in sorted(os.walk(OUT)):
        for f in sorted(fs):
            full=os.path.join(root,f); arc=os.path.relpath(full,OUT)
            zi=zipfile.ZipInfo(arc,(2026,1,1,0,0,0)); zi.compress_type=zipfile.ZIP_DEFLATED
            z.writestr(zi,open(full,'rb').read())
print(hashlib.sha1(open(zp,'rb').read()).hexdigest(), len(ids))
# preview sheet
names={'ember_blade':'Ember Blade','frost_axe':'Frost Axe','vampire_dagger':'Vampire Dagger','thunder_staff':'Thunder Staff','shadow_blade':'Shadow Blade','gravity_hammer':'Gravity Hammer','phoenix_bow':'Phoenix Bow','hermes_boots':'Hermes Boots','guardian_chestplate':'Guardian Plate','venom_dagger':'Venom Dagger','grapple_hook':'Grapple Hook','life_staff':'Life Staff','void_orb':'Void Orb','berserker_axe':'Berserker Axe'}
sc=6; cw,ch=16*sc+40,16*sc+40
sheet=Image.new('RGB',(cw*5,ch*3),(24,18,32)); dr=ImageDraw.Draw(sheet)
for n,i in enumerate(ids):
    x,y=(n%5)*cw,(n//5)*ch
    ic=img[i].img().resize((16*sc,16*sc),Image.NEAREST)
    sheet.paste(ic,(x+20,y+10),ic)
    dr.text((x+20,y+16*sc+16),names[i],fill=(230,220,240))
sheet.save('/home/claude/pack/out/preview.png')
