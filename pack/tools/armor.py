"""Custom worn-armor layer textures (humanoid layer 1, 64x32 layout painted at 4x)."""
import numpy as np
from PIL import Image
from hd import paint_material, vnoise, col
K=4
# (u,v,w,h) regions in 64x32 space
def regions():
    R={}
    # right leg + left leg share layout (left mirrored by engine)
    R['leg']={'top':(4,16,4,4),'bottom':(8,16,4,4),'right':(0,20,4,12),'front':(4,20,4,12),'left':(8,20,4,12),'back':(12,20,4,12)}
    R['body']={'top':(20,16,8,4),'bottom':(28,16,8,4),'right':(16,20,4,12),'front':(20,20,8,12),'left':(28,20,4,12),'back':(32,20,8,12)}
    R['arm']={'top':(44,16,4,4),'bottom':(48,16,4,4),'right':(40,20,4,12),'front':(44,20,4,12),'left':(48,20,4,12),'back':(52,20,4,12)}
    return R
def paint_rect(img,rect,fn):
    u,v,w,h=rect; W,H=w*K,h*K
    yy,xx=np.mgrid[0:H,0:W]
    px=(xx+0.5)/K; py=(yy+0.5)/K     # in 64x32 pixel units
    out=fn(px,py,w,h)     # returns HxWx3 uint8 or None for transparent => (arr, alpha)
    arr,alpha=out
    block=np.dstack([arr,alpha]).astype(np.uint8)
    img[v*K:v*K+H,u*K:u*K+W]=block
def mat(name,px,py,seed=1,ph=0):
    P=np.dstack([px*0.55,py*0.55,np.full(px.shape,3.0+seed)])
    n=np.array([0,0,1.0])
    out,_=paint_material(name,P,n,ph,seed)
    return np.clip(out,0,255)
def blend(base,over,mask):
    m=mask[...,None]
    return base*(1-m)+over*m
def boots():
    img=np.zeros((32*K,64*K,4),np.uint8); R=regions()['leg']
    def side(face):
        def fn(px,py,w,h):
            ry=py                     # 0..12 down the leg
            arr=np.zeros(px.shape+(3,)); alpha=np.zeros(px.shape,np.uint8)
            vis=ry>=6.0               # boot covers the lower 6 rows
            body=mat('white',px,py,2)
            gold=mat('gold',px,py,3)
            cyan=mat('cyan_light',px,py,4)
            feather=mat('feather',px,py,5)
            fl=mat('feather_lo',px,py,6)
            out=body.copy()
            out=blend(out,gold,((ry>=6)&(ry<7.2)).astype(float))           # gold cuff
            out=blend(out,gold*0.8,(ry>=11.2).astype(float))               # sole
            if face in('right','left'):
                # feather wing panel on the side
                for k,(y0,y1,c) in enumerate([(7.4,8.6,feather),(8.2,9.4,fl),(9.0,10.2,feather),(9.8,11.0,fl)]):
                    wid=1.0+k*0.9
                    xm=(px-px.min())/ (w*1.0)
                    out=blend(out,c,((ry>=y0)&(ry<y1)&(xm<wid/ w*1.0+0.0+0.25*(3-k))).astype(float))
            if face=='front':
                out=blend(out,cyan,((abs(px-px.min()-w/2)<0.6)&(ry>=8)&(ry<9.6)).astype(float))
            arr=out; alpha=np.where(vis,255,0).astype(np.uint8)
            return arr,alpha
        return fn
    for f in ('right','front','left','back','top','bottom'):
        paint_rect(img,R[f],side(f))
    return Image.fromarray(img,'RGBA')
def chest():
    img=np.zeros((32*K,64*K,4),np.uint8); RR=regions()
    def full(face,part):
        def fn(px,py,w,h):
            ry=py-py.min()+0
            u0=px.min()
            iron=mat('iron',px,py,2); dark=mat('iron_dark',px,py,3); gold=mat('gold',px,py,4)
            green=mat('green',px,py,5); gdk=mat('green_dark',px,py,6); lea=mat('leather',px,py,7)
            stl=mat('steel',px,py,8); sth=mat('steel_hi',px,py,9); red=mat('red',px,py,10); ven=mat('venom',px,py,11); vdk=mat('venom_dark',px,py,12)
            xr=(px-u0)/w; yr=(py-py.min())/h
            out=iron.copy()
            if part=='body':
                out=blend(out,dark,((yr>0.55)&(yr<0.62)).astype(float))             # belt line
                out=blend(out,lea,(yr>0.92).astype(float))
                seg=((np.floor(yr*12)%2)==0)&(yr>0.62)&(yr<0.92)
                out=blend(out,stl,seg.astype(float))
                out=blend(out,gold,((((yr*12)%1)<0.1)&(yr>0.62)&(yr<0.92)).astype(float))
                if face in('front','right','left'):
                    out=blend(out,stl,((yr>0.07)&(yr<0.5)&(np.abs(xr-0.5)>0.22)).astype(float)*0.8)
                riv=(((px*2)%2)<0.5)&(((py*2)%2)<0.5)&(((yr>0.1)&(yr<0.14))|((yr>0.55)&(yr<0.6)))
                out=blend(out,gold,riv.astype(float))
                out=blend(out,gold,(yr<0.07).astype(float))
                if face=='front':
                    dx=np.abs(xr-0.5); dy=np.abs(yr-0.35)
                    out=blend(out,gold,((dx<0.2)&(dy<0.2)).astype(float))
                    out=blend(out,gdk,((dx<0.16)&(dy<0.16)).astype(float))
                    out=blend(out,vdk,((dx<0.13)&(dy<0.13)).astype(float))
                    out=blend(out,ven,((dx<0.10)&(dy<0.10)).astype(float))
                    out=blend(out,sth,((dx<0.04)&(dy<0.04)).astype(float))
                    out=blend(out,gold,(np.abs(xr-0.5)<0.03)*(yr>0.5)*(yr<0.9)*1.0)
                if face=='back':
                    out=blend(out,red,((xr>0.1)&(xr<0.9)&(yr>0.14)&(yr<0.97)).astype(float))
                    out=blend(out,gold,((xr>0.1)&(xr<0.9)&(yr>=0.12)&(yr<0.17)).astype(float))
                    out=blend(out,gold,((xr>0.1)&(xr<0.9)&(yr>=0.93)).astype(float))
                    out=blend(out,sth,((np.abs(xr-0.5)<0.05)&(yr>0.0)&(yr<0.14)).astype(float))
                    out=blend(out,ven,((np.abs(xr-0.5)<0.12)&(np.abs(yr-0.5)<0.12)).astype(float))
            else:  # arm / shoulder
                out=blend(out,dark,(yr<0.38).astype(float))
                out=blend(out,sth,(yr<0.12).astype(float)); out=blend(out,stl,((yr>=0.12)&(yr<0.24)).astype(float))
                out=blend(out,gdk,((yr>=0.24)&(yr<0.34)).astype(float))
                out=blend(out,gold,((((px*2)%2)<0.5)&(((py*2)%2)<0.5)&(yr>0.05)&(yr<0.1)).astype(float))
                out=blend(out,gold,((yr>=0.36)&(yr<0.44)).astype(float))
                out=blend(out,green,((np.abs(xr-0.5)<0.22)&(yr>0.08)&(yr<0.30)).astype(float))
                out=blend(out,lea,(yr>0.9).astype(float))
            return out,np.full(px.shape,255,np.uint8)
        return fn
    for f in ('top','bottom','right','front','left','back'):
        paint_rect(img,RR['body'][f],full(f,'body'))
        paint_rect(img,RR['arm'][f],full(f,'arm'))
    return Image.fromarray(img,'RGBA')
if __name__=='__main__':
    boots().save('out/armor_boots.png'); chest().save('out/armor_chest.png')
