from city import *
from fronts import entrances,steps
entries=[]
clearance=np.zeros_like(occupied)
def access():
    # Paved aprons follow all four elevations, including rear doors. Every side has a direct street spur where possible.
    apron=occupied & False
    for o in lots:
        if o['kind']!='house':continue
        x,z,w,d=[o[j] for j in ('x','z','w','d')]
        apron[box(x-2,z-2,w+4,d+4)]=True
        for u,v,dx,dz in [(x-1,z+d//2,-1,0),(x+w,z+d//2,1,0),(x+w//2,z-1,0,-1),(x+w//2,z+d,0,1)]:
            for l in range(1,34):
                i,j=v+dz*l+L,u+dx*l+L
                if occupied[i,j] or bank[i,j]:break
                if road[i,j]:
                    apron[box(min(u,u+l*dx)-abs(dz),min(v,v+l*dz)-abs(dx),1+abs(dx)*l+2*abs(dz),1+abs(dz)*l+2*abs(dx))]=True
                    break
    for o,x,z,dx,dz,r in entrances():
        entries.append((x,z,dx,dz,r+3))
    for x,z,dx,dz,n in entries:
        s=box(min(x,x+n*dx)-abs(dz),min(z,z+n*dz)-abs(dx),1+abs(dx)*n+2*abs(dz),1+abs(dz)*n+2*abs(dx))
        clearance[s]=True
        mask=~original[s]&~bank[s]&(city[Y][s]==flat)&(city[Y+1][s]==0)
        city[Y][s][mask]=B('polished_andesite')
        apron[s]=True
    for j in range(1,3):
        for axis in (0,1):
            for sign in (-1,1):
                apron|=np.roll(primary>= (5 if j<=1 else 9),sign*j,axis)&(abs(X)<209)&(abs(Z)<199)
    apron&=~(occupied|bank|(road!=0))
    road[apron]=2
    city[Y,apron]=B('polished_andesite')
    trim=apron&(((abs(X)==8)&(Z>=-95))|(abs(Z-9)==8))
    city[Y,trim]=B('stone_bricks')
    city[Y,trim & ((X+Z)%7==0)]=B('chiseled_stone_bricks')
    # Join the boat landing, the south gate and the palace's central front court.
    for x,z,w,d in [(116,-68,5,4),(-23,-98,47,9),(-15,186,31,6),(-10,-90,21,6)]:
        s=box(x,z,w,d);mask=~occupied[s]&~bank[s]&(road[s]==0)
        road[s][mask]=2;city[Y][s][mask]=B('polished_andesite')
    # Match the original half-slab terrace to street height and extend paving over grass to the building footprint.
    for o in lots:
        if o['kind']!='house':continue
        x,z,w,d=[o[j] for j in ('x','z','w','d')]
        s=box(x,z,w,d)
        gnd=city[Y][s];a=model(o['key'],o['t']);base=meta[o['key']]['base']
        if o['key'] in ('3','5','42'):continue
        blockmask=(a[max(0,base):base+4]!=0).any(axis=0)
        iz,ix=np.mgrid[:d,:w]
        for j in (0,1):
            b=blockmask if j==0 else blockmask.T
            for i in range(len(b)):
                vals=np.flatnonzero(b[i])
                if len(vals):
                    for q in [*range(vals[0]),*range(vals[-1]+1,len(b[i]))]:
                        xx,zz=(q,i) if j==0 else (i,q)
                        if not original[s][zz,xx] and gnd[zz,xx]==flat and (abs(xx-w//2)<=2 if j else abs(zz-d//2)<=2):
                            gnd[zz,xx]=B('polished_andesite')
    for o in lots:
        if o['kind']!='bridge':continue
        x,z,w,d=[o[j] for j in ('x','z','w','d')]
        # Do not let the grass at the banks project through bridge landings.
        for xx,zz in ((x+i,z+j) for j in range(d) for i in range(w)):
            if city[Y,zz+L,xx+L]==flat:city[Y,zz+L,xx+L]=B('polished_andesite')
def free(x,z,w,d,buffer=0):
    if min(x,z)<-202 or x+w>202 or z+d>193:return False
    s=box(x,z,w,d);pad=box(x-buffer,z-buffer,w+2*buffer,d+2*buffer)
    return not (occupied[pad].any() or bank[s].any() or road[s].any())
pairs=[]
def avenues():
    # Each station has a pair of poles at the same longitudinal coordinate.
    def pair(x,z,ns,width):
        main=width==9
        k='ivory' if main else 'red'
        radius=width//2+(1 if main else 2)
        spots=[]
        for side in [-radius,radius]:
            u=x+(side if ns else 0);v=z+(0 if ns else side)
            t=((0 if ns else 90)+(180 if side>0 else 0)) if main else (0 if ns else 90)
            a=model(k,t);h,d,w=a.shape
            i=u-(0 if side<0 else 3) if main and ns else u-w//2
            j=v-(0 if side<0 else 3) if main and not ns else v-d//2
            s=box(i,j,w,d)
            if bank[s].any() or (main and (road[L+z,L+x]!=9 or (ns and z>185) or (not ns and 105<x<160))):return False
            if (a[0].astype(bool)&(city[Y][s]==0)).any():return False
            if (((road[s]>=3)|clearance[s])&a[:4].any(0)).any():return False
            if ((city[(slice(Y+1,Y+1+h),*s)]!=0)&(a!=0)).any():return False
            if not main and ((abs(u)<10 and (v>-99 or v<-180)) or abs(v-9)<10):return False
            spots.append((i,j,t))
        for i,j,t in spots:
            a=model(k,t)
            put(k,i,j,t,'light')
            s=box(i,j,w,d);band=a[0]!=0
            city[Y][s][band&~original[s]]=B('polished_andesite')
        pairs.append(dict(key=k,x=x,z=z,ns=ns,offset=radius))
        return True
    for ns,stations in [(True,[-87,-68,-54,-32,-9,21,43,65,87,111,133,155,179]),(False,[-194,-171,-142,-116,-96,-76,-56,-36,-14,15,32,48,69,89,167,189])]:
        for pos in stations:
            for shift in [0,1,-1,2,-2,3,-3,4,-4,5,-5,6,-6]:
                p=pos+shift
                if (not ns and p< -198) or abs(p-(9 if ns else 0))<12:continue
                if any((p-(o['z'] if ns else o['x']))**2<14**2 for o in pairs if o['ns']==ns):continue
                if pair(0 if ns else p,p if ns else 9,ns,9):break
    for x,z,u,v,width in segments:
        if width!=5:continue
        ns=x==u
        for pos in range(12,max(v-z,u-x)-4,26):
            for shift in [0,1,-1,2,-2,3,-3,4,-4,5,-5,6,-6,7,-7]:
                a=x+(0 if ns else pos+shift);b=z+(pos+shift if ns else 0)
                if any((a-o['x'])**2+(b-o['z'])**2<16**2 for o in pairs):continue
                if pair(a,b,ns,5):break
    print('white',[(o['x'],o['z']) for o in pairs if o['key']=='ivory'])
def crowd():
    # Frontage sites face a continuous public street, never another building or a blank patch of lawn.
    line=[]
    for x,z,u,v,width in segments:
        if width<3:continue
        for i in range(4,max(u-x,v-z)-3,2):
            for f in [-1,1]:
                line.append((x if x==u else x+i,z if z==v else z+i,f if x==u else 0,f if z==v else 0,width))
    def site(k,p,kind):
        a,b,dx,dz,width=p;t=90 if dx==-1 else 270 if dx==1 else 180 if dz==-1 else 0
        h,d,w=model(k,t).shape
        x=a+(width//2+2 if dx>0 else -(width//2)-1-w if dx<0 else -(w//2))
        z=b+(width//2+2 if dz>0 else -(width//2)-1-d if dz<0 else -(d//2))
        return x,z,w,d,t
    rng=np.random.default_rng(9127)
    rng.shuffle(line)
    # Keep existing vendors on their streets. The umbrella stall is twelve blocks farther south.
    sites=json.loads((D/'market.json').read_text('utf8'))
    stalls=[]
    for j in range(64):
        k='s'+str((j*7)%10+1)
        best=None
        for p in line:
            a,b,dx,dz,width=p
            x,z,w,d,t=site(k,p,'stall')
            if min(x,z)<-202 or x+w>202 or z+d>193:continue
            s=box(x,z,w,d)
            if occupied[box(x-1,z-1,w+2,d+2)].any() or bank[s].any() or clearance[s].any() or (road[s]>=3).any():continue
            ux=a+dx*(width//2+1);uz=b+dz*(width//2+1)
            if occupied[uz+L,ux+L] or bank[uz+L,ux+L] or city[Y+1,uz+L,ux+L]:continue
            if (road[s]==2).sum()>max(w,d)*4:continue
            distance=min([((a-u)**2+(b-v)**2)**.5 for u,v,_ in stalls] or [300])
            if distance<9 or any(key==k and (u-a)**2+(v-b)**2<46**2 for u,v,key in stalls):continue
            weight=(40 if width==9 else 0)+min(70,distance)-.08*(abs(a)+abs(b))
            if list(p)==sites[j]:weight+=10000
            if best is None or weight>best[0]:best=weight,x,z,w,d,t,a,b,dx,dz,width
        if not best:continue
        _,x,z,w,d,t,a,b,dx,dz,width=best;road[box(x,z,w,d)]=0;put(k,x,z,t,'stall')
        city[Y][box(x,z,w,d)]=B('polished_andesite')
        lots[-1]['street']=[a,b,dx,dz,width]
        for l in range(-2,3):
            u=a+dx*(width//2+1)+l*dz;v=b+dz*(width//2+1)+l*dx
            if not occupied[v+L,u+L] and not bank[v+L,u+L] and not primary[v+L,u+L]:
                road[v+L,u+L]=2;city[Y,v+L,u+L]=B('polished_andesite')
                clearance[v+L,u+L]=True
        stalls.append((a,b,k))
    assert len(stalls)>=54,len(stalls)
    print('street',len(stalls),'stalls',used['red'],used['ivory'],'lamps',used['well'],'wells')
def plants():
    rng=np.random.default_rng(713)
    for z in [-180,-156,-131,-90,-31,-13,33,58,105,123]:
        for x in [123]:
            if z in (-90,-31) and x==123:continue
            if not occupied[box(x-1,z-1,3,3)].any():put('lotus',x-1,z-1,kind='lotus')
    for x in (151,167,198):
        for z in (135,153):put('lotus',x-1,z-1,kind='lotus')
    for z,x in rng.permutation(np.argwhere((abs(X)<197)&(abs(Z)<187)&~occupied&~bank&(road==0)))[::8]:
        u,v=int(x-L),int(z-L)
        if free(u-4,v-4,9,9,1):put(str(rng.choice(['pine','elm','sakura'])),u-4,v-4,int(rng.integers(4))*90,'tree',register=False)
    room=(abs(X)<210)&(abs(Z)<198)&~occupied&~bank&(road==0)&(city[Y]==flat)
    for z,x in rng.permutation(np.argwhere(room))[::43]:
        if not room[z-2:z+3,x-2:x+3].all():continue
        city[Y+1,z,x]=g.prop(str(rng.choice(['dda_ba','zhiwu_inf_meihua','zhiwu_inf_songshu_1','dda_aa'])))
        room[z-2:z+3,x-2:x+3]=False
    choice=[B(i) for i in ['short_grass','fern','azure_bluet','oxeye_daisy','allium','pink_tulip','cornflower','white_tulip','poppy','lily_of_the_valley']]
    dots=room&(rng.random(room.shape)<.32)
    flowers=2+((X//21+Z//17)%8)
    a=rng.random(room.shape)
    city[Y+1,dots]=np.array(choice)[np.where(a<.6,0,np.where(a<.8,1,flowers))[dots]]
def stage():
    place();steps();access()
    for car in json.loads((D/'carriages.json').read_text('utf8')):
        clearance[box(car['x'],car['z'],5,10)]=True
    from walk import connect
    connect()
    avenues();crowd()
    # Finish narrow verges with stone and retain broad pockets for planted courtyards.
    margin=(road>=3)
    near=np.zeros_like(margin)
    for ax in (0,1):
        for j in (-2,-1,1,2):near|=np.roll(margin,j,axis=ax)
    empty=(abs(X)<210)&(abs(Z)<198)&~occupied&~bank&(city[Y]==flat)&~original
    verge=empty&near
    city[Y,verge]=B('polished_andesite')
    city[Y,verge&((X+Z)%6==0)]=B('stone_bricks')
    road[verge]=2
    plants()
if __name__=='__main__':stage();print(used)

