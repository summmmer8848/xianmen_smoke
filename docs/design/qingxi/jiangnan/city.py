"""Build from the current ModMind documents, from the project root."""
from pathlib import Path
import sys,json,hashlib,functools,collections,os
D=Path(__file__).resolve().parent
sys.path.insert(0,str(Path('docs/design/qingxi').resolve()))
import plates as src,shops,game as g,flat_save as fs,numpy as np
from preview import palette,block as B
from game import name as N
O=Path(os.environ.get('QINGXI_OUTPUT',D/'output'))
O.mkdir(exist_ok=True,parents=True)
meta=json.loads((D/'models.json').read_text('utf8'))
def dump(f,value):
    (O/f).write_text(json.dumps(value,ensure_ascii=False,indent=1,default=int),'utf8')
def doc(k):return Path('structures')/(meta[k]['id']+'.modmind.json')
def digest(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def read(k):
    f=doc(k);b=f.read_bytes();data=json.loads(b)
    assert data['id']==meta[k]['id'];v=data['build'];w,h,d=v['size']
    a=np.zeros((h,d,w),np.uint16)
    lut=np.array([B(s['Name'],**s.get('Properties',{})) for s in v['palette']],np.uint16)
    for cell in v['blocks']:
        x,y,z=cell['pos'];a[y,z,x]=lut[cell['state']]
    meta[k].update(revision=data['revision'],name=data['name'],sha256=hashlib.sha256(b).hexdigest(),size=v['size'],blocks=len(v['blocks']))
    return a
models={k:read(k) for k in meta}
def verify_live():
    for k in meta: assert digest(doc(k))==meta[k]['sha256'],'文档在生成过程中更改，请重新生成 '+k
@functools.lru_cache(None)
def oriented(k,t):
    s=palette[k]
    if s['Name'].startswith('minecraft:'):return g.oriented(s,t)
    p=s['Properties'].copy()
    if p.get('facing') in g.dirs:p['facing']=g.dirs[(g.dirs.index(p['facing'])+t//90)%4]
    return B(s['Name'],**p)
@functools.lru_cache(None)
def model(k,t=0):
    a=models[k]
    if not t:return a
    lut=np.zeros(len(palette),np.uint16)
    for j in np.unique(a):lut[j]=oriented(j,t)
    return np.rot90(lut[a],-t//90,axes=(1,2))
L=224;Y=18
city=np.zeros((124,448,448),np.uint16)
Z,X=np.mgrid[-L:L,-L:L]
road=np.zeros(X.shape,np.uint8);edge=np.zeros_like(road);occupied=road.astype(bool)
bank=((abs(X-132)<=11)&(Z<=144))|((X>=121)&(abs(Z-144)<=11))
flat=B('grass_block',snowy='false')
city[:Y-2]=B('stone');city[Y-2:Y]=B('dirt');city[Y]=flat
city[Y-5,bank]=B('gravel')
water=B('water',level='0')
city[Y-4:Y-1,bank]=water
city[Y-1:Y+1,bank]=0
curb=(np.roll(bank,1,0)|np.roll(bank,-1,0)|np.roll(bank,1,1)|np.roll(bank,-1,1))&~bank
city[Y-4:Y+1,curb]=B('stone_bricks')
def box(x,z,w,d):
    assert -L<=x<x+w<=L and -L<=z<z+d<=L,(x,z,w,d)
    return (slice(z+L,z+d+L),slice(x+L,x+w+L))
# The road network is reserved before lots. Clear widths are 9, 5, 3; the two border lanes are inside.
segments=[]
def strip(x,z,X1,Z1,width):
    assert x==X1 or z==Z1
    r=width//2
    s=box(x-r if x==X1 else x,z-r if z==Z1 else z,X1-x+(width if x==X1 else 1),Z1-z+(width if z==Z1 else 1))
    dist=abs((X[s]-x) if x==X1 else (Z[s]-z))
    pri=np.where(dist==r,1,2)
    edge[s]=np.maximum(edge[s],pri)
    road[s]=np.maximum(road[s],width)
    segments.append([x,z,X1,Z1,width])
strip(0,-96,0,223,9)
strip(-224,9,223,9,9)
for x,a,b in [(-204,-192,-6),(-204,24,193),(-71,-192,9),(-83,97,193),(-90,9,76),(104,-156,12),(104,47,193),(153,-192,124),(202,-192,-4),(202,22,124),(181,124,159),(202,159,193),(-17,188,193),(17,188,193),(-51,-192,-91),(51,-192,-91),(51,76,193),(-111,-103,9),(46,-91,-47),(52,-47,9),(76,9,12),(76,49,76)]:
    strip(x,a,x,b,5)
for z,a,b in [(-192,-204,-51),(-192,51,86),(-192,153,202),(-103,-204,-51),(-103,51,202),(-91,-71,-51),(-95,-51,51),(-91,51,104),(-38,-71,0),(-47,0,104),(-31,-204,-71),(76,-204,-90),(76,0,202),(97,-83,0),(193,-204,-17),(188,-17,17),(193,17,204),(124,153,202),(160,104,202),(131,51,104),(-48,153,202),(-141,51,104),(168,-83,-28),(162,24,51),(53,76,104)]:
    strip(a,z,b,z,5)
for x in (-51,51):strip(x,-95,x,-91,5)
strip(104,-156,117,-156,3)
strip(86,-192,86,-141,3)
strip(86,-156,104,-156,3)
strip(-42,-211,42,-211,3)
for x in [-42,42]:
    strip(x,-211,x,-192,3)
    strip(min(x,x//42*51),-192,max(x,x//42*51),-192,5)
strip(-198,-6,-198,24,3)
for z in [-6,24]:strip(-204,z,-198,z,5)
# Quays end before each bridge's sloping deck.
for x in (117,147):
    for a,b in [(-190,-111),(-95,1),(17,68),(84,121)]:
        strip(x,a,x,b,3)
        for z in [a,b]:strip(min(x,104 if x==117 else 153),z,max(x,104 if x==117 else 153),z,3)
strip(-127,40,-90,40,5)
strip(-127,9,-127,76,5)
strip(104,12,104,47,3)
strip(75,12,75,49,3)
strip(104,128,120,128,3);
# The cloister bridge has longer landings than the open bridges.
for x in (104,153):
    for z in (-2,14):
        strip(x-5,z,x+6,z,3)
    strip(x-5 if x==104 else x+6,-2,x-5 if x==104 else x+6,14,3)
road[bank]=0;edge[bank]=0
primary=road.copy()
original=occupied.copy()
# Axis stonework and cross-street borders.
def pave():
    core=road>0
    city[Y,core]=B('smooth_stone')
    city[Y,core&(edge==1)]=B('polished_deepslate')
    city[Y,core&(edge==2)&((X%12==0)&(Z%12==0))]=B('chiseled_stone_bricks')
pave()
lots=[];displays=[];used=collections.Counter()
def put(key,x,z,t=0,kind='house',y=None,register=True):
    k=str(key);a=model(k,t);h,d,w=a.shape
    if y is None:y=Y-meta[k]['base']
    s=box(x,z,w,d)
    if kind=='house':
        a=a.copy()
        base=Y-y
        # Roof overhangs may extend above streets. The public surface and its headroom stay clear.
        lane=primary[s]>0
        if lane.any():
            for j in range(base,base+4):
                vals=[N(i) for i in np.unique(a[j,lane]) if i and N(i) not in ('grass_block','short_grass','fern','poppy')]
                assert not vals,('lane',k,j,vals,x,z)
                a[j,lane]=0
        assert not (bank[s]&a.any(0)).any(),('water',k,x,z)
        assert not (occupied[s]&a.any(0)).any(),('overlap',k,x,z)
    if kind in ('well','stall','tree','lamp','planter'):
        assert not bank[s].any(),('water',k,x,z)
        assert not occupied[s].any(),('overlap',k,x,z)
        assert not road[s].any(),('road',k,x,z,np.unique(X[s][road[s]>0])[:5],np.unique(Z[s][road[s]>0])[:5])
    target=city[(slice(y,y+h),*s)]
    if kind=='house':
        # Keep every projected air cell above the local foundation, even over dry rock beds.
        protect=np.maximum.accumulate(a!=0,axis=0)
        protect[Y-y:,lane]=False
        target[protect]=0
        if k in ('3','5','42'):target[:,~lane]=0
        original[s]|=protect[Y-y]
    if kind=='ship':
        # Empty cabin below the deck, keeping the outer river and hull.
        for j in range(4):
            for iz,line in enumerate(a[j]):
                ends=np.flatnonzero(line)
                if len(ends)>1:target[j,iz,ends[0]:ends[-1]+1]=0
    np.copyto(target,a,where=a!=0)
    if kind=='light':
        occupied[s]|=a.any(0)
        kind='lamp'
    elif kind=='house':occupied[s]|=a.any(0)
    else:occupied[s]=True
    used[k]+=1
    if register:lots.append(dict(key=k,kind=kind,x=x,z=z,y=y+68,t=t,w=w,d=d,h=h))
    if kind=='stall':
        goods=[g for g in meta[k]['goods'] if g[0]<models[k].shape[2] and g[1]<h and g[2]<models[k].shape[1] and models[k][g[1],g[2],g[0]]]
        displays.extend(shops.showcases(models[k],goods,x+L,y,z+L,t))
def walls():
    for x in range(-215,215,5):
        for z,t in [(-205,0),(200,180)]:
            if (z>0 and -15<=x<=10) or (z<0 and 115<=x<=145):continue
            put('wall',x,-220 if z<0 and -45<=x<45 else z,t,'wall',register=False)
    for z in [-220,-215,-210]:
        for x,t in [(-50,270),(45,90)]:put('wall',x,z,t,'wall',register=False)
    for z in range(-200,200,5):
        if not -5<=z<=20:put('wall',-217,z,270,'wall',register=False)
        if not(-5<=z<=20 or 125<=z<=155):put('wall',212,z,90,'wall',register=False)
    for i,x,z in [(60,-11,191),(62,201,-2)]:
        put(i,x,z,0,'gate')
    put(62,-224,-2,180,'gate')
    for x in [-221,206]:
        for z in [-210,195]:put(63,x,z,0,'tower')
    put('sluice',117,-207,0,'watergate')
    put('sluice',210,129,90,'watergate')
    # Close short masonry joints not covered by the five-block modules.
    join=(((abs(Z+203)<=2)|(abs(Z-202)<=2))&(abs(X)<214)&((abs(X)>10)|(Z<0))&~((Z<0)&(abs(X-132)<16)))|((abs(X+215)<=2)&(abs(Z)<201)&(abs(Z-9)>10))|((abs(X-214)<=2)&(abs(Z)<201)&(abs(Z-9)>10)&(abs(Z-144)>15))
    join &= ~((Z<-200)&(X>=-45)&(X<45))
    join |= ((abs(Z+218)<=2)&(X>=-50)&(X<50))|((Z>=-220)&(Z<=-201)&(((X>=-50)&(X<-45))|((X>=45)&(X<50))))
    for j in range(1,12):
        fill=join&(city[Y+j]==0)
        city[Y+j,fill]=B('stone_bricks' if j<11 else 'polished_andesite')
    for x,z,w,d in [(-224,4,24,11),(-5,190,11,25),(200,4,24,11)]:
        s=box(x,z,w,d);city[(slice(Y+1,Y+7),*s)]=0
    
def place():
    walls()
    for i,x,z,t in [(20,107,4,90),(21,119,-106,90),(21,119,73,90),(21,178,131,0)]:put(i,x,z,t,'bridge')
    put(29,122,-82,0,'ship')
    for x in range(119,125):
        for z in (-67,-66):
            city[Y,z+L,x+L]=B('cherry_planks')
            city[Y+1:Y+4,z+L,x+L]=0
    # plots are keyed to original dimensions, never stretched. Entry axes connect to the road reserve below.
    for row in PLOTS:put(*row)
    pave()
PLOTS=[
 (44,-39,-206),(3,-198,-169),(6,43,-187,0),(7,55,-135,180),
 (23,-194,10,270),(26,7,119,180),(17,5,162),(22,163,-188),(34,166,-120),
 (4,-193,-98),(39,-97,-98),(2,-98,-52,180),(33,-102,-12),
 (30,-173,-16,90),(12,-43,-91,270),(37,-66,-24),(15,-27,-28),
 (9,57,-83,180),(25,4,-92,180),(14,55,-22,90),
 (24,6,-39,270),(18,77,15,270),(27,-25,62),
 (36,159,-102),(28,166,-19,90),
 (5,-87,15,270),(8,-35,17,270),(31,-78,97),
 (59,7,16),(38,161,6,270),(42,-193,79),
 (16,89,-187,90),(35,63,80),(41,51,139,180),
 (19,160,75),(40,161,161,270),
 (10,-21,101),(11,-25,125),(13,-19,153),
 ('ting',-198,-190),('ting',180,58),
 ('well',-173,-188,0,'well'),('well',-118,28,0,'well'),('well',91,64,0,'well'),
 ('well',79,-115,0,'well'),('well',-64,156,0,'well')
]
# Side-street residential rows, leaving the gate axes for businesses.
for z,xx,t in [(81,[5,20],180),(-188,[-161,-140,-119,-98],180),(177,[-76,-55,-34],0),(44,[-123,-108],180),(61,[-123,-108],0),(-137,[79],180),(-118,[184],0),(177,[86,108,125,142],0),(164,[108,125,142],180)]:
    for x in xx:PLOTS.append(('hui',x,z,t))
for x,z in [(-158,-175),(-116,-175),(-74,171),(-32,171)]:
    PLOTS.append(('planter',x,z,0,'planter'))
for x,zs,t in [(31,[-90,-72],270),(35,[85,105,125,145],270),(-67,[-183,-164,-145,-126],90)]:
    for z in zs:PLOTS.append(('hui',x,z,t))
for x in (-139,):
    PLOTS.append(('hui',x,-26,180))
if __name__=='__main__':place()

