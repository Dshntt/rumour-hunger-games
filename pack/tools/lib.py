import json, math, os, random
from PIL import Image, ImageDraw
random.seed(3)
PAL = {
 'steel_hi':'#e6ecf2','steel':'#aeb8c4','steel_lo':'#6f7b8a','iron':'#8d96a3','iron_dark':'#4a505b','stone':'#7b808a','stone_dark':'#50555e',
 'gold':'#f2c230','gold_dark':'#a87a14','wood':'#8a5a32','wood_dark':'#5a3a20','leather':'#6b4226','black':'#17141c','bone':'#ece4d0',
 'ember_yellow':'#ffe27a','ember_orange':'#ff8a1f','ember_red':'#d1360c','ice_white':'#f2fcff','ice':'#9fe0f5','ice_deep':'#4aa3d6',
 'blood':'#c4203f','blood_dark':'#650c20','venom':'#8fe03a','venom_dark':'#2f7a22','shadow_purple':'#5a2db0','shadow_dark':'#1c1030','violet_glow':'#c9a0ff',
 'obsidian':'#1d1030','rune_purple':'#9a5cff','light_y':'#ffe94d','light_w':'#fffbd0','crystal':'#ff6fb0','crystal_light':'#ffd0e8','feather':'#f4f7ff','feather_lo':'#c8d4ee',
 'cyan':'#2fb5c9','cyan_light':'#9ff4ff','void':'#0d0a24','void_purple':'#34207a','green':'#3f9a3a','green_dark':'#24591f','red':'#b81d1d','rope':'#d8c89a','string':'#efe9dc','white':'#f4f4f4','gray':'#c8ccd0',
}
NAMES=list(PAL.keys())
def hexrgb(h): h=h.lstrip('#'); return tuple(int(h[i:i+2],16) for i in (0,2,4))
def make_palette(path):
    im=Image.new('RGBA',(32,32),(0,0,0,255))
    for i,n in enumerate(NAMES):
        c,r=i%8,i//8; base=hexrgb(PAL[n])
        for x in range(4):
            for y in range(4):
                d=random.randint(-9,9)
                im.putpixel((c*4+x,r*4+y),tuple(max(0,min(255,v+d)) for v in base)+(255,))
    im.save(path)
def uv(name):
    i=NAMES.index(name); c,r=i%8,i//8
    return [c*2+0.3,r*2+0.3,c*2+1.7,r*2+1.7]
class Model:
    def __init__(s,diag=True,display='hand'):
        s.boxes=[]; s.diag=diag; s.display=display
    def box(s,x0,y0,z0,x1,y1,z1,col):
        s.boxes.append((min(x0,x1),min(y0,y1),min(z0,z1),max(x0,x1),max(y0,y1),max(z0,z1),col))
    def cb(s,cx,y0,y1,w,t,col,cz=8):
        s.box(cx-w/2,y0,cz-t/2,cx+w/2,y1,cz+t/2,col)
    def blade(s,y0,y1,w0,w1,t,core,edge,steps=8,shift=lambda y:0,tipcol=None):
        for i in range(steps):
            a=y0+(y1-y0)*i/steps; b=y0+(y1-y0)*(i+1)/steps
            w=w0+(w1-w0)*(i+0.5)/steps; cx=8+shift((a+b)/2)
            s.cb(cx,a,b,w*0.36,t,core)
            s.box(cx-w/2,a,8-t*0.3,cx-w*0.18,b,8+t*0.3,edge)
            s.box(cx+w*0.18,a,8-t*0.3,cx+w/2,b,8+t*0.3,edge)
        s.cb(8+shift(y1),y1,y1+1.0,w1*0.4,t*0.8,tipcol or core)
    def json(s):
        els=[]
        for (x0,y0,z0,x1,y1,z1,col) in s.boxes:
            e={"from":[round(x0,3),round(y0,3),round(z0,3)],"to":[round(x1,3),round(y1,3),round(z1,3)],
               "faces":{f:{"uv":uv(col),"texture":"#p"} for f in ["north","south","east","west","up","down"]}}
            if s.diag: e["rotation"]={"origin":[8,8,8],"axis":"z","angle":-45}
            els.append(e)
        return {"textures":{"p":"rumours:item/palette","particle":"rumours:item/palette"},"elements":els,"display":DISPLAY[s.display],"gui_light":"front" if s.display in('hand','bow') else "side"}
HAND={"thirdperson_righthand":{"rotation":[0,-90,55],"translation":[0,4,0.5],"scale":[0.85,0.85,0.85]},
"thirdperson_lefthand":{"rotation":[0,90,-55],"translation":[0,4,0.5],"scale":[0.85,0.85,0.85]},
"firstperson_righthand":{"rotation":[0,-90,25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
"firstperson_lefthand":{"rotation":[0,90,-25],"translation":[1.13,3.2,1.13],"scale":[0.68,0.68,0.68]},
"ground":{"translation":[0,2,0],"scale":[0.5,0.5,0.5]},"fixed":{"scale":[0.9,0.9,0.9]}}
BLOCK={"gui":{"rotation":[30,225,0],"scale":[0.62,0.62,0.62]},
"thirdperson_righthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[0.4,0.4,0.4]},
"thirdperson_lefthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[0.4,0.4,0.4]},
"firstperson_righthand":{"rotation":[0,45,0],"scale":[0.42,0.42,0.42]},
"firstperson_lefthand":{"rotation":[0,225,0],"scale":[0.42,0.42,0.42]},
"ground":{"translation":[0,3,0],"scale":[0.3,0.3,0.3]},"fixed":{"scale":[0.55,0.55,0.55]}}
DISPLAY={'hand':HAND,'bow':HAND,'block':BLOCK}
# ---------- preview renderer ----------
def corners(b):
    x0,y0,z0,x1,y1,z1,_=b
    return [(x,y,z) for x in(x0,x1) for y in(y0,y1) for z in(z0,z1)]
def rotz(p,diag):
    x,y,z=p
    if not diag: return (x,y,z)
    dx,dy=x-8,y-8; c=s=math.sqrt(.5)
    return (8+dx*c+dy*s, 8-dx*s+dy*c, z)
def view(p,yaw,pitch):
    x,y,z=p[0]-8,p[1]-8,p[2]-8
    a=math.radians(yaw); x,z=x*math.cos(a)+z*math.sin(a),-x*math.sin(a)+z*math.cos(a)
    b=math.radians(pitch); y,z=y*math.cos(b)-z*math.sin(b),y*math.sin(b)+z*math.cos(b)
    return (x,y,z)
FACES=[((0,0,0),(0,0,1),(0,1,1),(0,1,0),(-1,0,0)),((1,0,0),(1,1,0),(1,1,1),(1,0,1),(1,0,0)),
       ((0,0,0),(1,0,0),(1,0,1),(0,0,1),(0,-1,0)),((0,1,0),(0,1,1),(1,1,1),(1,1,0),(0,1,0)),
       ((0,0,0),(0,1,0),(1,1,0),(1,0,0),(0,0,-1)),((0,0,1),(1,0,1),(1,1,1),(0,1,1),(0,0,1))]
def render(model,yaw,pitch,size=300,scale=11.5):
    polys=[]
    for b in model.boxes:
        x0,y0,z0,x1,y1,z1,col=b; lo=(x0,y0,z0); hi=(x1,y1,z1)
        base=hexrgb(PAL[col])
        for f in FACES:
            pts=[tuple(hi[i] if f[k][i] else lo[i] for i in range(3)) for k in range(4)]
            n=f[4]
            # normal rotated
            nr=rotz((8+n[0],8+n[1],8+n[2]),model.diag); nr=(nr[0]-8,nr[1]-8,nr[2]-8)
            nv=view((nr[0]+8,nr[1]+8,nr[2]+8),yaw,pitch); nv=(nv[0],nv[1],nv[2])
            if nv[2]<=0: continue
            vp=[view(rotz(p,model.diag),yaw,pitch) for p in pts]
            depth=sum(p[2] for p in vp)/4
            light=0.55+0.45*max(0,(nv[1]*0.8+nv[2]*0.5+nv[0]*0.3))
            polys.append((depth,vp,tuple(min(255,int(c*light)) for c in base)))
    polys.sort(key=lambda t:t[0])
    im=Image.new('RGB',(size,size),(30,24,40)); d=ImageDraw.Draw(im)
    for depth,vp,col in polys:
        d.polygon([(size/2+p[0]*scale,size/2-p[1]*scale) for p in vp],fill=col,outline=tuple(int(c*0.55) for c in col))
    return im
