# Hand-built 16x16 Minecraft-style item sprites (own artwork, no vanilla textures copied).
from PIL import Image, ImageDraw
import math

def new(): return Image.new('RGBA',(16,16),(0,0,0,0))
def rgb(*c): return tuple(c)+(255,)
def lighten(c,f): return tuple(min(255,int(v*f)) for v in c[:3])+(255,)
def darken(c,f): return tuple(int(v*f) for v in c[:3])+(255,)

def post(im):
    px=im.load(); base=[[px[x,y] for x in range(16)] for y in range(16)]
    def opq(x,y): return 0<=x<16 and 0<=y<16 and base[y][x][3]>0
    out=new(); o=out.load()
    for y in range(16):
        for x in range(16):
            c=base[y][x]
            if c[3]>0:
                if not opq(x-1,y) or not opq(x,y-1): c=lighten(c,1.28)
                elif not opq(x+1,y) or not opq(x,y+1): c=darken(c,0.74)
                o[x,y]=c
    for y in range(16):
        for x in range(16):
            if base[y][x][3]==0 and (opq(x-1,y) or opq(x+1,y) or opq(x,y-1) or opq(x,y+1)):
                o[x,y]=rgb(28,20,30)
    for xx in (0,15):
        if o[xx,8][3]==0: o[xx,8]=(0,0,0,1)   # invisible edge pixels = every icon has the same glyph width
    return out

def sword(blade,edge,guard,hilt):
    im=new(); d=ImageDraw.Draw(im)
    d.line([(6,9),(13,2)],fill=blade); d.line([(7,9),(14,3)],fill=blade); d.line([(7,8),(13,2)],fill=edge)
    d.point((14,2),fill=edge)
    d.line([(4,7),(8,11)],fill=guard); d.line([(5,10),(2,13)],fill=hilt); d.point((1,14),fill=guard)
    return im
def pickaxe(head):
    im=new(); d=ImageDraw.Draw(im)
    d.line([(3,13),(10,6)],fill=rgb(130,90,48)); d.line([(4,13),(10,7)],fill=rgb(100,68,34))
    for a,b in (((3,6),(5,3)),((5,3),(8,2)),((8,2),(11,3)),((11,3),(13,6))): d.line([a,b],fill=head,width=2)
    d.line([(3,6),(13,6)],fill=darken(head,0.001)) if False else None
    return im
def ingot(top,side,dark):
    im=new(); d=ImageDraw.Draw(im)
    d.polygon([(1,8),(8,5),(15,8),(8,11)],fill=top)
    d.polygon([(1,8),(8,11),(8,14),(1,11)],fill=side)
    d.polygon([(15,8),(8,11),(8,14),(15,11)],fill=dark)
    return im
def gem(c,hi):
    im=new(); d=ImageDraw.Draw(im)
    d.polygon([(4,2),(11,2),(14,6),(8,14),(2,6)],fill=c)
    d.polygon([(4,2),(11,2),(10,6),(5,6)],fill=hi); d.line([(2,6),(14,6)],fill=lighten(c,1.15)[:3])
    d.line([(5,6),(8,14)],fill=darken(c,0.8)[:3]); d.line([(10,6),(8,14)],fill=darken(c,0.7)[:3])
    return im
def apple(c,hi,leaf=rgb(70,150,50)):
    im=new(); d=ImageDraw.Draw(im)
    d.ellipse([2,4,13,14],fill=c); d.ellipse([4,5,7,8],fill=hi)
    d.line([(8,4),(9,1)],fill=rgb(110,74,36)); d.polygon([(9,2),(12,1),(11,3)],fill=leaf)
    return im
def ball(c,hi,x0=3,y0=3,x1=12,y1=12):
    im=new(); d=ImageDraw.Draw(im)
    d.ellipse([x0,y0,x1,y1],fill=c); d.ellipse([x0+2,y0+1,x0+4,y0+3],fill=hi)
    return im

S={}
S['diamond_sword']=sword(rgb(90,230,225),rgb(190,255,250),rgb(110,76,38),rgb(88,60,30))
S['iron_sword']=sword(rgb(200,204,212),rgb(240,242,248),rgb(110,76,38),rgb(88,60,30))
S['netherite_sword']=sword(rgb(74,66,78),rgb(120,108,126),rgb(60,48,60),rgb(70,52,40))
S['golden_sword']=sword(rgb(250,206,60),rgb(255,240,150),rgb(110,76,38),rgb(88,60,30))
S['diamond_pickaxe']=pickaxe(rgb(90,230,225))
im=new(); d=ImageDraw.Draw(im)
for a,b in (((11,1),(13,4)),((13,4),(13,8)),((13,8),(11,12)),((11,12),(9,14))): d.line([a,b],fill=rgb(150,100,50),width=2)
d.line([(11,1),(9,14)],fill=rgb(225,225,225)); d.line([(3,13),(10,6)],fill=rgb(120,80,40)); d.polygon([(10,5),(13,3),(11,8)],fill=rgb(170,172,180))
S['bow']=im
S['apple']=apple(rgb(210,40,40),rgb(255,150,140))
S['golden_apple']=apple(rgb(250,200,50),rgb(255,245,170),rgb(120,190,60))
im=new(); d=ImageDraw.Draw(im)
d.polygon([(5,5),(12,8),(3,14)],fill=rgb(250,196,50)); d.polygon([(5,5),(12,8),(8,8)],fill=rgb(255,230,120))
for p in ((10,2),(12,3),(13,5),(9,3),(11,4)): d.point(p,fill=rgb(80,170,60))
S['golden_carrot']=im
im=new(); d=ImageDraw.Draw(im)
d.ellipse([4,6,11,14],fill=rgb(110,210,90)); d.rectangle([6,3,9,6],fill=rgb(150,230,200)); d.rectangle([6,2,9,3],fill=rgb(130,90,50)); d.ellipse([5,8,7,10],fill=rgb(220,255,200))
S['experience_bottle']=im
S['diamond']=gem(rgb(70,215,215),rgb(190,255,250))
S['emerald']=gem(rgb(40,200,90),rgb(170,255,190))
S['gold_ingot']=ingot(rgb(255,226,110),rgb(236,170,40),rgb(196,128,24))
S['iron_ingot']=ingot(rgb(236,238,244),rgb(190,194,204),rgb(150,154,166))
S['gold_nugget']=ball(rgb(250,200,50),rgb(255,240,160),4,6,11,12)
im=new(); d=ImageDraw.Draw(im)
pts=[]
for k in range(10):
    ang=-math.pi/2+k*math.pi/5; r=7 if k%2==0 else 3
    pts.append((8+r*math.cos(ang),8.5+r*math.sin(ang)))
d.polygon(pts,fill=rgb(255,250,200)); d.ellipse([6,6,9,9],fill=rgb(255,255,255))
S['nether_star']=im
im=new(); d=ImageDraw.Draw(im)
d.ellipse([1,1,14,14],fill=rgb(236,176,40)); d.ellipse([3,3,12,12],fill=rgb(40,60,150)); d.line([(8,8),(8,4)],fill=rgb(255,255,255)); d.line([(8,8),(11,9)],fill=rgb(255,200,60))
S['clock']=im
im=new(); d=ImageDraw.Draw(im)
d.ellipse([1,1,14,14],fill=rgb(150,154,166)); d.ellipse([3,3,12,12],fill=rgb(60,70,96)); d.polygon([(8,3),(10,8),(8,13),(6,8)],fill=rgb(230,60,60)); d.polygon([(8,13),(10,8),(6,8)],fill=rgb(230,230,235))
S['compass']=im
im=new(); d=ImageDraw.Draw(im)
d.polygon([(3,5),(9,5),(13,9),(9,13),(3,13)],fill=rgb(220,196,140)); d.ellipse([5,7,7,9],fill=rgb(110,80,44)); d.line([(9,5),(11,2)],fill=rgb(120,90,50))
S['name_tag']=im
im=new(); d=ImageDraw.Draw(im)
d.line([(3,13),(12,4)],fill=rgb(140,100,52),width=2); d.polygon([(11,1),(15,2),(14,6),(12,4)],fill=rgb(190,194,204)); d.polygon([(1,11),(4,12),(3,15),(1,14)],fill=rgb(240,240,240))
S['arrow']=im
im=new(); d=ImageDraw.Draw(im)
d.ellipse([2,8,13,14],fill=rgb(250,150,30)); d.polygon([(5,9),(8,3),(11,9)],fill=rgb(255,200,50)); d.ellipse([6,9,9,12],fill=rgb(255,240,120))
S['blaze_powder']=im
S['ender_pearl']=ball(rgb(30,120,110),rgb(150,255,220),2,2,13,13)
im=ball(rgb(40,150,90),rgb(190,255,200),2,2,13,13); d=ImageDraw.Draw(im); d.ellipse([6,6,9,9],fill=rgb(20,20,30)); S['ender_eye']=im
im=ball(rgb(130,40,60),rgb(220,120,130),2,2,13,13); d=ImageDraw.Draw(im); d.ellipse([6,6,9,9],fill=rgb(40,10,20)); S['fermented_spider_eye']=im
im=new(); d=ImageDraw.Draw(im)
d.line([(4,12),(12,4)],fill=rgb(240,238,225),width=2); d.ellipse([1,11,5,15],fill=rgb(240,238,225)); d.ellipse([11,1,15,5],fill=rgb(240,238,225))
S['bone']=im
im=ball(rgb(70,70,80),rgb(130,130,140),2,2,13,13); d=ImageDraw.Draw(im); d.ellipse([5,5,10,10],fill=rgb(255,140,30)); d.ellipse([6,6,8,8],fill=rgb(255,230,100)); S['fire_charge']=im
im=new(); d=ImageDraw.Draw(im)
d.regular_polygon((8,8,7),6,fill=rgb(250,170,40)); d.regular_polygon((8,8,3),6,fill=rgb(255,220,110))
S['honeycomb']=im
S['pink_dye']=ball(rgb(240,120,170),rgb(255,200,225),4,5,11,12)
im=ball(rgb(30,30,36),rgb(90,90,100),1,1,14,14); d=ImageDraw.Draw(im); d.ellipse([5,5,10,10],fill=rgb(220,80,80)); d.ellipse([7,7,8,8],fill=rgb(20,20,20)); S['music_disc_cat']=im
im=new(); d=ImageDraw.Draw(im)
d.polygon([(13,1),(6,3),(3,9),(4,14),(6,11),(10,8)],fill=rgb(240,244,250)); d.line([(4,14),(11,4)],fill=rgb(190,196,210))
S['feather']=im
im=new(); d=ImageDraw.Draw(im)
d.polygon([(2,13),(5,8),(8,5),(11,8),(14,13)],fill=rgb(245,245,245)); d.line([(5,10),(11,10)],fill=rgb(215,215,220))
S['sugar']=im
im=new(); d=ImageDraw.Draw(im)
d.polygon([(2,5),(11,3),(14,9),(10,14),(3,12)],fill=rgb(120,130,70)); d.ellipse([5,6,8,9],fill=rgb(150,70,60)); d.ellipse([9,9,11,11],fill=rgb(150,70,60))
S['rotten_flesh']=im
S={k:post(v) for k,v in S.items()}

# --- extra pictures for the sidebar / chat (replace text symbols)
im=new(); d=ImageDraw.Draw(im)
for (a,b) in (((2,3),(6,7)),((9,3),(13,7))): d.rectangle([a[0],a[1],b[0],b[1]],fill=rgb(222,40,52))
d.rectangle([2,5,13,8],fill=rgb(222,40,52)); d.polygon([(2,8),(13,8),(8,14)],fill=rgb(222,40,52))
d.rectangle([3,4,5,5],fill=rgb(255,150,150))
S['heart']=im
im=new(); d=ImageDraw.Draw(im)
d.polygon([(8,1),(10,6),(15,6),(11,9),(12,14),(8,11),(4,14),(5,9),(1,6),(6,6)],fill=rgb(250,205,50)); d.rectangle([7,5,8,8],fill=rgb(255,240,160))
S['star']=im
im=new(); d=ImageDraw.Draw(im)
d.ellipse([3,1,12,9],fill=rgb(225,228,236)); d.rectangle([5,8,10,13],fill=rgb(225,228,236))
d.rectangle([4,4,6,6],fill=rgb(30,30,40)); d.rectangle([9,4,11,6],fill=rgb(30,30,40)); d.rectangle([7,8,8,9],fill=rgb(60,60,70))
S['skull']=im


# --- glossy 3D look for font glyphs (sidebar / chat pictures): smooth shape, lighting, glint, outline, drop shadow
def render3d(sp):
    import numpy as np
    from PIL import ImageFilter
    N=64
    big=sp.resize((N,N),Image.NEAREST)
    a=np.array(big.split()[3],dtype=np.float32)/255.0
    a[a<0.02]=0
    am=Image.fromarray((a*255).astype('uint8')).filter(ImageFilter.GaussianBlur(2.2))
    m=(np.array(am,dtype=np.float32)>118).astype(np.float32)
    mask=Image.fromarray((m*255).astype('uint8')).filter(ImageFilter.GaussianBlur(0.9))
    rgb=np.array(big.convert('RGBA'),dtype=np.float32)
    pre=rgb[:,:,:3]*rgb[:,:,3:4]/255.0
    prei=Image.fromarray(np.clip(pre,0,255).astype('uint8')).filter(ImageFilter.GaussianBlur(1.6))
    ali=Image.fromarray((rgb[:,:,3]).astype('uint8')).filter(ImageFilter.GaussianBlur(1.6))
    p=np.array(prei,dtype=np.float32); al=np.maximum(np.array(ali,dtype=np.float32)/255.0,1e-3)[:,:,None]
    col=np.clip(p/al,0,255)
    h=np.array(Image.fromarray((m*255).astype('uint8')).filter(ImageFilter.GaussianBlur(4.5)),dtype=np.float32)/255.0
    gy,gx=np.gradient(h)
    light=-(gx*0.7+gy*0.9)*14.0
    col=col*(1.0+np.clip(light,-0.45,0.5))[:,:,None]
    col=np.clip(col+np.clip(light-0.18,0,1)[:,:,None]*120,0,255)
    col=col*(1.0-0.16*np.linspace(0,1,N)[:,None,None])
    mk=np.array(mask,dtype=np.float32)/255.0
    er=np.array(Image.fromarray((m*255).astype('uint8')).filter(ImageFilter.MinFilter(5)),dtype=np.float32)/255.0
    edge=np.clip(mk-er,0,1)[:,:,None]
    col=col*(1-0.55*edge)+np.array([20,14,26])*0.55*edge
    out=np.zeros((N,N,4),dtype=np.float32); out[:,:,:3]=col; out[:,:,3]=mk*255
    img=Image.fromarray(out.astype('uint8'),'RGBA')
    sh=Image.new('RGBA',(N,N),(0,0,0,0)); s=Image.new('L',(N,N),0)
    s.paste(mask.point(lambda v:int(v*0.45)),(3,4)); s=s.filter(ImageFilter.GaussianBlur(2.4))
    sh.putalpha(s)
    res=Image.alpha_composite(sh,img)
    px=res.load()
    for xx in (0,N-1):
        if px[xx,N//2][3]==0: px[xx,N//2]=(0,0,0,1)
    return res
