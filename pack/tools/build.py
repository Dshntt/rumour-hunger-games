import json, os, shutil, zipfile, hashlib
from models import *
OUT='/home/claude/pack3d/RumourPack'
shutil.rmtree(OUT,ignore_errors=True)
for d in ['assets/rumours/items','assets/rumours/models/item','assets/rumours/textures/item']: os.makedirs(f'{OUT}/{d}')
make_palette(f'{OUT}/assets/rumours/textures/item/palette.png')
def wj(p,o): json.dump(o,open(f'{OUT}/{p}','w'),indent=1)
for n,fn in BUILD.items():
    if n=='phoenix_bow':
        for i,pull in enumerate((0.0,0.8,1.8,2.8)):
            nm=n if i==0 else f'{n}_pulling_{i-1}'
            wj(f'assets/rumours/models/item/{nm}.json',phoenix_bow(pull).json())
        mod=lambda x:{"type":"minecraft:model","model":f"rumours:item/{x}"}
        wj(f'assets/rumours/items/{n}.json',{"model":{"type":"minecraft:condition","property":"minecraft:using_item","on_false":mod(n),
          "on_true":{"type":"minecraft:range_dispatch","property":"minecraft:use_duration","scale":0.05,
          "entries":[{"threshold":0.65,"model":mod(f'{n}_pulling_1')},{"threshold":0.9,"model":mod(f'{n}_pulling_2')}],"fallback":mod(f'{n}_pulling_0')}}})
    else:
        wj(f'assets/rumours/models/item/{n}.json',fn().json())
        wj(f'assets/rumours/items/{n}.json',{"model":{"type":"minecraft:model","model":f"rumours:item/{n}"}})
wj('pack.mcmeta',{"pack":{"description":"§cRUMOUR §7Hunger Games\n§83D legendary weapons","min_format":[75,0],"max_format":[75,999]}})
im=Image.new('RGBA',(64,64),(24,16,34,255)); r=render(ember_blade(),0,0,64,2.4).convert('RGBA'); im.paste(r,(0,0)); im.save(f'{OUT}/pack.png')
os.makedirs('/home/claude/pack3d/out',exist_ok=True)
zp='/home/claude/pack3d/out/RumourPack.zip'
with zipfile.ZipFile(zp,'w') as z:
    for root,_,fs in sorted(os.walk(OUT)):
        for f in sorted(fs):
            full=os.path.join(root,f); arc=os.path.relpath(full,OUT)
            zi=zipfile.ZipInfo(arc,(2026,1,1,0,0,0)); zi.compress_type=zipfile.ZIP_DEFLATED
            z.writestr(zi,open(full,'rb').read())
print(hashlib.sha1(open(zp,'rb').read()).hexdigest())
# showcase
from PIL import ImageFont
label={'ember_blade':'Ember Blade','frost_axe':'Frost Axe','vampire_dagger':'Vampire Dagger','thunder_staff':'Thunder Staff','shadow_blade':'Shadow Blade','gravity_hammer':'Gravity Hammer','phoenix_bow':'Phoenix Bow','hermes_boots':'Hermes Boots','guardian_chestplate':'Guardian Plate','venom_dagger':'Venom Dagger','grapple_hook':'Grapple Hook','life_staff':'Life Staff','void_orb':'Void Orb','berserker_axe':'Berserker Axe'}
sz=300; sheet=Image.new('RGB',(sz*4,sz*4+0),(30,24,40)); d=ImageDraw.Draw(sheet)
for i,(n,fn) in enumerate(BUILD.items()):
    m=fn(); a=render(m,-35,20,sz) if m.diag else render(m,135,25,sz,10)
    x,y=(i%4)*sz,(i//4)*sz; sheet.paste(a,(x,y)); d.text((x+10,y+sz-18),label[n],fill=(235,225,245))
sheet.save('/home/claude/pack3d/out/showcase.png')
