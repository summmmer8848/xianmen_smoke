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
strip(-204,9,223,9,9)
for x,a,b in [(-204,-192,193),(-71,-192,76),(-81,76,193),(104,-192,21),(104,47,193),(153,-192,124),(202,-192,-4),(202,22,124),(181,124,159),(202,159,193),(-17,188,193),(17,188,193),(-51,-192,-91),(51,-192,-91),(51,76,193),(-111,-103,9),(46,-91,-47),(52,-47,9),(76,9,19),(76,49,76)]:
    strip(x,a,x,b,5)
for z,a,b in [(-192,-204,104),(-192,153,202),(-103,-204,-51),(-103,51,202),(-91,-71,-51),(-95,-51,51),(-91,51,104),(-38,-71,0),(-47,0,104),(-31,-204,-111),(76,-204,-71),(76,0,202),(97,-81,0),(193,-204,-17),(188,-17,17),(193,17,204),(124,153,202),(160,104,202),(131,51,104),(-48,153,202),(-141,51,104),(168,-81,-6),(162,24,51),(53,76,104)]:
    strip(a,z,b,z,5)
for x in (-51,51):strip(x,-95,x,-91,5)
# Quays end before each bridge's sloping deck.
for x in (117,147):
    for a,b in [(-190,-111),(-95,1),(17,68),(84,121)]:
        strip(x,a,x,b,3)
        for z in [a,b]:strip(min(x,104 if x==117 else 153),z,max(x,104 if x==117 else 153),z,3)
strip(-124,9,-124,76,5)
strip(104,21,104,47,3)
strip(75,19,75,49,3)
strip(104,128,120,128,3);
# The cloister bridge has longer landings than the open bridges.
for x in (104,153):
    for z in (-2,20):
        strip(x-5,z,x+6,z,3)
    strip(x-5 if x==104 else x+6,-2,x-5 if x==104 else x+6,20,3)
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
    if kind in ('house','well','stall','tree','lamp','planter'):
        assert not bank[s].any(),('water',k,x,z)
        assert not occupied[s].any(),('overlap',k,x,z)
        assert not road[s].any(),('road',k,x,z,np.unique(X[s][road[s]>0])[:5],np.unique(Z[s][road[s]>0])[:5])
    target=city[(slice(y,y+h),*s)]
    if kind=='house':
        # Keep every projected air cell above the local foundation, even over dry rock beds.
        protect=np.maximum.accumulate(a!=0,axis=0)
        target[protect]=0
        if k in ('3','5','42'):target[:]=0
        original[s]=protect[Y-y]
    if kind=='ship':
        # Empty cabin below the deck, keeping the outer river and hull.
        for j in range(4):
            for iz,line in enumerate(a[j]):
                ends=np.flatnonzero(line)
                if len(ends)>1:target[j,iz,ends[0]:ends[-1]+1]=0
    np.copyto(target,a,where=a!=0)
    if k=='16':
        # Additional walkable treads above the low bamboo slabs.
        a0=np.rot90(target,t//90,axes=(1,2))
        for q,f in [(1,'south'),(-1,'north')]:
            for l in (1,2):
                a0[l,l if q==1 else -l-1,12:15]=B('bamboo_stairs',facing=g.dirs[(g.dirs.index(f)+t//90)%4],half='bottom',shape='straight',waterlogged='false')
    if kind=='light':
        occupied[s]|=a.any(0)
        kind='lamp'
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
            put('wall',x,z,t,'wall',register=False)
    for z in range(-200,200,5):
        put('wall',-217,z,270,'wall',register=False)
        if not(-5<=z<=20 or 125<=z<=155):put('wall',212,z,90,'wall',register=False)
    for i,x,z in [(60,-11,191),(62,201,-2)]:
        put(i,x,z,0,'gate')
    for x in [-221,206]:
        for z in [-210,195]:put(63,x,z,0,'tower')
    put('sluice',117,-207,0,'watergate')
    put('sluice',210,129,90,'watergate')
    # Close short masonry joints not covered by the five-block modules.
    join=(((abs(Z+203)<=2)|(abs(Z-202)<=2))&(abs(X)<214)&((abs(X)>10)|(Z<0))&~((Z<0)&(abs(X-132)<16)))|((abs(X-214)<=2)&(abs(Z)<201)&(abs(Z-9)>10)&(abs(Z-144)>15))
    for j in range(1,12):
        fill=join&(city[Y+j]==0)
        city[Y+j,fill]=B('stone_bricks' if j<11 else 'polished_andesite')
    for x,z,w,d in [(-5,190,11,25),(200,4,24,11)]:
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
PLOTS=[
 (44,-42,-183),(3,-198,-169),(6,56,-187,180),(7,56,-133,180),(10,84,-128),
 (23,-71,101),(26,9,119,180),(17,10,162),(22,162,-186),(34,163,-123),
 (4,-196,-98),(39,-99,-98),(2,-99,-56,180),(33,-102,-18),
 (13,-199,-12,90),(11,-171,-20,90),(30,-147,-22,90),
 (12,-48,-91,270),(37,-66,-30),(15,-31,-28),
 (9,56,-86,180),(25,9,-92,180),(14,55,-27,90),
 (24,9,-39,270),(18,77,23,270),(27,123,167,90),
 (36,159,-98),(28,166,-25,90),
 (5,-60,18,270),(8,-118,18,180),(31,-187,17),
 (59,9,21),(38,161,19,270),(42,-191,79),
 (16,9,84,270),(35,63,89),(41,60,142),
 (19,160,84),(40,160,164,270),
 ('ting',-198,-188),('ting',180,55),
 ('hui',-151,-182,180),('planter',-155,-188,0,'planter'),
 ('hui',-115,-182,180),('planter',-119,-188,0,'planter'),
 ('hui',-61,171),('planter',-65,184,0,'planter'),
 ('hui',-34,171),('planter',-38,184,0,'planter')
]
if __name__=='__main__':place()

