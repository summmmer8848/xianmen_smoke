from city import *
from streets import pairs
def audit(v):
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
        assert np.array_equal(a[a!=0],dst[a!=0]),(k,(a[a!=0]!=dst[a!=0]).sum())
        if k in ('3','5','42'):
            raw,mask,names,pal=src.region(meta[k]['source'])
            watermask=np.rot90(np.array([i=='water' for i in names])[raw],-o['t']//90,axes=(1,2))
            assert np.array_equal(watermask,wet[dst])
            uncovered=np.rot90(~mask,-o['t']//90,axes=(1,2))
            assert not (uncovered&soil[dst]).any()
            results[k]=dict(water=int(watermask.sum()),addedSoil=0)
    print('gardens',results)
    dump('gardens.json',results)

