"""Build the independent Qingxi survey viewer. Run from the project root."""
import json,base64,gzip,re
import numpy as np
import plates as p
from pathlib import Path
D=p.D
rng=np.random.default_rng(713)
palette=[]
def block(n,**props):
    if isinstance(n,int):return n
    state={'Name':n if ':' in n else 'minecraft:'+n,'Properties':props}
    if state not in palette:palette.append(state)
    return palette.index(state)
block('air')
def arena():
    a=np.zeros((12,48,64),np.uint16)
    def put(x,y,z,w,h,d,n,**pr):
        a[y:y+h,z:z+d,x:x+w]=block(n,**pr)
    put(0,0,0,64,1,48,'stone_bricks')
    put(1,0,1,62,1,46,'smooth_stone')
    for i in [15,44]:put(i,0,0,5,1,48,'polished_diorite')
    put(0,0,37,64,1,8,'polished_diorite')
    for z in [36,45]:put(0,0,z,64,1,1,'polished_andesite')
    for z in [4,30]:
        for j in range(2):
            put(28,1+j,z+j if z==4 else z+1-j,8,1,1,'stone_brick_stairs',facing='south' if z==4 else 'north')
    put(20,1,6,24,2,24,'deepslate_bricks')
    put(21,2,7,22,1,22,'cut_copper')
    put(22,2,8,20,1,20,'spruce_planks')
    for i in range(20):
        for j in range(20):
            r=np.hypot(i-9.5,j-9.5)
            if r<2 or 7<r<8:put(22+i,2,8+j,1,1,1,'chiseled_sandstone')
            if 2<r<3:put(22+i,2,8+j,1,1,1,'polished_blackstone')
    for x in [20,43]:
        for z in [6,29]:
            put(x,2,z,1,2,1,'mangrove_planks')
            put(x,4,z,1,1,1,'lantern')
    v,m,names,pal=p.region('176e0235')
    assert v.shape==(9,23,11)
    for x in [2,51]:
        for y,k,j in zip(*np.where(m)):
            name=names[v[y,k,j]]
            if y in (1,2) and name in ['barrel','lectern','grindstone','chest','jukebox','crafting_table','spruce_stairs','oak_stairs']:continue
            props=pal[v[y,k,j]].get('Properties',{}).copy()
            if x==51:
                rev={'east':'west','west':'east','north':'south','south':'north'}
                props={rev.get(t,t):rev.get(b,b) for t,b in props.items()}
                j,k=10-j,22-k
            put(x+j,y+1,6+k,1,1,1,name,**props)
        for z in [9,15,21]:
            for j in [2,5]:
                put(x+(j if x==2 else 10-j),2,z,1,1,4,'dark_oak_stairs',facing='west' if x==2 else 'east')
    for i in [3,12,51,60]:
        for j in [2,32]:
            put(i-1,1,j-1,3,1,3,'polished_andesite')
            put(i,2,j,1,4,1,'spruce_log')
            for y,r in [(4,2),(5,2),(6,1),(7,0)]:
                put(i-r,y,j-r,2*r+1,1,2*r+1,'azalea_leaves',persistent='true')
    assert not a[1:,:,15:20].any() and not a[1:,:,44:49].any() and not a[1:,37:45].any()
    assert not a[3:,8:28,22:42].any()
    return a

def building():
    a=arena()
    return dict(size=[64,12,48],palette=palette,blocks=[dict(pos=[int(x),int(y),int(z)],state=int(a[y,z,x])) for y,z,x in zip(*np.where(a))])


L=224
B=55
city=np.zeros((124,2*L,2*L),np.uint16)
Z,X=np.mgrid[-L:L,-L:L]
lots=[]
def put(x,y,z,w,h,d,n):
    assert x>=-L and x+w<=L and z>=-L and z+d<=L and B<=y and y+h<=B+len(city)
    city[y-B:y-B+h,z+L:z+L+d,x+L:x+L+w]=block(n)
def paste(x,y,z,a,cut=0):
    h,d,w=a.shape
    zone=city[y-B:y-B+h,z+L:z+L+d,x+L:x+L+w]
    assert zone.shape==a.shape
    if cut:zone[:cut]=0
    np.copyto(zone,a,where=a!=0)
def sample(i,turn,w,d):
    key=p.loadplots()[i-1][2]
    v,m,names,pal=p.region(key)
    lookup=np.array([block(name) for name in names],np.uint16)
    v=np.rot90(np.where(m,lookup[v],0),-turn//90,axes=(1,2))
    # shortcut: scale footprints for massing only. Rebuild enlarged bays before in-game placement.
    for axis,size in [(1,d),(2,w)]:
        if size!=v.shape[axis]:
            v=v.take(np.linspace(0,v.shape[axis]-1,size).round().astype(int),axis)
    return v
def water_gate(g):
    # Local axes: height above the water block, outside to inside, across the channel.
    # The adjacent paving is at 86, the water at 72. Leave the parapet untouched.
    assert g.shape==(18,9,23)
    stone=block('stone_bricks')
    rim=block('polished_andesite')
    base=block('deepslate_bricks')
    for i in range(23):
        r=abs(i-11)
        if r<=5:
            soffit=1+(9,9,9,8,7,5)[r]
            g[soffit:14,2:7,i]=stone
            g[soffit:soffit+2,1:8,i]=rim
        elif r==6:
            g[1:9,1:8,i]=rim
        elif r in (7,8):
            g[1:5,:,i]=base
            g[5:13,1:8,i]=stone
            g[5,:,i]=g[12,:,i]=rim
    for side,outer in [(1,0),(7,8)]:
        g[13,side,3:20]=base
        g[10:13,side,10:13]=block('chiseled_stone_bricks')
        g[11,outer,11]=block('chiseled_sandstone')
        for i in [4,18]:
            g[11,outer,i]=block('dark_oak_log')
            g[10,outer,i]=block('lantern',hanging='true')
    # Check all five deck rows, three clear walking lanes and the entire water passage.
    assert (g[14,2:7]==rim).all() and not g[15:17,4:7].any()
    assert (g[0,:,6:17]==block('water')).all() and not g[1:6,:,6:17].any()
    assert not g[1:10,:,9:14].any()

def streets(sample_plot=sample, plaza=arena, collect=None, *, plant=True):
    a=plaza()
    rows=p.loadplots()
    for i,x,z,t in p.ANNEXES:
        _,name,key,_,_,w,d,turn=rows[i-1]
        if t%180:w,d=d,w
        rows.append((i,name,key,x,z,w,d,t+turn))
    assert len(rows)==58
    land=np.interp(X,[-115,-73,-48,45,118,216],[102,100,86,86,75,75]).round().astype(int)
    bank=np.maximum.reduce([abs(X)-216,abs(Z)-204,abs(X)+abs(Z)-388])
    canal=((abs(X-145)<=5)&(Z<66))|((X>=145)&(abs(Z-65)<=5))
    roads=(abs(X)<9)|((abs(Z-9)<5)&(X>-100))|(abs(X+74)<3)|(abs(Z+94)<3)|(abs(Z-107)<3)|(abs(Z-72)<3)|(abs(Z+111)<3)|(abs(X-135)<3)|(abs(X-156)<3)|(abs(Z-148)<3)
    yard=(bank<=0)&~canal
    clear=yard&~roads&(bank<-8)
    apron=(X>=-32)&(X<32)&(Z>=-32)&(Z<16)
    clear[apron]=False
    used=apron.copy()
    for j,(i,name,key,x,z,w,d,t) in enumerate(rows):
        k=(X>=x)&(X<x+w)&(Z>=z)&(Z<z+d)
        assert not (k&used).any() and bank[k].max()<=0
        used|=k
        y=int(land[z+L+d//2,x+L+w//2])
        if i in [20,21]:y=75
        else:land[k]=y
        clear[max(0,z+L-3):z+L+d+3,max(0,x+L-3):x+L+w+3]=False
        lots.append([name,x,y,z,w,d,i,t])
    land[canal]=72
    land[apron]=86
    for y in range(B,land.max()):
        city[y-B,land>y]=block('stone')
    city[land-B,Z+L,X+L]=np.where(canal,block('water'),np.where(roads,block('polished_andesite'),block('grass_block')))
    for x,z in zip(X[clear][::8],Z[clear][::8]) if plant else ():
        if rng.random()>.10 or not clear[z+L,x+L]:continue
        clear[z+L-5:z+L+6,x+L-5:x+L+6]=False
        y=land[z+L,x+L];h=int(rng.integers(4,10))
        put(x,y+1,z,1,h,1,'spruce_log')
        c=rng.choice(['cherry_leaves','oak_leaves','spruce_leaves','azalea_leaves'])
        for q,r in enumerate([2,3,2,2,1]):
            put(x-r,y+h-2+q,z-r,2*r+1,1,2*r+1,c)
    for name,x,y,z,w,d,i,t in lots:
        sub={1:5,3:2,5:4,14:1,16:2,20:0,21:0,29:3,32:6,35:1,42:5}.get(i,0)
        part=sample_plot(i,t,w,d)
        if collect:collect(name,x,y-sub,z,part,i)
        if i in (3,5):
            # Remove the artificial ground cap only above the source pond.
            wet=np.array([s['Name']=='minecraft:water' for s in palette])[part[:sub+1]].any(axis=0)
            city[y-B,z+L:z+L+d,x+L:x+L+w][wet]=0
        paste(x,y-sub,z,part,sub+1 if i in (32,42) else sub)
    if collect:collect('演武场',-32,86,-32,a,0)
    paste(-32,86,-32,a)
    # Crenellations follow the chamfered curtain wall. Leave three gate passages.
    gates=((abs(X)<6)&(abs(Z)>186))|((X>195)&(abs(Z-9)<6))
    wall=(bank<=0)&(bank>-5)&~gates
    wall_base=np.where(canal,75,land)
    for dz in range(1,15):
        k=wall
        if dz<11:k=wall&~canal
        if dz>11:k=wall&(bank>=-1)&(((X+Z)%5<3)|(dz==12))
        city[wall_base[k]+dz-B,Z[k]+L,X[k]+L]=block('stone_bricks' if dz!=11 else 'polished_andesite')
    water_gate(city[72-B:90-B,L-206:L-197,L+134:L+157])
    water_gate(city[72-B:90-B,L+54:L+77,L+218:L+209:-1].transpose(0,2,1))
    def tower(x,z,y,r,gate=0):
        put(x-r,y,z-r,r*2+1,12,r*2+1,'stone_bricks')
        if gate==1:put(x-5,y,z-r,11,9,r*2+1,0)
        if gate==2:put(x-r,y,z-5,r*2+1,9,11,0)
        for j in [0,1]:
            u=r-1-j*2
            b=y+12+j*8
            put(x-u,b,z-u,2*u+1,5,2*u+1,'white_terracotta')
            for k in [-u,-u//2,0,u//2,u]:
                for f in [-1,1]:
                    put(x+k,b,z+f*u,1,5,1,'mangrove_planks')
                    put(x+u*f,b,z+k,1,5,1,'mangrove_planks')
                    if abs(k)<u:
                        put(x+k+1,b+2,z+f*u,1,2,1,'dark_oak_planks')
                        put(x+f*u,b+2,z+k+1,1,2,1,'dark_oak_planks')
            for t in range(4):
                g=u+2-t
                put(x-g,b+5+t,z-g,2*g+1,1,2*g+1,'deepslate_tiles')
                if t==0:
                    for dx in [-g,g]:
                        for dz in [-g,g]:put(x+dx,b+6,z+dz,1,1,1,'dark_prismarine')
        put(x-r+2,y+29,z,2*r-3,1,1,'dark_prismarine')
    for x,z,r,g in [(0,200,10,1),(0,-200,10,1),(212,9,10,2)]+[(x,z,6,0) for x in (-197,197) for z in (-186,186)]:
        base=int(land[z+L,x+L])+1
        tower(x,z,base,r,g)
        if collect:
            title=('北门' if z<0 else '南门') if g==1 else '东门' if g==2 else ('东' if x>0 else '西')+('北' if z<0 else '南')+'角楼'
            collect(title,x-r-1,base,z-r-1,city[base-B:base-B+30,z-r-1+L:z+r+2+L,x-r-1+L:x+r+2+L].copy(),0)
    for z in range(-185,200,16):
        if -44<z<32:continue
        for x in [-7,6]:
            put(x,87,z,1,4,1,'dark_oak_log')
            direction=1 if x<0 else -1
            put(min(x,x+direction*2),92,z,3,1,1,'dark_oak_planks')
            put(x,91,z,1,1,1,'dark_oak_log')
            put(x+direction*2,91,z,1,1,1,block('lantern',hanging='true'))
    assert (city[72-B,65+L,145+L:]==block('water')).all()
    wet=np.array([v['Name']=='minecraft:water' for v in palette])[city[74-B]]
    assert wet[19+L:55+L,157+L:203+L].sum()>350
    assert wet[76+L:188+L,87+L:193+L].sum()>600
    assert not city[87-B:95-B,-204+L,-4+L:4+L].any()
    assert not city[89-B:99-B,-24+L:-4+L,-10+L:10+L].any()
    return land


def relief(land):
    y,near,width=p.terrain()
    # 7 blocks between samples keeps the pass open and both banks continuous.
    step=2
    y=y[::step,::step].copy()
    z,x=np.mgrid[-2240:2241:7,-2240:2241:7]
    d=np.maximum(abs(x),abs(z))-L
    edge=land[(z+L).clip(0,2*L-1),(x+L).clip(0,2*L-1)]
    a=((d+1)/52).clip(0,1)
    y=y*a+(edge+.65)*(1-a)
    y[(d<0)&(d>=-7)]=edge[(d<0)&(d>=-7)]-.5
    y[d<-7]=62
    path=np.full_like(y,1e6)
    for (u,v),(s,t) in zip(p.ROUTE,p.ROUTE[1:]):
        dx,dz=s-u,t-v
        k=(((x-u)*dx+(z-v)*dz)/(dx*dx+dz*dz)).clip(0,1)
        np.minimum(path,np.hypot(x-u-k*dx,z-v-k*dz),out=path)
    water=(near[::step,::step]<width[::step,::step])&(d>0)
    y[water]=64
    outlet=(x>=224)&(x<=357)&(abs(z-65)<=8)&~water
    y[outlet]=np.maximum(64,73-(x[outlet]-224)/10)
    water|=outlet
    assert (water[329,352:370]).all()
    dz,dx=np.gradient(y,7)
    shade=((1+.67*dx-.22*dz)/np.sqrt(1+dx*dx+dz*dz)).clip(.46,1.22)
    shade+=rng.uniform(-.035,.035,y.shape)
    colors=['76a388','b1b678','899b5b','50774e','285946','4b6152','888474','dedaca','fffbee']
    ramp=[65,81,105,130,185,270,350,421,565]
    c=np.array([list(bytes.fromhex(s)) for s in colors])
    rgb=np.stack([np.interp(y,ramp,k)*shade for k in c.T],axis=-1)
    rgb[(d>=0)&(d<12)]=[132,151,91]
    rgb[water]=[65,155,161]
    rgb[(path<6)&(d>=0)]=[211,175,110]
    # Fixed camera and surveyed sightline to the market.
    j=np.arange(0,1290,2)
    def height(u,v):return y[np.rint((v+2240)/7).astype(int),np.rint((u+2240)/7).astype(int)]
    assert np.all(height(-160+j*160/1290,-1290+j)<282-j*183/1290)
    pts=np.stack([x,y,z],-1)
    def pack(pos,col):
        return np.concatenate([np.round(pos.reshape(-1,3)*4).astype('<i2').view('u1'),np.clip(col.reshape(-1,3),0,255).astype('u1'),np.zeros((pos.size//3,1),'u1')],1)
    trees=(d>20)&~water&(path>14)&(y>68)&(y<386)&(rng.random(y.shape)<np.interp(y,[66,75,98,125,155,320,386],[.07,.022,.017,.48,.73,.55,.03]))
    trees&=~((z<-210)&(z>=-1306)&(abs(x-z*160/1290)<70))
    trees&=np.hypot(x+160,z+1290)>37
    trees&=~((x>198)&(x<410)&(abs(z-65)<24))
    woods=pts[trees].copy()
    woods[:,[0,2]]+=rng.uniform(-2,2,(len(woods),2))
    woods[:,1]-=2
    rng.shuffle(woods)
    leaf=np.array([[29,73,62],[44,83,53],[62,106,67],[89,123,68],[167,82,44],[206,144,117]])
    hue=rng.choice(6,size=len(woods),p=[.29,.21,.24,.17,.05,.04])
    forest=pack(woods,leaf[hue]*shade[trees,None])
    forest[:,9]=rng.integers(10,24,len(woods))
    return pack(pts,rgb),forest

def faces():
    names=[k['Name'].split(':')[-1] for k in palette]
    colors=np.array([p.color(n) for n in names])
    for i,n in enumerate(names):
        for key,c in [('grass_block','84975b'),('water','409d9e'),('polished_andesite','b9ae98'),('stone_bricks','80837a'),('lantern','ffaf38'),('white_terracotta','eddbbc'),('chiseled_sandstone','f9cd68'),('deepslate_tiles','35424a'),('cherry_leaves','ea9486')]:
            if n==key:colors[i]=list(bytes.fromhex(c))
    # Sun from the west. Project the highest visible surface onto the next column.
    height=len(city)-1-(city[::-1]!=0).argmax(0)
    sun=height.copy()
    for k in range(1,2*L):
        sun[:,k]=np.maximum(sun[:,k],sun[:,k-1]-1)
    out=[]
    for f,(axis,sign,bright) in enumerate([(2,1,.71),(2,-1,1.01),(0,1,1.11),(0,-1,.53),(1,1,.85),(1,-1,.79)]):
        visible=(city>0)&(np.roll(city,-sign,axis=axis)==0)
        if axis==0:visible[0]=False
        else:
            s=[slice(None)]*3
            s[axis]=-1 if sign>0 else 0
            visible[tuple(s)]=city[tuple(s)]!=0
        y,z,x=np.where(visible)
        base=colors[city[y,z,x]]
        occlusion=np.clip((sun[z,(x-1).clip(0)]-y-1)*.16,0,.32)
        light=bright*(1-occlusion)+rng.uniform(-.038,.038,len(x))
        col=np.clip(base*light[:,None],0,255).astype('u1')
        pos=np.stack([x-L,y+B,z-L],1).astype('<i2')
        out.append(np.column_stack([pos.view('u1'),col,np.full(len(x),f,'u1')]))
    # A small viewing apron at the measured eye point, outside the city grid.
    front=[]
    def cube(x,y,z,c):
        for f in range(6):
            front.append(list(np.array([x,y,z],'<i2').view('u1'))+list((np.array(c)*[.76,.93,1,.6,.75,.88][f]).astype(int))+[f])
    for x in range(-185,-133):
        for z in range(-1299,-1276):
            cube(x,278,z,(170,161,141) if (x+z)%3 else (160,154,134))
        if abs(x+158)>4:
            cube(x,280,-1277,(144,57,36))
            if x%4==0:cube(x,279,-1277,(83,41,30))
    for x in [-165,-151]:
        for dy in range(1,5):cube(x,278+dy,-1277,(87,71,56) if dy!=3 else (255,174,49))
    out.append(np.array(front,dtype='u1'))
    return np.vstack(out)

def main():
    land=streets()
    ground,forest=relief(land)
    blocks=faces()
    print('Vertices, trees, exposed faces',len(ground),len(forest),len(blocks))
    raw=b''.join(k.tobytes() for k in [ground,forest,blocks])
    assert len(raw)==10*(len(ground)+len(forest)+len(blocks))
    data=base64.b64encode(gzip.compress(raw,compresslevel=4,mtime=0)).decode()
    meta=json.dumps([len(ground),len(forest),len(blocks),lots[:42]],ensure_ascii=False)
    doc=(D/'viewer.html').read_text(encoding='utf8')
    (D/'qingxi-3d.html').write_text(doc.replace('__META__',meta).replace('__BINARY__',data),encoding='utf8')
if __name__=='__main__':main()

