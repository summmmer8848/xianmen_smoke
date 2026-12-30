from city import *
from streets import pairs
def audit(v):
    carts=json.loads((D/'carriages.json').read_text('utf8'))
    palace=next(o for o in lots if o['key']=='44')
    tally=collections.Counter()
    for car in carts:
        x,z=car['x'],car['z'];s=box(x,z,5,10)
        assert not (primary[s]>0).any()
        a=v[(slice(Y+1,Y+4),*s)]
        counts=collections.Counter(N(i)for i in a.flat if N(i) not in ('air','light'))
        assert sum(counts.values())==car['blocks'],(x,z,counts)
        assert counts['campfire']==car['cover'] and counts['chest']==counts['oak_log']==counts['spruce_fence_gate']==4
        assert counts['diorite_wall']==2 and counts['polished_diorite_stairs']==1
        tally.update(counts)
        u,q=car['origin'];s=box(palace['x']+u,palace['z']+q,5,10)
        old=v[(slice(Y+1,Y+4),*s)]
        assert all(N(i) in ('air','light','stone_pressure_plate','smooth_stone_slab')for i in np.unique(old))
    assert sum(tally.values())==213 and tally['campfire']==24
    assert np.all(primary[box(49,-183,5,34)]==5)
    for s in (box(49,-183,5,34),box(54,-169,7,7)):
        assert all(N(i) in ('air','light') for i in np.unique(v[(slice(Y+1,Y+4),*s)]))
    dump('transfer.json',dict(carriages=carts,blocks=tally))
    print('carriages',len(carts),sum(tally.values()),'chests',tally['chest'])
    lamps=[o for o in lots if o['kind']=='lamp']
    assert len(lamps)==len(pairs)*2
    for j,p in enumerate(pairs):
        for o,side in zip(lamps[j*2:j*2+2],(-1,1)):
            k=p['key'];ns=p['ns'];a=model(k,o['t'])
            assert k==o['key']==('ivory' if primary[p['z']+L,p['x']+L]==9 else 'red')
            layer,material=(0,'dark_oak_log') if k=='red' else (1,'stripped_birch_log')
            post=np.argwhere(a[layer]==next(i for i in np.unique(a[layer]) if N(i)==material))
            z,x=post[0];r=side*p['offset']
            assert (x+o['x'],z+o['z'])==(p['x']+r*int(ns),p['z']+r*int(not ns))
            s=box(o['x'],o['z'],o['w'],o['d'])
            assert np.all(v[(slice(Y+1,Y+1+len(a)),*s)][a!=0]==a[a!=0])
    soil=np.array([N(i) in ('grass_block','dirt','coarse_dirt') for i in range(len(palette))])
    wet=np.array([N(i)=='water' for i in range(len(palette))])
    results={}
    for o in lots:
        if o['kind']!='house':continue
        k=o['key'];a=model(k,o['t']);y=o['y']-68
        dst=v[(slice(y,y+len(a)),*box(o['x'],o['z'],o['w'],o['d']))]
        extra=np.maximum.accumulate(a!=0,axis=0)&(a==0)&soil[dst]
        assert not extra.any(),(k,extra.sum())
        diff=(a!=0)&(dst!=a)
        if diff.any():
            assert k in ('23','31','22') and (a[diff]==flat).all(),(k,np.sum(diff))
            assert all(N(i) in ('smooth_stone','polished_deepslate','chiseled_stone_bricks','stone_bricks') for i in dst[diff])
        if k in ('3','5','42'):
            raw,mask,names,pal=src.region(meta[k]['source'])
            watermask=np.rot90(np.array([i=='water' for i in names])[raw],-o['t']//90,axes=(1,2))
            assert np.array_equal(watermask,wet[dst])
            uncovered=np.rot90(~mask,-o['t']//90,axes=(1,2))
            assert not (uncovered&soil[dst]).any()
            results[k]=dict(water=int(watermask.sum()),addedSoil=0)
    from fronts import entrances
    checks=[]
    for o,x,z,dx,dz,r in entrances():
        k=o['key'];ground=[]
        for j in range(1,4):
            iz,ix=L+z+dz*(j+r),L+x+dx*(j+r)
            assert primary[iz,ix]==0,(k,x,z,j)
            foot,block=[N(i) for i in v[Y:Y+2,iz,ix]]
            if block not in ('air','light'):ground.append(block)
            else:ground.append(foot)
        gap=next((j for j,n in enumerate(ground) if n not in ('grass_block','polished_andesite','light','air','dirt')),3)
        assert gap in [1,2],(o,ground,gap)
        assert primary[L+z+dz*r,L+x+dx*r] in ((3,) if k=="16" else (5,9))
        main=(r==4 or k=='44')
        if k in '8 10 11 12 13 14 15 17 18 25 26 27 28 38'.split():assert main,k
        if k=='hui':assert not main
        checks.append(dict(name=meta[k]['name'],key=k,road=[x,z],threshold=[x+dx*(r+gap+1),z+dz*(r+gap+1)],main=main,gap=gap,blocks=ground))
    for o in lots:
        if o['kind']!='stall':continue
        x,z,dx,dz,width=o['street'];r=width//2
        assert primary[L+z,L+x]==width
        assert primary[L+z+dz*(r+1),L+x+dx*(r+1)]==0
        assert (x+dx*(r+2) in range(o['x'],o['x']+o['w']) and z+dz*(r+2) in range(o['z'],o['z']+o['d']))
    assert len(checks)==len([o for o in lots if o['kind'] in ('house','well')])
    assert len([o for o in lots if o['kind']=='stall'])>=54
    print('fronts',collections.Counter(o['gap'] for o in checks))
    dump('fronts.json',checks)
    import csv
    with (O/'临街间距.csv').open('w',encoding='utf-8-sig',newline='') as f:
        out=csv.writer(f)
        out.writerow(['建筑','道路','路沿 X','路沿 Z','建筑起点 X','建筑起点 Z','间距（格）','起点方块'])
        for row in checks:
            x,z=row['road'];u,w=row['threshold'];n=row['gap']
            out.writerow([row['name'],'主干道' if row['main'] else '支路',u-int(np.sign(u-x))*(n+1),w-int(np.sign(w-z))*(n+1),u,w,n,row['blocks'][n]])
    print('gardens',results)
    dump('gardens.json',results)

