from lib import *
M={}
def wraps(m,cx,ys,w,t,col):
    for y in ys: m.cb(cx,y,y+0.5,w,t,col)

def ember_blade():
    m=Model()
    m.cb(8,-3,-1.5,2.6,2.6,'gold_dark'); m.cb(8,-2.7,-1.8,1.2,3.0,'ember_red'); m.cb(8,-2.7,-1.8,3.0,1.2,'ember_red')
    m.cb(8,-1.5,3,1.5,1.6,'leather'); wraps(m,8,[-1,0.5,2],1.7,1.9,'wood_dark')
    m.cb(8,3,4.3,8,2.2,'gold'); m.cb(3.6,4.3,6.2,1.4,1.8,'gold'); m.cb(12.4,4.3,6.2,1.4,1.8,'gold')
    m.cb(2.9,6.2,7.2,0.8,1.2,'ember_orange'); m.cb(13.1,6.2,7.2,0.8,1.2,'ember_orange')
    m.cb(8,3.2,4.1,2.4,2.6,'ember_red')
    m.blade(4.3,17.5,4.0,2.6,1.2,'ember_yellow','ember_orange',steps=8,tipcol='ember_yellow')
    m.cb(8,5.5,15,0.7,1.5,'ember_red')
    for (x,y,z,c) in [(6.2,15.5,8,'ember_orange'),(9.8,17.5,8,'ember_yellow'),(6.8,19.5,8,'ember_orange')]:
        m.box(x-.5,y,z-.5,x+.5,y+1.4,z+.5,c)
    return m
def frost_axe():
    m=Model()
    m.cb(8,-3,15,1.6,1.6,'wood'); wraps(m,8,[0,1.5,3],1.9,1.9,'ice_deep')
    m.cb(8,-4,-3,2.4,2.4,'ice_deep'); m.cb(8,15,16,2.4,2.4,'steel')
    m.cb(8,9,17,3.4,2.2,'ice_deep')
    for (x0,x1,ya,yb,t,c) in [(9.7,11.2,9.2,17,1.5,'ice'),(11.2,12.6,8.4,17.8,1.1,'ice'),(12.6,13.6,7.8,18.4,0.7,'ice_white')]:
        m.box(x0,ya,8-t/2,x1,yb,8+t/2,c)
    m.box(4.6,11,7.2,6.3,15,8.8,'ice'); m.box(3.2,12,7.5,4.6,14,8.5,'ice_white')
    m.cb(8,17,20,1.4,1.4,'ice_white')
    for (x,y) in [(10.5,12),(12,13.5),(11,15.5)]: m.box(x-.4,y,6.9,x+.4,y+.9,7.1,'ice_white'); m.box(x-.4,y,8.9,x+.4,y+.9,9.1,'ice_white')
    return m
def vampire_dagger():
    m=Model()
    m.cb(8,-3.2,-1,2.4,2.4,'blood'); m.cb(8,-1,2,1.4,1.6,'black'); wraps(m,8,[-0.5,0.8],1.7,1.9,'blood_dark')
    m.cb(8,2,3.2,8.4,2,'blood_dark'); m.cb(3.2,0.6,2,1.2,1.6,'blood_dark'); m.cb(12.8,0.6,2,1.2,1.6,'blood_dark')
    m.cb(4.6,3.2,4.2,2,1.6,'black'); m.cb(11.4,3.2,4.2,2,1.6,'black'); m.cb(8,3.2,4,2.4,2.6,'blood')
    m.blade(4,14.5,3.2,1.8,1.0,'blood','blood_dark',steps=7,shift=lambda y:0.04*(y-4)**1.5*0.5,tipcol='steel_hi')
    m.cb(8,5,11,0.5,1.3,'black')
    for (x,y) in [(9.9,3.9),(10.4,2.6)]: m.box(x-.3,y,7.7,x+.3,y+.9,8.3,'blood')
    return m
def thunder_staff():
    m=Model()
    m.cb(8,-4,14,1.5,1.5,'wood_dark'); wraps(m,8,[-1,1,3],1.8,1.8,'gold')
    m.cb(8,-5,-4,2.4,2.4,'gold_dark'); m.cb(8,13,14.3,3.6,3.6,'gold')
    m.cb(8,14.3,19.5,1,1,'steel'); m.cb(5.7,14.3,17.5,1,1,'steel'); m.cb(10.3,14.3,17.5,1,1,'steel')
    m.cb(5.7,17.5,18.3,0.7,0.7,'steel_hi'); m.cb(10.3,17.5,18.3,0.7,0.7,'steel_hi'); m.cb(8,19.5,20.5,0.7,0.7,'light_w')
    m.cb(8,14.6,16.4,2.2,2.2,'light_w')
    for (x,y0,y1) in [(7.2,16.4,17.8),(8.8,17.8,19.2),(7.4,19.2,20.4)]: m.cb(x,y0,y1,1.2,1.2,'light_y')
    m.cb(6.4,14.8,15.8,0.8,0.8,'light_y'); m.cb(9.6,14.8,15.8,0.8,0.8,'light_y')
    return m
def shadow_blade():
    m=Model()
    m.cb(8,-3,-1.4,2.4,2.4,'shadow_purple'); m.cb(8,-2.8,-1.6,1.2,2.8,'violet_glow'); m.cb(8,-1.4,2.5,1.4,1.6,'black'); wraps(m,8,[-1,0.2,1.4],1.7,1.9,'shadow_purple')
    m.cb(8,2.5,3.6,5.4,2,'shadow_purple')
    for (cx,y0,y1,w) in [(4.4,3.6,4.8,2.0),(3.0,4.8,6.0,1.6),(2.0,6.0,7.4,1.0),(11.6,3.6,4.8,2.0),(13.0,4.8,6.0,1.6),(14.0,6.0,7.4,1.0)]: m.cb(cx,y0,y1,w,1.6,'shadow_dark')
    m.cb(8,3.4,4.4,2,2.4,'violet_glow')
    m.blade(3.6,19.5,3.0,1.4,1.0,'violet_glow','shadow_dark',steps=10,tipcol='violet_glow')
    for (x,y) in [(5.6,12),(10.6,15),(5.4,18),(10.4,8)]: m.box(x-.5,y,7.5,x+.5,y+1.3,8.5,'violet_glow')
    return m
def gravity_hammer():
    m=Model()
    m.cb(8,-4,14,1.6,1.6,'wood_dark'); wraps(m,8,[-2,-0.5,1],1.9,1.9,'iron_dark'); m.cb(8,-5.2,-4,2.8,2.8,'iron_dark')
    m.cb(8,13,14,2.6,2.6,'iron_dark')
    m.cb(8,13,20,10.4,7,'stone'); m.cb(8,13,14.1,10.8,7.4,'iron_dark'); m.cb(8,18.9,20,10.8,7.4,'iron_dark')
    m.cb(3.3,13,20,1.8,7.6,'obsidian'); m.cb(12.7,13,20,1.8,7.6,'obsidian')
    m.cb(8,14.4,18.6,4,7.8,'rune_purple'); m.cb(8,15.2,17.8,2,8.2,'violet_glow')
    m.cb(8,20,22,2.4,2.4,'iron'); m.cb(5,20,21.2,1.4,1.4,'iron'); m.cb(11,20,21.2,1.4,1.4,'iron')
    m.cb(1.7,15,18,1.4,3,'iron'); m.cb(14.3,15,18,1.4,3,'iron')
    return m
def phoenix_bow(pull=0.0):
    m=Model(display='bow')
    cx=lambda y: 10.5-0.045*(y-8)**2
    ys=[ -2+i*1.5 for i in range(15)]
    for y in ys:
        x=cx(y+0.75); col='ember_red' if abs(y-8)>4 else 'ember_orange'
        m.cb(x,y,y+1.6,1.4,1.3,col)
    m.cb(10.5,6.2,9.8,1.8,2.0,'leather'); m.cb(10.5,7,9,2.2,2.4,'wood_dark')
    # fire crests on tips
    m.cb(cx(19)+0.6,18.5,20.8,1.0,1.0,'ember_yellow'); m.cb(cx(-2)+0.6,-3.2,-1,1.0,1.0,'ember_yellow')
    m.cb(cx(16)+1.2,15,17,1,1,'ember_orange'); m.cb(cx(0)+1.2,-0.5,1.5,1,1,'ember_orange')
    m.cb(12.8,7,9,1.2,4.4,'ember_orange'); m.cb(13.8,7.6,8.4,0.8,6,'ember_yellow')
    # string
    xs=cx(19.5)-0.6; xp=xs-pull
    pts=[(xs,19.5),(xp,8),(xs,-2.5)]
    for a,b in zip(pts,pts[1:]):
        n=int(abs(b[1]-a[1])*1.5)
        for i in range(n+1):
            t=i/n; x=a[0]+(b[0]-a[0])*t; y=a[1]+(b[1]-a[1])*t
            m.box(x-.2,y-.2,7.8,x+.2,y+.2,8.2,'string')
    if pull>0:
        m.cb(xp+2,7.6,8.4,6,0.7,'wood'); m.cb(xp+5.4,7.4,8.6,1.4,1.4,'steel'); m.cb(xp-0.4,7.4,8.6,1.2,1.8,'feather')
    return m
def hermes_boots():
    m=Model(diag=False,display='block')
    m.box(4,2,5.5,13.5,3,10.5,'gold_dark'); m.box(4,3,5.5,13,5.5,10.5,'white'); m.box(12.5,3,6,13.6,5,10,'gray')
    m.box(4.5,5.5,5.8,9.6,14,10.2,'white'); m.box(4.2,12.8,5.4,9.9,14.4,10.6,'gold')
    m.box(4,2,5.5,6.2,3.6,10.5,'gold'); m.box(8.8,5.5,5.6,9.8,10,6.2,'gray')
    for side,z in ((0,4.6),(1,10.6)):
        zz0,zz1=(z-0.6,z+0.6) if side==0 else (z-0.2,z+1.0)
        for (xa,xb,ya,yb,c) in [(5.4,7.2,8.5,9.7,'feather'),(4.2,7.2,9.7,10.9,'feather'),(3.0,7.2,10.9,12.1,'feather_lo'),(1.8,6.6,12.1,13.3,'feather'),(0.8,5.8,13.3,14.4,'feather_lo')]:
            m.box(xa,ya,zz0,xb,yb,zz1,c)
    m.box(3.4,2.4,6.5,4,4.6,9.5,'cyan_light')
    return m
def guardian_chestplate():
    m=Model(diag=False,display='block')
    B=m.box
    # core cuirass + side plates + belt
    B(3.2,2.6,5.3,12.8,13.0,10.7,'iron'); B(2.6,3.2,5.7,3.4,11.6,10.3,'iron_dark'); B(12.6,3.2,5.7,13.4,11.6,10.3,'iron_dark')
    B(3.0,2.2,5.1,13.0,3.5,10.9,'leather'); B(3.0,2.0,5.0,13.0,2.3,11.0,'gold')
    # layered breast plates (front)
    B(3.6,8.0,4.7,12.4,12.6,5.5,'steel'); B(4.0,8.0,4.4,12.0,8.6,4.8,'gold'); B(4.2,9.2,4.3,7.6,12.2,4.7,'steel_hi'); B(8.4,9.2,4.3,11.8,12.2,4.7,'steel_hi')
    for y0,y1,c in ((6.4,7.9,'steel'),(4.9,6.3,'iron_dark'),(3.6,4.8,'steel')):
        B(4.0,y0,4.8,12.0,y1,5.3,c); B(3.9,y0,4.7,12.1,y0+0.25,5.2,'gold')
    B(7.3,3.2,4.3,8.7,12.6,4.9,'steel_hi')
    # glowing guardian gem in a gold frame
    B(6.0,7.6,4.0,10.0,11.6,4.5,'gold'); B(6.5,8.1,3.75,9.5,11.1,4.1,'venom_dark'); B(6.9,8.5,3.5,9.1,10.7,3.9,'venom'); B(7.5,9.1,3.3,8.5,10.1,3.6,'light_w')
    # gorget / neck with spikes
    B(5.4,12.6,5.8,10.6,13.7,10.2,'iron_dark'); B(6.3,12.8,6.7,9.7,13.9,9.3,'black')
    for x,z in ((5.4,5.8),(10.0,5.8),(5.4,9.6),(10.0,9.6)):
        B(x,13.7,z,x+0.6,15.0,z+0.6,'steel'); B(x+0.15,15.0,z+0.15,x+0.45,15.8,z+0.45,'steel_hi')
    # pauldrons: three stacked domes, spike, gem, mirrored
    for sg in (0,1):
        def X(a,b): return (a,b) if sg==0 else (16-b,16-a)
        def P(xa,ya,za,xb,yb,zb,c):
            x0,x1=X(xa,xb); B(x0,ya,za,x1,yb,zb,c)
        P(0.5,11.5,4.9,4.4,12.8,11.1,'iron'); P(0.2,10.3,4.5,4.0,11.6,11.5,'steel'); P(0.0,9.1,4.2,3.6,10.4,11.8,'iron_dark')
        P(0.0,8.7,4.2,3.6,9.2,11.8,'gold'); P(0.1,12.8,5.4,3.6,13.2,10.6,'green_dark')
        P(1.5,13.2,7.2,2.7,15.0,8.8,'steel'); P(1.8,15.0,7.5,2.4,16.0,8.5,'steel_hi')
        P(0.0,10.4,7.0,0.3,11.7,9.0,'venom')
        # upper arm guard hanging below pauldron
        P(0.6,5.4,5.3,3.2,8.6,10.7,'iron_dark'); P(0.6,6.8,5.1,3.2,7.5,10.9,'green'); P(0.5,5.2,5.2,3.3,5.7,10.8,'gold')
        P(0.9,5.9,4.9,2.9,8.2,5.3,'steel_lo')
        # tasset hanging from belt
        P(3.4,0.4,4.9,6.2,2.3,5.6,'iron'); P(3.4,0.2,4.8,6.2,0.6,5.7,'gold')
    B(6.4,0.2,4.9,9.6,2.3,5.7,'iron_dark'); B(6.4,0.0,4.8,9.6,0.4,5.8,'gold')
    # belt buckle with gem
    B(6.6,2.0,4.6,9.4,3.6,5.2,'gold'); B(7.4,2.4,4.4,8.6,3.2,4.7,'venom')
    # back: spine ridge, shoulder blades, rune emblem, cape
    B(7.3,3.2,10.7,8.7,12.6,11.4,'steel_hi'); B(4.0,8.0,10.7,7.1,12.4,11.3,'steel'); B(8.9,8.0,10.7,12.0,12.4,11.3,'steel')
    B(6.2,4.6,11.3,9.8,8.0,11.7,'rune_purple')
    B(4.2,0.3,11.3,11.8,8.4,11.9,'red'); B(4.2,8.2,11.1,11.8,8.7,12.0,'gold'); B(4.6,0.0,11.4,11.4,0.5,11.8,'gold')
    return m
def venom_dagger():
    m=Model()
    m.cb(8,-3,-1.2,2.2,2.2,'venom_dark'); m.cb(8,-1.2,2,1.4,1.6,'black'); wraps(m,8,[-0.8,0.4],1.7,1.9,'venom_dark')
    m.cb(8,2,3,5.6,1.8,'bone'); m.cb(5.6,0.8,2,1,1.4,'bone'); m.cb(10.4,0.8,2,1,1.4,'bone'); m.cb(8,2,3,2,2.2,'venom')
    sh=lambda y: 0.5 if int((y-3)/2)%2==0 else -0.5
    m.blade(3,14,3.6,1.8,1.0,'venom','venom_dark',steps=6,shift=sh,tipcol='venom')
    for (x,y) in [(9.8,4),(6.4,6),(9.9,8.4)]: m.box(x-.35,y,7.6,x+.35,y+1.1,8.4,'venom')
    return m
def grapple_hook():
    m=Model()
    m.cb(8,-4,6,1.8,1.8,'wood_dark'); wraps(m,8,[-3,-1.5,0],2.1,2.1,'leather'); m.cb(8,-5,-4,2.6,2.6,'iron_dark')
    m.cb(8,4,8,4.6,4.6,'iron_dark')
    for y in (4.4,5.4,6.4,7.2): m.cb(8,y,y+0.6,5.2,5.2,'rope')
    m.cb(11.4,5.2,6.4,2.4,0.8,'gold'); m.cb(12.6,5.2,7.8,0.9,0.9,'gold')
    m.cb(8,8,10.5,3.2,3.2,'iron'); m.cb(8,10.5,12,2.2,2.2,'steel_lo')
    for (dx,dz) in ((0,0),):
        m.cb(8,12,18.5,1.3,1.3,'steel'); m.cb(8,18.5,20,0.8,0.8,'steel_hi')
    for sgn in (-1,1):
        m.cb(8+sgn*1.8,11.5,13,1.4,1.4,'steel'); m.cb(8+sgn*3.0,13,15,1.2,1.2,'steel'); m.cb(8+sgn*3.8,15,17,1.1,1.1,'steel'); m.cb(8+sgn*3.2,17,18.4,0.9,0.9,'steel_hi')
        m.cb(8,11.5,13,1.4,1.4,'steel',cz=8+sgn*1.8); m.cb(8,13,15,1.2,1.2,'steel',cz=8+sgn*3.0); m.cb(8,15,17,1.1,1.1,'steel',cz=8+sgn*3.8); m.cb(8,17,18.4,0.9,0.9,'steel_hi',cz=8+sgn*3.2)
    return m
def life_staff():
    m=Model()
    m.cb(8,-4,13,1.5,1.5,'wood'); wraps(m,8,[-1,1,3],1.8,1.8,'gold'); m.cb(8,-5,-4,2.4,2.4,'gold_dark')
    m.cb(8,12.5,13.8,3.6,3.6,'gold')
    for (dx,dz) in ((-1,-1),(1,-1),(-1,1),(1,1)):
        m.cb(8+dx*2.2,13.8,16,0.9,0.9,'gold',cz=8+dz*2.2); m.cb(8+dx*2.7,16,19,0.8,0.8,'gold',cz=8+dz*2.7); m.cb(8+dx*2.0,19,20,0.8,0.8,'gold',cz=8+dz*2.0)
    for (y0,y1,w,c) in [(14,15,1.6,'crystal'),(15,16.6,2.8,'crystal_light'),(16.6,18.6,3.6,'crystal'),(18.6,20,2.8,'crystal_light'),(20,21,1.4,'crystal')]:
        m.cb(8,y0,y1,w,w,c)
    m.cb(8,19.8,21.6,1.0,1.0,'gold')
    for sgn in (-1,1):
        for (d0,d1,y0,y1,c) in [(2.8,5,9,10.2,'feather'),(2.8,6.6,10.2,11.4,'feather_lo'),(2.8,7.6,11.4,12.6,'feather'),(2.8,8.2,12.6,13.6,'feather_lo')]:
            x0,x1=(8+sgn*d0,8+sgn*d1); m.box(min(x0,x1),y0,7.3,max(x0,x1),y1,8.7,c)
    return m
def void_orb():
    m=Model(diag=False,display='block')
    for (y0,y1,w,c) in [(4.5,5.5,3.2,'void_purple'),(5.5,6.8,5.0,'void'),(6.8,9.4,6.4,'void'),(9.4,10.7,5.0,'void'),(10.7,11.7,3.2,'void_purple')]:
        m.cb(8,y0,y1,w,w,c)
    m.cb(8,7.4,8.8,6.8,2.4,'void_purple'); m.cb(8,7.4,8.8,2.4,6.8,'void_purple')
    m.cb(8,7.2,9.0,1.8,6.9,'cyan'); m.cb(8,7.2,9.0,6.9,1.8,'cyan'); m.cb(8,7.6,8.6,1.4,7.1,'cyan_light')
    import math
    for i in range(8):
        a=i*math.pi/4; x=8+math.cos(a)*6.6; z=8+math.sin(a)*6.6
        m.box(x-.8,8-0.4,z-.8,x+.8,8+0.4,z+.8,'cyan')
        x2=8+math.cos(a)*6.6; y2=8+math.sin(a)*6.6
        m.box(x2-.8,y2-.8,8-0.4,x2+.8,y2+.8,8+0.4,'void_purple')
    for (x,y,z) in [(1.6,12.5,8),(14.4,3.5,8),(8,13.5,2),(8,2.5,14.2)]: m.box(x-.7,y-.7,z-.7,x+.7,y+.7,z+.7,'cyan_light')
    m.box(5,0.6,5,11,1.4,11,'void_purple'); m.box(6,1.4,6,10,2.2,10,'cyan')
    return m
def berserker_axe():
    m=Model()
    m.cb(8,-4,15,1.6,1.6,'wood_dark'); wraps(m,8,[-2.5,-1,0.5,2],1.9,1.9,'red'); m.cb(8,-5,-4,2.6,2.6,'iron_dark')
    m.cb(8,9,17,3.6,2.6,'iron_dark'); m.cb(8,17,18.4,2.2,2.2,'iron')
    for sgn in (1,-1):
        for (a,b,ya,yb,t,c) in [(1.8,3.6,8.4,17.6,1.8,'iron_dark'),(3.6,5.2,7.2,18.8,1.3,'steel_lo'),(5.2,6.4,6.2,19.8,0.8,'steel_hi')]:
            x0,x1=(8+sgn*a,8+sgn*b); m.box(min(x0,x1),ya,8-t/2,max(x0,x1),yb,8+t/2,c)
        x0,x1=(8+sgn*2.4,8+sgn*5.0); m.box(min(x0,x1),11,7.1,max(x0,x1),15,7.3,'red'); m.box(min(x0,x1),11,8.7,max(x0,x1),15,8.9,'red')
    m.cb(8,18.4,21.5,1.4,1.4,'iron'); m.cb(8,21.5,22.3,0.8,0.8,'steel_hi')
    m.cb(8,14,15.4,1.6,3.4,'bone'); m.cb(8,14.3,14.9,2.4,3.6,'black')
    return m
BUILD={'ember_blade':ember_blade,'frost_axe':frost_axe,'vampire_dagger':vampire_dagger,'thunder_staff':thunder_staff,'shadow_blade':shadow_blade,'gravity_hammer':gravity_hammer,'phoenix_bow':phoenix_bow,'hermes_boots':hermes_boots,'guardian_chestplate':guardian_chestplate,'venom_dagger':venom_dagger,'grapple_hook':grapple_hook,'life_staff':life_staff,'void_orb':void_orb,'berserker_axe':berserker_axe}

def storm_trident():
    m=Model()
    m.cb(8,-4,16,1.5,1.5,'steel_lo'); wraps(m,8,[-2.5,-1,0.5],1.9,1.9,'ice_deep'); m.cb(8,-5,-4,2.4,2.4,'cyan')
    m.cb(8,16,17.2,3.2,2.2,'steel_hi')
    m.cb(8,17.2,22,1.3,1.3,'steel_hi'); m.cb(8,22,23.4,0.8,0.8,'light_w')
    for sgn in (-1,1):
        m.cb(8+sgn*3.0,16.5,21,1.1,1.1,'steel'); m.cb(8+sgn*3.0,21,22.4,0.7,0.7,'light_w')
        m.cb(8+sgn*2.0,17.2,18.4,1.2,1.0,'steel'); m.cb(8+sgn*1.2,19.5,21,0.5,0.5,'cyan_light')
    m.cb(8,14.4,16,2.0,2.0,'cyan'); m.cb(8,13,14.4,1.6,1.6,'ice_deep')
    for (x,y) in [(6.6,18),(9.4,19.6),(7.0,21)]: m.box(x-.3,y,7.7,x+.3,y+1.0,8.3,'light_y')
    return m
def blood_scythe():
    m=Model()
    m.cb(8,-5,17,1.4,1.4,'wood_dark'); wraps(m,8,[-3,-1.5,0],1.8,1.8,'blood_dark'); m.cb(8,-6,-5,2.2,2.2,'black')
    m.cb(8,16,18,2.4,2.0,'iron_dark'); m.cb(8,17,18.4,1.6,1.8,'blood')
    xs=[(8,18.2,1.4),(6.6,19.2,1.2),(5.0,19.6,1.0),(3.2,19.2,1.0),(1.6,18.2,0.9),(0.4,16.8,0.8),(-0.4,15.2,0.7)]
    for i,(x,y,t) in enumerate(xs):
        m.box(x-1.0,y-0.9,8-0.5,x+1.0,y+0.9,8+0.5,'steel' if i<5 else 'steel_hi')
        m.box(x-1.0,y-0.9-0.0,8-0.2,x+1.0,y-0.5,8+0.2,'blood')
    m.cb(8,13.5,15,1.8,1.8,'iron_dark'); m.cb(8,15,16,2,2,'blood')
    for (x,y) in [(5,18.3),(3,17.9)]: m.box(x-.3,y,7.7,x+.3,y+0.8,8.3,'blood')
    return m
def chrono_clock():
    m=Model(diag=False,display='block')
    import math
    m.box(3,3,7,13,13,9,'gold_dark'); m.box(4,4,6.6,12,12,9.4,'gold')
    m.box(5,5,9.4,11,11,9.8,'white'); m.box(5,5,6.2,11,11,6.6,'white')
    m.box(7.7,7.7,9.8,8.3,11,10.1,'black'); m.box(7.7,7.7,9.8,10.4,8.3,10.1,'black'); m.box(7.6,7.6,10.1,8.4,8.4,10.4,'gold')
    for i in range(12):
        a=i*math.pi/6; x=8+math.sin(a)*4.4; y=8+math.cos(a)*4.4
        m.box(x-.3,y-.3,9.8,x+.3,y+.3,10.0,'cyan' if i%3==0 else 'steel_lo')
    m.box(7,13,7.2,9,15,8.8,'gold'); m.box(7.4,15,7.4,8.6,16,8.6,'gold_dark')
    for (x,y,z) in [(2,8,8),(14,8,8),(8,2,8)]: m.box(x-.8,y-.8,z-.8,x+.8,y+.8,z+.8,'cyan_light')
    m.box(6,6,5.4,10,10,6.2,'rune_purple')
    return m
def wraith_cloak():
    m=Model(diag=False,display='block')
    m.box(3,13,5.5,13,14.5,10.5,'shadow_dark'); m.box(3.4,12,5.8,12.6,13,10.2,'shadow_purple')
    for i in range(7):
        y0=11-i*1.5; w=4.6+i*0.35
        m.box(8-w,y0,6-i*0.0,8+w,y0+1.6,10,'shadow_dark' if i%2 else 'black')
        m.box(8-w+0.6,y0,5.7,8+w-0.6,y0+1.6,6.1,'shadow_purple')
    for x in (2.2,4.4,6.6,8.8,11.0,13.2): m.box(x-.6,0.6,5.8,x+.6,1.6,10.2,'black')
    m.box(7,10.5,5.3,9,12.5,5.9,'cyan'); m.box(7.4,10.9,5.1,8.6,12.1,5.5,'cyan_light')
    for (x,y) in [(4,6),(11.5,4.2),(9,8)]: m.box(x-.5,y,5.4,x+.5,y+1.2,5.9,'violet_glow')
    m.box(6,14.5,6.2,10,16,9.8,'shadow_dark')
    return m
def titan_gauntlet():
    m=Model(diag=False,display='block')
    m.box(5,2,5,11,6,11,'iron_dark'); m.box(4.6,2,4.6,11.4,3.4,11.4,'leather'); m.box(5.4,5.5,5.4,10.6,6.4,10.6,'gold')
    m.box(4,6,4,12,11,12,'iron'); m.box(3.8,8.8,3.8,12.2,9.6,12.2,'gold_dark')
    for k in range(4):
        x=4.4+k*2.0; m.box(x,11,4.6,x+1.7,13.4,6.8,'iron_dark'); m.box(x+0.15,13.4,4.75,x+1.55,14.4,6.65,'steel')
        m.box(x,10.9,5.2,x+1.7,11.4,11,'iron_dark')
    m.box(12,9,6,14.4,12,8.4,'iron_dark'); m.box(12.2,11.5,6.2,14.2,13.2,8.2,'steel')
    m.box(6,7,3.6,10,10.4,4.1,'rune_purple'); m.box(6.8,7.8,3.4,9.2,9.6,3.8,'ember_orange')
    for (x,z) in [(4,4),(12,4),(4,12),(12,12)]: m.box(x-.5,10.2,z-.5,x+.5,11.2,z+.5,'gold')
    m.box(5,0.8,5,11,2,11,'iron_dark')
    return m
def spirit_lantern():
    m=Model(diag=False,display='block')
    m.box(5,2,5,11,3,11,'iron_dark'); m.box(5.6,3,5.6,10.4,4,10.4,'iron')
    for (x,z) in [(5,5),(10,5),(5,10),(10,10)]: m.box(x,3,z,x+1,11.5,z+1,'iron_dark')
    m.box(5.5,4,5.5,10.5,11,10.5,'cyan')
    m.box(6.6,5,6.6,9.4,10,9.4,'cyan_light'); m.box(7.3,5.8,7.3,8.7,8.6,8.7,'light_w')
    m.box(5,11,5,11,12.2,11,'iron'); m.box(5.8,12.2,5.8,10.2,13,10.2,'iron_dark')
    m.box(7.2,13,7.2,8.8,15.4,8.8,'iron'); m.box(6.8,15.4,7.5,9.2,16.2,8.5,'iron_dark')
    for (x,y,z) in [(3.4,7,8),(12.6,6,8),(8,8,3.4),(8,9,12.6),(4.5,10.5,4.5)]: m.box(x-.5,y-.5,z-.5,x+.5,y+.5,z+.5,'cyan_light')
    m.box(5.4,3.1,5.4,10.6,3.8,10.6,'rune_purple')
    return m
BUILD.update({'storm_trident':storm_trident,'blood_scythe':blood_scythe,'chrono_clock':chrono_clock,'wraith_cloak':wraith_cloak,'titan_gauntlet':titan_gauntlet,'spirit_lantern':spirit_lantern})
