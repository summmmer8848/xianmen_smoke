from pathlib import Path
import json
root=Path(__file__).resolve().parent
OUT=root/'new'
OUT.mkdir(exist_ok=True)
dirs=['north','east','south','west']
def slab(n,half='bottom'):return (n+'_slab',dict(type=half,waterlogged='false'))
def step(n,face,half='bottom'):return (n+'_stairs',dict(facing=face,half=half,shape='straight',waterlogged='false'))
def log(n,axis='y'):return (n+'_log',dict(axis=axis))
def trap(n,face='north',op=False,half='bottom'):return (n+'_trapdoor',dict(facing=face,open=str(op).lower(),half=half,powered='false',waterlogged='false'))
def fence(n):return (n+'_fence',{**dict.fromkeys(dirs,'false'),'waterlogged':'false'})
def post(n):return (n+'_wall',{**dict.fromkeys(dirs,'none'),'up':'true','waterlogged':'false'})
def lantern():return ('lantern',dict(hanging='true',waterlogged='false'))
def chain():return ('chain',dict(axis='y',waterlogged='false'))
def start(c):
    global cells,origin
    cells={};origin=c
def put(x,y,z,b):
    p=x+origin,y,z+origin
    if b:cells[p]=b
    else:cells.pop(p,None)
def turn(x,z,r):
    for i in range(r):x,z=-z,x
    return x,z
def side(r,x,y,z,b):
    u,v=turn(x,z,r);put(u,y,v,b)
def finish(k,title,base):
    palette=[];blocks=[]
    for p,s in sorted(cells.items(),key=lambda t:(t[0][1],t[0][2],t[0][0])):
        if isinstance(s,str):s=(s,{})
        entry={'Name':'minecraft:'+s[0]}
        if s[1]:entry['Properties']=s[1]
        if entry not in palette:palette.append(entry)
        blocks.append(dict(pos=p,state=palette.index(entry)))
    assert min(min(p) for p in cells)>=0
    size=[max(p[i]for p in cells)+1 for i in range(3)]
    print(k,size,len(cells))
    obj=dict(name='清溪城 · '+title,base=base,build=dict(size=size,blocks=blocks,palette=palette,dataVersion=3955))
    (OUT/(k+'.json')).write_text(json.dumps(obj,ensure_ascii=False),'utf8')
def pavilion():
    start(8)
    for x in range(-5,6):
        for z in range(-5,6):
            a,b=sorted([abs(x),abs(z)])
            if b==5 and a>=4:continue
            put(x,0,z,'stone_bricks')
            if b<=3:put(x,1,z,'spruce_planks')
            if b==4:put(x,1,z,'polished_andesite' if a>=2 else 'spruce_planks')
            if b==5 and a>=2:put(x,1,z,slab('stone_brick'))
    for r in range(4):
        inside=dirs[(r+2)%4];ax='x' if r%2==0 else 'z'
        def at(x,y,z,b):side(r,x,y,z,b)
        for x in range(-1,2):at(x,1,-5,step('spruce',inside))
        at(3,1,-3,'chiseled_stone_bricks')
        at(3,2,-3,'stone_bricks')
        for y in range(3,9):at(3,y,-3,log('spruce'))
        for x in [2,3]:
            at(x,5,-3,step('spruce',dirs[(1+r)%4],'top'))
        at(-2,5,-3,step('spruce',dirs[(r-1)%4],'top'))
        for x in range(-2,3):
            at(x,6,-3,('stone_bricks' if abs(x)<2 else 'spruce_planks'))
            at(x,5,-3,trap('oak',dirs[r],False,'top') if abs(x)<2 else step('spruce',dirs[(r+(1 if x>0 else -1))%4],'top'))
            at(x,7,-3,log('stripped_spruce',ax))
            at(x,8,-3,'birch_planks')
            at(x,7,-4,trap('oak',dirs[r],False,'bottom') if abs(x)<2 else slab('spruce'))
            if abs(x)==2:at(x,8,-4,post('stone_brick'))
        at(3,7,-4,slab('spruce'));at(4,7,-3,slab('spruce'))
        at(4,7,-4,'spruce_planks');at(4,8,-4,post('stone_brick'))
        at(3,4,-4,trap('oak',dirs[r],True));at(4,4,-3,trap('oak',dirs[(r+1)%4],True))
        at(4,6,-4,'spore_blossom')
        at(4,2,-4,'decorated_pot')
        at(4,3,-4,('flowering_azalea_leaves',dict(persistent='true',distance='1',waterlogged='false')))
        for x,z in [(2,-2),(1,-2),(2,-1)]:at(x,2,z,'bookshelf')
        at(2,3,-2,'bookshelf')
        at(3,9,-3,log('stripped_oak'))
        for x in range(-3,4):
            if abs(x)<3:at(x,9,-3,log('stripped_oak',ax))
            if x%2==0:
                for z in [-4,-5]:at(x,9,z,log('stripped_oak','z' if r%2==0 else 'x'))
            else:at(x,9,-4,trap('spruce',dirs[r],False,'top'))
        for x in range(-5,6):
            at(x,10,-6,slab('polished_andesite','top') if abs(x)%2==0 else 'polished_andesite')
            if abs(x)%2==0:at(x,10,-5,log('stripped_birch','z' if r%2==0 else 'x'))
            if abs(x)%2:at(x,9,-6,trap('spruce',dirs[r],False,'top'))
        at(5,9,-5,('hopper',dict(enabled='true',facing='down')))
        at(5,8,-5,chain());at(5,7,-5,chain());at(5,6,-5,lantern())
    put(0,2,0,'enchanting_table')
    for x in range(-5,6):
        for z in range(-5,6):
            a,b=sorted([abs(x),abs(z)])
            y=15-b
            f=('west' if x>0 else 'east') if abs(x)>abs(z) else ('north' if z>0 else 'south')
            if b<5 or a%2==1:put(x,y,z,'deepslate_bricks')
            if b>0:put(x,y+1,z,step('deepslate_brick',f) if b>a else 'polished_andesite')
            if a==b and a>0:put(x,y+2,z,slab('polished_andesite'))
            if a<b and a==b-1:put(x,y+1,z,'deepslate_bricks')
    for r in range(4):
        for q,y in [(5,11),(6,11),(7,12),(8,13)]:
            side(r,q,y,-q,'polished_andesite')
            side(r,q,y+1,-q,slab('polished_andesite'))
            if q>=6:
                side(r,q-1,y,-q,'polished_andesite')
                side(r,q,y,-q+1,'polished_andesite')
                side(r,q-1,y-1,-q+1,'polished_andesite')
        side(r,6,10,-6,'polished_andesite')
        side(r,5,10,-5,'deepslate_bricks')
    put(0,16,0,'polished_deepslate');put(0,17,0,post('deepslate_brick'))
    for y in (18,19):put(0,y,0,fence('spruce'))
    finish('ting','揽月书亭',0)
def home():
    start(0)
    for x in range(15):
        for z in range(1,11):
            put(x,0,z,'stone_bricks')
            put(x,1,z,'polished_andesite' if z in [1,10] or x in (0,14) else 'birch_planks')
            if z==1 or x in [0,14]:
                for y in range(2,7):put(x,y,z,'white_concrete')
    for x in range(5,10):put(x,1,11,step('polished_andesite','north'))
    for x in range(1,14):
        for y in [5,6]:put(x,y,9,log('dark_oak','x'))
        put(x,5,10,step('dark_oak','north','top'))
        put(x,6,10,'chiseled_stone_bricks' if x%2 else slab('stone_brick','top'))
        if x in (1,5,9,13):
            for y in range(2,6):put(x,y,9,log('stripped_spruce'))
            put(x,2,10,trap('jungle','south',True))
        elif x in (6,7,8):
            put(x,4,9,log('stripped_oak','x'));put(x,4,10,('brown_wall_banner',dict(facing='south')))
        else:
            put(x,2,9,log('spruce','x'))
            put(x,3,9,'brown_stained_glass');put(x,4,9,'brown_stained_glass')
            for y in (3,4):put(x,y,10,trap('acacia' if x in (3,11) else 'jungle','south',True))
    for x in [0,14]:
        for z in range(12):
            depth=min(z,11-z)
            h=[7,7,8,9,11,11][depth]
            for y in range(6 if depth else 5,h+1):put(x,y,z,'white_concrete')
            put(x,h+1,z,slab('stone_brick'))
            if depth in (0,4):
                put(x,h+1,z,'stone_bricks')
                put(x,h+2,z,slab('stone_brick'))
            if depth==0:put(x,4,z,step('quartz','south' if z==0 else 'north','top'))
    for x in range(1,14):
        for z in range(1,11):
            n=min(z-1,10-z);y=7+n
            put(x,y-1,z,log('dark_oak','x') if n>0 else ('chiseled_stone_bricks' if x%2 else slab('stone_brick','top')))
            put(x,y,z,step('stone_brick','south' if z<=5 else 'north') if n<4 else 'stone_bricks')
            if n==4 and x%2==1:put(x,y+1,z,slab('stone_brick'))
            if n in (1,2,3) and x%2==1:put(x,y,z,'stone_bricks')
    for x in [2,3,4,10,11,12]:
        for y in (3,4):put(x,y,1,'brown_stained_glass')
    for z in (3,7):
        for x in range(1,14):put(x,6,z,log('spruce','x'))
        for x in (4,10):put(x,5,z,lantern())
    for z in [2,3]:put(2,2,z,('red_bed',dict(part='head' if z==2 else 'foot',facing='north',occupied='false')))
    for x in [9,10,11,12]:
        for y in (2,3):put(x,y,2,'bookshelf')
    put(4,2,2,'crafting_table');put(1,2,6,('barrel',dict(facing='up',open='false')))
    put(11,2,5,slab('spruce','top'));put(11,3,5,'potted_bamboo')
    for z in (4,6):put(11,2,z,step('spruce','north' if z==4 else 'south'))
    finish('hui','徽巷小宅',0)
def tree():
    start(0)
    for x in range(9):
        for z in range(5):
            if x in (0,8) and z in (0,4):continue
            put(x,0,z,'moss_block')
            if x in (0,8) or z in (0,4) or (x in (1,7) and z in (1,3)):put(x,1,z,post('diorite'))
    for (x,y,z),b in list(cells.items()):
        if y!=1:continue
        p={'up':'true','waterlogged':'false'}
        for name,(dx,dz) in zip(dirs,[(0,-1),(1,0),(0,1),(-1,0)]):p[name]='low' if (x+dx,1,z+dz) in cells else 'none'
        if (p['north']==p['south']=='low' and p['east']==p['west']=='none') or (p['east']==p['west']=='low' and p['north']==p['south']=='none'):p['up']='false'
        put(x,1,z,('diorite_wall',p))
    for y in range(1,7):put(4,y,2,log('dark_oak'))
    for x in [2,3,5,6]:put(x,4+(x>4),2,log('dark_oak','x'))
    for z in [1,3]:put(4,5,z,log('dark_oak','z'))
    for x,z in [(3,2),(4,1),(5,2),(4,3)]:put(x,1,z,step('dark_oak','east' if x==3 else 'west' if x==5 else 'south' if z==1 else 'north'))
    for x,z in [(2,1),(6,3),(3,3),(7,2)]:put(x,1,z,'azure_bluet' if x<4 else 'pink_tulip')
    for x in range(9):
        for z in range(5):
            for y in range(4,9):
                if (x,y,z) in cells:continue
                if ((x-3.85)/4.5)**2+((z-2)/2.85)**2+((y-6-0.18*(x-4))/2.3)**2<1.0+0.11*((x*13+y*23+z*7)%4-1):
                    put(x,y,z,('oak_leaves' if y<7 else 'azalea_leaves',dict(distance='1',persistent='true',waterlogged='false')))
    for x,z,n in [(1,2,3),(2,0,2),(2,4,3),(6,4,2),(7,1,3),(5,0,2)]:
        y=min((v for u,v,w in cells if u==x and w==z and v>=4),default=0)
        for j in range(y-1,max(1,y-1-n),-1):
            if (x,j,z) in cells:break
            last=j==max(2,y-n) or (x,j-1,z) in cells
            put(x,j,z,('cave_vines',dict(berries='false',age='25')) if last else ('cave_vines_plant',dict(berries='false')))
            if last:break
    finish('planter','粉墙垂荫树池',0)
pavilion();home();tree()

