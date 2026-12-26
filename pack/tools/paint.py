import numpy as np, random
from PIL import Image, ImageFilter
from lib import PAL, hexrgb
T=32
def rgb(h): return np.array(hexrgb(h),dtype=float)
def noise(seed,gw,gh,w=T,h=T):
    r=np.random.RandomState(seed); g=r.rand(gh,gw)*255
    return np.asarray(Image.fromarray(g.astype('uint8')).resize((w,h),Image.BICUBIC),dtype=float)/255
def fbm(seed,w=T,h=T,sx=1,sy=1):
    t=0;a=1;tot=0
    for i,(gx,gy) in enumerate([(3,3),(6,6),(12,12),(24,24)]):
        t=t+noise(seed+i*17,max(2,int(gx*sx)),max(2,int(gy*sy)),w,h)*a; tot+=a; a*=0.55
    return t/tot
def voronoi(seed,n):
    r=np.random.RandomState(seed); pts=r.rand(n,2)*T
    yy,xx=np.mgrid[0:T,0:T]
    d=np.stack([np.hypot(xx-p[0],yy-p[1]) for p in pts]); 
    # wrap for tiling not needed
    s=np.sort(d,axis=0); idx=np.argmin(d,axis=0)
    return idx,(s[1]-s[0]),r.rand(n)
def clamp(a): return np.clip(a,0,255)
def finish(arr): return Image.fromarray(clamp(arr).astype('uint8'),'RGB').convert('RGBA')
def scratches(arr,seed,n,col=255,alpha=.45,vert=True):
    r=np.random.RandomState(seed)
    for _ in range(n):
        x=r.randint(0,T); y=r.randint(0,T); L=r.randint(3,10); dx=r.choice([-1,0,0,1]) if vert else r.randint(1,3)
        for i in range(L):
            xx=(x+(dx*i if vert else i))%T; yy=(y+(i if vert else dx*i))%T
            arr[yy,xx]=arr[yy,xx]*(1-alpha)+col*alpha
    return arr
def metal(h,seed):
    b=rgb(h); s=noise(seed,2,16)*0.5+noise(seed+1,5,32)*0.3+fbm(seed+2)*0.2
    arr=b[None,None,:]*(0.78+0.4*s[...,None])
    yy,xx=np.mgrid[0:T,0:T]; band=np.exp(-(((xx+yy)-T*0.9)**2)/60.0)*38
    arr=arr+band[...,None]
    arr=scratches(arr,seed+3,10,255,.5)
    arr=scratches(arr,seed+4,6,20,.35)
    for _ in range(3):
        r=np.random.RandomState(seed+9+_); x,y=r.randint(3,T-3),r.randint(3,T-3)
        arr[y,x]=b*1.35; arr[y,x+1]=b*0.55; arr[y+1,x]=b*0.6
    return finish(arr)
def wood(h,seed):
    b=rgb(h); yy,xx=np.mgrid[0:T,0:T]; f=fbm(seed,sx=.6,sy=2)
    g=np.sin((xx+f*9)*1.1)*0.5+0.5; g=g*0.55+noise(seed+5,3,24)*0.45
    arr=b[None,None,:]*(0.6+0.7*g[...,None])
    r=np.random.RandomState(seed); kx,ky=r.randint(8,24),r.randint(8,24)
    d=np.hypot(xx-kx,(yy-ky)*0.6); arr[d<3.2]*=0.55; arr[(d>=3.2)&(d<4.4)]*=0.8
    arr=scratches(arr,seed+2,5,20,.3)
    return finish(arr)
def leather(h,seed):
    b=rgb(h); f=fbm(seed,sx=2,sy=2); arr=b[None,None,:]*(0.7+0.55*f[...,None])
    for x in range(0,T,4): arr[5,x:x+2]=b*1.45; arr[6,x:x+2]=b*0.5
    for x in range(0,T,4): arr[26,x:x+2]=b*1.45; arr[27,x:x+2]=b*0.5
    return finish(arr)
def ice(h,seed):
    b=rgb(h); idx,edge,val=voronoi(seed,9)
    arr=b[None,None,:]*(0.8+0.38*val[idx][...,None])
    arr=arr+(edge<1.3)[...,None]*70
    r=np.random.RandomState(seed)
    for _ in range(10): arr[r.randint(0,T),r.randint(0,T)]=255
    arr=arr*(0.92+0.16*fbm(seed+1)[...,None])
    return finish(arr)
def crystal(h,seed):
    b=rgb(h); idx,edge,val=voronoi(seed,7)
    arr=b[None,None,:]*(0.65+0.75*val[idx][...,None])
    arr=arr+(edge<1.1)[...,None]*60
    yy,xx=np.mgrid[0:T,0:T]; arr=arr+(np.exp(-(((xx-9)**2+(yy-8)**2))/14.0)*110)[...,None]
    return finish(arr)
def glossy(h,seed):
    b=rgb(h); f=fbm(seed,sx=1.5,sy=1.5); yy,xx=np.mgrid[0:T,0:T]
    arr=b[None,None,:]*(0.75+0.45*f[...,None])
    arr=arr+(np.exp(-(((xx-10)**2+(yy-9)**2))/22.0)*85)[...,None]
    arr=arr*(1-0.35*np.clip((xx+yy-40)/24.0,0,1))[...,None]
    return finish(arr)
def lava(h,seed):
    b=rgb(h); idx,edge,val=voronoi(seed,8); crack=np.clip(1-edge/2.4,0,1)
    f=fbm(seed+3,sx=1.5,sy=1.5)
    arr=b[None,None,:]*(0.35+0.5*f[...,None]); hot=rgb('#ffe27a')
    arr=arr*(1-crack[...,None])+hot[None,None,:]*crack[...,None]*(0.75+0.25*f[...,None])
    arr=arr+ (crack[...,None]>0.2)*b*0.4
    return finish(arr)
def stone(h,seed):
    b=rgb(h); f=fbm(seed,sx=2,sy=2); arr=b[None,None,:]*(0.7+0.5*f[...,None])
    r=np.random.RandomState(seed)
    for _ in range(40): arr[r.randint(0,T),r.randint(0,T)]*=r.choice([0.6,1.3])
    for _ in range(3):
        x,y=r.randint(0,T),r.randint(0,T)
        for i in range(12): arr[(y+i)%T,(x+int(np.sin(i)*2))%T]*=0.45
    return finish(arr)
def feather(h,seed):
    b=rgb(h); yy,xx=np.mgrid[0:T,0:T]
    barbs=np.sin((xx*0.9+yy*0.9)*1.9)*0.5+0.5; f=fbm(seed)
    arr=b[None,None,:]*(0.86+0.14*barbs[...,None]+0.1*f[...,None]-0.05)
    arr[:,15:17]=b*0.78
    return finish(arr)
def veins(h,seed,glow):
    b=rgb(h); f=fbm(seed,sx=1.2,sy=1.2); v=np.abs(f-0.5); vm=np.clip(1-v*9,0,1)
    arr=b[None,None,:]*(0.7+0.6*fbm(seed+4)[...,None])+rgb(glow)[None,None,:]*vm[...,None]*0.85
    return finish(arr)
def glow(h,seed):
    b=rgb(h); yy,xx=np.mgrid[0:T,0:T]; d=np.hypot(xx-16,yy-16)/22
    arr=b[None,None,:]*(0.8+0.3*(1-d)[...,None])+ (fbm(seed)[...,None]-0.5)*40
    arr=arr+(np.exp(-d*d*6)*70)[...,None]
    return finish(arr)
def cloth(h,seed):
    b=rgb(h); yy,xx=np.mgrid[0:T,0:T]; w=((xx//2+yy//2)%2)*0.18+0.82
    arr=b[None,None,:]*w[...,None]*(0.9+0.2*fbm(seed)[...,None])
    return finish(arr)
def plain(h,seed):
    b=rgb(h); arr=b[None,None,:]*(0.9+0.2*fbm(seed,sx=3,sy=3)[...,None]); return finish(arr)
def bone(h,seed):
    b=rgb(h); f=fbm(seed,sx=2,sy=2); arr=b[None,None,:]*(0.82+0.3*f[...,None]); r=np.random.RandomState(seed)
    for _ in range(2):
        x,y=r.randint(4,T-4),r.randint(0,T//2)
        for i in range(14): arr[(y+i)%T,(x+int(np.sin(i*.7)*2))%T]*=0.5
    return finish(arr)
KIND={}
for n in ['steel_hi','steel','steel_lo','iron','iron_dark','gold','gold_dark','shadow_purple']: KIND[n]=('metal',)
for n in ['wood','wood_dark']: KIND[n]=('wood',)
KIND['leather']=('leather',)
for n in ['ice_white','ice','ice_deep']: KIND[n]=('ice',)
for n in ['crystal','crystal_light','violet_glow']: KIND[n]=('crystal',)
for n in ['blood','blood_dark','venom','venom_dark','red','green','green_dark']: KIND[n]=('glossy',)
for n in ['ember_yellow','ember_orange','ember_red']: KIND[n]=('lava',)
for n in ['stone','stone_dark']: KIND[n]=('stone',)
for n in ['feather','feather_lo']: KIND[n]=('feather',)
KIND['obsidian']=('veins','#9a5cff'); KIND['shadow_dark']=('veins','#7a3fe0'); KIND['void']=('veins','#2fb5c9'); KIND['void_purple']=('veins','#7fe8f0')
KIND['rune_purple']=('veins','#e0c8ff')
for n in ['cyan','cyan_light','light_y','light_w']: KIND[n]=('glow',)
for n in ['rope','string']: KIND[n]=('cloth',)
KIND['bone']=('bone',)
for n in ['black','white','gray']: KIND[n]=('plain',)
FN={'metal':metal,'wood':wood,'leather':leather,'ice':ice,'crystal':crystal,'glossy':glossy,'lava':lava,'stone':stone,'feather':feather,'glow':glow,'cloth':cloth,'plain':plain,'bone':bone}
def tile(name,seed=0):
    k=KIND[name]; s=abs(hash(name))%9973+seed
    if k[0]=='veins': return veins(PAL[name],s,k[1])
    return FN[k[0]](PAL[name],s)
if __name__=='__main__':
    names=list(PAL.keys()); sheet=Image.new('RGBA',(T*8*3,T*5*3))
    for i,n in enumerate(names): sheet.paste(tile(n).resize((T*3,T*3),Image.NEAREST),((i%8)*T*3,(i//8)*T*3))
    sheet.save('/home/claude/pack3d/out/materials.png')
