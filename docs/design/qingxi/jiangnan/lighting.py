from city import *
from walk import types
def measure(a,rebuild=False):
    tab,_=types()
    empty=(tab[a]==0)
    full=np.array([bool(j) and tab[j]>0 and not N(j).endswith(('_stairs','_slab','_trapdoor','_pane','glass','leaves')) for j in range(len(palette))])[a]
    roof=np.logical_or.accumulate(full[::-1],axis=0)[::-1]
    # Test foot-level cells with a solid surface, two air cells, and a roof.
    points=empty & np.roll(empty,-1,axis=0)&roof&np.roll(tab[a]>0,1,axis=0)
    points[0]=points[-1]=False
    # Deliberately count only air / invisible light as light-transmitting. This excludes skylight.
    air=np.array([i==0 or N(i)=='light' for i in range(len(palette))])[a]
    sources=np.array([N(i)=='light' and palette[i]['Properties'].get('level')=='15' for i in range(len(palette))])[a]
    test=points&air
    def propagate(src):
        lit=src.copy()
        for j in range(7):
            prev=lit.copy()
            for ax in [0,1,2]:
                u,v=[slice(None)]*3,[slice(None)]*3
                u[ax]=slice(1,None);v[ax]=slice(None,-1)
                lit[tuple(u)]|=prev[tuple(v)]
                lit[tuple(v)]|=prev[tuple(u)]
            lit&=air
        return lit
    if rebuild:
        # Keep roof fittings invisible. Resolve residual pockets iteratively, without replacing any original block.
        for _ in range(20):
            missing=np.argwhere(test&~propagate(sources))
            if not len(missing):break
            taken=set()
            for y,z,x in missing.tolist():
                cell=y//4,z//5,x//5
                if cell in taken:continue
                taken.add(cell)
                up=2 if y+2<len(a) and air[y+1:y+3,z,x].all() else int(air[y+1,z,x])
                sources[y+up,z,x]=True
        a[sources]=B('light',level='15',waterlogged='false')
    return int(test.sum()),int(sources.sum()),int((test&~propagate(sources)).sum())
def illuminate(vox,patch):
    counts={}
    for o in lots:
        if o['kind'] not in ('house','ship','gate','bridge','stall','well'):continue
        s=box(o['x'],o['z'],o['w'],o['d'])
        a=vox[(slice(Y,Y+o['h']+1),*s)]
        counts['%s@%s,%s'%(o['key'],o['x'],o['z'])]=measure(a,patch)
    assert sum(t[2] for t in counts.values())==0
    print('covered cells / lights / dim cells',np.sum(list(counts.values()),axis=0))
    return counts

