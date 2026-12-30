"""Rebuild the review projections from V1. Never reads or writes a Minecraft save."""
import json
from collections import Counter
import numpy as np
import market as old
import shops as shop
from shops import b, g, block, OUT, palette
from package_city import check_city

LEAVES = [(0,-1,'north'), (1,0,'east'), (0,1,'south'), (-1,0,'west')]
QUAY = [(23,4,6),(32,4,9),(25,4,16),(32,4,18)]
BOATS = [(5.5,1.94,6.5,'boat','spruce',0),(13.5,1.94,17.5,'chest_boat','oak',180),
         (5.5,1.94,17.5,'boat','bamboo',0)]

def read(path,full=False):
    grid,_,_,states=b.load_region(path,full_city=full)
    ids=np.array([block(s['Name'],**s.get('Properties',{})) for s in states],np.uint16)
    return ids[grid]

def lotus(a,x,y,z,replace=True):
    # y is the water block, with its upper face just below the flower.
    if replace:
        assert g.name(a[y,z,x])=='pearlescent_froglight'
        assert g.name(a[y+1,z,x])=='pink_stained_glass'
        for dx,dz,_ in LEAVES:
            assert g.name(a[y,z+dz,x+dx])=='green_wool'
            assert g.name(a[y+1,z+dz,x+dx])=='pink_stained_glass_pane'
            a[y+1,z+dz,x+dx]=0
    a[y,z,x]=block('oxidized_copper_trapdoor',half='top',open='false',facing='north',
                   powered='false',waterlogged='true')
    a[y+1,z,x]=block('xianmen:cactus_flower')
    for dx,dz,face in LEAVES:
        a[y-1,z+dz,x+dx]=block('clay')
        a[y,z+dz,x+dx]=block('big_dripleaf',facing=face,tilt='none',waterlogged='true')

def samples():
    unit=np.zeros((3,3,3),np.uint16)
    lotus(unit,1,1,1,False)
    shop.export('lotus',unit,[])
    quay=read(old.OUT/'quay-review.litematic')
    for pos in QUAY:lotus(quay,*pos)
    g.nbt(shop.PART/'quay.nbt',quay,BOATS)
    g.litematic(OUT/'quay-v2.litematic',quay,BOATS)
    assert np.array_equal(read(OUT/'quay-v2.litematic'),quay)
    assert np.count_nonzero(quay==block('xianmen:cactus_flower'))==4
    print('Quay: 4 full flowers, 3 boats, 16 leaves')

def base():
    report=json.loads((old.OUT/'review.json').read_text('utf8'))
    a=read(old.OUT/'qingxi-market.litematic',True)
    assert np.count_nonzero(a)==report['blocks']
    for x,y,z in report['water']['lotus']:lotus(a,x+224,y-68,z+224)
    assert np.count_nonzero(a==block('xianmen:cactus_flower'))==17
    return a,report

# Preserve the front edge of each old stall as closely as the wider roofs allow.
CORNERS=[(-11,-164),(6,-149),(-9,-120),(6,-82),(-10,-54),(6,-43),(160,-75),
         (126,-64),(37,14),(-10,124),(6,25),(-10,46),(6,79),(-10,160),(170,14)]

def city_review():
    a,report=base()
    road=a[:,:,220:229].copy()
    zgrid,xgrid=np.mgrid[-224:224,-224:224]
    lane=((abs(xgrid-145)<=2)&(zgrid<=65))|((xgrid>=145)&(abs(zgrid-65)<=2))
    channel=a[:,lane].copy()
    sites=[]
    displays=[]
    for (i,px,pz,y,t),(x,z) in zip(report['sites'],CORNERS,strict=True):
        # Only erase blocks that match the corresponding old stall.
        prev=old.rotate(old.stall(i),t)
        h,d,w=prev.shape
        old_area=a[y-67:y-67+h,pz+224:pz+224+d,px+224:px+224+w]
        assert (old_area[prev!=0]==prev[prev!=0]).all()
        old_area[prev!=0]=0
        plan,goods=shop.plan(i)
        new=old.rotate(plan,t)
        h,d,w=new.shape
        ox,oy,oz=x+224,y-67,z+224
        area=a[oy:oy+h,oz:oz+d,ox:ox+w]
        assert not area.any() and a[oy-1,oz:oz+d,ox:ox+w].all(),i
        area[:]=new
        ents=shop.showcases(plan,goods,ox,oy,oz,t)
        assert all(ox<=u<ox+w and oy<=v<oy+h and oz<=q<oz+d for (u,v,q),_ in ents)
        displays.extend(ents)
        sites.append([i,x,z,y,t])
    assert np.array_equal(a[:,:,220:229],road)
    assert np.array_equal(a[:,lane],channel) and int(lane.sum())==report['water']['channelCells']
    ships=[(x+224,y-68,z+224,k,w,r) for x,y,z,k,w,r in report['boats']]
    path=OUT/'qingxi-market-v2.litematic'
    g.litematic(path,a,ships,displays=displays)
    counts=Counter()
    for i,n in enumerate(np.bincount(a.ravel())):
        if n and i:counts[g.name(i)]+=int(n)
    check_city(path,dict(counts))
    assert np.array_equal(read(path,True),a)
    report.update(sites=sites,displays=len(displays),lamps=g.lamps(a),blocks=sum(counts.values()))
    report['water'].update(flower='xianmen:cactus_flower',leaves=4*len(report['water']['lotus']))
    (OUT/'review.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
    print('City:',len(sites),'stalls,',len(displays),'displays,',report['blocks'],'blocks,',counts['cactus_flower'],'flowers')

if __name__=='__main__':
    samples()
    city_review()
