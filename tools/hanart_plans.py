"""Compile the supplied Chengxiao hall and seven matching, walkable compound plans.
Usage: python tools/hanart_plans.py <directory containing the original .litematic>.
Only the palette and positions are consumed. Never import block entities, items or commands.
"""
from pathlib import Path
import struct, sys, gzip, io, json, base64, math
from collections import defaultdict

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'src/main/resources/xianmen/plans'
PREVIEW=ROOT/'build/hanart'
PREVIEW.mkdir(exist_ok=True,parents=True)

def litematic(path):
    f=io.BytesIO(gzip.decompress(path.read_bytes()))
    def number(fmt):return struct.unpack('>'+fmt,f.read(struct.calcsize('>'+fmt)))[0]
    def string():return f.read(number('H')).decode('utf8')
    def tag(t):
        if t in range(1,7):return number('bhiqfd'[t-1])
        if t==8:return string()
        if t in (7,11,12):
            fmt={7:'B',11:'i',12:'Q'}[t]
            return [number(fmt) for _ in range(number('i'))]
        if t==9:
            element=number('B')
            return [tag(element) for _ in range(number('i'))]
        if t==10:
            a={}
            while (k:=number('B')):
                name=string()
                a[name]=tag(k)
            return a
        raise ValueError(t)
    assert number('B')==10
    string()
    regions=tag(10)['Regions']
    assert len(regions)==1
    r=next(iter(regions.values()))
    w,h,d=[abs(r['Size'][k]) for k in 'xyz']
    palette=[p['Name'].removeprefix('minecraft:')+''.join(' '+k+'='+v for k,v in p.get('Properties',{}).items()) for p in r['BlockStatePalette']]
    bits=max(2,(len(palette)-1).bit_length())
    words=list(r['BlockStates'])+[0]
    out={}
    for i in range(w*h*d):
        a,b=divmod(i*bits,64)
        name=palette[((words[a]>>b)|(words[a+1]<<(64-b)))&((1<<bits)-1)]
        if name not in ('air','cave_air','void_air'):
            out[i%w,i//(w*d),i//w%d]=name
    origin=[min(p[j] for p in out) for j in range(3)]
    return {(x-origin[0]-39,y-origin[1],z-origin[2]-35):name for (x,y,z),name in out.items()}

def mesh(space):
    # Greedy surface merging, with face order shared with Draft.surface.
    faces=bytearray()
    for axis in range(3):
        u,v=(axis+1)%3,(axis+2)%3
        for sign in (-1,1):
            planes=defaultdict(set)
            for pos in space:
                q=list(pos);q[axis]+=sign
                if tuple(q) not in space:planes[pos[axis]+int(sign>0)].add((pos[u],pos[v]))
            for depth,cells in sorted(planes.items()):
                for a,b in sorted(cells):
                    if (a,b) not in cells:continue
                    w=h=1
                    while (a+w,b) in cells:w+=1
                    while all((i,b+h) in cells for i in range(a,a+w)):h+=1
                    for i in range(a,a+w):
                        for j in range(b,b+h):cells.remove((i,j))
                    faces.append(axis*2+int(sign>0))
                    corners=[(a,b),(a+w,b),(a+w,b+h),(a,b+h)]
                    for i,j in (corners if sign>0 else reversed(corners)):
                        p=[0,0,0];p[axis]=depth;p[u]=i;p[v]=j;faces.extend(p)
    return faces

def scenery(key):
    def prop(x,y,z,model,facing='south',ns='hanart_mod'):
        put(x,y,z,'xianmen:garden_'+ns+'_'+model+' facing='+facing)
    # Eave strips are baked as part of each chunk, not per-frame entities.
    guide=cells.copy()
    for (x,y,z),b in guide.items():
        if b.startswith('decorated_pot'):prop(x,y,z,'qhc_2x')
        if b.startswith('lantern') and cells.get((x,y-1,z))=='andesite_wall':
            put(x,y,z,None);put(x,y-1,z,None);prop(x,y-2,z,'shidenga')
        if key!='chengxiao' and b in ('deepslate_tile_slab type=top','dark_prismarine_slab type=top'):
            if cells.get((x,y-1,z))!=RED:continue
            if all(guide.get((x+dx,y,z))==b for dx in (-1,1)) and abs(z)>=2:
                prop(x,y,z,'wapianaaa','south' if z>0 else 'north')
    if key=='chengxiao':
        pond={(x,z) for x in range(-30,31) for z in range(16,34)
              if 13<=abs(x)<=30 and (abs(x) in (13,30) or z in (16,33))}
        for x,z in sorted(pond):
            arms=[n+'=low' for dx,dz,n in ((1,0,'east'),(-1,0,'west'),(0,1,'south'),(0,-1,'north'))
                  if (x+dx,z+dz) in pond]
            assert len(arms)==2
            put(x,2,z,'andesite_wall up=true '+' '.join(arms))
        for side in (-1,1):
            prop(side*6,6,11,'zuoshizhi' if side<0 else 'youshizhi')
            prop(side*10,1,29,'aa','south','dda')
            prop(side*10,1,24,'shidenga')
            prop(side*11,1,32,'shitou_2','south','zhiwu_inf')
            prop(side*24,6,7,'ba','south','dda')
            prop(side*8,6,9,'sanyantongxuanding')
            prop(side*15,6,0,'pingfeng')
            for x,z in ((6,3),(12,3),(18,-5)):
                put(side*x,7,z,None)
                prop(side*x,6,z,'qhc_1')
            fill(side*12-1,6,-6,side*12+1,6,-6,WOOD)
            prop(side*12,7,-6,'guzheng' if side<0 else 'shenkan')
            prop(side*9,7,-1,'bijia')
            prop(side*9,7,1,'qhc_2x')
            for x in (7,15):
                for dx in (-1,0,1):prop(side*x+dx,10,-9,'wapianaaa')
        for (x,y,z),b in list(cells.items()):
            if b.startswith('andesite_wall') and y==6 and cells.get((x,8,z))==WHITE:
                fill(x,7,z,x,9,z,None)
                inner=z+1 if z<0 else z-1
                if (x,6,inner) not in cells:prop(x,6,inner,'shidenga')
    if key=='lingtian':
        for s in (-1,1):
            prop(s*15,1,-6,'luokuanga','east' if s<0 else 'west')
            prop(s*15,1,6,'madai')
            prop(s*15,1,9,'meihua','south','zhiwu_inf')
    if key=='shanmen':
        for side in (-1,1):
            prop(side*6,1,3,'zuoshizhi' if side<0 else 'youshizhi')
            prop(side*7,1,-3,'meihua','south','zhiwu_inf')
    if key=='dizi':
        prop(4,1,4,'ba','south','dda');prop(-4,1,4,'meihua','south','zhiwu_inf')
    if key=='biwu':
        for s in (-1,1):
            prop(13*s,1,-13,'songshu_1','south','zhiwu_inf')
            prop(13*s,1,13,'shitou_2','south','zhiwu_inf')
    if key=='cangku':
        prop(-5,2,5,'shuanpan');prop(5,2,5,'jiutan')
        for s in (-1,1):prop(s*6,1,6,'madai')
    if key=='cangjing':
        for s in (-1,1):
            prop(s*4,2,1,'bijia');prop(s*9,1,6,'meihua','south','zhiwu_inf')
    if key=='liandan':
        for s in (-1,1):prop(s*5,1,6,'sanyantongxuanding')
    if key=='lianqi':
        for s in (-1,1):prop(s*6,1,4,'huolu')
    if key=='kuangqu':
        for s in (-1,1):
            prop(s*4,1,6,'shitou_2','south','zhiwu_inf')
            prop(s*7,1,3,'madai')

def save(key):
    if not key.startswith("river_"):mountain(key)
    scenery(key)
    w=max(abs(x) for x,y,z in cells);d=max(abs(z) for x,y,z in cells)
    size=[2*w+1,max(y for x,y,z in cells)+1,2*d+1]
    space={(x+w,y,z+d):b for (x,y,z),b in cells.items()}
    assert min(y for x,y,z in space)==0 and max(size)<255 and len(space)<=50000
    pal=sorted(set(space.values()));index={b:i for i,b in enumerate(pal)}
    assert len(pal)<256
    blocks=bytearray()
    for x,y,z in sorted(space,key=lambda p:(p[1],p[2],p[0])):
        blocks.extend((x,y,z,index[space[x,y,z]]))
    surface=mesh(space)
    with (OUT/(key+'.gz')).open('wb') as raw,gzip.GzipFile(filename='',mode='wb',fileobj=raw,mtime=0) as f:
        f.write(bytes(size+[0]));f.write(struct.pack('>H',len(pal)))
        for b in pal:
            data=b.encode('ascii');f.write(struct.pack('>H',len(data))+data)
        f.write(struct.pack('>I',len(space)));f.write(blocks)
        f.write(struct.pack('>I',len(surface)));f.write(surface)
    (PREVIEW/(key+'.json')).write_text(json.dumps(dict(size=size,palette=pal,coords=base64.b64encode(blocks).decode())),'ascii')
    print(key,size,len(space),len(surface)//13,'faces')

def put(x,y,z,b):
    if b:cells[x,y,z]=b
    else:cells.pop((x,y,z),None)
def fill(x,y,z,X,Y,Z,b):
    for i in range(x,X+1):
        for j in range(y,Y+1):
            for k in range(z,Z+1):put(i,j,k,b)

WOOD='dark_oak_planks'
POST='stripped_mangrove_log'
RED='mangrove_planks'
INK='deepslate_tiles'
STONE='stone_bricks'
WHITE='smooth_quartz'
BASE='chiseled_stone_bricks'
GOLD='waxed_cut_copper'
JADE='dark_prismarine'
LAMP='lantern hanging=true'
LEAF='spruce_leaves persistent=true'
def lamp(x,y,z):
    put(x,y,z,BASE);put(x,y+1,z,'andesite_wall')
    put(x,y+2,z,'lantern')
def platform(w,d,inner='polished_andesite'):
    for x in range(-w,w+1):
        for z in range(-d,d+1):
            ring=min(w-abs(x),d-abs(z))
            put(x,0,z,(BASE if (x+z)%5==0 else STONE) if not ring else 'polished_diorite' if ring==1 else inner)
def roof(cx,cz,y,w,d,material=INK,trim=RED):
    # Swept hips: low eaves, stepped fillets, cheek ridges and lifted finials.
    tile='deepslate_tile' if material==INK else 'dark_prismarine'
    for x in range(-w,w+1):
        for z in range(-d,d+1):
            ex,ez=w-abs(x),d-abs(z)
            line=min(ex,ez)
            corner=max(0,3-max(ex,ez))
            up=(line+1)//2+max(0,corner-1)
            X,Z=cx+x,cz+z
            top=y+up
            if line==0:
                put(X,top-1,Z,trim)
                put(X,top,Z,tile+'_slab type=top')
            elif line%2==1:
                facing=('north' if z>0 else 'south') if ez<=ex else ('west' if x>0 else 'east')
                put(X,top,Z,tile+'_stairs facing='+facing)
                put(X,top-1,Z,material)
            else:put(X,top,Z,material)
            if ex==ez or (z==0 and ex>=d):
                put(X,top,Z,material);put(X,top+1,Z,'polished_blackstone_brick_slab' if line else GOLD)
                if not line:put(X,top+2,Z,'lightning_rod facing=up')
    ridge=max(0,w-d)
    for side in (-1,1):
        put(cx+side*ridge,y+(d+1)//2+1,cz,GOLD)
        put(cx+side*ridge,y+(d+1)//2+2,cz,'deepslate_tile_wall')
def post(x,y,z,h):
    put(x,y,z,BASE);fill(x,y+1,z,x,y+h-2,z,POST);put(x,y+h-1,z,GOLD);put(x,y+h,z,WOOD)
    for a,b in ((1,0),(-1,0),(0,1),(0,-1)):put(x+a,y+h-1,z+b,'dark_oak_slab type=top')
def lattice(facing,upper=False):
    return ('bamboo' if upper else 'acacia')+'_trapdoor open=true facing='+facing
def shell(w,d,h,base=0,wall='white_terracotta',tile=INK,open_front=False):
    for side in (-1,1):
        for x in range(-w,w+1):
            z=d*side
            if (side==1 and (open_front or abs(x)<=1)):continue
            for k in range(1,h):
                b=WOOD if k==1 else lattice('south' if side>0 else 'north',k==3) if k in (2,3) and abs(x)>1 else wall
                put(x,base+k,z,b)
        for z in range(-d,d+1):
            for k in range(1,h):
                put(side*w,base+k,z,WOOD if k==1 else lattice('east' if side>0 else 'west',k==3) if k in (2,3) and abs(z)<d-1 else wall)
        fill(-w-1,base+h,side*d,w+1,base+h,side*d,RED)
        fill(side*w,base+h,-d-1,side*w,base+h,d+1,WOOD)
        for x in (-w,-2,2,w):post(x,base+1,side*d,h-1)
        post(side*w,base+1,0,h-1)
        for z in (-d,d):
            put(side*(w-1),base+h,z+(1 if z>0 else -1),WOOD)
            put(side*(w-1),base+h-1,z+(1 if z>0 else -1),LAMP)
    fill(-1,base+h-1,d,1,base+h-1,d,JADE)
    roof(0,0,base+h+2,w+2,d+2,tile)
def tree(x,z,y=1):
    fill(x,y,z,x,y+3,z,'spruce_log')
    for k,r in ((2,2),(3,2),(4,1),(5,0)):
        for i in range(-r,r+1):
            for j in range(-r,r+1):
                if abs(i)+abs(j)<=r+1 and (i or j or k>=4):put(x+i,y+k,z+j,LEAF)

def main_hall():
    cells.update(litematic(Path(sys.argv[1])/'宗门大殿.litematic'))
    assert len(cells)==35536 and (0,5,0) in cells
    # Harmonise the double hip roof with HanArt's glazed dark ridges.
    for (x,y,z),b in list(cells.items()):
        if y>=14 and b.startswith('dark_prismarine') and (y<23 or y>34):
            put(x,y,z,b.replace('dark_prismarine_stairs','deepslate_tile_stairs').replace('dark_prismarine_slab','deepslate_tile_slab').replace('dark_prismarine','deepslate_tiles'))
        if b=='gold_block':put(x,y,z,GOLD)
    # Keep the throne dais undisturbed. Central seal desk and side counters.
    fill(-4,6,-3,4,9,4,None)
    put(0,6,-2,'lectern facing=south')
    for s in (-1,1):
        for z in (-5,0,5):
            fill(s*9,6,z-1,s*9,6,z+1,WOOD)
            put(s*9,7,z,'lantern')
            put(s*8,6,z,'dark_oak_stairs facing='+('east' if s>0 else 'west'))
        for x in (5,11,17,23):
            for z in (-10,5,9):
                put(s*x,10,z,WOOD);put(s*x,9,z,'chain');put(s*x,8,z,LAMP)
        for z in (-8,0,7):
            fill(s*20,6,z-1,s*20,8,z+1,'bookshelf')
            fill(s*20,9,z-1,s*20,9,z+1,'dark_oak_slab')
    # Central open gateway and name beam. Preserve five blocks of clear width.
    fill(-2,6,5,2,9,11,None)
    fill(-3,10,5,3,10,5,WOOD)
    fill(-1,9,4,1,9,4,WOOD)
    # Three-course, nine-wide plaque at the original copper motif.
    fill(-4,12,8,4,14,8,WOOD)
    for x in (-4,4):fill(x,12,8,x,14,8,GOLD)
    for y in (12,14):fill(-3,y,8,3,y,8,JADE)
    for (x,y,z),b in list(cells.items()):
        if b=='yellow_stained_glass' and 9<=y<=13:
            facing=('north' if z<0 else 'south') if z in (-19,3) else ('west' if x<0 else 'east')
            put(x,y,z,'glass' if y==11 else lattice(facing,y==13))
    for x in (-3,3):post(x,6,5,4)
    for z in range(14,19):
        for x in range(-2,3):
            fill(x,19-z,z,x,7,z,None)
            put(x,19-z,z,'mangrove_stairs facing=north')
    # Keep the two lotus ponds open. No guest wing or garden foundations.
    neighbours=((0,-1,0),(1,0,0),(-1,0,0),(0,0,1),(0,0,-1))
    for (x,y,z),b in list(cells.items()):
        if b.startswith('water') and any((x+i,y+j,z+k) not in cells for i,j,k in neighbours):
            put(x,y,z,STONE)
    for (x,y,z),b in list(cells.items()):
        if b=='lily_pad' and not cells.get((x,y-1,z),'').startswith('water'):put(x,y,z,None)
        if b.startswith('water'):
            assert all((x+i,y+j,z+k) in cells for i,j,k in neighbours)
    for x in range(-4,5):
        for z in range(17,20):put(x,0,z,RED if abs(x)<=2 else WHITE)
    # Terrace rail follows the actual stepped perimeter of the projection.
    rail={(x,z) for (x,y,z),b in cells.items() if y==6 and b in (WHITE,'chiseled_quartz_block') and (abs(x)==31 or z in (-29,13))}
    assert len(rail)==185
    for x,z in rail:
        sides=[name+'=low' for dx,dz,name in [(1,0,'east'),(-1,0,'west'),(0,1,'south'),(0,-1,'north')] if (x+dx,z+dz) in rail]
        put(x,6,z,'andesite_wall up=true '+' '.join(sides))
        for y in (7,8):
            if cells.get((x,y,z),'').startswith(('smooth_quartz_slab','quartz_pillar','chiseled_quartz_block')):put(x,y,z,None)
    for side in (-1,1):
        # Two reading alcoves and a row of framed hanging scrolls.
        for xx in (7,15):
            x=side*xx
            fill(x-2,6,-9,x+2,10,-9,WOOD)
            fill(x-1,7,-9,x+1,9,-9,'white_terracotta')
            fill(x-1,7,-8,x+1,9,-8,None)
            fill(x-2,10,-9,x+2,10,-9,JADE)
            for edge in (-2,2):
                fill(x+edge,7,-8,x+edge,9,-8,'bamboo_trapdoor open=true facing=south')
            fill(x-1,6,-7,x+1,6,-7,WOOD)
            put(x,7,-7,'lantern')
        for x,z in ((6,3),(12,3),(18,-5)):
            put(x*side,6,z,'blue_glazed_terracotta facing=south')
            put(x*side,7,z,'decorated_pot facing=south')
        for x,z,h in ((25,10,5),(26,9,6),(27,10,4),(27,8,5),(26,7,3)):
            bamboo(side*x,z,h,5)
        for z in (-24,-14,-4,6):
            put(side*30,6,z,'xianmen:garden_hanart_mod_shidenga facing=south')
    save('chengxiao')

def lodge():
    fill(6,0,20,18,0,30,STONE);fill(6,1,21,18,10,30,None)
    fill(8,0,22,16,0,26,'spruce_planks')
    for x in range(8,17):
        for z in range(22,27):
            if x not in (8,16) and z not in (22,26):continue
            if z==22 and abs(x-12)<=1:continue
            for y in range(1,4):put(x,y,z,POST if x in (8,16) or x in (10,14) else 'white_terracotta' if y!=2 else lattice('north' if z==22 else 'south'))
    fill(8,4,22,16,4,26,'spruce_planks')
    roof(12,24,5,5,3)
    for x in (13,14):fill(x,4,25,x,10,25,None)
    for x in (9,15):put(x,3,21,LAMP);put(x,4,21,WOOD)
    centered={(x-12,y,z-24):b for (x,y,z),b in cells.items()}
    cells.clear();cells.update(centered)
    fill(-1,2,2,1,3,2,'white_terracotta')
    for x in (-4,4):
        put(x,1,-3,'blue_glazed_terracotta');put(x,2,-3,'decorated_pot')
    save('dizi')

def gateway():
    # Side bays and tall central passage. Keep the central five blocks clear.
    fill(-11,0,-3,11,0,3,STONE)
    for side in (-1,1):
        for x in (3,9):
            for z in (-1,1):
                post(side*x,1,z,7 if x==3 else 5)
                put(side*x,2,z,WHITE)
        for z in (-1,1):
            fill(min(side*3,side*9),5,z,max(side*3,side*9),5,z,RED)
            fill(min(side*4,side*8),6,z,max(side*4,side*8),6,z,JADE)
            put(side*8,4,z, LAMP)
        roof(side*7,0,7,4,3,INK)
        for z in (-3,3):lamp(side*10,1,z)
    for z in (-1,1):
        fill(-4,7,z,4,7,z,RED);fill(-4,8,z,4,8,z,WOOD)
        fill(-2,6,z,2,6,z,JADE)
        for x in (-2,2):put(x,5,z,LAMP)
    roof(0,0,9,5,4,JADE)
    for side in (-1,1):
        for z in (-2,0,2):bamboo(11*side,z,5+z//2)
        for x in (5,6,7):put(side*x,4,1,'bamboo_trapdoor open=true facing=south')
    save('shanmen')

def bamboo(x,z,h,y=0):
    put(x,y,z,'podzol')
    for j in range(1,h+1):
        leaves='large' if j>=h-1 else 'small' if j==h-2 else 'none'
        put(x,y+j,z,'bamboo age=1 stage=1 leaves='+leaves)
def garden():
    # Four large open plots, accessible on both axes, with contained waterlogged channels.
    platform(17,14,STONE)
    for side in (-1,1):
        for end in (-1,1):
            for i in range(2,14):
                for j in range(2,12):
                    x,z=side*i,end*j
                    put(x,0,z,'dirt' if i!=7 else 'smooth_stone_slab waterlogged=true')
            for i in range(2,16):
                put(i*side,0,12*end,'polished_andesite')
                put(i*side,1,14*end,'acacia_fence east=true west=true')
            for i in range(2,14):put(17*side,1,end*i,'acacia_fence north=true south=true')
            for i in (2,13):lamp(side*i,1,end*13)
            for i,j,h in ((16,13,5),(16,11,4),(15,12,6),(16,9,3)):
                bamboo(side*i,end*j,h)
        # Covered seed benches at the ends of the cross path.
        for z in (-3,3):
            post(15*side,1,z,3)
            put(side*14,3,z,LAMP);put(side*14,4,z,WOOD)
        fill(side*16,1,-2,side*16,1,2,WOOD)
        put(side*16,2,0,'barrel facing=up')
        put(side*16,2,2,'potted_bamboo')
        put(side*16,2,-2,'potted_fern')
        roof(side*15,0,5,2,4,JADE)
    put(0,1,-2,'composter')
    assert sum(b=='dirt' for b in cells.values())==440
    save('lingtian')

def mine():
    platform(9,8,'andesite')
    for x in range(-8,9):
        for z in range(-7,0):
            h=round((1-abs(z+5)/5)*(4+2*math.cos(x*.9)+1.5*math.sin(z+x)))
            if abs(x)<=2 and z>=-6:continue
            for y in range(1,h+1):put(x,y,z,('tuff','stone','andesite','cobbled_deepslate','mossy_cobblestone')[(x*3+z+y)%5])
    for x in (-3,3):
        post(x,1,-2,4);post(x,1,-6,4)
        fill(x,5,-6,x,5,-1,'spruce_log axis=z')
        for z in (-1,-5):put(x,4,z,LAMP)
    fill(-3,5,-2,3,5,-2,'spruce_log axis=x')
    fill(-3,5,-6,3,5,-6,'spruce_log axis=x')
    fill(-2,1,-7,2,4,-7,'deepslate_bricks')
    roof(0,-4,6,5,3,INK)
    for x in (-1,1):
        for z in range(-6,6):put(x,1,z,'rail shape=north_south')
    put(0,1,-2,'stonecutter facing=south')
    for x in (-7,-5):
        fill(x,1,1,x,7,1,'spruce_log');put(x,8,1,GOLD)
    fill(-8,7,1,-3,7,1,'spruce_log axis=x');fill(-3,4,1,-3,6,1,'chain')
    put(-3,3,1,'barrel facing=up')
    for x,z in ((4,1),(5,1),(6,2),(5,3),(4,2)):
        put(x,1,z,'barrel facing=south')
    put(5,2,1,'blast_furnace facing=south');put(4,2,1,'lantern')
    for x in (-6,6):lamp(x,1,6)
    for side in (-1,1):
        for i in range(3):bamboo(side*8,4+i,3+i)
    fill(-1,2,-7,1,3,-7,'polished_diorite')
    save('kuangqu')

def warehouse():
    platform(9,7,'spruce_planks')
    shell(6,4,5,open_front=True)
    for x in (-5,-4,-3,-1,0,1,3,4,5):
        fill(x,1,-3,x,3,-3,'barrel facing=south')
    for s in (-1,1):
        for z in range(-1,4):
            for x in (4,5):fill(x*s,1,z,x*s,1+(z%2),z,'barrel facing='+('west' if s>0 else 'east'))
        for x in (2,3):put(s*x,1,-1,'chest facing=south')
        lamp(7*s,1,5)
        put(5*s,1,5,'crafting_table')
        for z in (-4,0,4):put(7*s,1,z,'composter')
    put(0,1,-2,'barrel facing=south')
    for side in (-1,1):
        for i in range(3):bamboo(8*side,-2+i,3+i)
        put(side*4,1,5,WOOD);put(side*4,2,5,'decorated_pot')
    save('cangku')

def workshop(forge):
    w=7 if forge else 6
    platform(w+3,8,'polished_andesite' if forge else 'birch_planks')
    shell(w,5,5,wall='mud_bricks' if forge else 'white_terracotta',tile=INK if forge else JADE,open_front=forge)
    for x in (-1,0,1):
        for z in (-1,0,1):put(x,0,z,STONE if (x+z)%2==0 else 'cobblestone')
    put(0,0,0,'smithing_table' if forge else 'furnace facing=south')
    put(0,1,0,'xianmen_workshop:smith_core' if forge else 'xianmen_workshop:alchemy_core')
    for s in (-1,1):
        for x in range(2,w):
            put(x*s,1,-4,'barrel facing=south' if x%2 else WOOD)
            put(x*s,2,-4,'lantern' if x==w-1 else ('blast_furnace facing=south' if forge else 'potted_azalea_bush'))
        lamp(s*(w+1),1,6)
        for z in (-2,2):
            if forge:
                put(s*5,1,z,'anvil facing=east' if z==2 else 'water_cauldron level=3')
            else:
                put(s*4,1,z,'bookshelf');put(s*4,2,z,'brewing_stand')
                put(s*5,1,z,'moss_block');put(s*5,2,z,'flowering_azalea')
    if forge:
        for x in (-5,5):
            fill(x,1,-3,x,11,-3,'deepslate_bricks')
            put(x,1,-2,'blast_furnace facing=south')
            put(x,12,-3,'campfire lit=true')
            put(x,13,-3,'iron_bars')
        fill(-2,1,-4,2,2,-4,'polished_blackstone_bricks')
        put(0,1,-3,'magma_block');put(0,2,-3,'iron_bars east=true west=true')
    else:
        for x in (-8,8):tree(x,-4)
        fill(-1,1,-4,1,1,-4,WOOD);put(0,2,-4,'water_cauldron level=3')
        for s in (-1,1):put(s,2,-4,'flower_pot')
    for side in (-1,1):
        for j in (0,1,2):bamboo((w+2)*side,j,4+j)
        fill(3*side,1,3,3*side,1,4,WOOD)
        put(3*side,2,4,'decorated_pot' if not forge else 'lantern')
    save('lianqi' if forge else 'liandan')

def library():
    platform(10,10,'spruce_planks')
    # Open galleries between pillars and rice-paper lattices.
    shell(7,7,5)
    fill(-6,6,-6,6,6,6,WOOD)
    # Remove the centre of the lower roof so the upper storey is usable.
    fill(-5,7,-5,5,14,5,None)
    shell(5,5,5,base=6,tile=JADE)
    for s in (-1,1):
        for z in (-5,-3,0,3,5):
            fill(s*6,1,z,s*6,4,z,'bookshelf')
            fill(s*5,1,z,s*5,3,z,'bookshelf')
        for z in range(-4,4):
            put(s*4,7,z,'bookshelf');put(s*4,8,z,'bookshelf')
        for x in (2,3,4,5):fill(s*x,1,-6,s*x,4,-6,'bookshelf')
        lamp(s*8,1,8)
        put(s*3,1,2,'lectern facing=south')
        put(s*3,1,3,'dark_oak_stairs facing=south')
        put(s*3,7,1,'lectern facing=south')
    for i in range(6):
        z=1-i
        for x in (2,3):
            fill(x,i+1,z,x,9,z,None)
            put(x,i+1,z,'spruce_stairs facing=north')
    put(0,1,-2,'lectern facing=south')
    put(0,7,0,'enchanting_table')
    for x in (-1,1):put(x,2,-6,'lantern');put(x,1,-6,WOOD)
    # A roof lantern and tall central fleuron over the upper stack room.
    put(0,17,0,'waxed_cut_copper');put(0,18,0,'ochre_froglight');put(0,19,0,JADE);put(0,20,0,'lightning_rod facing=up')
    for side in (-1,1):
        for i in range(4):bamboo(side*9,i-1,4+i)
        fill(4*side,1,1,4*side,1,3,WOOD)
        put(4*side,2,3,'lantern')
    save('cangjing')

def arena():
    platform(14,14,STONE)
    for x in range(-12,13):
        for z in range(-12,13):
            r=math.hypot(x,z)
            if r>12.4:continue
            b='polished_andesite'
            if r<6:
                dark=(x<0) if x*x+(abs(z)-3)**2>9 else z>0
                if x==0 and abs(z)==3:dark=not dark
                b='polished_blackstone' if dark else WHITE
            elif r<6.7 or 10.7<r<11.5:b=GOLD
            elif r>=11.5:b=JADE
            put(x,1,z,b)
    for turn in range(4):
        def rot(x,z):
            for _ in range(turn):x,z=-z,x
            return x,z
        for a in range(-3,4):
            x,z=rot(a,13);put(x,1,z,'stone_brick_stairs facing='+['north','east','south','west'][turn])
        for p in range(-2,3):
            for j in range(3):
                if j==1 and not p:continue
                x,z=rot(p,8+j);put(x,1,z,INK)
        x,z=rot(10,10)
        for i in (-2,2):
            for j in (-2,2):post(x+i,1,z+j,4)
        fill(x-2,5,z-2,x+2,5,z+2,WOOD)
        roof(x,z,6,3,3,INK)
        put(x,1,z,'note_block');put(x,4,z,LAMP)
        for p in (-5,5):
            x,z=rot(p,12);lamp(x,1,z)
    for side in (-1,1):
        for end in (-1,1):
            for i in (8,9,10):bamboo(side*14,end*i,4+i%3)
            put(side*10,1,end*12,WHITE);put(side*10,2,end*12,'decorated_pot')
    save('biwu')

# Mountain courtyard silhouettes. Keep functional blocks, layout anchors and movement lanes.
def mountain(key):
    # Slender three-step brackets below long eaves, slate field and copper tile caps.
    for p,b in list(cells.items()):
        x,y,z=p
        if y>=4 and b.startswith('dark_prismarine') and key!='biwu':
            cells[p]=b.replace('dark_prismarine_slab','deepslate_tile_slab').replace('dark_prismarine_stairs','deepslate_tile_stairs').replace('dark_prismarine','deepslate_tiles')
        if b==POST and y>1:cells[p]='stripped_spruce_log'
        if b==RED and y>=4:cells[p]='dark_oak_planks'
    if key=='chengxiao':
        # Upper gallery lantern bays and paired square belvederes surveying the pools.
        for s in (-1,1):
            for z in (-21,-13,-5,3):
                for y in (7,8,9):put(s*28,y,z,POST)
                for i in range(-2,3):
                    put(s*28,10,z+i,WOOD)
                    put(s*29,10,z+i,'dark_oak_slab type=top')
                put(s*29,9,z,LAMP)
            for z in (10,):
                x=32*s
                fill(x-4,5,z-4,x+4,5,z+4,STONE)
                for i in (-3,3):
                    for j in (-3,3):
                        post(x+i,6,z+j,5)
                        put(x+i,9,z+j//2,LAMP);put(x+i,10,z+j//2,WOOD)
                roof(x,z,12,5,5)
                for i in range(-2,3):
                    put(x+s*3,6,z+i,'dark_oak_fence north=true south=true')
                    put(x+i,6,z+3,'dark_oak_fence east=true west=true')
                fill(x-1,6,z,x+1,6,z,WOOD);put(x,7,z,'lantern')
        for (x,y,z),b in list(cells.items()):
            if b=='red_concrete' and y>14:put(x,y,z,'dark_oak_wood')
            if y>13 and b.startswith('deepslate_tile_slab') and abs(x)>3 and not (x%3):
                if (x,y-1,z) not in cells:put(x,y-1,z,'dark_oak_slab type=top')
    if key in ('lianqi','liandan','cangku','dizi','cangjing'):
        width={'lianqi':7,'liandan':6,'cangku':6,'dizi':4,'cangjing':7}[key]
        front={'lianqi':6,'liandan':6,'cangku':5,'dizi':3,'cangjing':8}[key]
        for s in (-1,1):
            for x in (2,width-1):
                for step in (0,1):
                    for a in range(-step,step+1):
                        put(s*x+a,(3 if key=='dizi' else 4)+step,front,'dark_oak_stairs half=top facing=north' if a else WOOD)
            if key!='dizi':
                for z in (-front+1,0,front-1):
                    for a in (-1,1):put(s*(width+1),5,z+a,'dark_oak_slab type=top')
                    put(s*(width+1),5,z,WOOD)
                    put(s*(width+1),4,z,LAMP)
        if key=='dizi':
            # Enclosed sleeping bays, clear entry from the front path.
            fill(-1,1,2,1,3,2,None)
            for side in (-1,1):
                put(side*3,1,0,'red_bed facing=north part=foot')
                put(side*3,1,-1,'red_bed facing=north part=head')
                put(side*3,1,1,'barrel facing=up')
        if key=='cangku':
            for i in (-5,-2,2,5):
                fill(i,4,4,i,5,4,WOOD);put(i,3,4,LAMP)
            roof(0,4,6,5,2)
        if key=='liandan':
            roof(0,0,11,3,3,JADE)
            fill(-1,10,-1,1,10,1,'ochre_froglight')
        if key=='lianqi':
            for x in (-5,5):
                for y in (9,11):fill(x-1,y,-4,x+1,y,-2,'polished_blackstone_brick_slab')
                fill(x,9,-3,x,11,-3,'deepslate_bricks')
        if key=='cangjing':
            fill(-3,14,-3,3,20,3,None)
            shell(3,3,4,base=13)
            fill(0,21,0,0,23,0,'deepslate_tile_wall')
            put(0,24,0,GOLD);put(0,25,0,'lightning_rod')
    if key=='lingtian':
        # An open moon gate on each end. All 440 sowing cells stay available.
        for s in (-1,1):
            for x in (-3,3):post(x,1,s*13,4)
            fill(-3,5,s*13,3,5,s*13,WOOD)
            for x in (-2,2):put(x,4,s*13,LAMP)
            roof(0,s*13,6,4,1)
        assert sum(b=='dirt' for b in cells.values())==440
    if key=='kuangqu':
        for x in (3,7):post(x,1,1,4)
        fill(3,5,1,7,5,1,WOOD)
        roof(5,1,6,4,3)
        put(5,4,1,LAMP)
    if key=='biwu':
        for x in (-6,6):
            fill(x,1,-13,x,7,-13,POST);put(x,8,-13,GOLD)
            for j in range(2):fill(x+j,3+j,-12,x+j,6,-12,'red_wool' if x<0 else 'cyan_wool')
    if key=='shanmen':
        # A second narrower roof and phoenix tail under the ridge.
        for s in (-1,1):
            fill(3*s,9,-1,3*s,12,1,POST)
            put(3*s,11,2,LAMP)
        fill(-3,12,-2,3,12,2,WOOD)
        roof(0,0,13,4,3)
        for i in (-3,3):
            fill(i,1,-3,i,4,-3,'stripped_dark_oak_log')
            put(i,5,-3,'lantern')
    for (x,y,z),b in list(cells.items()):
        if y>4 and b.startswith('dark_prismarine_') and b.split('_')[2][:4] in ('slab','stai'):
            put(x,y,z,b.replace('dark_prismarine','deepslate_tile'))
def town():
    # The riverside town uses the same palette/mesh writer as the placeable plans.
    def room(w,d,h,level=0,open_front=False):
        fill(-w-1,level,-d-1,w+1,level,d+1,'spruce_planks')
        shell(w,d,h,level,'white_concrete',INK,open_front)
        for s in (-1,1):
            for n in range(-w+1,w,4):
                put(n,level+h-1,s*(d+1),LAMP)
                put(n,level+h,s*(d+1),WOOD)
    def double(w,d):
        room(w,d,6)
        fill(-w+1,7,-d+1,w-1,16,d-1,None)
        room(w-2,d-2,5,level=7)
        for x in (-w+1,w-1):
            for z in range(-d+1,d):put(x,8,z,'dark_oak_fence north=true south=true')
        for i in range(7):
            for x in (2,3):
                fill(x,1+i,3-i,x,10,3-i,None)
                put(x,1+i,3-i,'spruce_stairs facing=north')
    def bed(x,y,z):
        put(x,y,z,'red_bed facing=north part=foot')
        put(x,y,z-1,'red_bed facing=north part=head')
        put(x-1,y,z-1,'barrel facing=up')
    def store(key):
        save('river_'+key);cells.clear()
    cells.clear()
    # Five diminishing lantern storeys, in the proportions of the cliff tower study.
    platform(11,11,'polished_andesite')
    for tier in range(5):
        w=8-tier
        y=8*tier
        if tier:
            fill(-w-1,y,-w-1,w+1,y+6,w+1,None)
            fill(-w-1,y,-w-1,w+1,y,w+1,WOOD)
        shell(w,w,5,y,'white_concrete')
        for x in range(-w+1,w,2):
            if abs(x)<2:continue
            for s in (-1,1):
                put(x,y+3,s*w,'ochre_froglight')
                put(x,y+3,s*(w+1),lattice('south' if s>0 else 'north',True))
        for i in (-1,1):
            for j in (-1,1):
                put(i*(w+1),y+4,j*w,LAMP);put(i*(w+1),y+5,j*w,WOOD)
        if tier<4:
            for i in range(8):
                put(-2,y+1+i,0,WOOD);put(-2,y+1+i,1,'ladder facing=south')
            fill(-2,y+8,1,-2,y+9,1,None)
    for y in (8,16,24,32):
        put(-2,y,0,WOOD);put(-2,y,1,'ladder facing=south')
    for y in range(43,50):put(0,y,0,GOLD if y%2==0 else 'deepslate_tile_wall')
    put(0,50,0,'lightning_rod')
    put(0,1,-3,'enchanting_table')
    store('pagoda')
    # On-axis magistrate court, rear screens, hearing desk and flanking archives.
    platform(18,13);double(14,9)
    for s in (-1,1):
        for x in (5,9,13):
            post(s*x,1,10,5)
            put(s*x,5,11,LAMP);put(s*x,6,11,WOOD)
        fill(s*12,1,-8,s*12,4,0,'bookshelf')
        for z in (-5,-1,3):
            fill(s*6,1,z,s*6,5,z,POST);put(s*6,4,z+1,LAMP);put(s*6,5,z+1,WOOD)
        fill(s*4,1,-8,s*4,5,-8,POST);lamp(s*14,1,12)
    fill(-4,1,-5,4,1,-5,WOOD);fill(-3,1,-8,3,5,-8,'red_wool')
    fill(-1,3,-7,1,3,-7,GOLD);put(0,2,-5,'lectern facing=south')
    fill(-1,1,-4,1,1,10,'red_carpet')
    put(-4,2,-5,'lantern');put(4,2,-5,'lantern')
    store('court')
    # Inn with six dining tables, kitchen and rooms reached by the stair.
    platform(13,11);double(10,8)
    for x in (-7,-3,7):
        for z in (-2,3):
            put(x,1,z,WOOD);put(x,2,z,'flower_pot' if z>0 else 'lantern')
            for dx in (-1,1):put(x+dx,1,z,'spruce_stairs facing='+('east' if dx==1 else 'west'))
    fill(-9,1,-5,0,1,-5,WOOD)
    for x in (-7,-5,-3,-1):
        put(x,1,-7,'smoker facing=south');put(x,2,-5,'brewing_stand')
        bed(x,8,-3)
    put(-2,1,-6,'barrel facing=up')
    for x in (-8,8):
        post(x,1,9,5);lamp(x,1,11)
    store('inn')
    platform(11,10);room(8,6,5,open_front=True)
    for x in (-5,5):
        fill(x-1,1,-5,x+1,10,-3,'deepslate_bricks')
        put(x,11,-4,'campfire');put(x,12,-4,'iron_bars')
        put(x,1,-3,'blast_furnace facing=south')
        put(x,1,2,'anvil');put(x,1,4,'water_cauldron level=3')
        put(x,2,-3,'blast_furnace facing=south')
    fill(-2,1,-4,2,1,-4,WOOD)
    put(0,1,-4,'smithing_table');put(-2,2,-4,'lantern')
    put(2,2,-4,'grindstone facing=south')
    store('smith')
    platform(15,15);room(9,6,6)
    for s in (-1,1):
        for x in range(-15,16):
            if s==1 and abs(x)<3:continue
            fill(x,1,s*15,x,3,s*15,'white_concrete')
            put(x,4,s*15,'deepslate_tile_slab')
        fill(s*15,1,-15,s*15,3,15,'white_concrete')
        fill(s*15,4,-15,s*15,4,15,'deepslate_tile_slab')
        for z in (-10,0,9):tree(s*12,z)
        bed(s*6,1,-3);post(s*3,1,14,4)
        put(s*3,3,13,LAMP);put(s*3,4,13,WOOD)
        fill(min(s*6,s*10),0,9,max(s*6,s*10),0,12,'water level=0')
        put(s*8,1,11,'lily_pad')
    fill(-3,5,14,3,5,14,WOOD);roof(0,14,6,4,1)
    fill(-2,1,0,2,1,0,WOOD);put(0,2,0,'decorated_pot')
    store('villa')
    for k in range(3):
        platform(7,6)
        room(5,4,4)
        bed(-3,1,-2)
        put(3,1,-3,'crafting_table');put(4,1,-3,'furnace facing=south')
        put(2,1,1,('cartography_table','loom','fletching_table')[k])
        put(-3,1,1,WOOD);put(-3,2,1,'lantern')
        if k==0:
            fill(3,2,-3,3,8,-3,'stone_bricks');put(3,9,-3,'campfire')
        if k==1:
            for x in (-4,4):
                put(x,1,5,'moss_block');put(x,2,5,'flowering_azalea')
        if k==2:
            for x in (-4,4):put(x,1,5,'barrel facing=up')
            roof(0,4,5,4,2)
        store('house'+str(k))
    for i in range(2):
        platform(4,3)
        for x in (-3,3):
            for z in (-2,2):post(x,1,z,3)
        for x in range(-4,5):
            fill(x,4,-3,x,4,3,('red_wool' if i==0 else 'cyan_wool') if x%2 else 'white_wool')
            for z in (-3,3):put(x,3,z,'spruce_trapdoor half=top')
        fill(-3,1,1,3,1,1,WOOD)
        for x in (-2,0,2):put(x,2,1,'decorated_pot' if i==0 else 'potted_bamboo')
        put(-3,1,-1,'barrel facing=south')
        store('market'+str(i))
    # Gatehouses, each with a through passage. Ground at Y=0 is the top of the rampart.
    for w,name in ((5,'watch'),(8,'gate')):
        platform(w,5,WOOD)
        shell(w-2,3,4)
        fill(-1,1,-3,1,3,-3,None)
        for s in (-1,1):
            for t in (-1,1):post(s*(w-1),1,t*4,4)
        if name=='gate':
            fill(-3,6,-1,3,9,1,WOOD)
            roof(0,0,9,5,3)
        store(name)

cells={}
for builder in (main_hall,lodge,gateway,garden,mine,warehouse,lambda:workshop(False),lambda:workshop(True),library,arena):
    cells.clear();builder()


town()
