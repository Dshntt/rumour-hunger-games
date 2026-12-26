"""HD per-face painted 3D item models. Every box face gets its own painted texture region with baked AO, bevel and animated glow."""
import math, json, random, zlib
import numpy as np
from PIL import Image
import lib
from lib import PAL, hexrgb, DISPLAY as _D
DISPLAY=dict(_D)
DISPLAY['bow']={"thirdperson_righthand":{"rotation":[-80,260,-40],"translation":[-1,-2,2.5],"scale":[0.9,0.9,0.9]},
"thirdperson_lefthand":{"rotation":[-80,-280,40],"translation":[-1,-2,2.5],"scale":[0.9,0.9,0.9]},
"firstperson_righthand":{"rotation":[0,-90,25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
"firstperson_lefthand":{"rotation":[0,90,-25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
"ground":{"translation":[0,2,0],"scale":[0.5,0.5,0.5]},"fixed":{"scale":[0.9,0.9,0.9]}}

PPU=12          # texture pixels per model unit
FRAMES=8
GUTTER=2
FACES=['west','east','down','up','north','south']

# ---------------- noise ----------------
def _h(ix,iy,iz,seed):
    n=(ix.astype(np.int64)*73856093)^(iy.astype(np.int64)*19349663)^(iz.astype(np.int64)*83492791)^(seed*2654435761)
    n=(n^(n>>13))*1274126177 & 0x7fffffff
    return ((n^(n>>16))&0xffff)/65535.0
def vnoise(P,freq,seed=0):
    x=P[...,0]*freq; y=P[...,1]*freq; z=P[...,2]*freq
    ix=np.floor(x); iy=np.floor(y); iz=np.floor(z); fx=x-ix; fy=y-iy; fz=z-iz
    fx=fx*fx*(3-2*fx); fy=fy*fy*(3-2*fy); fz=fz*fz*(3-2*fz)
    out=0
    for dx in (0,1):
        for dy in (0,1):
            for dz in (0,1):
                w=(fx if dx else 1-fx)*(fy if dy else 1-fy)*(fz if dz else 1-fz)
                out=out+w*_h(ix+dx,iy+dy,iz+dz,seed)
    return out
def fbm(P,freq,seed=0,oct=3):
    a=0;amp=1;tot=0
    for o in range(oct):
        a=a+amp*vnoise(P,freq*(2**o),seed+o*17); tot+=amp; amp*=0.5
    return a/tot
def pnoise(P,freq,ph,seed=0):
    """periodic-in-time noise: ph in [0,1)"""
    a=2*math.pi*ph
    Q=P.copy(); Q[...,1]=Q[...,1]+0.0
    n1=vnoise(P+np.array([math.cos(a)*0.9,0,math.sin(a)*0.9]),freq,seed)
    n2=vnoise(P+np.array([0,math.sin(a)*0.9,math.cos(a)*0.9]),freq*1.7,seed+5)
    return 0.6*n1+0.4*n2

# ---------------- materials ----------------
def col(h): return np.array(hexrgb(h),dtype=float)
def lerp(a,b,t): return a+(b-a)*t[...,None]
CLAMP=lambda a: np.clip(a,0,255)

def m_metal(P,n,base,ph,seed,wear=1.0):
    c=col(base)
    g=vnoise(P*np.array([6,0.6,6]),9,seed)          # brushed along y
    sc=vnoise(P*np.array([14,1.5,14]),14,seed+3)
    sheen=0.5+0.5*np.sin((P[...,0]+P[...,2])*1.1+P[...,1]*0.25)
    t=0.66+0.26*g+0.2*sheen-0.2*(sc>0.86)
    out=c*t[...,None]
    edge=vnoise(P,3.5,seed+9)
    out=lerp(out,c*0.55,np.clip((edge-0.72)*3,0,1)*0.6*wear)   # dirt patches
    return out,np.zeros(P.shape[:-1])
def m_gold(P,n,base,ph,seed):
    c=col(base)
    s=0.5+0.5*np.sin(P[...,1]*1.3+P[...,0]*0.9+P[...,2]*0.9)
    g=vnoise(P,6,seed); eng=(np.abs(((P[...,0]+P[...,2])*1.7+P[...,1]*0.0)%1.0-0.5)<0.05)&(vnoise(P,0.9,seed)>0.45)
    t=0.62+0.45*s+0.18*g-0.22*eng
    out=c*t[...,None]
    out=lerp(out,np.array([255,248,200.]),np.clip((s-0.9)*7,0,1)*0.6)
    return out,np.zeros(P.shape[:-1])
def m_wood(P,n,base,ph,seed):
    c=col(base)
    warp=vnoise(P,2.5,seed)*2.0
    r=np.sin((P[...,0]*2.6+P[...,2]*2.6+warp)*3.1)
    f=vnoise(P*np.array([5,0.5,5]),10,seed+1)
    t=0.8+0.12*r+0.22*f
    return c*t[...,None],np.zeros(P.shape[:-1])
def m_leather(P,n,base,ph,seed):
    c=col(base)
    g=vnoise(P,16,seed); g2=vnoise(P,38,seed+2)
    t=0.78+0.28*g+0.12*g2
    st=(np.abs(((P[...,1]*3.0)%1.0)-0.5)<0.07)&(vnoise(P,1.3,seed)>0.2)
    out=c*t[...,None]; out=lerp(out,col('#d8c9a0'),st*0.65)
    return out,np.zeros(P.shape[:-1])
def m_stone(P,n,base,ph,seed):
    c=col(base)
    v=vnoise(P,5,seed); g=vnoise(P,22,seed+1)
    cell=np.abs(vnoise(P,3.2,seed+4)-0.5)
    crack=(cell<0.018).astype(float)
    t=0.78+0.3*v+0.14*g
    out=c*t[...,None]; out=lerp(out,c*0.25,crack*0.85)
    return out,np.zeros(P.shape[:-1])
def m_dark(P,n,base,ph,seed):
    c=col(base); g=vnoise(P,12,seed)
    return c*(0.7+0.5*g)[...,None],np.zeros(P.shape[:-1])
def m_bone(P,n,base,ph,seed):
    c=col(base); g=vnoise(P*np.array([1,3,1]),7,seed); f=vnoise(P,28,seed+1)
    return c*(0.82+0.2*g+0.08*f)[...,None],np.zeros(P.shape[:-1])
def m_rope(P,n,base,ph,seed):
    c=col(base)
    tw=np.sin((P[...,1]*5.0+(P[...,0]+P[...,2])*3.0)*2.0)
    t=0.8+0.2*tw+0.1*vnoise(P,25,seed)
    return c*t[...,None],np.zeros(P.shape[:-1])
def m_gloss(P,n,base,ph,seed):
    c=col(base)
    s=0.5+0.5*np.sin((P[...,1]*1.1+P[...,0]*0.8+P[...,2]*0.8))
    sp=np.clip((s-0.86)*8,0,1)
    t=0.65+0.35*vnoise(P,4,seed)+0.1*vnoise(P,14,seed+1)
    out=c*t[...,None]; out=lerp(out,np.array([255,200,210.]),sp*0.5)
    return out,np.zeros(P.shape[:-1])
def m_lava(P,n,base,ph,seed,hot):
    c=col(base)
    v=pnoise(P,1.3,ph,seed); w=pnoise(P,2.6,ph+0.31,seed+7)
    veins=np.clip(1-np.abs(v-0.5)*4.0,0,1)**1.3
    veins=np.clip(veins+0.3*np.clip(1-np.abs(w-0.5)*6,0,1),0,1)
    dark=col('#4a0e06')*(0.8+0.3*vnoise(P,4,seed))[...,None]
    out=lerp(dark,c,np.clip(veins*1.3,0,1)); out=lerp(out,col('#fff0a0'),np.clip(veins-0.7,0,1)*hot)
    em=np.clip(veins*1.1,0,1)*0.9
    return out,em
def m_glow(P,n,base,ph,seed,speed=1.0,flick=0.12):
    c=col(base)
    p=pnoise(P,2.0,ph,seed)
    pulse=0.5+0.5*math.sin(2*math.pi*ph)
    t=0.8+0.3*p+flick*pulse
    out=np.minimum(c*t[...,None]+40*p[...,None],255)
    out=lerp(out,np.array([255,255,255.]),np.clip((p-0.62)*2.0,0,1)*0.55)
    return out,np.full(P.shape[:-1],0.92)
def m_ice(P,n,base,ph,seed,white=False):
    c=col(base)
    v=vnoise(P,3,seed); cr=np.abs(vnoise(P,4.2,seed+3)-0.5)
    crack=np.clip(1-cr*40,0,1); frost=np.clip(vnoise(P,18,seed+2)-0.62,0,1)*3
    t=0.8+0.3*v
    out=c*t[...,None]; out=lerp(out,np.array([240,252,255.]),np.clip(crack*0.7+frost*0.8,0,1))
    sp=0.5+0.5*np.sin(2*math.pi*ph+P[...,1]*0.7)
    out=lerp(out,np.array([255,255,255.]),np.clip(frost*sp,0,1)*0.5)
    return out,(0.25 if not white else 0.6)*np.ones(P.shape[:-1])*(0.6+0.4*sp)
def m_venom(P,n,base,ph,seed):
    c=col(base)
    b=pnoise(P,3.2,ph,seed)
    bubble=np.clip((b-0.62)*5,0,1)
    t=0.7+0.4*vnoise(P,7,seed+2)
    out=c*t[...,None]; out=lerp(out,np.array([220,255,150.]),bubble*0.7)
    return out,0.35*bubble+0.15
def m_shadow(P,n,base,ph,seed):
    c=col(base)
    sw=np.sin((P[...,1]*0.9+vnoise(P,2.2,seed)*4)*3+2*math.pi*ph)
    t=0.55+0.35*vnoise(P,5,seed+1)+0.25*np.clip(sw,0,1)*vnoise(P,3,seed+2)
    out=c*t[...,None]
    sp=np.clip((vnoise(P,30,seed+3)-0.9)*10,0,1)
    out=lerp(out,np.array([200,160,255.]),sp*0.9)
    return out,np.clip(sp*0.8,0,1)
def m_void(P,n,base,ph,seed):
    c=col(base)
    s=pnoise(P,2.6,ph,seed)
    arms=np.sin(np.arctan2(P[...,2]-8,P[...,0]-8)*3+np.hypot(P[...,0]-8,P[...,2]-8)*1.4-2*math.pi*ph)
    t=0.5+0.6*np.clip(arms,0,1)*s
    out=c*(0.5+t)[...,None]; out=lerp(out,np.array([70,230,255.]),np.clip((s-0.7)*3,0,1)*0.8)
    return out,np.clip((s-0.55)*1.6,0,0.8)
def m_crystal(P,n,base,ph,seed):
    c=col(base)
    f=np.abs(((P[...,0]*1.3+P[...,1]*0.9+P[...,2]*1.3))%1.6-0.8)
    t=0.65+0.5*f
    out=c*t[...,None]
    sp=0.5+0.5*np.sin(2*math.pi*ph+P[...,1]*1.4)
    out=lerp(out,np.array([255,230,245.]),np.clip(1.0-f*2.2,0,1)*sp*0.6)
    return out,0.55*np.ones(P.shape[:-1])*(0.7+0.3*sp)
def m_feather(P,n,base,ph,seed):
    c=col(base)
    b=np.sin((P[...,1]*2.2-np.abs(P[...,0]-8)*1.2+P[...,2]*0.4)*6)
    t=0.85+0.12*b+0.1*vnoise(P,18,seed)
    return c*t[...,None],np.zeros(P.shape[:-1])
def m_enamel(P,n,base,ph,seed):
    c=col(base); s=0.5+0.5*np.sin(P[...,0]*1.3+P[...,1]*1.0+P[...,2]*1.1)
    t=0.7+0.25*vnoise(P,5,seed)+0.18*s
    out=c*t[...,None]; out=lerp(out,np.array([255,255,255.]),np.clip((s-0.9)*6,0,1)*0.45)
    return out,np.zeros(P.shape[:-1])

RUNEMATS={'rune_purple'}
def glyph(P,n):
    # carved rune mask based on a 2D projection of the face
    ax=np.argmax(np.abs(n))
    u,v=[P[...,i] for i in range(3) if i!=ax]
    cs=1.1
    cu=np.floor(u/cs); cv=np.floor(v/cs); fu=(u/cs)-cu; fv=(v/cs)-cv
    hsh=(_h(cu,cv,np.zeros_like(cu),77)*255).astype(int)
    m=np.zeros(u.shape,bool)
    w=0.09
    m|= ((hsh&1)>0)&(np.abs(fu-0.5)<w)&(fv>0.15)&(fv<0.85)
    m|= ((hsh&2)>0)&(np.abs(fv-0.5)<w)&(fu>0.15)&(fu<0.85)
    m|= ((hsh&4)>0)&(np.abs((fu-0.2)-(fv-0.2))<w*1.3)&(fu>0.2)&(fu<0.8)
    m|= ((hsh&8)>0)&(np.abs((fu-0.2)+(fv-0.8))<w*1.3)&(fu>0.2)&(fu<0.8)
    m|= ((hsh&16)>0)&(((fu-0.5)**2+(fv-0.5)**2)<0.04)&(((fu-0.5)**2+(fv-0.5)**2)>0.02)
    return m

MATS={}
def reg(names,fn,**kw):
    for n in names.split(): MATS[n]=(fn,kw)
reg('steel_hi steel steel_lo iron iron_dark white gray',m_metal)
reg('stone stone_dark',m_stone); reg('gold gold_dark',m_gold); reg('wood wood_dark',m_wood); reg('leather',m_leather)
reg('black obsidian',m_dark); reg('bone',m_bone); reg('rope string',m_rope); reg('blood blood_dark',m_gloss)
reg('ember_red',m_lava,hot=0.3); reg('ember_orange',m_lava,hot=0.6); reg('ember_yellow',m_lava,hot=1.0)
reg('ice_deep ice',m_ice); reg('ice_white',m_ice,white=True)
reg('venom venom_dark',m_venom); reg('shadow_purple shadow_dark',m_shadow)
reg('violet_glow light_y light_w cyan cyan_light',m_glow); reg('rune_purple',m_glow)
reg('void void_purple',m_void); reg('crystal crystal_light',m_crystal); reg('feather feather_lo',m_feather)
reg('green green_dark red',m_enamel)
EXTRA_DARK={'blood_dark':0.55,'gold_dark':0.6,'wood_dark':0.62,'iron_dark':0.7,'stone_dark':0.7,'steel_lo':0.85,'shadow_dark':0.55,'venom_dark':0.65,'green_dark':0.6,'obsidian':0.6}
def paint_material(name,P,n,ph,seed):
    fn,kw=MATS[name]
    base=PAL[name]
    if fn is m_metal: out,em=fn(P,n,base,ph,seed,**kw)
    else: out,em=fn(P,n,base,ph,seed,**kw)
    out=out*EXTRA_DARK.get(name,1.0)
    if name in RUNEMATS:
        g=glyph(P,n)
        out=lerp(out*0.35,np.array([255,230,255.]),g.astype(float))
        em=np.where(g,1.0,0.25)
    if name=='light_w': out=lerp(out,np.array([255,255,255.]),np.full(out.shape[:2],0.35))
    return out,em

# ---------------- model ----------------
class HD:
    def __init__(s,diag=True,display='hand'):
        s.boxes=[]; s.diag=diag; s.display=display; s.glow={'violet_glow','light_y','light_w','cyan','cyan_light','crystal_light','crystal','rune_purple','ember_yellow','ember_orange'}
    def box(s,x0,y0,z0,x1,y1,z1,c):
        s.boxes.append((min(x0,x1),min(y0,y1),min(z0,z1),max(x0,x1),max(y0,y1),max(z0,z1),c))
    def cb(s,cx,y0,y1,w,t,col,cz=8):
        s.box(cx-w/2,y0,cz-t/2,cx+w/2,y1,cz+t/2,col)
    def blade(s,y0,y1,w0,w1,t,core,edge,steps=8,shift=lambda y:0,tipcol=None,fuller=None):
        for i in range(steps):
            a=y0+(y1-y0)*i/steps; b=y0+(y1-y0)*(i+1)/steps
            w=w0+(w1-w0)*(i+0.5)/steps; cx=8+shift((a+b)/2)
            s.cb(cx,a,b,w*0.36,t,core)
            s.box(cx-w/2,a,8-t*0.3,cx-w*0.18,b,8+t*0.3,edge)
            s.box(cx+w*0.18,a,8-t*0.3,cx+w/2,b,8+t*0.3,edge)
        s.cb(8+shift(y1),y1,y1+1.0,w1*0.4,t*0.8,tipcol or core)

# ---------------- atlas build ----------------
ANIM={'ember_red','ember_orange','ember_yellow','ice_deep','ice','ice_white','venom','shadow_purple','void','void_purple','crystal','crystal_light','violet_glow','light_y','light_w','cyan','cyan_light','rune_purple'}
def face_geom(b,f):
    x0,y0,z0,x1,y1,z1=b[:6]
    if f=='up':    o=(x0,y1,z0); U=(1,0,0); V=(0,0,1); su,sv=x1-x0,z1-z0; n=(0,1,0)
    elif f=='down':o=(x0,y0,z1); U=(1,0,0); V=(0,0,-1);su,sv=x1-x0,z1-z0; n=(0,-1,0)
    elif f=='north':o=(x1,y1,z0);U=(-1,0,0);V=(0,-1,0);su,sv=x1-x0,y1-y0; n=(0,0,-1)
    elif f=='south':o=(x0,y1,z1);U=(1,0,0); V=(0,-1,0);su,sv=x1-x0,y1-y0; n=(0,0,1)
    elif f=='east': o=(x1,y1,z1);U=(0,0,-1);V=(0,-1,0);su,sv=z1-z0,y1-y0; n=(1,0,0)
    else:           o=(x0,y1,z0);U=(0,0,1); V=(0,-1,0);su,sv=z1-z0,y1-y0; n=(-1,0,0)
    return np.array(o,float),np.array(U,float),np.array(V,float),su,sv,np.array(n,float)
def paint_face(b,f,bi,ph):
    o,U,V,su,sv,n=face_geom(b,f)
    w=max(2,int(round(su*PPU))); h=max(2,int(round(sv*PPU)))
    uu=(np.arange(w)+0.5)/w*su; vv=(np.arange(h)+0.5)/h*sv
    UU,VV=np.meshgrid(uu,vv)
    P=o[None,None,:]+UU[...,None]*U+VV[...,None]*V
    name=b[6]
    out,em=paint_material(name,P,n,ph,seed=(bi*7+zlib.crc32(name.encode()))%997)
    # bevel / AO from distance to face edges
    d=np.minimum(np.minimum(UU,su-UU),np.minimum(VV,sv-VV))
    small=min(su,sv)
    lim=min(0.35,small*0.45)
    ao=0.78+0.22*np.clip(d/lim,0,1)
    hl=1+0.20*np.exp(-d/0.07)*(1 if f in('up','west','north') else 0.35)
    out=out*(ao*hl)[...,None]
    # fine speckle
    out=out*(0.975+0.05*vnoise(P,30,3))[...,None]
    return np.clip(out,0,255).astype(np.uint8), (np.clip(em,0,1)*0).astype(float)
class Atlas:
    def __init__(s,model,frames=None):
        s.model=model
        anim=any(b[6] in ANIM for b in model.boxes)
        s.F=frames if frames is not None else (FRAMES if anim else 1)
        # layout
        items=[]
        for bi,b in enumerate(model.boxes):
            for f in FACES:
                o,U,V,su,sv,n=face_geom(b,f)
                w=max(2,int(round(su*PPU))); h=max(2,int(round(sv*PPU)))
                items.append((bi,f,w+2*GUTTER,h+2*GUTTER))
        items.sort(key=lambda t:-t[3])
        area=sum(i[2]*i[3] for i in items)
        S=64
        while True:
            S*=2
            pos={}; x=y=rh=0; ok=True
            for bi,f,w,h in items:
                if x+w>S: x=0; y+=rh; rh=0
                if y+h>S: ok=False; break
                pos[(bi,f)]=(x,y,w,h); x+=w; rh=max(rh,h)
            if ok: break
        s.S=S; s.pos=pos
    def render(s):
        frames=[]
        cache={}
        for k in range(s.F):
            ph=k/s.F
            im=np.zeros((s.S,s.S,4),np.uint8)
            for bi,b in enumerate(s.model.boxes):
                for f in FACES:
                    x,y,w,h=s.pos[(bi,f)]
                    key=(bi,f)
                    if b[6] not in ANIM and key in cache: tex=cache[key]
                    else:
                        tex,_=paint_face(b,f,bi,ph); cache[key]=tex
                    padded=np.pad(tex,((GUTTER,GUTTER),(GUTTER,GUTTER),(0,0)),mode='edge')
                    im[y:y+h,x:x+w,:3]=padded; im[y:y+h,x:x+w,3]=255
            frames.append(im)
        s.frames=frames
        return frames
    def image(s):
        if s.F==1: return Image.fromarray(s.frames[0],'RGBA')
        big=np.concatenate(s.frames,axis=0)
        return Image.fromarray(big,'RGBA')
    def json(s,texname):
        els=[]
        for bi,b in enumerate(s.model.boxes):
            e={"from":[round(b[0],3),round(b[1],3),round(b[2],3)],"to":[round(b[3],3),round(b[4],3),round(b[5],3)],"faces":{}}
            for f in FACES:
                x,y,w,h=s.pos[(bi,f)]
                u0=(x+GUTTER)/s.S*16; v0=(y+GUTTER)/s.S*16; u1=(x+w-GUTTER)/s.S*16; v1=(y+h-GUTTER)/s.S*16
                e["faces"][f]={"uv":[round(u0,4),round(v0,4),round(u1,4),round(v1,4)],"texture":"#p"}
            if s.model.diag: e["rotation"]={"origin":[8,8,8],"axis":"z","angle":-45}
            els.append(e)
        return {"textures":{"p":texname,"particle":texname},"elements":els,"display":DISPLAY[s.model.display],"gui_light":"front" if s.model.display in('hand','bow') else "side"}

# ---------------- software renderer (orthographic, textured) ----------------
def render_hd(atlas,yaw,pitch,size=420,scale=14,frame=0,bg=(30,24,40)):
    m=atlas.model; img=np.zeros((size,size,3),np.float32); img[:]=bg
    zb=np.full((size,size),-1e9,np.float32)
    tex=atlas.frames[frame%atlas.F]
    a=math.radians(yaw); b=math.radians(pitch)
    def rot(p):
        x,y,z=p[0]-8,p[1]-8,p[2]-8
        if m.diag:
            c=s_=math.sqrt(.5); x,y=x*c+y*s_,-x*s_+y*c
        x,z=x*math.cos(a)+z*math.sin(a),-x*math.sin(a)+z*math.cos(a)
        y,z=y*math.cos(b)-z*math.sin(b),y*math.sin(b)+z*math.cos(b)
        return np.array([x,y,z])
    def rotn(n):
        return rot(n+8)-rot(np.zeros(3)+8)
    L=np.array([0.3,0.8,0.5]); L/=np.linalg.norm(L)
    for bi,bx in enumerate(m.boxes):
        for f in FACES:
            o,U,V,su,sv,n=face_geom(bx,f)
            nv=rotn(n)
            if nv[2]<=0: continue
            po=rot(o); pu=rot(o+U*su)-po; pv=rot(o+V*sv)-po
            x,y,w,h=atlas.pos[(bi,f)]
            ft=tex[y+GUTTER:y+h-GUTTER,x+GUTTER:x+w-GUTTER,:3]
            th,tw=ft.shape[:2]
            pts=[po,po+pu,po+pv,po+pu+pv]
            sx=[size/2+p[0]*scale for p in pts]; sy=[size/2-p[1]*scale for p in pts]
            x0=max(0,int(min(sx))-1); x1=min(size,int(max(sx))+2); y0=max(0,int(min(sy))-1); y1=min(size,int(max(sy))+2)
            if x1<=x0 or y1<=y0: continue
            X,Y=np.meshgrid(np.arange(x0,x1)+0.5,np.arange(y0,y1)+0.5)
            # solve screen = origin + s*A + t*B
            A=np.array([pu[0]*scale,-pu[1]*scale]); B=np.array([pv[0]*scale,-pv[1]*scale]); O=np.array([size/2+po[0]*scale,size/2-po[1]*scale])
            det=A[0]*B[1]-A[1]*B[0]
            if abs(det)<1e-6: continue
            dx=X-O[0]; dy=Y-O[1]
            s=(dx*B[1]-dy*B[0])/det; t=(A[0]*dy-A[1]*dx)/det
            mk=(s>=0)&(s<1)&(t>=0)&(t<1)
            if not mk.any(): continue
            z=po[2]+s*pu[2]+t*pv[2]
            ok=mk&(z>zb[y0:y1,x0:x1])
            if not ok.any(): continue
            ti=np.clip((t*th).astype(int),0,th-1); si=np.clip((s*tw).astype(int),0,tw-1)
            c=ft[ti,si].astype(np.float32)
            light=0.55+0.45*max(0,float(np.dot(nv/np.linalg.norm(nv),L)))+0.15
            c=np.minimum(c*light,255)
            sub=img[y0:y1,x0:x1]; sub[ok]=c[ok]; zb[y0:y1,x0:x1][ok]=z[ok]
    return Image.fromarray(img.clip(0,255).astype(np.uint8))
