import models
from hd import HD
RECOLOR={
 'ember_blade':{'ember_orange':'steel','ember_yellow':'steel_hi'},
 'frost_axe':{},
}
def conv(name,m,pull=None):
    h=HD(m.diag,m.display); rc=RECOLOR.get(name,{})
    h.boxes=[b[:6]+(rc.get(b[6],b[6]),) for b in m.boxes]
    if name=='phoenix_bow':   # vanilla bows have the arc on the upper-left and the string lower-right: mirror x
        h.boxes=[(16-b[3],b[1],b[2],16-b[0],b[4],b[5],b[6]) for b in h.boxes]
    return h
def get(name,pull=None):
    fn=models.BUILD[name]
    return conv(name, fn(pull) if pull is not None else fn())
