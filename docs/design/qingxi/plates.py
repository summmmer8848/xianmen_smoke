"""Plot only 2D survey plates. Run from the project root with Python, Numpy and Pillow."""
import gzip,io,math,re,struct,zipfile
from pathlib import Path
from functools import lru_cache
import numpy as np
from PIL import Image,ImageDraw,ImageFont
D=Path(__file__).resolve().parent
A=Path('.modmind/attachments')
PAPER='#f7f3e6'; INK='#163f40'; PAL='#51726e'; GOLD='#ae8651'; RED='#ae482f'; GRID='#e8e4d6'
@lru_cache(None)
def font(size,face):
    return ImageFont.truetype('C:/Windows/Fonts/'+['msyh.ttc','STKAITI.TTF','msyhbd.ttc','consola.ttf'][face],size)
def txt(x,y,s,sz=26,co=INK,f=0,a='lm'):
    g.text((x,y),str(s),font=font(sz,f),fill=co,anchor=a)
def line(p,c=GOLD,w=2):
    g.line(p,fill=c,width=w,joint='curve')
def box(b,fill=None,edge=None,w=1):
    g.rectangle(b,fill,edge,width=w)
def page(n,name,sub,right,h=1380,w=2160):
    global im,g,W,H
    W,H=w,h
    im=Image.new('RGB',(W,H),PAPER);g=ImageDraw.Draw(im)
    box((24,24,W-25,H-25),None,INK,3);box((32,32,W-33,H-33),None,GOLD,1)
    box((68,62,162,155),RED);box((74,68,156,149),None,'#f0ceb1',2)
    txt(115,111,n,39,PAPER,3,'mm')
    txt(191,106,name,63,INK,1)
    txt(W-68,86,right,29,INK,2,'rm')
    txt(W-68,133,sub,23,PAL,0,'rm')
    line((68,182,W-68,182),INK,3)
    line((68,H-102,W-68,H-102))
    txt(68,H-68,'仙 门     /     清 溪 城      ·      二 维 审 阅 稿',22,PAL)
    txt(W-68,H-68,'QINGXI    /    01      +      '+str(n),25,INK,3,'rm')
def save(path):
    im.save(D/(path+'.png'))
def badge(x,y,s,co=RED,r=18):
    g.ellipse((x-r,y-r,x+r,y+r),co,PAPER,2);txt(x,y,s,int(r*1.1),PAPER,3,'mm')
def grid(x,y,w,h,n=32):
    for a in range(x,x+w+1,n):line((a,y,a,y+h),GRID,1)
    for b in range(y,y+h+1,n):line((x,b,x+w,b),GRID,1)
def region(key):
    return load_region(next(A.glob(key+'-*.litematic')))

def read_nbt(path, *, full_city=False):
    with gzip.open(path,'rb') as z:
        b=z.read((48 if full_city else 16)*1024**2)
        assert not z.read(1)
    f=io.BytesIO(b)
    def val(t):return struct.unpack('>'+t,f.read(struct.calcsize('>'+t)))[0]
    def st():return f.read(val('H')).decode('utf8','replace')
    def tag(t,depth=0):
        assert depth<64
        if 1<=t<=6:return val('bhiqfd'[t-1])
        if t==8:return st()
        if t in (7,9,11,12):
            if t==9:typ=val('B')
            n=val('i');assert 0<=n<=len(b)
            if t==9:return [tag(typ,depth+1) for _ in range(n)]
            dt=np.dtype({7:'u1',11:'>i4',12:'>u8'}[t])
            return np.frombuffer(f.read(n*dt.itemsize),dtype=dt,count=n)
        if t==10:
            a={}
            while (k:=val('B')):
                label=st();a[label]=tag(k,depth+1)
            return a
        raise ValueError(t)
    assert val('B')==10
    st()
    return tag(10)

def load_region(path, *, full_city=False):
    rs=read_nbt(path,full_city=full_city)['Regions'];assert len(rs)==1
    r=next(iter(rs.values()))
    w,h,d=[abs(r['Size'][i]) for i in 'xyz']
    pal=r['BlockStatePalette'];n=w*h*d
    bits=max(2,(len(pal)-1).bit_length())
    words=np.append(r['BlockStates'].astype(np.uint64),np.uint64(0))
    if full_city:
        assert (w,h,d)==(448,100,448) and 2<=bits<=16
    else:
        assert 0<n<16000000
    assert len(words)==1+(bits*n+63)//64
    v=np.zeros(n,np.uint16)
    for i in range(0,n,300000):
        pos=np.arange(i,min(n,i+300000),dtype=np.uint64)*bits
        k=pos>>6;s=pos&63
        v[i:i+len(k)]=((words[k]>>s)|(words[k+1]<<(64-s)))&((1<<bits)-1)
    names=[k['Name'].split(':')[-1] for k in pal]
    v=v.reshape(h,d,w)
    mask=np.array([k not in ('air','cave_air','void_air','light','barrier','structure_void') for k in names])[v]
    if full_city:return v,mask,names,pal
    slices=[]
    for axes in ((1,2),(0,2),(0,1)):
        a=np.where(mask.any(axis=axes))[0]
        slices.append(slice(a[0],a[-1]+1))
    return v[tuple(slices)],mask[tuple(slices)],names,pal

def color(n):
    for pat,hexcode in [
      ('lantern|froglight|glowstone|campfire|torch|bell','eeb74f'),('banner|red_wool|red_carpet','c8482e'),
      ('orange_wool|pumpkin','d27637'),('yellow_wool','deb85c'),('magenta_wool','a65076'),('blue_wool','426286'),
      ('lime_wool|melon','90aa50'),('garden_hanart_mod_qhc','6c9bb3'),('garden_hanart_mod','935939'),
      ('cherry_leaves|petals|pink','d89285'),('water|ice|blue_glass','6faaa9'),('glass','a6c9bf'),
      ('leaves|grass|moss|azalea|lily|vine|fern','597f55'),('bamboo','92955a'),('wheat|hay','cca445'),
      ('prismarine|warped|cyan|green','326961'),('black|deepslate|anvil|hopper|nether_brick','344047'),
      ('red_nether_brick|^brick|red_|mangrove|jungle|terracotta|acacia','99583d'),('white|birch|quartz|diorite|sandstone|calcite','e9ddbd'),
      ('dark_oak|log|wood|lectern','583c31'),('spruce|barrel|bookshelf|chest|oak','936749'),('andesite|stone|wall|cobble|tuff','8b918a'),
      ('dirt|mud|farmland','866849'),('flower|poppy','cd6758')]:
        if re.search(pat,n):break
    else:hexcode='929283'
    return np.array(list(bytes.fromhex(hexcode)),float)
def view(v,m,names,pal,side,scale):
    # Parallel rays through the input palette. Partial blocks use their occupied grid cell.
    arr=[lambda a:a[::-1,::-1].transpose(1,0,2),lambda a:a[::-1,:,::-1].transpose(2,0,1)[:,:,::-1],lambda a:a[::-1]][side]
    p=arr(v);valid=arr(m);depth=valid.argmax(axis=0)
    idx=np.take_along_axis(p,depth[None],axis=0)[0];here=valid.any(axis=0)
    colors=np.array([color(n) for n in names]);c=colors[idx]
    delta=lambda ax:depth-np.roll(depth,1,ax)
    shade=np.where(delta(0)>0,-.20,np.where(delta(0)<0,.14,0))+np.where(delta(1)>0,-.11,np.where(delta(1)<0,.08,0))
    shade+=.04-.25*depth/max(1,p.shape[0])
    if side==2:
        shade+=.10*np.cos(depth*2)
    rgb=np.clip(c*(1+shade[:,:,None]),0,255)
    pix=np.dstack((rgb,here*255)).astype('uint8')
    q=Image.fromarray(pix).resize((idx.shape[1]*scale,idx.shape[0]*scale),Image.Resampling.NEAREST)
    if scale>=4:
        draw=ImageDraw.Draw(q)
        for y,x in np.argwhere(here):
            a,b=int(x)*scale,int(y)*scale
            col=rgb[y,x]
            draw.line((a,b,a+scale-1,b),tuple(np.minimum(255,col*1.13+4).astype(int)))
            draw.line((a,b+scale-1,a+scale-1,b+scale-1),tuple((col*.75).astype(int)))
            draw.line((a,b,a,b+scale-1),tuple((col*.89).astype(int)))
            if side==2:continue
            k=idx[y,x];n=names[k];props=pal[k].get("Properties",{})
            def detail(u,t,r,z,c):
                draw.rectangle((a+int(u*scale),b+int(t*scale),a+max(int(u*scale),round(r*scale)-1),b+max(int(t*scale),round(z*scale)-1)),c)
            def reset():
                detail(0,0,1,1,(0,0,0,0))
                behind=valid[depth[y,x]+1:,y,x].nonzero()[0]
                if len(behind):
                    j=depth[y,x]+1+behind[0]
                    detail(0,0,1,1,tuple((colors[p[j,y,x]]*.68).astype(int)))
            dark=tuple((col*.62).astype(int))
            flat=tuple(col.astype(int))
            if n.endswith('_slab') and props.get('type') in ('top','bottom'):
                reset();t=.5 if props['type']=='bottom' else 0
                detail(0,t,1,t+.5,flat);detail(0,t+.39,1,t+.5,dark)
            elif n.endswith('_stairs'):
                detail(0,.44,1,.56,dark)
            elif n.endswith('_trapdoor'):
                if props.get('open')=='false':
                    reset();t=0 if props.get('half')=='top' else .76
                    detail(0,t,1,t+.24,flat)
                else:
                    detail(.13,.16,.9,.25,dark);detail(.13,.73,.9,.82,dark)
            elif n.endswith('_fence'):
                reset()
                detail(.3,0,.7,1,flat)
                for t in [.2,.56]:detail(0,t,1,t+.13,dark)
            elif n in ['lantern','chain','soul_lantern']:
                reset();detail(.42,0,.58,1,INK)
                if n!='chain':
                    detail(.13,.16,.87,.94,dark);detail(.24,.30,.76,.80,'#ffdb74')
            elif '_log' in n or '_planks' in n:
                detail(.8,0,.95,1,dark) if '_log' in n else detail(0,.45,1,.55,dark)
    return q
def loadplots():
    rows=[]
    for i,s in enumerate((D/'layout-02.txt').read_text(encoding='utf-8-sig').splitlines()):
        name,key=s.split()[:2];x,z,w,d,*turn=map(int,re.findall(r'-?\d+',s.split(key)[1]))
        rows.append((i+1,name,key,x,z,w,d,turn[0] if turn else 0))
    assert len(rows)==len(set(t[2] for t in rows))==42
    return rows
def structure(t):
    i,name,key,x,z,w,d,turn=t
    v,m,names,pal=region(key)
    h,src_d,src_w=v.shape
    a,b=(d,w) if turn else(w,d)
    note=f'原宽深 {src_w} × {src_d} 格   /   拟扩建，仅调整平面' if (a,b)!=(src_w,src_d) else '建议用途与朝向待审'
    page('%02d'%i,name,'原投影   /   '+key+'      ·      '+note,'清溪城    /    建筑选材',1170)
    sc=min(24,600//max(a,b,h))
    for j,(label,width,height) in enumerate([('南立面',a,h),('东立面',b,h),('俯视 · 上北',a,b)]):
        mid=402+678*j
        txt(mid,242,'0'+str(j+1)+'    '+label,30,INK,2,'mm')
        grid(mid-310,295,620,615,sc*max(1,round(48/sc)))
        pic=view(v,m,names,pal,j,sc).resize((width*sc,height*sc),Image.Resampling.NEAREST)
        l=mid-pic.width//2
        im.paste(pic,(l,906-pic.height),pic)
        line((mid-310,909,mid+310,909),INK,2)
        txt(mid,951,f'{width} × {height} 格',27,PAL,0,'mm')
    txt(73,1020,f'外框     宽 {a}    深 {b}    高 {h} 格      /      每格 {sc} px      /      轮廓按方块占格简化',24)
    txt(W-73,1020,f'城内定位    ({x}, {z})     ·     旋转 {turn}°',24,RED,0,'rm')
    save(f'r2/{i:02}-{key}')
    v=np.rot90(v,-turn//90,axes=(1,2));m=np.rot90(m,-turn//90,axes=(1,2))
    views=[view(v[:,::-1,::-1],m[:,::-1,::-1],names,pal,0,3),view(v,m,names,pal,1,3),view(v,m,names,pal,2,3)]
    return [p.resize((u*3,t*3),Image.Resampling.NEAREST) for p,(u,t) in zip(views,[(w,h),(d,h),(w,d)])],h


ANNEXES=[[24,152,-190,0],[27,-157,-119,90],[27,-78,-122,0],[28,90,-79,0],[27,109,-108,90],[26,10,-108,90],[17,55,-105,0],[27,12,70,0],[26,-72,20,0],[26,-72,63,0],[29,-64,176,90],[17,-101,180,0],[17,-131,180,0],[17,-161,180,0],[34,84,-108,0],[7,38,70,0]]

ROUTE=[(-160,-1290),(-257,-1230),(-354,-1239),(-305,-1179),(-485,-1140),(-438,-1080),(-576,-1008),(-505,-886),(-408,-836),(-360,-680),(-202,-501),(-90,-420),(0,-347),(0,-204)]

def city(rows,plots):
    page('02','清溪城   ·   坊巷总图','墙内 432 × 408 格      /      斜切四角 32 格      /      西高东低','城市规划    /    总平面与双向天际线',1960,2220)
    ox,oz=767,878
    def pt(x,z):return int(ox+3*x),int(oz+3*z)
    def poly(points,c):g.polygon([pt(*p) for p in points],c)
    def path(points,c,w):line([pt(*p) for p in points],c,w)
    def rect(x,z,w,d,c):box((*pt(x,z),*pt(x+w,z+d)),c)
    grid(76,220,1390,1310,48)
    corners=[(-184,-204),(184,-204),(216,-172),(216,172),(184,204),(-184,204),(-216,172),(-216,-172)]
    poly(corners,'#dbdfc5')
    rect(-73,-198,211,396,'#c7d5ba')
    rect(139,-178,71,354,'#cbdcca')
    rng=np.random.default_rng(70)
    for _ in range(2450):
        x,z=rng.integers(-210,210),rng.integers(-198,198)
        if abs(x)+abs(z)>376:continue
        a,b=pt(x,z);r=rng.integers(2,8)
        g.ellipse((a-r,b-r,a+r,b+r),rng.choice(['#8ba17b','#769779','#79938a','#c4ae78','#b99d5f','#adba87']))
    for x,z,w,d in [(-8,-204,16,408),(-76,6,292,8),(-74,-193,4,385),(-193,-95,185,4),(-193,105,277,6),(134,-186,4,240),(9,-113,125,4),(45,14,161,4),(13,145,73,6),(9,72,192,4),(154,-150,3,208)]:
        rect(x,z,w,d,'#f6ebd3')
    for c,sw in [('#51888b',36),('#80b4af',29)]:
        path([(145,-207),(145,56),(154,65),(235,65)],c,sw)
    path([(233,-221),(225,-120),(230,-27),(224,98),(235,223)],'#669c9c',56)
    path(corners+[corners[0]],INK,17);path(corners+[corners[0]],'#7c8984',10)
    for x,z in corners:rect(x-4,z-4,8,8,INK)
    for x,z in [(0,-204),(0,204),(216,9)]:
        rect(x-9,z-5,18,10,RED);rect(x-6,z-3,12,6,'#f4d597')
    global canopy
    v,m,names,pal=region('176e0235')
    canopy=[view(v,m,names,pal,k,5) for k in range(3)]
    annexes=ANNEXES
    units=[]
    for idx,x,z,angle in annexes:
        q=plots[idx][0][2].rotate(-angle,expand=True)
        units.append((x,z,q.width//3,q.height//3))
        im.paste(q,pt(x,z),q)
    areas=[t[3:7] for t in rows]+units+[(-32,-32,64,48)]
    for i,(x,z,w,d) in enumerate(areas):
        assert all(abs(X)<=216 and abs(Z)<=204 and abs(X)+abs(Z)<=388 for X in (x,x+w) for Z in (z,z+d))
        for X,Z,U,V in areas[:i]:assert max(x-X-U,z-Z-V,X-x-w,Z-z-d)>=3,(i,x,z,X,Z)
    im.paste(plaza(3),pt(-32,-32))
    badge(*pt(0,-14),'A',RED,16)
    for i,name,key,x,z,w,d,turn in rows:
        top=plots[i][0][2]
        assert top.size==(3*w,3*d)
        im.paste(top,pt(x,z),top)
        badge(*pt(x+w/2,z+d/2),f'{i:02}',RED if i<=19 else INK,15)
    txt(ox,221,'北门  ·  通往山门',24,RED,2,'mm')
    txt(ox,1534,'南门',24,RED,2,'mm')
    txt(92,240,'北 ↑',26,INK,2)
    txt(1472,852,'东门',21,PAPER,2,'rm')
    line((80,1535,230,1535),INK,4)
    for x in [80,155,230]:line((x,1528,x,1542),INK,3)
    txt(244,1535,'50 格',20)
    x0=1510
    txt(x0,240,'四十二处投影选材',37,INK,1)
    for j,(_,name,*_) in enumerate(rows):
        x=x0+328*(j//21);y=310+42*(j%21)
        badge(x+16,y,f'{j+1:02}',RED if j<19 else INK,16)
        txt(x+48,y,name,24)
    line((x0,1198,W-72,1198))
    for j,(c,t) in enumerate([('#c7a77c','A    演武广场 64 × 48 格，台宽 24 格'),('#6fa6a3','42    临江竹园 106 × 112 格，保留原尺度'),('#a84431','巷内增排 16 处投影，留出过道')]):
        box((x0,1227+j*43,x0+28,1252+j*43),c);txt(x0+47,1239+j*43,t,23)
    txt(x0,1418,'174,208',58,INK,3);txt(x0+265,1418,'格²    ·    约原城 8.29 倍',24)
    txt(x0,1480,'北上南下，双向立面只标主建筑。',23,PAL)
    txt(x0,1522,'九处扩建只作平面比例示意。',23,PAL)
    for j,descr in enumerate(['北望南   /   西府高，东港低','东望西   /   北关至南坊']):
        x0=82+j*1080; y0=1830
        line((x0,y0,x0+961,y0),PAL)
        txt(x0,1596,descr,24,INK,2)
        for i,name,key,x,z,w,d,turn in sorted(rows,key=lambda t: -t[4] if j==0 else t[3]):
            dim=w if j==0 else d
            rx=(x+w if j==0 else z+d)
            floor=102 if x+w/2<-74 else 73 if x+w/2>130 else 86
            # Uniform two pixels per block in both profiles.
            pic=plots[i][0][j]
            pic=pic.resize((dim*2,plots[i][1]*2),Image.Resampling.NEAREST)
            l=x0+470-2*rx;bot=y0-(floor-70)*2
            box((l,bot,l+2*dim,y0),'#b1b89c')
            im.paste(pic,(l,bot-pic.height),pic)
    save('city-02')


def terrain():
    n=1281
    zl,xl=np.mgrid[-640:641,-640:641]
    X=xl*3.5;Z=zl*3.5
    # Correlated contours are a drawing of the target relief, not seed output.
    rng=np.random.default_rng(123)
    def field(k):
        knots=np.linspace(0,n-1,k);r=np.arange(n)
        a=rng.normal(0,1,(k,k))
        return np.array([np.interp(r,knots,b) for b in np.array([np.interp(r,knots,b) for b in a]).T]).T
    jitter=sum(field(t)*v for t,v in [(12,.36),(27,.22),(52,.15),(99,.1),(212,.05),(512,.024)])
    R=np.hypot(X,Z)
    rim=R+230*jitter+100*np.sin(4*np.arctan2(Z,X))
    def hill(x,z,w,d):return np.exp(-((X-x)/w)**2-((Z-z)/d)**2)
    rough=1+.46*jitter
    a=np.exp(-((rim-1780)/465)**2)
    channel=330+90*np.sin(Z/294)+36*np.sin(Z/124)-145*np.tanh(Z/460)
    water=channel+np.where(Z>0,1450*(Z/1710)**2,640*(np.maximum(Z,-1080)/1710)**2)
    # Keep the headwaters inside the northern foothills. Widen both banks only downstream.
    source=np.hypot(X-water,np.minimum(Z+1080,0))
    near=source/np.sqrt(1+np.gradient(water,3.5,axis=0)**2)
    plains=81+19*jitter+18*np.maximum(0,np.minimum(1,-X/226))
    relief=193*a+345*hill(-360,-1900,520,320)+135*hill(-1450,-860,364,490)+174*hill(-40,1480,780,290)+170*hill(1450,-719,480,600)+140*hill(-1780,580,295,412)
    # Bend the mountain ends back from a broad, asymmetric southeast floodplain.
    along=X*.70+Z*.714
    across=X*.714-Z*.70
    edge=across+65*np.sin(along/240)+32*jitter
    ramp_out=np.clip((along-680)/670,0,1)
    breadth=np.where(edge<0,445,605)+75*np.sin(along/380)
    opening=np.clip((1.12-np.abs(edge)/breadth)/.64,0,1)*ramp_out
    opening=opening**2*(3-2*opening)
    y=plains+relief*rough*(1-.968*opening)
    y+=(278-y)*hill(-160,-1290,195,161)
    y+=(102-y)*hill(-576,-1008,156,130)
    y+=(390-y)*hill(184,1480,320,180)
    y=66+(y-66)*(1-np.exp(-(near/120)**2))
    y=np.where(y>435,435+159*np.tanh((y-435)/144),y)
    y+=(600-y)*hill(-376,-1900,96,90)
    half_width=52*np.clip((Z+1080)/455,.10,1.0)
    y=np.where(near<half_width,64,y)
    # Check low relief across the pass, including the outer bank.
    for distance in range(1400,2151,35):
        band=(np.abs(along-distance)<3)&(np.abs(across)<130)
        assert y[band].max()<115 and (y[band]>65).any()
    assert y[1063,693]>370 and y.max()<=600.01
    return y,near,half_width

def valley():
    from math import pi
    page('01','松樱河谷   ·   东南开谷','地形设计值     /     以清溪城为原点     /     单位为格','选址参照    /    等高图与地势剖面',1650,2420)
    y,near,half_width=terrain()
    n=len(y)
    # Keep the basin readable at regional scale.
    colors=['487d82','a3c9b1','c2cc94','b7bc78','7a9c69','427862','2e5c53','3c5651','8d8e75','bab6a0','ece7d9','fffdf1']
    ramp=[64,67,76,95,115,160,207,270,335,388,440,600]
    dy,dx=np.gradient(y)
    shade=np.clip((1+(dx+dy)/8)/np.sqrt(1+(dx*dx+dy*dy)/30),.48,1.38)
    shade*=1-.20*((y%25)<np.minimum(7,.5+.55*np.hypot(dx,dy)))
    base=np.array([list(bytes.fromhex(c)) for c in colors])
    rgb=np.stack([np.interp(y,ramp,b)*shade for b in base.T],axis=-1)
    rgb[near<half_width]=[68,139,148]
    rgb[(near>half_width-5)&(near<half_width)]=[166,208,193]
    im.paste(Image.fromarray(np.clip(rgb,0,255).astype('uint8')),(76,221))
    def pt(x,z):return (716+round(x/3.5),861+round(z/3.5))
    def tag2(x,z,label,offset,co=INK):
        a,b=pt(x,z);c,d=a+offset[0],b+offset[1]
        line((a,b,c,d),PAPER,3)
        g.ellipse((a-6,b-6,a+6,b+6),RED,PAPER,2)
        w=int(font(24,2).getlength(label)/2)
        box((c-w-15,d-23,c+w+15,d+23),co)
        txt(c,d,label,24,PAPER,2,'mm')
    line([pt(-160,-1290),pt(-226,204),pt(216,204),pt(-160,-1290)],'#eed99a',2)
    for k in range(0,1280,22):
        line((76+k,861,86+k,861),PAPER,2)
        line((716+(k-640)*160/1290,221+k,716+(k-630)*160/1290,231+k),PAPER,2)
    route=ROUTE
    line([pt(*p) for p in route],INK,7);line([pt(*p) for p in route],'#fbd592',4)
    cx,cz=pt(0,0)
    points=[pt(*p)for p in [(-184,-204),(184,-204),(216,-172),(216,172),(184,204),(-184,204),(-216,172),(-216,-172)]]
    g.polygon(points,'#dbba78',RED,4)
    for i in range(-50,51,17):
        for j in range(-46,50,17):
            box((cx+i,cz+j,cx+i+9,cz+j+12),INK)
    line((cx,cz-59,cx,cz+59),PAPER,5);line((cx-60,cz,cx+60,cz),PAPER,5)
    for x,z,t,o,c in [(-376,-1900,'北麓主峰  600',(-150,-20),INK),(-160,-1290,'宗门前庭  278',(151,0),RED),(-576,-1008,'山门  102',(-105,24),INK),(0,0,'清溪城',(-165,33),RED),(184,1480,'对山  390',(-121,48),INK),(334,0,'东江',(91,-85),INK)]:tag2(x,z,t,o,c)
    tag2(1330,1310,'东南谷口',(-35,-84),RED)
    arrow=[pt(1510,1450),pt(1810,1670)]
    line(arrow,INK,6)
    line([pt(1670,1650),arrow[1],pt(1760,1530)],INK,6)
    txt(522,745,'河 谷 平 原',29,INK,1)
    txt(112,269,'北 ↑',31,PAPER,2)
    for z,lab in [(861,'乙'),(228,'甲')]:
        badge(100 if z==861 else 640,z if z==861 else 248,lab,INK,20)
    box((94,1429,322,1484),INK);line((115,1455,258,1455),PAPER,3)
    txt(279,1455,'500',19,PAPER,3,'mm')
    txt(1427,252,'由前庭向南望',47,INK,1)
    txt(1427,318,'城心距大殿约 1,300 格，远峰在城后约 1,480 格。',26)
    txt(1427,365,'左前方山势向两侧退开，东江穿过谷口流向外平原。',26)
    for j in range(2):
        baseY=769+447*j
        x0=1430
        txt(x0,baseY-306,['甲   /   北麓至南峰','乙   /   西岭至东江'][j],30,RED,2)
        txt(2342,baseY-306,['北   →   南','西   →   东'][j],23,PAL,0,'rm')
        for h in range(0,601,150):
            y0=baseY-h*.36
            line((x0,y0,2305,y0),'#d9d3c0',1);txt(2349,y0,h,18,PAL,3,'rm')
        arr=y[:,640] if j==0 else y[640]
        if j==0:
            dist=np.arange(-640,641)*3.5
            arr=y[np.arange(n),640+np.round(dist*(160/1290)/3.5).astype(int)]
        def p(x,h):return x0+437+x*.195,baseY-h*.36
        pts=[p((i-640)*3.5,h) for i,h in enumerate(arr)]
        g.polygon([p(-2240,0)]+pts+[p(2240,0)],'#7e9c80')
        line(pts,INK,3)
        for x,h in [(-197,113),(-170,150),(-120,130),(-83,126),(-36,109),(9,116),(40,133),(70,116),(129,92),(170,85)]:
            u,v=p(x,h);box((u-3,v,u+3,baseY-25),INK)
        if not j:
            line([p(-1290,278),p(0,92)],RED,3)
            line([p(-1290,278),p(1480,390)],GOLD,2)
            for x,h,lab in [(-1290,278,'前庭'),(0,92,'城'),(1480,390,'南峰')]:
                u,v=p(x,h);g.ellipse((u-5,v-5,u+5,v+5),RED)
                txt(u if x else u+61,v-46 if x else v-36,lab,21,INK,2,'mm')
        else:
            for x,h,lab in [(-905,120,'西坡'),(386,130,'江面'),(1490,382,'东岭')]:
                txt(*p(x,h+106),lab,22,INK,2,'mm')
        txt(x0,baseY+36,'水平 4,480 格     /     高程 0 – 600     /     两剖面同尺度，垂直放大约 1.85 倍',21,PAL)
    for j,c in enumerate(colors):box((1430+j*75,1325,1504+j*75,1359),'#'+c)
    for j,st in enumerate(['水面','平原','山林','岩脊','雪顶']):txt(1430+208*j,1390,st,22)
    txt(1430,1462,'等高距 25 格     ·     虚线为剖切方向     ·     金线为山路及视野',23,PAL)
    txt(1430,1507,'规划示意，尚未匹配新种子或实测遮挡。',24,RED)
    save('valley-02')


def furnishings():
    items=[('yizia','木交椅'),('yizib','木椅'),('beikaomuyi','靠背木椅'),('zhuyi','竹椅'),('tangyi','躺椅'),('xiaomudeng','小木凳'),('baibaojiaoyi','百宝交椅'),('fangzhuo','方桌'),('yuanzhuo','圆桌')]
    raw={}
    with zipfile.ZipFile(next(A.glob('d6d0444c-*.jar'))) as arc:
        for i,(key,label) in enumerate(items,1):
            path='assets/hanart_mod/models/item/'+key+'.obj'
            assert arc.getinfo(path).file_size<15000000
            data=arc.read(path).decode('utf8','replace').splitlines()
            vs=np.array([list(map(float,l.split()[1:4])) for l in data if l.startswith('v ')])
            faces=[[int(s.split('/')[0])-1 for s in l.split()[1:]] for l in data if l.startswith('f ')]
            assert np.isfinite(vs).all() and min(map(min,faces))>=0 and max(map(max,faces))<len(vs)
            extent=np.ptp(vs,axis=0);vs-=(vs.min(0)+vs.max(0))/2
            if key not in ['beikaomuyi','fangzhuo','yuanzhuo']:vs[:,[0,2]]*=-1
            raw[key]=vs,faces,extent
    def plate(key,x,y,s,v):
        points,faces,dims=raw[key]
        if v==0:proj=points
        elif v==1:proj=points[:,[2,1,0]]*[-1,1,1]
        elif v==2:proj=points*[-1,1,-1]
        else:proj=points[:,[0,2,1]]*[1,-1,1]
        off=[x,y]
        clay=np.array([181,113,60] if key!='zhuyi' else [187,150,72])
        for f in sorted(faces,key=lambda f:proj[f,2].mean()):
            p=proj[f];normal=np.cross(p[1]-p[0],p[2]-p[0])
            if abs(normal[2])<1e-8:continue
            normal=normal*np.sign(normal[2])/np.linalg.norm(normal)
            val=.66+.35*normal.dot([-.5,.6,.55])+.24*p[:,2].mean()
            c=tuple(np.clip(val*clay,20,253).astype(int))
            xy=np.rint(p[:,:2]*[s,-s]+off).astype(int)
            g.polygon(list(map(tuple,xy)),c)
    for i,(key,label) in enumerate(items,1):
        a,h,b=raw[key][2]
        page('F'+str(i),label,'汉艺   /   '+key+'     ·     外形取自原件，着色示意','酒楼陈设    /    正交测绘',1050)
        s=int(min(410/max(a,b),490/h))
        for j,t in enumerate(['正面','右侧','背面','俯视']):
            x=315+510*j
            txt(x,251,t,29,INK,2,'mm');grid(x-232,310,464,490,40)
            plate(key,x,798-s*(b if j==3 else h)/2,s,j)
            line((x-229,799,x+229,799),INK)
        txt(78,888,f'原始外框     宽 {a:.2f}    深 {b:.2f}    高 {h:.2f} 格       /       {s} px 每格',26)
        txt(W-78,888,'原件几何参考    ·    待重绘与落座校准',24,RED,0,'rm')
        save(f'sheets/F{i}-{key}')
    page('04','听雨酒楼   ·   桌椅选型','原包比例     /     椅背方向已校正     /     建议正面与侧面','汉艺    /    陈设对照',1440)
    for i,(key,label) in enumerate(items):
        x=88+(i%3)*675;y=232+(i//3)*365
        a,h,b=raw[key][2];s=int(min(155,274/max(a,b,h)))
        txt(x,y,'F'+str(i+1),24,RED,3);txt(x+57,y,label,30,INK,2)
        txt(x+598,y,f'{a:.2f} × {b:.2f} × {h:.2f}',22,PAL,3,'rm')
        for j in range(2):
            plate(key,x+147+j*310,y+296-h*s/2,s,j)
        line((x,y+297,x+599,y+297),GOLD,2)
    save('furniture')


def first_street(rows):
    page('03','北关长街   ·   两侧店面','北门至十字街     /     纵向 204 格     /     朝街面按占格投影','街巷    /    立面展开与街道平面',1610)
    loc=1050;S=9
    for j,(ids,y0,title) in enumerate([([6,8,14,17],555,'街西   /   看向西侧'),([7,10,12,18],1170,'街东   /   看向东侧')]):
        txt(88,235+455*j,title,31,INK,2)
        txt(2070,235+455*j,'南   ←   北' if not j else '北   →   南',24,PAL,0,'rm')
        for i in ids:
            _,name,key,x,z,w,d,turn=rows[i-1]
            v,m,names,pal=region(key)
            v=np.rot90(v,-turn//90,axes=(1,2));m=np.rot90(m,-turn//90,axes=(1,2))
            if j:v=v[:,::-1,::-1];m=m[:,::-1,::-1]
            q=view(v,m,names,pal,1,S).resize((d*S,v.shape[0]*S),Image.Resampling.NEAREST)
            mid=int(loc+(z+d*.5+101)*S*(1 if j else -1))
            im.paste(q,(mid-q.width//2,y0-q.height),q)
            txt(mid,y0+38,f'{i:02}   {name}',26,INK,0,'mm')
        line((89,y0,2070,y0),GOLD,3)
    line((80,636,W-80,636))
    for i in [6,8,14,17,7,10,12,18]:
        _,name,key,x,z,w,d,_=rows[i-1]
        xx=loc+(z+101)*S
        yy=1350+ (29 if x>0 else -85)
        box((xx,yy,xx+d*S,yy+56),INK if x<0 else '#8d563e')
        txt(xx+d*S//2,yy+27,name,23,PAPER,0,'mm')
    line((130,1350,1972,1350),GOLD,4)
    txt(104,1350,'北门',23,RED,2)
    txt(1950,1350,'十字街',23,RED,2)
    txt(85,1471,'按门牌位置展开，沿街间距取自总平面。两侧均向街心读图，入口与檐口调整待确认。',23,PAL)
    save('street-02')

def inn():
    page('05','听雨酒楼   ·   首层布置','原投影   /   f7b80478     ·     上北下南     ·     单位为格','室内    /    原结构与拟增陈设',1430)
    v,m,names,pal=region('f7b80478')
    sc=32
    def pt(x,z):return 93+(x-5)*sc,248+(z-5)*sc
    for z in range(5,38):
        for x in range(5,44):
            a,b=pt(x,z)
            c='#ede9da'
            if m[1,z,x]:c='#ead6b7'
            if m[2,z,x]:c='#a6ad87'
            if m[3:6,z,x].any():c='#524335'
            if any(names[i] in ['barrel','chest','brewing_stand'] for i in v[2:6,z,x]):c=RED
            box((a,b,a+sc-1,b+sc-1),c)
    for i in (10,15,20,25,30,35,40):
        txt(pt(i,5)[0]+16,223,i,18,PAL,3,'mm')
        if i<=35:txt(74,pt(5,i)[1]+16,i,18,PAL,3,'mm')
    def chair(x,z,r):
        u,b=pt(x,z);a=u+16;c=b+16
        box((a-12,c-12,a+12,c+12),'#99603c',INK,2)
        if r==0:line((u+4,b+4,u+28,b+4),INK,5)
        if r==1:line((u+28,b+4,u+28,b+28),INK,5)
        if r==2:line((u+4,b+28,u+28,b+28),INK,5)
        if r==3:line((u+4,b+4,u+4,b+28),INK,5)
    centers=[(19,18),(29,18),(19,24),(29,24),(19,29),(29,29),(37,12),(37,19)]
    for i,(x,z) in enumerate(centers):
        assert not m[2:6,z-2:z+3,x-2:x+3].any()
        a,b=pt(x,z);a+=16;b+=16
        area=(a-24,b-24,a+24,b+24)
        (box if i<6 else g.ellipse)(area,'#c19151','#704132',3)
        g.ellipse((a-6,b-6,a+6,b+6),PAPER)
        for j,(dx,dz) in enumerate([(0,-2),(2,0),(0,2),(-2,0)]):chair(x+dx,z+dz,j)
    box((*pt(34,15),*pt(35,17)),'#ead6b7',RED,3)
    for p in [[(24.5,36),(24.5,15)],[(24.5,20.8),(33,20.8),(33,16),(38,16)],[(24.5,21),(14.5,21)]]:
        path=[pt(x,z)for x,z in p];line(path,'#3a827d',6)
        for a,b in path:g.ellipse((a-7,b-7,a+7,b+7),INK)
    for x,z,i in [(24.5,10,'1'),(24.5,27,'2'),(14.5,18,'3'),(36,16,'4'),(35,24,'5')]:
        badge(*pt(x,z),i,RED,23)
    line((1392,230,1392,1282))
    txt(1447,270,'八桌   /   三十二席',44,INK,1)
    for i,(a,b,c) in enumerate([
     ('后厨与酒柜','保留原酿造台和桶架，','传菜口朝南，对准中轴。'),
     ('迎客与跑堂','南侧进门留出迎客位，','穿堂通道保持约三格净宽。'),
     ('堂中散座','六张方桌，每桌围四把木椅。','西侧保留原有绿植和隔断。'),
     ('东窗茶席','两张圆桌配竹椅，','拟在东侧隔断开两格通道。'),
     ('东南木构','保留楼梯与原有围合。','核对层间入口后再布置雅间。')]):
        y=375+i*158
        badge(1465,y,i+1,RED,20)
        txt(1506,y,a,28,INK,2);txt(1506,y+48,b,24,PAL);txt(1506,y+86,c,24,PAL)
    for j,(col,lab) in enumerate([('#524335','原构件'),(RED,'桶箱与酿造'),('#a6ad87','低矮陈设'),('#3a827d','拟定动线')]):
        x,y=1448+290*(j%2),1194+56*(j//2);box((x,y-11,x+24,y+13),col);txt(x+45,y,lab,23)
    save('inn')

def plaza(s):
    a=Image.new('RGB',(64*s,48*s),'#d7d5c6')
    pen=ImageDraw.Draw(a)
    def tile(x,z,w,d,c,edge=None):
        pen.rectangle((x*s,z*s,(x+w)*s-1,(z+d)*s-1),fill=c,outline=edge,width=max(1,s//8))
    for j in range(24):
        for i in range(32):
            tile(i*2,j*2,2,2,['#ddd9c8','#dad6c6','#dedbce'][(j+i*2)%3])
    tile(1,1,62,46,None,'#9c9078')
    tile(2,37,60,8,'#efeadc')
    for x in [15,44]:tile(x,0,5,48,'#efeadc')
    for j in (37,45):tile(0,j,64,max(1/s,.18),'#baa987')
    # Stepped arena and four corner markers. The ring faces two projection stands.
    tile(20,6,24,24,'#496058',INK)
    tile(21,7,22,22,'#b69a62')
    tile(21.4,7.4,21.2,21.2,'#a35435')
    for i in range(20):tile(22,8+i,20,1,['#c6834c','#d39862'][i%2])
    for r,c in [(8,INK),(7.6,'#efc987'),(7.35,'#bc7044'),(3,'#edc884'),(2.6,INK)]:
        pen.ellipse(((32-r)*s,(18-r)*s,(32+r)*s,(18+r)*s),fill=c)
    pen.polygon([(x*s,z*s)for x,z in [(32,16),(34,18),(32,20),(30,18)]],fill='#e7c686')
    for j in [3,30]:
        for k in range(3):tile(28,j+k,8,1,'#c4c3b6',PAL)
    for i in [20,42]:
        for j in [6,28]:tile(i,j,2,2,RED,INK)
    for i in [2,51]:
        q=canopy[2].resize((11*s,23*s),Image.Resampling.NEAREST)
        if i==51:q=q.rotate(180)
        a.paste(q,(i*s,6*s),q)
    for i in [3,12,51,60]:
        for j in [2,32]:
            pen.ellipse(((i-1)*s,(j-1)*s,(i+2)*s,(j+2)*s),'#63846c',INK)
    return a

def square_sheet():
    page('06','清溪演武场   ·   十字街','广场 64 × 48 格      /      比武台 24 × 24 格      /      台高 2 格','城市公共空间    /    平面与两向立面',1550)
    im.paste(plaza(18),(84,238))
    for x,z,k in [(32,18,1),(7,17,2),(56,17,2),(17.5,28,3),(32,41,4)]:
        badge(84+x*18,238+z*18,k,RED,21)
    line((1306,238,1306,1100))
    txt(1370,285,'比武日与平日共用一座广场',36,INK,1)
    for j,(label,a,b) in enumerate([
        ('木台与石阶','台面保留二十格见方的净区。','南北各留八格宽登台阶。'),
        ('东西看棚','两侧沿用 176e0235 的木棚原型。','保留挑檐，撤摊改为面向台心的长凳。'),
        ('绕行与入场','南北主街分成两条五格宽侧道。','赛时可以绕台通行，平时可临时摆市。'),
        ('府前横街','南侧留八格宽通道直达东桥。','观众与货车从不同方向进出。')]):
        y=390+j*178;badge(1389,y,j+1,RED,20);txt(1432,y,label,29,INK,2)
        txt(1432,y+52,a,24,PAL);txt(1432,y+92,b,24,PAL)
    txt(85,1142,'北 ↑       /       平面每格 18 px       ·       两立面每格 14 px',22,PAL)
    for j,title in enumerate(['南立面   /   两棚之间望向擂台','东立面   /   剖去近侧看棚']):
        x=95+1040*j;y=1380
        txt(x,1200,title,25,INK,2)
        line((x,y,x+896,y),PAL,2)
        if j==0:
            for a in [2,51]:
                q=canopy[0].resize((154,126),Image.Resampling.NEAREST)
                im.paste(q,(x+14*a,y-126),q)
        else:
            q=canopy[1].resize((322,126),Image.Resampling.NEAREST)
            im.paste(q,(x+14*20,y-126),q)
        for k in range(2):box((x+280,y-14*(k+1),x+615,y-k*14),['#766557','#ac6945'][k],INK)
        for a in [20,42]:box((x+14*a,y-40,x+14*a+24,y-28),RED)
        for a in range(3):
            l=x+392 if not j else x+238+a*14
            box((l,y-8*(a+1),l+(112 if not j else 14),y-8*a),'#c2bfb2',PAL)
            if j:box((x+644-a*14,y-8*(a+1),x+658-a*14,y-8*a),'#c2bfb2',PAL)
    save('arena')


def main():
    (D/'r2').mkdir(exist_ok=True)
    rows=loadplots()
    plots={row[0]:structure(row) for row in rows}
    city(rows,plots)
    valley()
    square_sheet()
    first_street(rows)
    if not (D/'furniture.png').exists():furnishings()
    if not (D/'inn.png').exists():inn()

    pack()

def pack():
    rows=loadplots()
    files=[D/(k+'.png') for k in ('valley-02','city-02','street-02','furniture','inn','arena')]
    files+=[D/f'r2/{n:02}-{key}.png' for n,_,key,*_ in rows]
    files+=sorted((D/'sheets').glob('F?-*.png'))
    assert len(files)==57
    for f in files:
        with Image.open(f) as sheet:
            assert sheet.width>=2100 and sheet.height>=1000 and f.stat().st_size<8388608
            sheet.verify()
    with zipfile.ZipFile(D/'qingxi-02-png.zip','w',zipfile.ZIP_DEFLATED) as z:
        for f in files:z.write(f,f.relative_to(D))
    pages=[Image.open(f) for f in files]
    pages[0].save(D/'qingxi-02.pdf',save_all=True,append_images=pages[1:],quality=94,resolution=160,title='清溪城 · 二维审阅稿')
    print('Verified and packed',len(files),'plates')

if __name__=='__main__':
    main()
