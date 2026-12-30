"""Collision audit on decoded voxels. Heights in half blocks, heights of stair edges are direction-dependent."""
import numpy as np
from collections import deque
from city import *
import re
def types():
    table=[];steps=[]
    for state in palette:
        n=state['Name'].split(':')[-1];pr=state.get('Properties',{})
        small=n in ('air','light','short_grass','fern','tall_grass','dead_bush','vine','ladder','cave_air','torch','wall_torch','redstone_torch','tripwire','lever','string','light_weighted_pressure_plate','snow','rail') or n.endswith(('_door','_banner','_sign','_torch','_button','_pressure_plate','_carpet','_rail','petals')) or n in ('red_wool_pass','sunflower','poppy','allium','oxeye_daisy','lily_of_the_valley','dandelion','azure_bluet','cornflower') or n.endswith('_tulip')
        if n.endswith('_fence_gate') and pr.get('open')=='true':small=True
        notfloor=n in ('water','lava','fire','bamboo','cactus','lantern','soul_lantern','flower_pot','chain','end_rod','sugar_cane','campfire','iron_bars','lily_pad') or n.startswith(('potted_','garden_')) or n.endswith(('_pane','_fence','_wall','_fence_gate','_leaves','_head','_bars','_candle')) or (n.endswith('_trapdoor') and pr.get('open')=='true')
        low=(n.endswith('_slab') and pr.get('type','bottom')=='bottom') or (n.endswith('_trapdoor') and pr.get('half')=='bottom' and pr.get('open')=='false')
        st=n.endswith('_stairs') and pr.get('half','bottom')=='bottom'
        height=0 if small else -1 if notfloor else 1 if low else 2
        table.append(height)
        steps.append('nesw'.index(pr.get('facing','north')[0]) if st else -1)
    return np.array(table,np.int8),np.array(steps,np.int8)
def scan(vox,with_grass=False,origins=None,ceiling=11):
    table,steps=types()
    # Exclude vegetation and grass outside plot boundaries from the public path proof.
    floor=table[vox[Y-2:Y+ceiling]]
    stair=steps[vox[Y-2:Y+ceiling]]
    # Bamboo inn: upright hatches sit on the side of the original stair, leaving 13/16 clear.
    for o in lots:
        if o['key']!='7':continue
        s=box(o['x'],o['z'],o['w'],o['d'])
        source=vox[(slice(Y-2,Y+ceiling),*s)]
        f=floor[(slice(None),*s)]
        side=np.isin(source,[i for i in np.unique(source) if N(i)=='bamboo_trapdoor' and palette[i]['Properties']['open']=='true'])
        along=stair[(slice(None),*s)]
        f[side & (np.isin(np.roll(along,1,axis=0),[0,2])|np.isin(np.roll(along,2,axis=0),[0,2]))]=0
    ok=(floor[:-3]>0)&(floor[1:-2]==0)&(floor[2:-1]==0)
    if not with_grass:
        ground=np.isin(vox[Y],[i for i in range(len(palette)) if N(i) in ('grass_block','dirt','coarse_dirt','gravel')])
        ok[2,ground&~original]=False
    # Bottom slabs also require two empty cells above. Only walk along stair axes or along the high edge.
    cells={}
    for y,z,x in np.argwhere(ok).tolist():
        h=2*(y-2)+int(floor[y,z,x])
        cells.setdefault(z*448+x,[]).append((h,int(stair[y,z,x])))
    start=446*448+224
    assert start in cells,cells.get(start)
    if origins is not None:
        parent={node:None for node in origins}
        q=deque((p,h,t) for p,h in origins for v,t in cells[p] if v==h)
    else:
        parent={(start,2):None};q=deque([(start,2,-1)])
    while q:
        p,h,s=q.popleft()
        for i,step in enumerate((-448,1,448,-1)):
            b=p+step
            if i%2 and b//448!=p//448:continue
            for v,t in cells.get(b,()):
                if (b,v) in parent:continue
                old=h-(s==(i+2)%4);new=v-(t==i)
                if abs(old-new)>1:continue
                parent[b,v]=(p,h);q.append((b,v,t))
    mask=np.zeros(X.shape,bool);dist={}
    for c,h in parent:
        mask[c//448,c%448]=True
        dist[c,h]=1+dist.get(parent[c,h],0)
    return mask,parent,dist
def summary(vox,verbose=True,with_grass=False):
    mask,parent,dist=scan(vox,with_grass)
    fails=[];doors=[];stats=[];local=[]
    for o in lots:
        k=o['key'];kind=o['kind']
        if kind not in ['house','ship','well','stall','bridge','gate']:continue
        x,z,w,d=[o[i] for i in ('x','z','w','d')];s=box(x,z,w,d);m=mask[s]
        # Explicitly check every ground-storey door by position.
        a=vox[(slice(Y,Y+5),*s)]
        doorids=[j for j in np.unique(a) if N(j).endswith('_door') and palette[j]['Properties'].get('half')=='lower']
        dd=np.argwhere(np.isin(a,doorids)).tolist()
        # Window shutters and cupboard fronts in the projections use pairs of door blocks on raised sills.
        raised=[(y,v,u) for y,v,u in dd if (k,y) in [('44',3),('3',4),('25',3)] and (N(a[y-1,v,u])=='crafting_table' or (N(a[y-1,v,u]).endswith('_stairs') and palette[a[y-1,v,u]]['Properties']['half']=='top'))]
        bad=[(u,v,y) for y,v,u in dd if (y,v,u) not in raised and not m[v,u]]
        if bad:doors.append((k,len(bad),len(dd),bad[:4]))
        if kind=='stall':
            face=o['t']//90
            u,v=[(x+w//2,z-1),(x+w,z+d//2),(x+w//2,z+d),(x-1,z+d//2)][face]
            good=mask[v+L,u+L];target=(u,v)
        elif kind=='bridge':
            good=(m[d//2,:].all() if w>d else m[:,w//2].all())
            target=(x+w//2,z+d//2)
        else:
            zz,xx=np.mgrid[:d,:w]
            ddist=np.maximum(abs(zz-(d-1)/2)/d,abs(xx-(w-1)/2)/w)
            candidates=np.where(m,ddist,1)
            v,u=np.unravel_index(candidates.argmin(),m.shape)
            good=candidates[v,u]<(.41 if kind=='well' else .31)
            target=(x+u,z+v)
            stats.append((k,round(float(candidates[v,u]),2),int(m.sum())))
        if not good:fails.append((k,x,z,target))
        local.append(dict(key=k,x=x,z=z,reached=bool(good),target=target,reachable=int(m.sum()),raised=raised,doors=[item for item in dd if tuple(item) not in raised],unreached=bad))
    if verbose:
        print('paths',len(parent),'unconnected',fails,'doors',doors)
        print('central',[(k,r,n)for k,r,n in stats if r>.1])
    return mask,local
def connect():
    # Start from existing connected paving. For each isolated walkable floor trace the shortest
    # missing approach, then pave only grass cells on that approach. Keep private garden beds.
    paved,origins,_=scan(city)
    mask,parent,dist=scan(city,True,origins)
    grass=np.isin(city[Y],[i for i in range(len(palette)) if N(i) in ('grass_block','dirt','coarse_dirt','gravel')])
    additions=np.zeros(X.shape,bool)
    height={}
    for p,h in parent:
        if p not in height or dist[p,h]<dist[p,height[p]]:height[p]=h
    def trace(j,i):
        pos=int(j)*448+int(i)
        if pos not in height:return
        u=pos,height[pos]
        while u:
            c,h=u;z,x=divmod(c,448)
            if grass[z,x] and h==2:additions[z,x]=True
            u=parent[u]
    for o in lots:
        if o['kind'] not in ['house','well','ship']:continue
        x,z,w,d=[o[i] for i in ('x','z','w','d')]
        s=box(x,z,w,d);v,u=np.mgrid[:d,:w]
        scores=np.where(mask[s],abs(v-d//2)+abs(u-w//2),999)
        a,b=np.unravel_index(scores.argmin(),scores.shape)
        trace(z+L+a,x+L+b)
        # Link all disconnected walkable sections of each apron / floor, including side doors.
        floor=mask[s]&~grass[s]&~paved[s]
        todo=set(map(tuple,np.argwhere(floor).tolist()))
        while todo:
            part=[todo.pop()]
            for j,i in part:
                for pair in ((j-1,i),(j+1,i),(j,i-1),(j,i+1)):
                    if pair in todo:todo.remove(pair);part.append(pair)
            if len(part)>=4:
                j,i=min(part,key=lambda q:dist[(q[0]+z+L)*448+q[1]+x+L,height[(q[0]+z+L)*448+q[1]+x+L]])
                trace(j+z+L,i+x+L)
        a=city[(slice(Y,Y+5),*s)]
        for j in np.unique(a):
            if N(j).endswith('_door'):
                for y,b,c in np.argwhere(a==j):trace(b+z+L,c+x+L)
    spread=additions.copy()
    for axis in [0,1]:
        for d in [-1,1]:spread|=np.roll(additions,d,axis)
    spread&=grass&mask&~bank&(city[Y+1]==0)
    spread|=additions
    spread&=~original
    road[spread]=2;city[Y,spread]=B('polished_andesite')
    print('paths added',int(spread.sum()))
if __name__=='__main__':
    from streets import stage
    stage();mask,stats=summary(city)
    summary(city,True,True)
    dump('paths.json',stats)
    np.save(O/'reachable.npy',mask)

