import models
from hd import HD
RECOLOR={
 'ember_blade':{'ember_orange':'steel','ember_yellow':'steel_hi'},
 'frost_axe':{},
}
def conv(name,m,pull=None):
    h=HD(m.diag,m.display); rc=RECOLOR.get(name,{})
    h.boxes=[b[:6]+(rc.get(b[6],b[6]),) for b in m.boxes]
    # keep a hot lava core on recolored blades
    return h
def get(name,pull=None):
    fn=models.BUILD[name]
    return conv(name, fn(pull) if pull is not None else fn())
