"""Reference-led freestanding stalls. Run from the project root. No city or save edits."""
import math, struct, json, zipfile
import numpy as np
import plates as b
import game as g
from preview import palette, block


OUT=b.D/'market-v2'
PART=g.PART/'market_v2'
# Name, width, depth, height, reference numbers, distinguishing details.
PLANS=[
 ('竹影茶摊',7,6,5,'07 · 11','竹篾挑檐，双侧围坐，中置矮茶案'),
 ('磨刀修器',7,5,5,'08','木脊挂镐，磨石与砧座分列三器案后'),
 ('炊饼摊',8,5,6,'01 · 02','拼色偏伞，炉火出烟，双盘临街'),
 ('醉仙酒摊',7,7,5,'05','铜绿脊，悬铃酒幌，三席围吧'),
 ('灵草香囊',7,5,5,'04','藤叶覆棚，四盆药草，后排高架'),
 ('糖画摊',6,5,5,'03','层叠薄木檐，三枚吊牌，小炉熬糖'),
 ('时蔬瓜果',7,5,5,'04 · 09','高低果筐，瓜架上攀藤，侧陈鲜果'),
 ('河鲜鱼摊',7,7,6,'06 · 10','橙色短帘，鱼鲜石案，临街三凳'),
 ('锦绣油纸伞',8,5,6,'01 · 09','朱伞挑出铺面，织机旁悬双色绸'),
 ('墨香书画',7,5,5,'09 · 08','格架藏书，青花与笔筒围出展案')]

def slab(wood,half='bottom'):
    return block(wood+'_slab',type=half)
def flap(wood,half='top',face='north',up=False):
    return block(wood+'_trapdoor',half=half,facing=face,open=str(up).lower())
def flowers(n):
    return block('potted_'+n)
def leaf(n='azalea'):
    return block(n+'_leaves',persistent='true')
def step(wood,face):
    return block(wood+'_stairs',facing=face,half='bottom')
def prop(n):
    return g.prop(n,'north')

def plan(i):
    name,w,d,h,_,_=PLANS[i-1]
    a=np.zeros((h,d,w),np.uint16)
    barrel=block('barrel',facing='north')
    timber=block('stripped_spruce_log')
    pole=block('spruce_fence')
    oak=slab('oak','top')
    thin=flap('spruce')
    stock=[]
    # Thin trays and signs are separate from blocks, so the vendor retains working space.
    def display(x,y,z,item,wall=False):
        stock.append((x,y,z,item,wall))
    def posts(z,xs,wood='spruce'):
        for x in xs:
            a[0,z,x]=barrel
            a[1:4,z,x]=block(wood+'_fence')
    def light(x,z,y=2):
        assert a[y,z,x]==0,(i,x,z)
        ok=g.lamp(a,x,y,z)
        assert ok,(i,x,z)
    def eaves(wood,z0,z1):
        a[3,z0:z1+1,:]=flap(wood)
        a[4,z0+1:z1,:]=slab(wood)
    def vine(x,z,y=3):
        a[y,z,x]=block('oak_planks')
        a[y+1,z,x]=leaf('flowering_azalea')
        a[y-1,z,x]=block('cave_vines',berries='true',age='25')
    def parasol(x,z,colors):
        a[:5,z,x]=block('bamboo_fence')
        for dz,dx,color in [(-1,0,0),(0,1,1),(1,0,2),(0,-1,3)]:
            a[4,z+dz,x+dx]=flap('bamboo')
            a[5,z+dz,x+dx]=block(colors[color]+'_carpet')
        for dx in (-1,1):
            for dz in (-1,1):
                a[4,z+dz,x+dx]=flap('bamboo')
                a[5,z+dz,x+dx]=block('white_carpet')
        a[5,z,x]=slab('bamboo')
    if i==1:
        posts(1,[0,6],'bamboo')
        posts(5,[0,6],'bamboo')
        a[3,0:6,:]=flap('bamboo')
        a[4,2:5,:]=slab('bamboo_mosaic')
        for x in (0,6):
            a[3,1:6,x]=block('bamboo_planks')
            a[0,2:5,x]=[flap('spruce','bottom','east' if x==0 else 'west',True)]*3
            a[0,2:5,x+1 if x==0 else x-1]=step('birch','west' if x==0 else 'east')
            light(x,2)
        for x in (1,5):vine(x,1)
        a[0,5,1:6]=block('bamboo_mosaic')
        a[1,5,1:6]=[flowers('bamboo'),prop('qhc_2x'),block('brewing_stand'),block('cake'),flowers('azure_bluet')]
        a[0,2:4,3]=prop('fangzhuo')
        a[1,3,3]=prop('qhc_2x')
        a[3,3,3]=block('bamboo_planks')
        light(3,3)
    elif i==2:
        eaves('spruce',0,4)
        a[4,2,1:6]=block('stripped_spruce_log',axis='x')
        posts(1,[1,5],'dark_oak')
        posts(4,[1,5],'dark_oak')
        a[3,1,1:6]=block('spruce_planks')
        a[3,2,3]=block('spruce_planks')
        light(3,2)
        a[3,0,3]=block('stripped_oak_log')
        display(3,3,0,'diamond_pickaxe',True)
        a[0,1,2:5]=oak
        for x,n in enumerate(('iron_axe','iron_pickaxe','iron_shovel'),2):display(x,0,1,n)
        a[0,4,2:5]=[block('anvil',facing='east'),block('smithing_table'),block('grindstone',face='floor',facing='north')]
        a[0,1,0]=a[0,1,6]=block('spruce_planks')
        a[1,1,0]=prop('luokuanga')
        a[1,1,6]=flowers('spruce_sapling')
    elif i==3:
        parasol(1,1,['red','orange','yellow','lime'])
        posts(3,[3,6])
        a[3,1:5,3:7]=thin
        a[4,2:4,3:6]=slab('oak')
        a[3,1:5,6]=step('spruce','west')
        a[3,1,5]=slab('spruce')
        light(5,1)
        a[0,1,2:7]=[barrel,oak,oak,timber,barrel]
        display(3,0,1,'bread')
        display(4,0,1,'cooked_chicken')
        a[1,1,2]=block('sea_pickle',pickles='3',waterlogged='false')
        a[1,1,5]=block('flower_pot')
        a[1,1,6]=timber
        a[1,0,6]=block('red_wall_banner',facing='north')
        a[0,2,2]=block('campfire',lit='true',facing='west')
        a[0,3,2]=prop('madai')
        a[0,3,4]=block('smoker',facing='north')
        a[0,3,5]=block('crafting_table')
        a[1,3,5]=prop('qhc_2x')
        a[0,3,7]=block('oak_fence_gate',facing='east')
        a[0,2,1]=block('grindstone',face='floor',facing='east')
        a[0,3,0]=slab('spruce')
    elif i==4:
        posts(2,[1,5])
        posts(6,[1,5])
        a[3,1:7,:]=thin
        for z,f in [(2,'south'),(5,'north')]:
            a[4,z]=step('dark_oak',f)
            a[4,z,1:6]=step('prismarine_brick',f)
        a[4,3:5,:]=block('dark_oak_planks')
        a[4,3:5,1:6]=block('waxed_oxidized_cut_copper')
        for x in (1,5):
            a[3,2:7,x]=block('dark_oak_planks')
        a[3,1,1]=slab('dark_oak')
        light(1,1)
        a[3,3,3]=block('dark_oak_planks')
        a[2,3,3]=block('bell',attachment='ceiling',facing='north')
        a[2,1,5]=block('red_wall_banner',facing='north')
        # A horizontal support behind the hanging wine sign.
        a[2,2,5]=block('dark_oak_planks')
        light(5,3)
        a[0,2,2:5]=block('spruce_planks')
        a[0,1,1:6]=thin
        for x in (1,3,5):a[0,0,x]=slab('spruce')
        for x in (2,4):display(x,0,1,'cooked_porkchop' if x==2 else 'cooked_rabbit')
        a[1,1,3]=block('flower_pot')
        a[0,3:6,1]=barrel
        a[1,4,1]=prop('jiutan')
        a[0,6,2:5]=barrel
        a[1,6,2:5]=[prop('jiutan'),block('decorated_pot'),prop('jiutan')]
    elif i==5:
        posts(1,[0,6],'oak')
        posts(4,[0,6],'oak')
        a[3,0:5]=flap('oak')
        a[3,0,0:7:6]=slab('oak')
        for x in (0,6):
            light(x,0)
            a[1:4,4,x]=leaf()
        for x,z in [(0,2),(1,3),(5,3),(6,2),(6,4),(0,4)]:
            a[4,z,x]=leaf('flowering_azalea' if z==3 else 'azalea')
        vine(1,1)
        vine(5,1)
        a[0,1,1:6]=block('stripped_oak_log')
        a[0,0,1:6]=slab('spruce')
        a[1,1,1:6]=[flowers('poppy'),flowers('fern'),prop('qhc_2x'),flowers('blue_orchid'),flowers('azalea_bush')]
        for x,item in zip((1,2,4,5),('poppy','fern','blue_orchid','azalea')):
            display(x,0,0,item)
        a[0:2,4,1:6]=barrel
        a[2,4,1:6]=[flowers(n) for n in ('dandelion','spruce_sapling','oxeye_daisy','bamboo','orange_tulip')]
    elif i==6:
        eaves('oak',0,4)
        posts(3,[1,4],'oak')
        a[3,1,1:5]=block('oak_planks')
        for x,k in zip((1,2,3),('honeycomb','sugar','honey_bottle')):
            a[2,1,x]=flap('spruce','top','south',True)
            display(x,2,1,k,True)
        light(4,1)
        a[0,1,0:5]=[barrel,oak,block('smooth_stone'),oak,barrel]
        a[1,1,0]=block('sea_pickle',waterlogged='false',pickles='4')
        a[1,1,4]=block('flower_pot')
        display(1,0,1,'cookie')
        display(3,0,1,'pumpkin_pie')
        a[0,3,2]=prop('huolu')
        a[0,3,3]=block('barrel')
        a[1,3,3]=prop('shuanpan')
        a[0,1:3,5]=block('oak_fence_gate',facing='east')
        a[0,0,0]=slab('oak')
    elif i==7:
        posts(4,[0,6])
        posts(1,[0,6])
        a[3,1:5,:]=flap('jungle')
        a[4,3,0:7:2]=slab('spruce')
        a[3,0,0:7:6]=slab('spruce')
        for x in (0,6):light(x,0)
        vine(1,2)
        vine(5,2)
        a[0,1,1:6]=[barrel,thin,thin,thin,barrel]
        for x,n in enumerate(('carrot','apple','sweet_berries'),2):display(x,0,1,n)
        a[1,1,1]=flowers('bamboo')
        a[1,1,5]=block('sea_pickle',pickles='4',waterlogged='false')
        a[0,4,1:6]=barrel
        a[1,4,1:6]=[block('melon'),block('pumpkin'),prop('madai'),block('pumpkin'),block('melon')]
        a[2,4,1]=a[2,4,5]=block('melon')
        a[0,0,0]=block('pumpkin')
        a[0,0,5]=prop('luokuanga')
    elif i==8:
        posts(2,[0,6])
        posts(6,[0,6])
        a[3,1:7,:]=flap('spruce')
        a[4,1:6,:]=block('spruce_planks')
        a[4,1:6,1:6:2]=block('white_wool')
        a[5,3:5,:]=slab('oak')
        a[3,1,1:6]=block('orange_wall_banner',facing='north')
        a[3,2,1:6]=block('spruce_planks')
        for x in (0,6):
            a[3,1,x]=slab('spruce')
            light(x,1)
        a[0,2,1:6]=slab('smooth_stone','top')
        for x in (1,3,5):a[0,0,x]=slab('jungle')
        display(2,0,2,'cod')
        display(4,0,2,'salmon')
        a[1,2,1]=block('flower_pot')
        a[0,4,0]=prop('luokuanga')
        a[1,2,5]=block('sea_pickle',pickles='2',waterlogged='false')
        a[0,6,1:6]=[block('water_cauldron',level='3'),block('smoker',facing='north'),block('smoker',facing='north'),barrel,block('campfire',lit='true',facing='south')]
        a[1,6,4]=prop('qhc_2x')
    elif i==9:
        parasol(1,1,['red','pink','red','pink'])
        posts(4,[3,7],'dark_oak')
        posts(1,[3,7],'dark_oak')
        a[3,0:5,3:]=flap('dark_oak')
        a[4,2:4,3:]=slab('mangrove')
        a[3,1,3:8]=block('mangrove_planks')
        a[2,0,3]=block('pink_wall_banner',facing='north')
        a[2,0,7]=block('cyan_wall_banner',facing='north')
        a[2,1,3]=a[2,1,7]=timber
        light(5,1)
        a[0,1,4:7]=oak
        for x,n in enumerate(('string','red_dye','cyan_dye'),4):display(x,0,1,n)
        a[0,4,4:7]=[block('loom',facing='north'),block('pink_wool'),block('cyan_wool')]
        a[1,4,5:7]=[block('white_wool'),block('red_wool')]
        a[0,2,0]=a[0,2,2]=prop('zhuyi')
    else:
        posts(1,[1,5],'dark_oak')
        a[3,:,:]=flap('dark_oak')
        a[4,1:4,:]=slab('spruce')
        a[3,1,1:6]=block('dark_oak_planks')
        a[3,0,1:6:4]=slab('dark_oak')
        light(1,0)
        light(5,0)
        a[:4,4,1:6]=barrel
        a[1:3,4,2:5]=block('bookshelf')
        a[1:3,4,3]=0
        a[1,4,3]=block('amethyst_cluster',facing='up')
        a[0,1,2:5]=oak
        a[1,1,2]=prop('bijia')
        a[1,1,4]=prop('qhc_2x')
        display(3,0,1,'writable_book')
        a[0,1,0]=block('lectern',facing='south')
        a[0,1,6]=prop('zhuyi')
    # Connect the thin canopy to every post, including its projecting lantern brackets.
    for z,x in np.argwhere(a[2]!=0):
        if g.name(a[2,z,x]).endswith('_fence') and g.name(a[3,z,x]).endswith('_trapdoor'):
            a[3,z,x]=block(g.name(a[2,z,x])[:-6]+'_planks')
    for z,x in np.argwhere(a[2]==block('lantern',hanging='true',waterlogged='false')):
        if g.name(a[3,z,x]).endswith('_slab'):
            a[3,z,x]=block(g.name(a[3,z,x])[:-5]+'_planks')
    # Trace a two-block-tall route from an exterior edge to the working aisle.
    open_cells={(z,x) for z,x in np.argwhere(~a[:2].any(axis=0))}
    reached={(z,x) for z,x in open_cells if x in (0,w-1) or z in (0,d-1)}
    pending=list(reached)
    while pending:
        z,x=pending.pop()
        for q in ((z-1,x),(z+1,x),(z,x-1),(z,x+1)):
            if q in open_cells and q not in reached:
                reached.add(q)
                pending.append(q)
    assert any((d//2,x) in reached for x in range(2,w-1)),name
    assert g.lamps(a)>0
    for y,z,x in np.argwhere(a==block('cave_vines',berries='true',age='25')):
        assert g.name(a[y+1,z,x]).endswith('_planks')
    assert not any(g.name(k)=='lantern' for k in a[0].flat)
    for x,y,z,k,wall in stock:
        assert a[y,z,x] and (z==0 or not a[y,z-1,x] if wall else not a[y+1,z,x]),(name,x,y,z)
    return a,stock

def floats(tag,*values):
    return g.listing(tag,5,len(values),struct.pack('>'+str(len(values))+'f',*values))

def showcases(a,goods,ox=0,oy=0,oz=0,turn=0):
    def world(x,y,z):
        _,d,w=a.shape
        assert turn in (0,90,180,270)
        for _ in range(turn//90):
            x,z=d-z,x
            w,d=d,w
        return ox+x,oy+y,oz+z
    # Match the turned block grid. Front-facing signs and sloped trays are purely decorative.
    out=[]
    for x,y,z,item,wall in goods:
        angle=0 if wall else -math.radians(65)
        c,s=math.cos(angle),math.sin(angle)
        shelf=.5 if palette[a[y,z,x]]['Properties'].get('type')=='bottom' else 1
        pos=world(x+.5,y+(.5 if wall else shelf+.205),z+(.002 if wall else .5))
        for kind,asset,size,u,v,depth in [
            ('block_display','birch_planks',(.84,.76,.05),-.42,-.38,.005),
            ('block_display','stripped_spruce_wood',(.72,.64,.02),-.36,-.32,.056),
            ('item_display',item,(.62,.62,.62),0,0,.103)]:
            tr=floats('translation',u,c*v-s*depth,s*v+c*depth)+floats('scale',*size)
            tr+=floats('left_rotation',math.sin(angle/2),0,0,math.cos(angle/2))+floats('right_rotation',0,0,0,1)
            ent=g.text('id','minecraft:'+kind)+g.listing('Pos',6,3,struct.pack('>ddd',*pos))
            ent+=floats('Rotation',180+turn,0)+g.field(10,'transformation',tr+b'\0')
            if kind=='item_display':
                ent+=g.text('item_display','fixed')+g.field(10,'item',g.text('id','minecraft:'+asset)+g.integer('count',1)+b'\0')
            else:
                ent+=g.field(10,'block_state',g.text('Name','minecraft:'+asset)+b'\0')
            out.append((pos,ent+b'\0'))
    # Give the raised parasols a coloured cloth edge without using functional beds.
    for y,z,x in np.argwhere(a[5:]!=0):
        y+=5
        n=g.name(a[y,z,x])
        if not n.endswith('_carpet'):continue
        cx,cy,cz=world(x+.5,y+.055,z+.5)
        pos=(cx-.5,cy,cz-.5)
        tr=floats('translation',0,0,0)+floats('scale',1,.22,1)
        tr+=floats('left_rotation',0,0,0,1)+floats('right_rotation',0,0,0,1)
        ent=g.text('id','minecraft:block_display')+g.listing('Pos',6,3,struct.pack('>ddd',*pos))
        ent+=g.field(10,'transformation',tr+b'\0')+g.field(10,'block_state',g.text('Name','minecraft:'+n.replace('_carpet','_wool'))+b'\0')
        out.append((pos,ent+b'\0'))
    return out

def export(key,a,displays):
    h,d,w=a.shape
    for (x,y,z),_ in displays:assert 0<=x<w and 0<=y<h and 0<=z<d
    file=OUT/(key+'-v2.litematic')
    g.nbt(PART/(key+'.nbt'),a,displays=displays)
    g.litematic(file,a,displays=displays)
    before=b.A
    try:
        b.A=OUT
        v,mask,names,pal=b.region(key)
        ids=np.array([block(k['Name'],**k.get('Properties',{})) for k in pal])
        crop=tuple(slice(int(ax.min()),int(ax.max())+1) for ax in np.nonzero(a))
        assert np.array_equal(ids[v],a[crop]),key
    finally:
        b.A=before
    return dict(key=key,size=[w,h,d],blocks=int(np.count_nonzero(a)),lamps=g.lamps(a),
                displays=len(displays),file=file.name)

def build():
    assert all((OUT/f'plans-{j}.png').is_file() for j in (1,2))
    index=[]
    # Two parallel viewing rows face north. The paved strips in front are kept clear.
    street=np.zeros((7,30,47),np.uint16)
    street[0]=block('grass_block')
    for edge in (6,21):
        street[0,edge-6:edge+1]=block('polished_andesite')
        street[0,edge-1:edge+1]=block('stone_bricks')
        street[0,edge-4:edge-2]=block('smooth_stone')
    displays=[]
    for i in range(1,11):
        a,goods=plan(i)
        h,d,w=a.shape
        key='stall%02d'%i
        row=export(key,a,showcases(a,goods))
        x=1+9*((i-1)%5)
        z=7 if i<=5 else 22
        assert not street[1:,z:z+d,x:x+w].any()
        street[1:1+h,z:z+d,x:x+w]=a
        street[0,z:z+d,x:x+w]=block('spruce_planks')
        displays.extend(showcases(a,goods,x,1,z))
        row.update(title=PLANS[i-1][0],references=PLANS[i-1][4],origin=[x,1,z],goods=[k[3] for k in goods])
        index.append(row)
        for dz in (0,3):
            street[1,z+dz,x-1]=block('fern' if dz else 'short_grass')
        street[1,z+d,x+w//2]=block('flowering_azalea')
    assert not street[1:,:7].any() and not street[1:,15:22].any()
    assert len(displays)==sum(t['displays'] for t in index)
    index.append(export('street',street,displays))
    (OUT/'manifest.json').write_text(json.dumps(index,ensure_ascii=False,indent=2),encoding='utf8')
    print(index[-1])

if __name__=='__main__':build()
