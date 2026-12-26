import json, os, shutil, zipfile, hashlib
from hd import *; import hdmodels, models
OUT='/home/claude/pack3d/RumourPackHD'
shutil.rmtree(OUT,ignore_errors=True)
for d in ['assets/rumours/items','assets/rumours/models/item','assets/rumours/textures/item']: os.makedirs(f'{OUT}/{d}')
def wj(p,o): json.dump(o,open(f'{OUT}/{p}','w'),indent=1)
mod=lambda x:{"type":"minecraft:model","model":f"rumours:item/{x}"}
def emit(name,m,texname):
    a=Atlas(m); a.render()
    a.image().save(f'{OUT}/assets/rumours/textures/item/{texname}.png')
    if a.F>1: wj(f'assets/rumours/textures/item/{texname}.png.mcmeta',{"animation":{"frametime":3,"interpolate":True}})
    wj(f'assets/rumours/models/item/{name}.json',a.json(f'rumours:item/{texname}'))
    return a
atl={}
for n in models.BUILD:
    if n=='phoenix_bow':
        for i,pull in enumerate((0.0,0.8,1.8,2.8)):
            nm=n if i==0 else f'{n}_pulling_{i-1}'
            a=emit(nm,hdmodels.get(n,pull),nm)
            if i==0: atl[n]=a
        wj(f'assets/rumours/items/{n}.json',{"model":{"type":"minecraft:condition","property":"minecraft:using_item","on_false":mod(n),
          "on_true":{"type":"minecraft:range_dispatch","property":"minecraft:use_duration","scale":0.05,
          "entries":[{"threshold":0.65,"model":mod(f'{n}_pulling_1')},{"threshold":0.9,"model":mod(f'{n}_pulling_2')}],"fallback":mod(f'{n}_pulling_0')}}})
    elif n=='storm_trident':
        a=emit(n,hdmodels.get(n),n); atl[n]=a
        base=json.load(open(f'{OUT}/assets/rumours/models/item/{n}.json'))
        TH={"thirdperson_righthand":{"rotation":[0,60,0],"translation":[11,17,-2]},"thirdperson_lefthand":{"rotation":[0,60,0],"translation":[3,17,12]},
            "firstperson_righthand":{"rotation":[0,-90,25],"translation":[-3,17,1]},"firstperson_lefthand":{"rotation":[0,90,-25],"translation":[13,17,1]}}
        TT={"thirdperson_righthand":{"rotation":[0,90,180],"translation":[8,-17,9]},"thirdperson_lefthand":{"rotation":[0,90,180],"translation":[8,-17,-7]},
            "firstperson_righthand":{"rotation":[0,-90,25],"translation":[-3,17,1]},"firstperson_lefthand":{"rotation":[0,90,-25],"translation":[13,17,1]}}
        for suffix,disp in (('hand',TH),('throw',TT)):
            m2=json.loads(json.dumps(base))
            for e in m2['elements']:
                e.pop('rotation',None); e['from'][1]-=10.4; e['to'][1]-=10.4
            m2['display']=disp; m2['gui_light']='front'
            wj(f'assets/rumours/models/item/{n}_{suffix}.json',m2)
        wj(f'assets/rumours/items/{n}.json',{"model":{"type":"minecraft:select","property":"minecraft:display_context",
          "cases":[{"when":["gui","ground","fixed","on_shelf"],"model":mod(n)}],
          "fallback":{"type":"minecraft:condition","property":"minecraft:using_item","on_false":mod(f'{n}_hand'),"on_true":mod(f'{n}_throw')}}})
    elif n=='grapple_hook':
        a=emit(n,hdmodels.get(n),n); atl[n]=a
        mj=json.load(open(f'{OUT}/assets/rumours/models/item/{n}.json'))
        ROD={"thirdperson_righthand":{"rotation":[0,90,55],"translation":[0,4.0,2.5],"scale":[0.85,0.85,0.85]},
             "thirdperson_lefthand":{"rotation":[0,-90,-55],"translation":[0,4.0,2.5],"scale":[0.85,0.85,0.85]},
             "firstperson_righthand":{"rotation":[0,90,25],"translation":[0,1.6,0.8],"scale":[0.68,0.68,0.68]},
             "firstperson_lefthand":{"rotation":[0,-90,-25],"translation":[0,1.6,0.8],"scale":[0.68,0.68,0.68]},
             "ground":{"translation":[0,2,0],"scale":[0.5,0.5,0.5]},"fixed":{"scale":[0.9,0.9,0.9]}}
        mj['display']=ROD
        wj(f'assets/rumours/models/item/{n}.json',mj)
        wj(f'assets/rumours/items/{n}.json',{"model":{"type":"minecraft:condition","property":"minecraft:fishing_rod/cast","on_false":mod(n),"on_true":mod(n)}})
    else:
        atl[n]=emit(n,hdmodels.get(n),n)
        wj(f'assets/rumours/items/{n}.json',{"model":mod(n)})
import armor
os.makedirs(f'{OUT}/assets/rumours/equipment',exist_ok=True); os.makedirs(f'{OUT}/assets/rumours/textures/entity/equipment/humanoid',exist_ok=True)
for nm,fn in (('hermes_boots',armor.boots),('guardian_chestplate',armor.chest)):
    fn().save(f'{OUT}/assets/rumours/textures/entity/equipment/humanoid/{nm}.png')
    wj(f'assets/rumours/equipment/{nm}.json',{"layers":{"humanoid":[{"texture":f"rumours:{nm}"}]}})
wj('pack.mcmeta',{"pack":{"description":"§cRUMOUR §7Hunger Games\n§8HD animated legendaries","min_format":[75,0],"max_format":[75,999]}})
ic=render_hd(atl['ember_blade'],-35,20,64,2.6,0); ic.save(f'{OUT}/pack.png')
zp='/home/claude/pack3d/out/RumourPack.zip'
with zipfile.ZipFile(zp,'w') as z:
    for root,_,fs in sorted(os.walk(OUT)):
        for f in sorted(fs):
            full=os.path.join(root,f); arc=os.path.relpath(full,OUT)
            zi=zipfile.ZipInfo(arc,(2026,1,1,0,0,0)); zi.compress_type=zipfile.ZIP_DEFLATED
            z.writestr(zi,open(full,'rb').read())
print(hashlib.sha1(open(zp,'rb').read()).hexdigest(), os.path.getsize(zp)/1e6,'MB')
import pickle
