import math, random, json
import numpy as np
from PIL import Image
import lib
from lib import Model, FACES, rotz, view, PAL, hexrgb, DISPLAY
from paint import tile
TILE=4  # units per tile, 8 px per unit => 32px tiles, 128px atlas
FACE_NAMES=['west','east','down','up','north','south']
def fsize(face,dx,dy,dz):
    return {'west':(dz,dy),'east':(dz,dy),'down':(dx,dz),'up':(dx,dz),'north':(dx,dy),'south':(dx,dy)}[face]
def split(b):
    x0,y0,z0,x1,y1,z1,c=b
    def cuts(a,bv):
        d=bv-a; n=max(1,math.ceil(d/TILE-1e-9)); return [(a+d*i/n,a+d*(i+1)/n) for i in range(n)]
    out=[]
    for (a0,a1) in cuts(x0,x1):
        for (b0,b1) in cuts(y0,y1):
            for (c0,c1) in cuts(z0,z1): out.append((a0,b0,c0,a1,b1,c1,c))
    return out
def finalize(m,order=None,seed=1):
    rng=random.Random(seed); used=order or []
    for b in m.boxes:
        if b[6] not in used: used.append(b[6])
    assert len(used)<=16,(len(used),used)
    parts=[]
    for b in m.boxes:
        for p in split(b):
            x0,y0,z0,x1,y1,z1,c=p; ti=used.index(c); ox,oy=(ti%4)*TILE,(ti//4)*TILE
            uvs={}
            for f in FACE_NAMES:
                a,bb=fsize(f,x1-x0,y1-y0,z1-z0); a=min(a,TILE); bb=min(bb,TILE)
                ua=ox+rng.uniform(0,max(0,TILE-a)); va=oy+rng.uniform(0,max(0,TILE-bb))
                uvs[f]=[round(ua,3),round(va,3),round(ua+a,3),round(va+bb,3)]
            parts.append((p,uvs))
    m.parts=parts; m.used=used
    atlas=Image.new('RGBA',(128,128),(0,0,0,255))
    for i,n in enumerate(used): atlas.paste(tile(n),((i%4)*32,(i//4)*32))
    m.atlas=atlas
    return m
def to_json(m,texname):
    els=[]
    for (p,uvs) in m.parts:
        x0,y0,z0,x1,y1,z1,c=p
        e={"from":[round(x0,3),round(y0,3),round(z0,3)],"to":[round(x1,3),round(y1,3),round(z1,3)],
           "faces":{f:{"uv":uvs[f],"texture":"#p"} for f in FACE_NAMES}}
        if m.diag: e["rotation"]={"origin":[8,8,8],"axis":"z","angle":-45}
        els.append(e)
    return {"textures":{"p":texname,"particle":texname},"elements":els,"display":DISPLAY[m.display],"gui_light":"front" if m.display in('hand','bow') else "side"}
def render_tex(m,yaw,pitch,size=300,scale=11.5):
    polys=[]
    for (p,uvs) in m.parts:
        x0,y0,z0,x1,y1,z1,col=p; lo=(x0,y0,z0); hi=(x1,y1,z1)
        for fi,f in enumerate(FACES):
            pts=[tuple(hi[i] if f[k][i] else lo[i] for i in range(3)) for k in range(4)]
            n=f[4]
            nr=rotz((8+n[0],8+n[1],8+n[2]),m.diag); nv=view(nr,yaw,pitch)
            if nv[2]<=0: continue
            vp=[view(rotz(q,m.diag),yaw,pitch) for q in pts]
            depth=sum(q[2] for q in vp)/4
            light=0.58+0.42*max(0,(nv[1]*0.8+nv[2]*0.5+nv[0]*0.3))
            if fi in (0,2,4): o,u,v=0,1,3   # west, down, north
            polys.append((depth,vp,fi,light,uvs[FACE_NAMES[fi]]))
    polys.sort(key=lambda t:t[0])
    img=Image.new('RGB',(size,size),(30,24,40)); atlas=np.asarray(m.atlas.convert('RGB'),dtype=float)
    for depth,vp,fi,light,uv in polys:
        sp=[(size/2+q[0]*scale,size/2-q[1]*scale) for q in vp]
        pts4=vp
        # edges per face (screen space), U/V choice
        if fi==0: o,U,V=0,1,3
        elif fi==1: o,U,V=0,3,1
        elif fi==2: o,U,V=0,1,3
        elif fi==3: o,U,V=0,3,1
        elif fi==4: o,U,V=0,3,1
        else: o,U,V=0,1,3
        P0=np.array(sp[o]); Ue=np.array(sp[U])-P0; Ve=np.array(sp[V])-P0
        M=np.array([[Ue[0],Ve[0]],[Ue[1],Ve[1]]])
        if abs(np.linalg.det(M))<1e-6: continue
        px0,py0,px1,py1=[int(round(t*8)) for t in uv]
        patch=atlas[py0:max(py1,py0+1),px0:max(px1,px0+1)]*light
        ph,pw=patch.shape[:2]
        pim=Image.fromarray(np.clip(patch,0,255).astype('uint8'),'RGB')
        Mi=np.linalg.inv(M)
        # output (X,Y) -> a,b = Mi @ ([X,Y]-P0); input = (a*pw, b*ph)
        A=np.array([[Mi[0,0]*pw,Mi[0,1]*pw],[Mi[1,0]*ph,Mi[1,1]*ph]]); off=-A@P0
        coeffs=(A[0,0],A[0,1],off[0],A[1,0],A[1,1],off[1])
        xs=[q[0] for q in sp]; ys=[q[1] for q in sp]
        bx0,by0,bx1,by1=int(min(xs))-1,int(min(ys))-1,int(max(xs))+2,int(max(ys))+2
        w,h=bx1-bx0,by1-by0
        if w<=0 or h<=0: continue
        c2=(coeffs[0],coeffs[1],coeffs[2]+coeffs[0]*bx0+coeffs[1]*by0,coeffs[3],coeffs[4],coeffs[5]+coeffs[3]*bx0+coeffs[4]*by0)
        tr=pim.transform((w,h),Image.AFFINE,c2,Image.NEAREST)
        mask=Image.new('L',(pw,ph),255).transform((w,h),Image.AFFINE,c2,Image.NEAREST)
        img.paste(tr,(bx0,by0),mask)
    return img
