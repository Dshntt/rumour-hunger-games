# Generates GUI backgrounds, icons, rank badges, fonts into pack/source and zips the pack.
import os, json, zipfile, hashlib
from PIL import Image, ImageDraw, ImageFont
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC=os.path.join(ROOT,'source'); A=os.path.join(SRC,'assets')
def w(path,data,mode='w'):
    os.makedirs(os.path.dirname(path),exist_ok=True)
    open(path,mode).write(data)
def js(path,obj): w(path,json.dumps(obj,indent=1))

# ---------------- menu backgrounds ----------------
import random
def bg(rows):
    rnd=random.Random(7)
    H=114+rows*18; im=Image.new('RGBA',(176,H),(0,0,0,0)); px=im.load(); d=ImageDraw.Draw(im)
    def noise(c,a=5): n=rnd.randint(-a,a); return (max(0,min(255,c[0]+n)),max(0,min(255,c[1]+n)),max(0,min(255,c[2]+n)),255)
    # dark navy plate with vertical gradient + grain
    for y in range(H):
        t=y/H
        for x in range(176):
            base=(int(26-8*t),int(28-8*t),int(46-12*t)); px[x,y]=noise(base)
    # header band: crimson gradient with diagonal stripes
    for y in range(2,16):
        for x in range(2,174):
            t=(y-2)/14; c=(int(96-40*t),int(20-8*t),int(34-10*t))
            if (x+y)%6<2: c=tuple(min(255,v+10) for v in c)
            px[x,y]=noise(c,3)
    d.line([(2,16),(173,16)],fill=(255,214,110,255)); d.line([(2,17),(173,17)],fill=(60,36,10,255))
    # beveled gold frame (light top/left, dark bottom/right)
    d.rectangle([0,0,175,H-1],outline=(8,8,14,255))
    d.line([(1,1),(174,1)],fill=(255,226,140,255)); d.line([(1,1),(1,H-2)],fill=(255,206,100,255))
    d.line([(1,H-2),(174,H-2)],fill=(140,86,20,255)); d.line([(174,1),(174,H-2)],fill=(160,100,28,255))
    d.rectangle([2,2,173,H-3],outline=(150,30,44,255))
    d.rectangle([3,3,172,H-4],outline=(34,36,58,255)) if False else None
    for (cx,cy) in ((4,4),(171,4),(4,H-5),(171,H-5)):  # rivets
        d.rectangle([cx-1,cy-1,cx+1,cy+1],fill=(255,214,110,255)); px[cx,cy]=(255,250,200,255); px[cx+1,cy+1]=(150,96,24,255)
    def cell(x,y,top,bot,fill,hi,lo):
        d.rectangle([x,y,x+17,y+17],fill=lo)
        for yy in range(1,17):
            tt=yy/16
            c=tuple(int(top[i]*(1-tt)+bot[i]*tt) for i in range(3))
            d.line([(x+1,y+yy),(x+16,y+yy)],fill=c+(255,))
        d.line([(x+1,y+1),(x+16,y+1)],fill=lo); d.line([(x+1,y+1),(x+1,y+16)],fill=lo)   # inset shadow top/left
        d.line([(x+1,y+17),(x+17,y+17)],fill=hi); d.line([(x+17,y+1),(x+17,y+17)],fill=hi)  # lit bottom/right
    for r in range(rows):
        for c in range(9): cell(7+18*c,17+18*r,(30,33,54),(46,50,78),None,(82,90,130,255),(10,11,20,255))
    py=18*rows+24
    for y in range(py,H-4):
        for x in range(3,173):
            t=(y-py)/max(1,(H-4-py)); c=(int(138-26*t),int(146-26*t),int(168-26*t))
            if (x*3+y*2)%11==0: c=tuple(min(255,v+7) for v in c)
            px[x,y]=noise(c,3)
    d.line([(3,py-1),(172,py-1)],fill=(255,214,110,255)); d.line([(3,py-2),(172,py-2)],fill=(110,44,50,255))
    base=103+(rows-4)*18-1
    for r in range(3):
        for c in range(9): cell(7+18*c,base+18*r,(78,84,108),(96,102,128),None,(170,178,204,255),(30,34,50,255))
    for c in range(9): cell(7+18*c,base+58,(78,84,108),(96,102,128),None,(170,178,204,255),(30,34,50,255))
    return im
for r in range(1,7):
    bg(r).save(f'{A}/rumours/textures/font/gui{r}.png') if os.path.isdir(f'{A}/rumours/textures/font') else (os.makedirs(f'{A}/rumours/textures/font'),bg(r).save(f'{A}/rumours/textures/font/gui{r}.png'))

# ---------------- rank badges ----------------
F={'A':"010 101 111 101 101",'B':"110 101 110 101 110",'C':"011 100 100 100 011",'D':"110 101 101 101 110",
'E':"111 100 110 100 111",'H':"101 101 111 101 101",'I':"111 010 010 010 111",'L':"100 100 100 100 111",
'M':"10001 11011 10101 10001 10001",'N':"10001 11001 10101 10011 10001",'O':"010 101 101 101 010",
'P':"110 101 110 100 100",'R':"110 101 110 101 101",'S':"011 100 010 001 110",'T':"111 010 010 010 010",
'V':"101 101 101 101 010",'W':"10001 10001 10101 11011 10001",'Y':"101 101 010 010 010",'X':"101 101 010 101 101",
'-':"000 000 111 000 000",'K':"101 101 110 101 101",'G':"011 100 101 101 011",'U':"101 101 101 101 111",'F':"111 100 110 100 100",'J':"001 001 001 101 010",'Z':"111 001 010 100 111",'Q':"010 101 101 111 011",' ':"00 00 00 00 00",'0':"111 101 101 101 111",'1':"010 110 010 010 111",'2':"110 001 010 100 111",'3':"110 001 110 001 110",'4':"101 101 111 001 001",'5':"111 100 110 001 110",'6':"011 100 111 101 111",'7':"111 001 010 010 010",'8':"111 101 111 101 111",'9':"111 101 111 001 110"}
def textpix(s):
    cols=[]
    for ch in s:
        rows=F[ch].split(); wd=len(rows[0]); cols.append((wd,rows))
    return cols
def badge(txt,main,dark,name):
    cols=textpix(txt); tw=sum(c[0] for c in cols)+len(cols)-1
    W=tw+6; H=9
    im=Image.new('RGBA',(W,H),(0,0,0,0)); d=ImageDraw.Draw(im)
    d.rectangle([0,0,W-1,H-1],fill=main+(255,))
    d.rectangle([1,1,W-2,H-2],fill=dark+(255,))
    d.line([(1,1),(W-2,1)],fill=tuple(min(255,int(v*1.15)) for v in dark)+(255,))
    x=3
    for wd,rows in cols:
        for yy,row in enumerate(rows):
            for xx,b in enumerate(row):
                if b=='1': im.putpixel((x+xx,2+yy),(255,255,255,255))
        x+=wd+1
    im.save(f'{A}/rumours/textures/font/badge_{name}.png'); return W
BADGES=[('owner','OWNER',(220,40,48),(110,14,22)),('coowner','CO-OWNER',(236,90,60),(120,34,22)),
('dev','DEV',(40,170,230),(14,60,100)),('admin','ADMIN',(230,60,70),(100,18,30)),
('amethyst','AMETHYST',(186,90,240),(70,28,110)),('rlch','RLCH',(240,170,40),(110,70,10)),
('vip','VIP',(60,200,90),(16,84,36)),('member','MEMBER',(130,140,160),(50,56,72))]
prov=[]; space={'\ue000':-8,'\ue001':-169}
for i,(n,t,m,dk) in enumerate(BADGES):
    badge(t,m,dk,n); ch=chr(0xE200+i)
    prov.append({"type":"bitmap","file":f"rumours:font/badge_{n}.png","ascent":8,"height":9,"chars":[ch]})
for r in range(1,7):
    prov.append({"type":"bitmap","file":f"rumours:font/gui{r}.png","ascent":13,"height":114+r*18,"chars":[chr(0xE100+r-1)]})

LV=[(1,(130,140,160),(50,56,72)),(10,(60,200,90),(16,84,36)),(20,(60,150,245),(20,52,120)),(30,(186,90,240),(70,28,110)),(40,(245,150,40),(115,60,10)),(50,(235,60,70),(100,18,30))]
for lv in range(1,61):
    col=[c for c in LV if lv>=c[0]][-1]
    badge(str(lv),col[1],col[2],f'lv{lv}')
    prov.append({"type":"bitmap","file":f"rumours:font/badge_lv{lv}.png","ascent":8,"height":9,"chars":[chr(0xE300+lv)]})
# team name letters (white cell, dark letter, tinted by text colour)
import string
def cell(ch):
    im=Image.new('RGBA',(7,9),(255,255,255,255)); d=ImageDraw.Draw(im)
    d.line([(0,0),(6,0)],fill=(235,235,235,255))
    if ch in F:
        rows=F[ch].split(); wd=len(rows[0]); x0=(7-wd)//2
        for yy,row in enumerate(rows):
            for xx,b in enumerate(row):
                if b=='1': im.putpixel((x0+xx,2+yy),(34,34,34,255))
    return im
TEAMCH=string.ascii_uppercase+string.digits+'-'
for i,ch in enumerate(TEAMCH):
    cell(ch).save(f'{A}/rumours/textures/font/t_{i}.png')
    prov.append({"type":"bitmap","file":f"rumours:font/t_{i}.png","ascent":8,"height":9,"chars":[chr(0xE400+i)]})
cell(' ').save(f'{A}/rumours/textures/font/t_blank.png')
prov.append({"type":"bitmap","file":"rumours:font/t_blank.png","ascent":8,"height":9,"chars":[chr(0xE430)]})
for nm,ch,xs in (('capl',0xE431,[(0,0),(0,8)]),('capr',0xE432,[(1,0),(1,8)])):
    im=Image.new('RGBA',(2,9),(255,255,255,255))
    for q in xs: im.putpixel(q,(0,0,0,0))
    if nm=='capl': im.putpixel((0,1),(255,255,255,255)); 
    im.save(f'{A}/rumours/textures/font/t_{nm}.png')
    prov.append({"type":"bitmap","file":f"rumours:font/t_{nm}.png","ascent":8,"height":9,"chars":[chr(ch)]})
badge('RUMOUR',(235,60,70),(110,14,24),'logo1')
badge('HUNGER GAMES',(250,190,50),(120,76,10),'logo2')
prov.append({"type":"bitmap","file":"rumours:font/badge_logo1.png","ascent":8,"height":9,"chars":["\ue510"]})
prov.append({"type":"bitmap","file":"rumours:font/badge_logo2.png","ascent":8,"height":9,"chars":["\ue511"]})

# animated sidebar logo: 14 frames, a white shine sweeps across both boxes
base1=Image.open(f'{A}/rumours/textures/font/badge_logo1.png').convert('RGBA'); base2=Image.open(f'{A}/rumours/textures/font/badge_logo2.png').convert('RGBA')
W1,W2=base1.width,base2.width; FR=14
for k in range(FR):
    pos=-6+k*((W1+W2+12)/10.0)   # sweeps in the first 10 frames, then pauses
    for idx,(bim,off) in enumerate(((base1,0),(base2,W1+3))):
        im=bim.copy(); pxm=im.load()
        for x in range(im.width):
            dist=abs((x+off)-pos-(im.height-1)/2.0*0)   # vertical band, slanted by row below
            for y in range(im.height):
                d2=abs((x+off+(y*0.8))-pos)
                if d2<2.2 and pxm[x,y][3]>0:
                    a_=0.75 if d2<1.1 else 0.4
                    r,g,b,al=pxm[x,y]; pxm[x,y]=(int(r+(255-r)*a_),int(g+(255-g)*a_),int(b+(255-b)*a_),al)
        fn=f'logo_{idx}_{k}.png'; im.save(f'{A}/rumours/textures/font/{fn}')
        prov.append({"type":"bitmap","file":f"rumours:font/{fn}","ascent":8,"height":9,"chars":[chr(0xE700+k*2+idx)]})
# tab banner
ban=Image.new('RGBA',(150,16),(0,0,0,0)); bd=ImageDraw.Draw(ban)
for x in range(150):
    t=x/150; bd.line([(x,0),(x,15)],fill=(int(200+50*t),int(40+130*t),int(48-10*t),255))
bd.rectangle([0,0,149,15],outline=(255,225,140,255)); bd.rectangle([1,1,148,14],outline=(90,12,24,255))
fb=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',9)
bd.text((76,9),'RUMOUR HUNGER GAMES',font=fb,fill=(60,6,14,255),anchor='mm')
bd.text((75,8),'RUMOUR HUNGER GAMES',font=fb,fill=(255,255,255,255),anchor='mm')
ban.save(f'{A}/rumours/textures/font/banner.png')
prov.append({"type":"bitmap","file":"rumours:font/banner.png","ascent":12,"height":16,"chars":[chr(0xE500)]})

# item pictures as font glyphs (own pixel art from tools/sprites.py)
import sys
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import sprites
ITEMS=list(sprites.S)
jl=[]
for i,n in enumerate(ITEMS):
    sprites.render3d(sprites.S[n]).save(f'{A}/rumours/textures/font/i_{n}.png')
    prov.append({"type":"bitmap","file":f"rumours:font/i_{n}.png","ascent":8,"height":9,"chars":[chr(0xE600+i)]})
    jl.append(f'        m.put("{n.replace("_00","")}", "\\u{0xE600+i:04x}");')
open(os.path.join(ROOT,'..','src/main/java/gg/rumours/hunger/Icons.java'),'w').write("""package gg.rumours.hunger;

import java.util.HashMap;
import java.util.Map;

/** GENERATED by pack/tools/ui.py. Vanilla item pictures drawn as font glyphs (need the resource pack). */
public final class Icons {
    private Icons() {}
    public static boolean enabled = true;
    private static final Map<String, String> m = new HashMap<>();
    static {
"""+"\n".join(jl)+"""
    }

    /** Glyph for an item name (e.g. "diamond_sword"), or a small dot when the pack look is off. */
    public static String g(String name) {
        if (!enabled) return "\u25aa";
        String c = m.get(name);
        return c == null ? "" : c;
    }

    /** Same as g() but empty when the pack look is off (for titles). */
    public static String big(String name) { return enabled ? g(name) : ""; }
}
""")
prov.append({"type":"space","advances":space})
js(f'{A}/minecraft/font/default.json',{"providers":prov})

# ---------------- icons ----------------
S=256
def plate(c1,c2):
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    for y in range(S):
        t=y/S; col=tuple(int(c1[i]*(1-t)+c2[i]*t) for i in range(3))
        d.line([(0,y),(S,y)],fill=col+(255,))
    m=Image.new('L',(S,S),0); ImageDraw.Draw(m).rounded_rectangle([8,8,S-9,S-9],radius=44,fill=255)
    out=Image.new('RGBA',(S,S),(0,0,0,0)); out.paste(im,(0,0),m)
    d=ImageDraw.Draw(out); d.rounded_rectangle([8,8,S-9,S-9],radius=44,outline=(255,255,255,150),width=7)
    d.rounded_rectangle([15,15,S-16,S-16],radius=38,outline=(0,0,0,70),width=4)
    return out
def P(pts): return [(x*S/100,y*S/100) for x,y in pts]
def glyph(name,d):
    wh=(255,255,255,255)
    if name=='play': d.polygon(P([(36,24),(36,76),(78,50)]),fill=wh)
    elif name=='classes': d.polygon(P([(50,20),(76,28),(74,56),(50,80),(26,56),(24,28)]),fill=wh); d.polygon(P([(50,30),(66,35),(64,54),(50,68)]),fill=(0,0,0,70))
    elif name=='tags': d.polygon(P([(22,40),(46,20),(78,20),(78,52),(58,76),(22,60)]),fill=wh); d.ellipse(P([(60,28),(70,38)]),fill=(0,0,0,110))
    elif name=='cosmetics':
        d.polygon(P([(50,14),(58,42),(86,50),(58,58),(50,86),(42,58),(14,50),(42,42)]),fill=wh)
        d.polygon(P([(76,16),(79,24),(87,27),(79,30),(76,38),(73,30),(65,27),(73,24)]),fill=wh)
    elif name=='recipes':
        d.rectangle(P([(22,24),(48,76)]),fill=wh); d.rectangle(P([(52,24),(78,76)]),fill=wh)
        for y in (36,48,60): d.line(P([(27,y),(43,y)]),fill=(0,0,0,110),width=7); d.line(P([(57,y),(73,y)]),fill=(0,0,0,110),width=7)
    elif name=='guide':
        f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',int(S*.8)); d.text((S/2,S/2+8),'?',font=f,fill=wh,anchor='mm')
    elif name=='quests':
        d.rounded_rectangle(P([(26,18),(74,82)]),radius=18,fill=wh)
        for y in (34,50,66): d.line(P([(36,y),(64,y)]),fill=(0,0,0,110),width=8)
    elif name=='profile': d.ellipse(P([(36,18),(64,46)]),fill=wh); d.pieslice(P([(22,52),(78,112)]),180,360,fill=wh)
    elif name=='vote':
        d.rounded_rectangle(P([(20,24),(80,76)]),radius=12,fill=wh); d.line(P([(34,50),(46,62),(68,36)]),fill=(0,0,0,130),width=11)
    elif name=='top':
        d.polygon(P([(28,20),(72,20),(68,50),(50,62),(32,50)]),fill=wh); d.rectangle(P([(46,60),(54,72)]),fill=wh); d.rectangle(P([(32,72),(68,80)]),fill=wh)
        d.arc(P([(12,24),(34,48)]),90,270,fill=wh,width=8); d.arc(P([(66,24),(88,48)]),270,90,fill=wh,width=8)
    elif name=='team':
        d.ellipse(P([(18,26),(42,50)]),fill=wh); d.pieslice(P([(8,54),(52,104)]),180,360,fill=wh)
        d.ellipse(P([(58,26),(82,50)]),fill=wh); d.pieslice(P([(48,54),(92,104)]),180,360,fill=wh)
    elif name=='stats':
        for x,h in ((24,30),(42,48),(60,66)): d.rectangle(P([(x,80-h),(x+14,80)]),fill=wh)
    elif name=='admin':
        import math
        pts=[]
        for k in range(16):
            a=k*math.pi/8; r=34 if k%2==0 else 26; pts.append((50+r*math.cos(a),50+r*math.sin(a)))
        d.polygon(P(pts),fill=wh); d.ellipse(P([(38,38),(62,62)]),fill=(0,0,0,120))
    elif name=='back': d.polygon(P([(18,50),(46,24),(46,40),(80,40),(80,60),(46,60),(46,76)]),fill=wh)
    elif name=='next': d.polygon(P([(82,50),(54,24),(54,40),(20,40),(20,60),(54,60),(54,76)]),fill=wh)
    elif name=='close': d.line(P([(26,26),(74,74)]),fill=wh,width=22); d.line(P([(74,26),(26,74)]),fill=wh,width=22)
    elif name=='coins': d.ellipse(P([(20,20),(80,80)]),fill=wh); d.ellipse(P([(32,32),(68,68)]),outline=(0,0,0,110),width=9)
    elif name=='sword':
        d.polygon(P([(74,16),(84,16),(84,26),(44,66),(34,56)]),fill=wh); d.rectangle(P([(26,58),(44,66)]),fill=wh) if False else None
        d.polygon(P([(24,52),(48,76),(40,84),(16,60)]),fill=wh); d.line(P([(30,70),(20,80)]),fill=wh,width=16)
    elif name=='pause': d.rectangle(P([(28,24),(44,76)]),fill=wh); d.rectangle(P([(56,24),(72,76)]),fill=wh)
    elif name=='heart': d.ellipse(P([(18,22),(52,56)]),fill=wh); d.ellipse(P([(48,22),(82,56)]),fill=wh); d.polygon(P([(20,46),(80,46),(50,82)]),fill=wh)
    elif name=='food': d.ellipse(P([(40,16),(84,60)]),fill=wh); d.line(P([(48,52),(22,78)]),fill=wh,width=18); d.ellipse(P([(12,70),(28,86)]),fill=wh)
    elif name=='clock':
        d.ellipse(P([(18,18),(82,82)]),outline=wh,width=14); d.line(P([(50,50),(50,30)]),fill=wh,width=9); d.line(P([(50,50),(65,58)]),fill=wh,width=9)
    elif name=='skull':
        d.ellipse(P([(22,16),(78,64)]),fill=wh); d.rectangle(P([(34,56),(66,80)]),fill=wh)
        d.ellipse(P([(32,36),(46,52)]),fill=(0,0,0,150)); d.ellipse(P([(54,36),(68,52)]),fill=(0,0,0,150))
    elif name=='border': d.rectangle(P([(20,20),(80,80)]),outline=wh,width=11); d.rectangle(P([(40,40),(60,60)]),fill=wh)
    elif name=='bolt': d.polygon(P([(56,12),(24,54),(46,54),(38,88),(78,40),(54,40)]),fill=wh)
    elif name=='flask': d.rectangle(P([(42,14),(58,36)]),fill=wh); d.polygon(P([(42,34),(58,34),(82,80),(18,80)]),fill=wh); d.line(P([(30,62),(70,62)]),fill=(0,0,0,110),width=8)
    elif name=='horn': d.polygon(P([(18,40),(40,40),(78,18),(78,82),(40,60),(18,60)]),fill=wh); d.rectangle(P([(24,60),(36,82)]),fill=wh)
    elif name=='pickaxe': d.line(P([(24,86),(66,36)]),fill=wh,width=13); d.polygon(P([(30,28),(52,14),(84,26),(88,50),(74,46),(66,34),(46,26)]),fill=wh)
    elif name=='bow': d.arc(P([(8,18),(78,82)]),270,90,fill=wh,width=12); d.line(P([(43,18),(43,82)]),fill=wh,width=4); d.line(P([(24,50),(84,50)]),fill=wh,width=6); d.polygon(P([(84,50),(72,42),(72,58)]),fill=wh)
    elif name=='loot': d.rounded_rectangle(P([(16,34),(84,80)]),radius=8,fill=wh); d.rounded_rectangle(P([(16,20),(84,40)]),radius=10,fill=wh); d.line(P([(16,42),(84,42)]),fill=(0,0,0,110),width=6); d.rectangle(P([(44,40),(56,56)]),fill=(0,0,0,130))
    elif name=='compass': d.ellipse(P([(14,14),(86,86)]),outline=wh,width=10); d.polygon(P([(50,22),(60,50),(50,78),(40,50)]),fill=wh)
    elif name=='gem': d.polygon(P([(26,24),(74,24),(88,42),(50,84),(12,42)]),fill=wh); d.line(P([(12,42),(88,42)]),fill=(0,0,0,100),width=5); d.line(P([(38,24),(50,84),(62,24)]),fill=(0,0,0,80),width=4)
    elif name=='feather': d.polygon(P([(80,16),(30,30),(20,60),(40,80),(70,60)]),fill=wh); d.line(P([(24,80),(70,32)]),fill=(0,0,0,110),width=6)
    elif name=='trap':
        for a in (0,45,90,135): 
            import math; r=math.radians(a); d.line(P([(50-34*math.cos(r),50-34*math.sin(r)),(50+34*math.cos(r),50+34*math.sin(r))]),fill=wh,width=6)
        d.ellipse(P([(26,26),(74,74)]),outline=wh,width=6); d.ellipse(P([(40,40),(60,60)]),outline=wh,width=5)
    elif name=='calendar': d.rounded_rectangle(P([(18,24),(82,84)]),radius=10,fill=wh); d.rectangle(P([(18,24),(82,42)]),fill=(0,0,0,110)); d.rectangle(P([(30,14),(38,32)]),fill=wh); d.rectangle(P([(62,14),(70,32)]),fill=wh)
    elif name=='emote':
        d.ellipse(P([(14,14),(86,86)]),fill=wh); d.ellipse(P([(34,34),(44,48)]),fill=(0,0,0,150)); d.ellipse(P([(56,34),(66,48)]),fill=(0,0,0,150)); d.arc(P([(28,38),(72,74)]),20,160,fill=(0,0,0,150),width=7)
    elif name=='killmsg': d.rounded_rectangle(P([(14,22),(86,66)]),radius=12,fill=wh); d.polygon(P([(30,64),(30,84),(50,64)]),fill=wh); 
    elif name=='bp': d.polygon(P([(50,12),(61,38),(88,40),(67,58),(74,86),(50,70),(26,86),(33,58),(12,40),(39,38)]),fill=wh)
    elif name=='menu':
        for x,y in ((20,20),(54,20),(20,54),(54,54)): d.rounded_rectangle(P([(x,y),(x+26,y+26)]),radius=5,fill=wh)
    elif name=='lock': d.rounded_rectangle(P([(24,44),(76,84)]),radius=8,fill=wh); d.arc(P([(32,14),(68,60)]),180,360,fill=wh,width=10); d.ellipse(P([(44,56),(56,68)]),fill=(0,0,0,130))
    elif name=='check': d.line(P([(20,52),(42,74),(82,28)]),fill=wh,width=18)
    elif name=='leave': d.polygon(P([(18,22),(52,22),(52,34),(32,34),(32,66),(52,66),(52,78),(18,78)]),fill=wh); d.polygon(P([(48,40),(66,40),(66,28),(86,50),(66,72),(66,60),(48,60)]),fill=wh)
ICONS0={'play':((64,200,96),(24,110,52)),'classes':((240,190,60),(160,100,20)),'tags':((200,90,230),(100,34,140)),
'cosmetics':((150,90,240),(70,40,150)),'recipes':((235,150,60),(150,70,20)),'guide':((70,170,240),(24,80,150)),
'quests':((90,210,140),(30,120,80)),'profile':((200,206,220),(100,108,130)),'vote':((250,210,70),(170,120,20)),
'top':((255,200,60),(190,110,20)),'team':((60,200,220),(20,100,130)),'stats':((120,140,250),(50,60,160)),
'admin':((240,70,80),(120,20,34)),'back':((150,156,176),(70,76,96)),'next':((150,156,176),(70,76,96)),
'close':((240,90,90),(130,30,40)),'coins':((250,200,60),(170,110,20)),'leave':((240,90,90),(130,30,40))}
NEW={'sword':((230,90,70),(120,30,30)),'pause':((240,190,60),(150,100,20)),'heart':((240,90,130),(140,30,70)),'food':((220,140,70),(120,70,30)),
'clock':((90,170,240),(30,80,150)),'skull':((200,206,220),(70,76,96)),'border':((240,170,70),(150,90,20)),'bolt':((250,215,70),(170,120,20)),
'flask':((120,220,200),(30,120,110)),'horn':((250,150,70),(150,70,20)),'pickaxe':((150,160,180),(70,76,96)),'bow':((200,150,90),(110,70,30)),
'loot':((235,170,60),(130,80,20)),'compass':((90,200,230),(30,100,140)),'gem':((90,220,200),(20,120,130)),'feather':((120,200,250),(40,100,170)),
'trap':((200,206,220),(100,108,130)),'calendar':((240,120,90),(140,50,40)),'emote':((250,210,70),(170,120,20)),'killmsg':((120,170,250),(40,70,160)),
'bp':((190,100,250),(80,30,150)),'menu':((140,150,170),(60,66,90)),'lock':((120,126,146),(50,54,70)),'check':((70,210,110),(20,110,50)),
'arena_open':((64,200,96),(24,110,52)),'arena_busy':((230,80,80),(120,24,34)),'arena_off':((130,136,156),(60,64,84))}
GL={'arena_open':'play','arena_busy':'sword','arena_off':'close'}
ICONS={**ICONS0,**NEW}
os.makedirs(f'{A}/rumours/textures/item/ui',exist_ok=True)
from PIL import ImageChops, ImageFilter
def shift(m,dx,dy):
    return ImageChops.offset(m,int(dx),int(dy))
def mixc(a,b,t): return tuple(int(a[i]*(1-t)+b[i]*t) for i in range(3))
def vgrad(size,top,bot,mask):
    g=Image.new('RGBA',size,(0,0,0,0)); gd=ImageDraw.Draw(g)
    for y in range(size[1]):
        t=y/size[1]; gd.line([(0,y),(size[0],y)],fill=mixc(top,bot,t)+(255,))
    out=Image.new('RGBA',size,(0,0,0,0)); out.paste(g,(0,0),mask); return out
for n,(c1,c2) in ICONS.items():
    M=Image.new('L',(S,S),0); ImageDraw.Draw(M).rounded_rectangle([8,8,S-9,S-9],radius=46,fill=255)
    out=vgrad((S,S),c1,c2,M)
    # rim: light on top, dark on bottom
    inner=M.filter(ImageFilter.MinFilter(21)); rim=ImageChops.subtract(M,inner)
    rimimg=Image.new('RGBA',(S,S),(0,0,0,0)); rd=ImageDraw.Draw(rimimg)
    for y in range(S):
        t=y/S; a_=int(190*(1-t*1.6)) if t<0.62 else 0
        b_=int(150*max(0,(t-0.4)/0.6))
        rd.line([(0,y),(S,y)],fill=(255,255,255,max(0,a_)) if a_>0 else (0,0,0,b_))
    rc=Image.new('RGBA',(S,S),(0,0,0,0)); rc.paste(rimimg,(0,0),rim); out=Image.alpha_composite(out,rc)
    # gloss on the top half
    gl=Image.new('RGBA',(S,S),(0,0,0,0)); gd=ImageDraw.Draw(gl)
    for y in range(20,int(S*0.5)):
        gd.line([(0,y),(S,y)],fill=(255,255,255,int(70*(1-(y-20)/(S*0.5-20)))))
    gm=ImageChops.multiply(M.filter(ImageFilter.MinFilter(15)),Image.new('L',(S,S),255))
    glc=Image.new('RGBA',(S,S),(0,0,0,0)); glc.paste(gl,(0,0),gm); out=Image.alpha_composite(out,glc)
    # glyph silhouette
    sh=Image.new('RGBA',(S,S),(0,0,0,0)); sd=ImageDraw.Draw(sh); glyph(GL.get(n,n),sd)
    alpha=sh.split()[3]
    sil=alpha.point(lambda v:255 if v>0 else 0)
    face=alpha.point(lambda v:255 if v>200 else 0)
    detail=ImageChops.subtract(sil,face)
    # soft drop shadow
    shd=shift(sil,10,20).filter(ImageFilter.GaussianBlur(7)).point(lambda v:int(v*0.55))
    blk=Image.new('RGBA',(S,S),(0,0,0,255)); sc=Image.new('RGBA',(S,S),(0,0,0,0)); sc.paste(blk,(0,0),shd); out=Image.alpha_composite(out,sc)
    # extrusion (depth) toward bottom-right
    dark=mixc(c2,(0,0,0),0.55)
    for k in range(16,0,-1):
        m=shift(sil,k*0.7,k*1.1)
        col=mixc(dark,mixc(c2,(0,0,0),0.25),k/16)
        lay=Image.new('RGBA',(S,S),(0,0,0,0)); lay.paste(Image.new('RGBA',(S,S),col+(255,)),(0,0),m); out=Image.alpha_composite(out,lay)
    # lit face
    fimg=vgrad((S,S),mixc((255,255,255),c1,0.10),mixc((236,240,252),c2,0.45),sil)
    out=Image.alpha_composite(out,fimg)
    # carved details
    dc=Image.new('RGBA',(S,S),(0,0,0,0)); dc.paste(Image.new('RGBA',(S,S),mixc(c2,(0,0,0),0.55)+(255,)),(0,0),detail); out=Image.alpha_composite(out,dc)
    # edge light (top-left) and edge shade (bottom-right) on the face
    hi=ImageChops.subtract(sil,shift(sil,4,5)); lo=ImageChops.subtract(sil,shift(sil,-4,-5))
    hc=Image.new('RGBA',(S,S),(0,0,0,0)); hc.paste(Image.new('RGBA',(S,S),(255,255,255,255)),(0,0),hi); out=Image.alpha_composite(out,hc)
    lc=Image.new('RGBA',(S,S),(0,0,0,0)); lc.paste(Image.new('RGBA',(S,S),mixc(c2,(0,0,0),0.3)+(200,)),(0,0),lo.point(lambda v:v*0.8)); out=Image.alpha_composite(out,lc)
    out.resize((64,64),Image.LANCZOS).save(f'{A}/rumours/textures/item/ui/{n}.png')
Image.new('RGBA',(16,16),(0,0,0,0)).save(f'{A}/rumours/textures/item/ui/blank.png')
for n in list(ICONS)+['blank']:
    js(f'{A}/rumours/models/item/ui/{n}.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"rumours:item/ui/{n}"}})
    js(f'{A}/rumours/items/ui/{n}.json',{"model":{"type":"minecraft:model","model":f"rumours:item/ui/{n}"}})

# ---------------- zip ----------------
zp=os.path.join(ROOT,'RumourPack.zip')
with zipfile.ZipFile(zp,'w') as z:
    for root,_,fs in sorted(os.walk(SRC)):
        for f in sorted(fs):
            full=os.path.join(root,f); arc=os.path.relpath(full,SRC)
            zi=zipfile.ZipInfo(arc,(2026,1,1,0,0,0)); zi.compress_type=zipfile.ZIP_DEFLATED
            z.writestr(zi,open(full,'rb').read())
print(hashlib.sha1(open(zp,'rb').read()).hexdigest())
