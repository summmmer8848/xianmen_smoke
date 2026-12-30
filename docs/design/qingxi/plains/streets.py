from city import *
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
    apron&=~(occupied|bank|(road!=0))
    road[apron]=2
    city[Y,apron]=B('polished_andesite')
    # Join the boat landing, the south gate and the palace's central front court.
    for x,z,w,d in [(116,-68,5,4),(-17,80,35,21),(-15,186,31,6),(-5,97,11,5)]:
        s=box(x,z,w,d);mask=~occupied[s]&~bank[s]&(road[s]==0)
        road[s][mask]=2;city[Y][s][mask]=B('polished_andesite')
    # Match the original half-slab terrace to street height and extend paving over grass to the building footprint.
    for o in lots:
        if o['kind']!='house':continue
        x,z,w,d=[o[j] for j in ('x','z','w','d')]
        s=box(x,z,w,d)
        gnd=city[Y][s];a=model(o['key'],o['t']);base=meta[o['key']]['base']
        blockmask=(a[max(0,base):base+4]!=0).any(axis=0)
        iz,ix=np.mgrid[:d,:w]
        for j in (0,1):
            b=blockmask if j==0 else blockmask.T
            for i in range(len(b)):
                vals=np.flatnonzero(b[i])
                if len(vals):
                    for q in [*range(vals[0]),*range(vals[-1]+1,len(b[i]))]:
                        xx,zz=(q,i) if j==0 else (i,q)
                        if gnd[zz,xx]==flat and (abs(xx-w//2)<=2 if j else abs(zz-d//2)<=2):
                            gnd[zz,xx]=B('polished_andesite')
        if o['key']=='44':
            for j in range(4):
                a1=np.rot90(gnd,j)
                a1[0:2,30:55]=B('polished_andesite')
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
def add_wells():
    for x,z in [(-188,-188),(-95,61),(92,57)]:
        if not free(x,z,9,9):continue
        put('well',x,z,kind='well')
        s=box(x-2,z-2,13,13);ring=~occupied[s]&(road[s]==0)
        road[s][ring]=2;city[Y][s][ring]=B('polished_andesite')
    assert used['well']>=2,used['well']
def crowd():
    # Frontage sites face a continuous public street, never another building or a blank patch of lawn.
    line=[]
    for x,z,u,v,width in segments:
        if width<5:continue
        for i in range(6,max(u-x,v-z)-4,3):
            for f in [-1,1]:
                line.append((x if x==u else x+i,z if z==v else z+i,f if x==u else 0,f if z==v else 0,width))
    def site(k,p,kind):
        a,b,dx,dz,width=p;t=90 if dx==-1 else 270 if dx==1 else 180 if dz==-1 else 0
        if kind=='lamp':t=0 if dx else 90
        h,d,w=model(k,t).shape
        if kind=='lamp' and k=='ivory':
            # the beam runs perpendicular to the road; root it on the sidewalk
            t=90 if dx else 0
            h,d,w=model(k,t).shape
        x=a+(width//2+1 if dx>0 else -width//2-w+1 if dx<0 else -w//2)
        z=b+(width//2+1 if dz>0 else -width//2-d+1 if dz<0 else -d//2)
        return x,z,w,d,t
    selected=[]
    rng=np.random.default_rng(9127)
    rng.shuffle(line)
    # Reserve opposed lamps first along the entrance axis and the main east-west street.
    for k in ('red','ivory','red','ivory'):
        for a,b,dx,dz,width in line:
            if width<9 or (a*b!=0 and b!=9):continue
            if (k=='red')!=(b!=9):continue
            if any((a-u)**2+(b-v)**2<17**2 for u,v in selected):continue
            spots=[site(k,(a,b,dx*f,dz*f,width),'lamp') for f in (-1,1)]
            if all(free(x,z,w,d) for x,z,w,d,t in spots):
                for x,z,w,d,t in spots:put(k,x,z,t,'lamp')
                selected.append((a,b))
    stalls=[]
    for j in range(34):
        k='s'+str((j*7)%10+1)
        best=None
        for p in line:
            a,b,dx,dz,width=p
            x,z,w,d,t=site(k,p,'stall')
            if not free(x,z,w,d,1):continue
            distance=min([((a-u)**2+(b-v)**2)**.5 for u,v,_ in stalls] or [300])
            if distance<14 or any(key==k and (u-a)**2+(v-b)**2<90**2 for u,v,key in stalls):continue
            weight=(40 if width==9 else 0)+min(70,distance)-.08*(abs(a)+abs(b))
            if best is None or weight>best[0]:best=weight,x,z,w,d,t,a,b
        if not best:continue
        _,x,z,w,d,t,a,b=best;put(k,x,z,t,'stall')
        city[Y][box(x,z,w,d)]=B('polished_andesite')
        stalls.append((a,b,k))
    assert len(stalls)>=30,len(stalls)
    lamps=[]
    for p in sorted(line,key=lambda p:-p[-1]):
        a,b,dx,dz,width=p
        if any((a-u)**2+(b-v)**2<15**2 for u,v in selected):continue
        if any((a-u)**2+(b-v)**2<24**2 and dx==r and dz==s for u,v,r,s in lamps):continue
        for k in (('ivory','red') if (len(lamps)%3==0) else ('red',)):
            x,z,w,d,t=site(k,p,'lamp')
            if not free(x,z,w,d):continue
            put(k,x,z,t,'lamp');lamps.append((a,b,dx,dz));break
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
    place();access();add_wells()
    from walk import connect
    connect()
    crowd();plants()
if __name__=='__main__':stage();print(used)

