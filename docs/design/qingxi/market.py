"""Qingxi market review edition. Run from project root, no live world writes."""
import json, zipfile
from collections import Counter
import numpy as np
import plates as b
import game as g
from preview import B,L,X,Z,block,city,palette,paste
import preview as p

OUT=b.D/'market'
# width, depth, height, fascia, counter from left to right. @ uses project furniture.
DESIGNS=[
 ('竹影茶摊',5,3,4,'bamboo_slab','@zhuyi . @qhc_2x . @zhuyi','竹檐下留双座，茶案居中'),
 ('磨刀修器',4,3,3,'spruce_slab','anvil . grindstone smithing_table','敞架旁设磨轮、锻台与砧座'),
 ('炊饼摊',5,3,4,'orange_wool','@madai @huolu barrel . .','半幅暖篷，炉边堆粮袋'),
 ('醉仙酒摊',5,3,5,'red_wool','@jiutan . @jiutan barrel .','挑高酒幌，坛桶分列'),
 ('灵草香囊',6,3,4,'green_wool','@qhc_1 potted_fern . potted_azalea_bush @luokuanga .','药柜沿后墙，案前陈草木'),
 ('糖画摊',4,3,4,'yellow_wool','@huolu . @shuanpan .','单杆小篷，铜炉配算筹'),
 ('时蔬瓜果',6,4,4,'lime_wool','@luokuanga melon pumpkin . hay_block @luokuanga','两层果架，高低错落'),
 ('河鲜鱼摊',5,3,4,'cyan_wool','barrel @luokuanga . water_cauldron .','临河挂网，桶篓分开'),
 ('锦绣油纸伞',6,4,5,'magenta_wool','loom . pink_wool . cyan_wool .','叠色绸架，撑伞挑出檐线'),
 ('墨香书画',6,4,4,'blue_wool','lectern @bijia . @qhc_2x . bookshelf','背设书架，笔筒与青花瓶分置')]
SITES=[(1,-8,-164,86,90),(2,6,-147,86,270),(3,-8,-119,86,90),
       (4,6,-81,86,270),(5,-8,-53,86,90),(6,6,-42,86,270),
       (7,160,-74,75,270),(8,129,-64,75,90),(9,38,14,86,0),
       (10,-9,125,86,90),(3,6,27,86,270),(5,-8,47,86,90),
       (6,6,80,86,270),(1,-8,161,86,90),(7,171,14,75,0)]

def stall(i):
    title,w,d,h,cloth,wares,_=DESIGNS[i-1]
    a=np.zeros((h,d,w),np.uint16)
    pole=block('dark_oak_fence',north='false',south='false',west='false',east='false')
    top=3 if i!=2 else 2
    if i==6:
        a[:3,2,1]=pole
        a[3,1,:]=a[3,:,1:3]=block(cloth)
    else:
        a[:top,-1,0]=a[:top,-1,-1]=block('stripped_spruce_log')
        a[top,-1]=block('spruce_planks')
        if i!=2:
            end=3 if i==3 else w
            a[top,:-1,:end]=block('spruce_slab',type='bottom')
            a[top,0,:end]=block(cloth,type='bottom') if i==1 else block(cloth)
            if i not in (1,3,9):
                a[top,0,1:end:2]=block('white_wool')
            if i in (1,7,8,10):
                a[top,1,0]=a[top,1,-1]=block('dark_oak_planks')
    for x,n in enumerate(wares.split()):
        if x==w-1 and n=='.':continue
        if n in ('anvil','grindstone','smithing_table','water_cauldron','loom','lectern','@zhuyi'):
            a[0,0,x]=g.prop('zhuyi','south') if n=='@zhuyi' else (
                block(n,level='3') if n=='water_cauldron' else block(n) if n=='smithing_table' else block(n,facing='north'))
        else:
            a[0,0,x]=block('spruce_planks' if x%2 else 'barrel',**({} if x%2 else {'facing':'north'}))
            if n!='.':a[1,0,x]=g.prop(n[1:],'north') if n.startswith('@') else block(n)
    if i==1:a[2,-1,1:4]=block('bamboo_trapdoor',open='true',facing='north',half='top')
    if i==2:a[0,-1,1:3]=[block('crafting_table'),block('barrel')]
    if i==3:a[0,-1,1]=g.prop('madai')
    if i==4:
        a[3:5,-1,0]=pole
        a[4,-1,1:3]=block('red_wool')
        a[0,-1,2:4]=g.prop('jiutan')
    if i==5:a[:2,-1,1:-1]=block('barrel',facing='north')
    if i==7:
        a[0,-1,1:-1]=block('oak_planks')
        a[1,-1,1:-1]=[block('melon'),g.prop('luokuanga'),block('hay_block'),block('pumpkin')]
    if i==8:a[2,-1,1:3]=block('cobweb')
    if i==9:
        a[:4,2,2]=pole
        a[3,1:4,1:4]=block('pink_wool')
        a[3,1:4,2]=a[3,2,1:4]=block('red_wool')
        a[4,2,2]=block('mangrove_slab')
        a[:2,-1,4]=block('cyan_wool')
    if i==10:a[:2,-1,1:-1]=block('bookshelf')
    if i not in (2,6):
        x={1:1,3:0,4:1,5:2,7:3,8:2,9:1,10:2}[i]
        if i==3:
            a[1,0,0]=0
            a[0,-1,2]=g.prop('madai')
        assert not a[1,0,x]
        ok=g.lamp(a,x,2,0)
        assert ok and g.lamps(a)==1,title
    assert not a[:2,1].any() and not a[:2,1:-1,-1].any(),title
    return a

def rotate(a,t):
    if not t:return a
    lut=np.zeros(len(palette),np.uint16)
    for k in np.unique(a):
        s=palette[k]
        if s['Name'].startswith('xianmen:'):
            face=g.dirs.index(s['Properties']['facing'])
            lut[k]=block(s['Name'],facing=g.dirs[(face+t//90)%4])
        else:lut[k]=g.oriented(s,t)
    return np.rot90(lut[a],-t//90,axes=(1,2))

def drawings(models):
    OUT.mkdir(exist_ok=True)
    for batch in [0,5]:
        b.page('A'+str(1+batch//5),'清溪城  ·  沿街百业','正面朝街    /    每小格为一方块    /    家具按占位示意','木构摊铺     0'+str(batch//5+1)+'   /   02',h=1680,w=1860)
        for x,t in zip([106,796,1160,1540],['业态与陈设','临街正立面','侧立面','屋顶平面']):
            b.txt(x,227,t,26,b.PAL,2,'lm' if x==106 else 'mm')
        names=[g.name(k) for k in range(len(palette))]
        for j,a in enumerate(models[batch:batch+5]):
            i=batch+j
            title,w,d,h,cloth,_,note=DESIGNS[i]
            y=262+j*259
            b.line((70,y,1790,y),b.GRID,2)
            b.badge(110,y+65,str(i+1),r=25)
            b.txt(157,y+63,title,39,b.INK,1)
            b.txt(94,y+130,f'面宽 {w}    进深 {d}    总高 {h}',24,b.GOLD,2)
            b.txt(94,y+184,note,22,b.PAL)
            for k,cx in enumerate((796,1160,1540)):
                b.grid(cx-135,y+17,270,225,45)
                v=a[:,::-1,::-1] if k==0 else a[:,:,::-1] if k==2 else a
                pic=b.view(v,v!=0,names,palette,k,45)
                b.im.paste(pic,(cx-pic.width//2,y+242-pic.height),pic)
        b.save('market/stalls-'+str(1+batch//5))

def layout(land,models):
    reserved=np.zeros(land.shape,bool)
    for i,x,z,y,t in SITES:
        a=rotate(models[i-1],t)
        h,d,w=a.shape
        ys,zs,xs=slice(y+1-B,y+1-B+h),slice(z+L,z+L+d),slice(x+L,x+L+w)
        assert (land[zs,xs]==y).all() and not city[ys,zs,xs].any(),(i,x,z)
        assert not (abs(X[zs,xs])<=4).any()
        paste(x,y+1,z,a)
        reserved[z+L-2:z+L+d+2,x+L-2:x+L+w+2]=True
    return reserved

def plant(land,reserved):
    import cv2
    rng=np.random.default_rng(316)
    counts=Counter()
    free=(city[land-B,Z+L,X+L]==block('grass_block')) & ~reserved
    free&=(abs(X)<209)&(abs(Z)<196)&(abs(X)+abs(Z)<378)
    for _,x,y,z,w,d,_,_ in p.lots:
        free[z+L-1:z+L+d+1,x+L-1:x+L+w+1]=False
    # Keep the western court's axial approach and cross paths open between planted beds.
    lawn=(abs(X+136)<=28)&(Z>=-31)&(Z<=30)&(abs(X+136)>5)&(abs(Z)>3)
    free|=lawn&(land==102)&(city[102-B]==block('grass_block'))
    free[L-33:L+17,L-33:L+33]=False
    top=len(city)-1-(city[::-1]!=0).argmax(axis=0)+B
    free&=top==land
    room=cv2.distanceTransform(free.astype('uint8'),cv2.DIST_C,3)
    options=['dda_aa','dda_ba','zhiwu_inf_meihua','zhiwu_inf_songshu_1','pine','blossom','elm']
    radius=[4,2,3,4,4,4,4]
    for zz,xx in rng.permutation(np.argwhere(room>=2)):
        if room[zz,xx]<2:continue
        x,z,y=int(xx)-L,int(zz)-L,int(land[zz,xx])+1
        fits=[i for i,r in enumerate(radius) if r<=room[zz,xx]]
        if len(fits)==1 and rng.random()>.012:continue
        k=int(rng.choice(fits))
        r=radius[k]
        if k==0 and abs(x-145)>26 and rng.random()<.7:continue
        choice=options[k]
        if k<4:
            p.put(x,y,z,1,1,1,g.prop(choice,str(rng.choice(g.dirs))))
        else:
            height=int(rng.integers(6,10) if k==4 else rng.integers(4,7))
            wood,leaf=[('spruce','spruce'),('cherry','cherry'),('oak','oak')][k-4]
            log=block(wood+'_log',axis='y')
            leaves=block(leaf+'_leaves',persistent='true')
            p.put(x,y,z,1,height,1,log)
            twist=int(rng.integers(4))
            for j in range(4):
                dx,dz=[(1,0),(0,1),(-1,0),(0,-1)][(twist+j)%4]
                by=y+height-1-j//2
                length=1 if j==0 else 2
                if k==4:by-=j//2
                for n in range(1,length+1):
                    p.put(x+dx*n,by,z+dz*n,1,1,1,block(wood+'_log',axis='x' if dx else 'z'))
                for dy in (0,1):
                    for u in range(-2,3):
                        for v in range(-2,3):
                            if u*u+v*v>4.6-dy*2+rng.uniform(-1,1):continue
                            cell=(by+dy-B,zz+dz*length+v,xx+dx*length+u)
                            if not city[cell]:city[cell]=leaves
            p.put(x,y+height,z,1,2 if k==4 else 1,1,leaves)
        counts[choice]+=1
        gap=r+int(rng.integers(3,7))
        room[zz-gap:zz+gap+1,xx-gap:xx+gap+1]=0
        free[zz-r:zz+r+1,xx-r:xx+r+1]=False
    noise=cv2.resize(rng.random((68,68)),land.shape,interpolation=cv2.INTER_CUBIC)
    dots=free & (rng.random(land.shape)<np.clip(.07+.57*noise,0,.71))
    for zz,xx in np.argwhere(dots):
        k=rng.random()
        n='short_grass' if k<.61 else 'fern' if k<.87 else ('azure_bluet' if noise[zz,xx]<.66 else 'oxeye_daisy') if k<.96 else 'flowering_azalea'
        city[land[zz,xx]+1-B,zz,xx]=block(n)
        counts[n]+=1
    assert all(counts[k] for k in options) and (lawn&dots).sum()>100
    return counts

BOATS=[(141.5,72.94,-55.5,'boat','spruce',0),(149.5,72.94,34.5,'chest_boat','oak',180),
       (188.5,72.94,61.5,'boat','bamboo',90)]

def water():
    # Three recessed quays, each with two stair treads down to the waterline.
    for x,z,dx,dz,face in [(139,-59,-1,0,'west'),(151,32,1,0,'east'),(187,59,0,-1,'north')]:
        for t in range(5):
            for j in range(2):
                xx,zz=x+dx*j+abs(dz)*t+L,z+dz*j+abs(dx)*t+L
                assert g.name(city[75-B,zz,xx]) in ('grass_block','polished_andesite')
                city[73+j-B:76-B,zz,xx]=0
                city[73+j-B,zz,xx]=block('spruce_stairs',facing=face,half='bottom')
                city[72+j-B,zz,xx]=block('stripped_spruce_log')
            if t in (0,4):
                p.put(x+abs(dz)*t,74,z+abs(dx)*t,1,1,1,'dark_oak_fence')
        for t in (-2,-1,5,6):
            xx,zz=x+abs(dz)*t+L,z+abs(dx)*t+L
            if g.name(city[75-B,zz,xx])!='grass_block' or city[76-B:,zz,xx].any():continue
            if t in (-2,6):
                city[72-B:76-B,zz,xx]=block('stripped_spruce_log')
                city[76-B,zz,xx]=g.prop('shidenga')
            else:
                city[75-B,zz,xx]=block('polished_andesite')
                city[76-B,zz,xx]=block('andesite_wall')
    v,m,n,pal=b.region('8477dcaa')
    flower=np.zeros((2,3,3),np.uint16)
    for pos in np.ndindex(flower.shape):
        y,z,x=pos
        k=v[y+3,z+12,x+17]
        if n[k] in ('pearlescent_froglight','green_wool','pink_stained_glass','pink_stained_glass_pane'):
            flower[pos]=g.oriented(pal[k],0)
    assert np.count_nonzero(flower)==10
    rng=np.random.default_rng(812)
    sites=[]
    pads=0
    wet_ids=np.array([g.name(i)=='water' for i in range(len(palette))])
    for y,x,z,w,d,limit in [(100,-199,114,123,62,4),(99,-204,-177,76,52,4),(74,87,76,106,112,5),(74,157,19,46,36,4)]:
        s=city[y-B:,z+L:z+L+d,x+L:x+L+w]
        wet=wet_ids[s[0]]&~s[1:4].any(axis=0)
        initial=int(wet.sum())
        candidates=rng.permutation(np.argwhere(wet))
        if x==157:candidates=[(10,4),(20,12),(10,25),(15,33)]
        count=0
        for zz,xx in candidates:
            if min(zz,xx,d-zz-1,w-xx-1)<2 or not wet[zz-1:zz+2,xx-1:xx+2].all():continue
            paste(x+int(xx)-1,y,z+int(zz)-1,flower)
            sites.append((x+int(xx),y,z+int(zz)))
            wet[max(0,zz-5):zz+6,max(0,xx-5):xx+6]=False
            count+=1
            if count==limit:break
        assert count and initial>=250,(x,initial,count)
        for zz,xx in rng.permutation(np.argwhere(wet))[:9]:
            for dz,dx in [(0,0),(1,0),(1,1),(-1,1)]:
                u,v=zz+dz,xx+dx
                if 0<=u<d and 0<=v<w and wet[u,v] and rng.random()<.75:
                    s[1,u,v]=block('lily_pad')
                    wet[u,v]=False
                    pads+=1
    lane=((abs(X-145)<=2)&(Z<=65))|((X>=145)&(abs(Z-65)<=2))
    for z in range(-181,47,13):
        for x in (140,150):
            if any(abs(z-q[2])<9 for q in BOATS) or abs(z-9)<8:continue
            for dx,dz in [(0,0),(0,1),(1 if x==140 else -1,2)]:
                col=city[72-B:,z+dz+L,x+dx+L]
                if col[0]==block('water') and not col[1:5].any():
                    col[1]=block('lily_pad')
                    pads+=1
    for x,y,z,kind,wood,yaw in BOATS:
        xx,zz=int(np.floor(x))+L,int(np.floor(z))+L
        w,d=(4,1) if yaw==90 else (1,4)
        a=city[72-B:76-B,zz-d:zz+d+1,xx-w:xx+w+1]
        assert (a[0]==block('water')).all() and not a[1:].any()
    assert (city[72-B,lane]==block('water')).all() and not city[73-B:76-B,lane].any()
    return dict(lotus=sites,pads=pads,channelCells=int(lane.sum()))

PART=g.PART/'market'

def export(key,a,boats=()):
    g.lamps(a)
    g.nbt(PART/(key+'.nbt'),a,boats)
    g.litematic(OUT/(key+'-review.litematic'),a,boats)
    previous=b.A
    try:
        b.A=OUT
        v,m,n,pal=b.region(key)
        ids=np.array([block(k['Name'],**k.get('Properties',{})) for k in pal])
        assert np.array_equal(ids[v],a),key
    finally:b.A=previous

def samples(models):
    street=np.zeros((7,17,43),np.uint16)
    street[0]=block('stone_bricks')
    street[0,5:12]=block('polished_andesite')
    street[0,5:12,::7]=block('smooth_stone')
    street[0,5::6,:]=block('chiseled_stone_bricks')
    street[0,:4]=street[0,-4:]=block('spruce_planks')
    for x in (1,9,17,25,33,41):
        for z,direction in [(0,1),(16,-1)]:
            street[1:5,z,x]=block('stripped_dark_oak_log')
            street[5,[z,z+direction,z+2*direction],x]=block('dark_oak_planks')
            street[4,z+2*direction,x]=block('lantern',hanging='true')
            street[6,z,x]=block('deepslate_tile_slab',type='bottom')
            street[1,z+direction,x]=g.prop('qhc_1' if x%3 else 'luokuanga')
    assert not street[1:,4:13].any()
    for i,a in enumerate(models):
        export('stall%02d'%(i+1),a)
        h,d,w=a.shape
        x=2+8*(i%5)
        z=4-d if i<5 else 13
        street[1:h+1,z:z+d,x:x+w]=rotate(a,180 if i<5 else 0)
    assert not street[1:,4:13].any()
    export('street',street)
    # A closed test basin prevents water from spilling into a review world.
    quay=np.zeros((6,25,39),np.uint16)
    quay[:5]=block('stone_bricks')
    quay[4]=block('grass_block')
    quay[1:5,1:-1,4:15]=0
    quay[1,1:-1,4:15]=block('water')
    for j in range(2):
        sx,sz=(139,-59) if not j else (151,32)
        qx,qz=(2,4) if not j else (15,15)
        xx=sx-1 if not j else sx
        quay[:6,qz:qz+5,qx:qx+2]=city[71-B:77-B,sz+L:sz+L+5,xx+L:xx+L+2]
    quay[1,1:-1,4:15]=block('water')
    quay[4,3:22,20:36]=block('water')
    for x,z in [(23,6),(32,9),(25,16),(32,18)]:
        quay[4:6,z-1:z+2,x-1:x+2]=city[74-B:76-B,28+L:31+L,160+L:163+L]
    for x,z in [(21,7),(22,7),(21,8),(30,11),(29,11),(30,12),(33,16),(34,17)]:
        quay[5,z,x]=block('lily_pad')
    quay[5,5,17]=g.prop('dda_aa')
    quay[5,12,17]=g.prop('dda_ba')
    quay[5,19,18]=g.prop('zhiwu_inf_meihua')
    for x in (18,19,36,37):
        for z in range(2,23,3):
            if not quay[5,z,x]:quay[5,z,x]=block('fern' if z%2 else 'short_grass')
    quay[5,3,36]=g.prop('zhiwu_inf_songshu_1')
    for x in (3,15):
        for z in range(1,24):
            if g.name(quay[4,z,x])!='grass_block':continue
            quay[4,z,x]=block('polished_andesite')
            if z in (2,10,13,21):
                quay[1:5,z,x]=block('stripped_spruce_log')
                quay[5,z,x]=g.prop('shidenga')
            elif z%3:quay[5,z,x]=block('andesite_wall')
    for z in (0,24):
        quay[4,z,3:16]=block('mossy_stone_bricks')
        for x in range(4,15,2):quay[5,z,x]=block('flowering_azalea_leaves',persistent='true')
    for z in (3,12,19):
        quay[5,z,0]=g.prop('dda_ba' if z==12 else 'zhiwu_inf_meihua')
    for x,z in ((1,1),(1,9),(2,13),(17,2),(17,15),(22,1),(26,22),(29,1),(33,23),(37,14)):
        quay[5,z,x]=block('flowering_azalea')
    for x,z in ((4,11),(5,11),(4,12),(14,6),(13,7),(14,8)):
        quay[2,z,x]=block('lily_pad')
    export('quay',quay,[(5.5,1.94,6.5,'boat','spruce',0),(13.5,1.94,17.5,'chest_boat','oak',180),(5.5,1.94,17.5,'boat','bamboo',0)])

def assemble(models):
    land=p.streets(g.plot,g.arena,plant=False)
    g.street_details(land)
    main=city[:, :,L-4:L+5].copy()
    reserved=layout(land,models)
    waters=water()
    counts=plant(land,reserved)
    assert np.array_equal(main,city[:,:,L-4:L+5])
    samples(models)
    a=city[68-B:168-B]
    assert not city[168-B:].any()
    ships=[(x+L,y-68,z+L,k,w,r) for x,y,z,k,w,r in BOATS]
    g.litematic(OUT/'qingxi-market.litematic',a,ships)
    stats=Counter()
    for i,n in enumerate(np.bincount(a.ravel())):
        if n and i:stats[g.name(i)]+=int(n)
    from package_city import check_city
    check_city(OUT/'qingxi-market.litematic',dict(stats))
    report=dict(stalls=[d[0] for d in DESIGNS],sites=SITES,plants=counts,water=waters,boats=BOATS,
                lamps=g.lamps(a),blocks=sum(stats.values()),origin=[-224,68,-224])
    (OUT/'review.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
    print(report)
    b.page('B1','清溪城  ·  市集与水路','以西北角为原点    /    北向上','独立投影     448 × 448 格',w=1740,h=1640)
    top=len(a)-1-(a[::-1]!=0).argmax(axis=0)
    ids=a[top,Z+L,X+L]
    rgb=np.array([b.color(g.name(i)) for i in range(len(palette))])[ids]
    shade=1+np.clip(.06*(top-np.roll(top,1,0))+.04*(top-np.roll(top,1,1)),-.27,.16)
    rgb=np.clip(rgb*shade[:,:,None],0,255).astype('uint8')
    b.im.paste(b.Image.fromarray(rgb).resize((1280,1280),b.Image.Resampling.NEAREST),(70,221))
    def point(x,z):return (int(70+(x+224)*1280/448),int(221+(z+224)*1280/448))
    for i,x,z,y,t in SITES:
        w,d=DESIGNS[i-1][1:3]
        if t%180:w,d=d,w
        b.badge(*point(x+w/2,z+d/2),str(i),r=15)
    for x,y,z,*_ in BOATS:b.badge(*point(x,z),'B',b.INK,14)
    for x,y,z in waters['lotus']:
        u,v=point(x,z)
        b.g.ellipse((u-5,v-5,u+5,v+5),'#f5a7af',b.INK)
    for i,d in enumerate(DESIGNS):
        b.badge(1408,268+i*72,str(i+1))
        b.txt(1445,268+i*72,d[0],26)
    b.line((1380,992,1674,992))
    b.badge(1408,1042,'B',b.INK)
    b.txt(1445,1042,'临河泊位',26)
    b.g.ellipse((1398,1104,1418,1124),'#f5a7af',b.INK)
    b.txt(1445,1114,'新添荷花',26)
    for i,t in enumerate(['15 处摊位','3 处临水木阶','5 格主航道','9 格主街保留带']):
        b.txt(1392,1230+64*i,t,26,b.PAL)
    b.save('market/map')

if __name__=='__main__':
    models=[stall(i) for i in range(1,11)]
    drawings(models)
    assemble(models)
