from models import *
names=list(BUILD.keys()); sz=300
sheet=Image.new('RGB',(sz*4,sz*2*4),(30,24,40)); 
cnt=0
for n in names:
    m=BUILD[n]()
    if m.diag: a=render(m,0,0,sz); b=render(m,-35,20,sz)
    else: a=render(m,225,30,sz,10); b=render(m,135,25,sz,10)
    x=(cnt%2)*sz*2; y=(cnt//2)*sz
    sheet.paste(a,(x,y)); sheet.paste(b,(x+sz,y)); cnt+=1
sheet=sheet.crop((0,0,sz*4,sz*7))
sheet.save('/home/claude/pack3d/prev_all.png')
for i,half in enumerate([(0,0,sz*4,sz*4),(0,sz*4,sz*4,sz*7)]): sheet.crop(half).save(f'/home/claude/pack3d/prev_{i}.png')
print(sheet.size)
