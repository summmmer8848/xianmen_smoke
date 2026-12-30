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
strip(0,-224,0,98,9);strip(0,186,0,223,9)
strip(-204,9,223,9,9)
for x,a,b in [(-204,-192,193),(-71,-192,193),(104,-192,193),(153,-192,124),(202,-192,-4),(202,22,124),(181,124,159),(202,159,193),(-17,-192,-185),(17,-192,-185),(-17,188,193),(17,188,193),(-51,76,193),(51,76,193),(-111,-103,9),(46,-103,-50),(85,-103,-50),(53,-50,9),(76,-192,-103),(76,9,76)]:
    strip(x,a,x,b,5)
for z,a,b in [(-192,-204,-17),(-185,-17,17),(-192,17,104),(-192,153,202),(-103,-204,202),(-50,-71,104),(-31,-204,-111),(76,-204,202),(193,-204,-17),(188,-17,17),(193,17,204),(124,153,202),(160,104,202),(131,51,104),(-48,153,202)]:
    strip(a,z,b,z,5)
# Quays end before each bridge's sloping deck.
for x in (117,147):
    for a,b in [(-190,-111),(-95,1),(17,68),(84,121)]:
        strip(x,a,x,b,3)
        for z in [a,b]:strip(min(x,104 if x==117 else 153),z,max(x,104 if x==117 else 153),z,3)
strip(104,128,120,128,3);
# The cloister bridge has longer landings than the open bridges.
for x in (104,153):
    for z in (-2,20):
        strip(x-5,z,x+6,z,3)
    strip(x-5 if x==104 else x+6,-2,x-5 if x==104 else x+6,20,3)
road[bank]=0;edge[bank]=0
primary=road.copy()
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
    if kind in ('house','well','stall','tree','lamp'):
        assert not bank[s].any(),('water',k,x,z)
        assert not occupied[s].any(),('overlap',k,x,z)
        assert not road[s].any(),('road',k,x,z,np.unique(X[s][road[s]>0])[:5],np.unique(Z[s][road[s]>0])[:5])
    target=city[(slice(y,y+h),*s)]
    if k in ('3','5','42'):
        # Preserve the original private water gardens and clear only the artificial grass above them.
        wet=np.array([N(i)=='water' for i in range(len(palette))])[a[:Y-y+1]].any(axis=0)
        target[:Y-y+1,wet]=0
    if kind=='ship':
        # Empty cabin below the deck, keeping the outer river and hull.
        for j in range(4):
            for iz,line in enumerate(a[j]):
                ends=np.flatnonzero(line)
                if len(ends)>1:target[j,iz,ends[0]:ends[-1]+1]=0
    np.copyto(target,a,where=a!=0)
    occupied[s]=True
    used[k]+=1
    if register:lots.append(dict(key=k,kind=kind,x=x,z=z,y=y+68,t=t,w=w,d=d,h=h))
    if kind=='stall':
        goods=[g for g in meta[k]['goods'] if g[0]<models[k].shape[2] and g[1]<h and g[2]<models[k].shape[1] and models[k][g[1],g[2],g[0]]]
        displays.extend(shops.showcases(models[k],goods,x+L,y,z+L,t))
def walls():
    for x in range(-215,215,5):
        for z,t in [(-205,0),(200,180)]:
            if -15<=x<=10 or (z<0 and 115<=x<=145):continue
            put('wall',x,z,t,'wall',register=False)
    for z in range(-200,200,5):
        put('wall',-217,z,270,'wall',register=False)
        if not(-5<=z<=20 or 125<=z<=155):put('wall',212,z,90,'wall',register=False)
    for i,x,z in [(60,-11,191),(61,-11,-213),(62,201,-2)]:
        put(i,x,z,0,'gate')
    for x in [-221,206]:
        for z in [-210,195]:put(63,x,z,0,'tower')
    put('sluice',117,-207,0,'watergate')
    put('sluice',210,129,90,'watergate')
    # Close short masonry joints not covered by the five-block modules.
    join=(((abs(Z+203)<=2)|(abs(Z-202)<=2))&(abs(X)<214)&(abs(X)>10)&~((Z<0)&(abs(X-132)<16)))|((abs(X-214)<=2)&(abs(Z)<201)&(abs(Z-9)>10)&(abs(Z-144)>15))
    for j in range(1,12):
        fill=join&(city[Y+j]==0)
        city[Y+j,fill]=B('stone_bricks' if j<11 else 'polished_andesite')
    for x,z,w,d in [(-5,-214,11,25),(-5,190,11,25),(200,4,24,11)]:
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
 (3,-198,-173),(6,-65,-183),(7,-31,-181),(16,-64,-135),(10,-28,-138),
 (23,10,-179),(26,82,-180),(17,83,-132),(22,162,-184),(34,168,-125),
 (4,-197,-98),(39,-99,-96),(2,-99,-51),(33,-104,-22),
 (13,-192,-25),(11,-165,-26),(30,-139,-27),
 (12,-63,-98),(37,-66,-41),(15,-30,-38),
 (9,10,-96),(25,53,-98),(14,58,-43),
 (24,9,-43),(18,79,23),(27,123,167,90),
 (36,159,-98),(28,169,-41),
 (5,-199,19),(8,-119,26),(31,-65,16),
 (59,9,21),(38,164,26),(42,-195,79),
 (44,-42,101),(35,62,87),(41,58,141),
 (19,160,84),(40,160,164,90)
]
if __name__=='__main__':place()

