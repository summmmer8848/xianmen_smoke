"""Offline 1.21.1 structure compiler. Run from repository root. Never opens a save."""
import gzip, json, re, struct, zipfile
from pathlib import Path
from collections import Counter
import numpy as np
import preview as p
from plates import region,loadplots,D

ROOT=Path('src/main/resources')
DATA=ROOT/'data/xianmen'
PART=DATA/'structure/qingxi'
OUT=D/'game'
VERSION=3955
dirs=['north','east','south','west']
catalog=set((ROOT/'xianmen/plans/court.txt').read_text().split())
def prop(name,facing='south'):
    key='garden_'+(name if name.startswith(('dda_','zhiwu_inf_')) else 'hanart_mod_'+name)
    assert key in catalog
    return p.block('xianmen:'+key,facing=facing)
def name(k):return p.palette[k]['Name'].split(':')[1]
def oriented(s,t):
    n=s['Name'].split(':')[1]
    if n=='grass':n='short_grass'
    if n=='nether_portal':n='purple_stained_glass'
    props=s.get('Properties',{}).copy()
    r=t//90%4
    rot={v:dirs[(i+r)%4] for i,v in enumerate(dirs)}
    if n.endswith('_leaves'):props['persistent']='true'
    # Source containers and signs are intentionally empty. Never copy arbitrary commands or entity data.
    for k in props:
        if k.startswith('slot_') or k in ('has_record','has_book','occupied'):props[k]='false'
    if 'rotation' in props:props['rotation']=str((int(props['rotation'])+4*r)%16)
    if r%2 and props.get('axis') in ('x','z'):props['axis']='z' if props['axis']=='x' else 'x'
    if 'rail' in n and 'shape' in props:
        bits=[rot.get(k,k) for k in props['shape'].split('_')]
        if bits[0]!='ascending' and bits[0] in ('west','east') and bits[1] not in ('west',):bits.reverse()
        if bits==['south','north']:bits.reverse()
        props['shape']='_'.join(bits)
    return p.block(n,**{rot.get(k,k):rot.get(v,v) for k,v in props.items()})

def extend(v,axis,target):
    # Duplicate simple wall/roof bays, never a door, a bed, or an unrelated piece of furniture.
    extra=target-v.shape[axis]
    if not extra:return v
    assert extra>0
    a=np.moveaxis(v,axis,0)
    blacklist=np.array([bool(re.search(r'_door$|bed$|chest|lantern|rail|banner|lectern|bell|pot|campfire|button|head|candle|barrel',name(i))) for i in range(len(p.palette))])
    choices=[]
    for i in range(1,len(a)-1):
        if blacklist[a[i]].any():continue
        cost=min(np.count_nonzero(a[i]!=a[i-1]),np.count_nonzero(a[i]!=a[i+1]))
        choices.append((cost,i))
    assert choices
    repeats=np.ones(len(a),int)
    for j in range(extra):
        _,idx=min(choices,key=lambda t:(repeats[t[1]],abs(t[1]-(j+.5)*len(a)/extra)+.025*t[0]))
        repeats[idx]+=1
    return v.repeat(repeats,axis=axis)

def support(i):
    s=p.palette[i];n=name(i)
    return bool(i) and (n.endswith(('_planks','_log','_wood','_bricks','_tiles','_wool','_concrete')) or n in ('stone','polished_andesite','smooth_stone','polished_diorite','bamboo_block','chain','quartz_block','mangrove_roots') or s['Properties'].get('type') in ('double','bottom') and n.endswith('_slab'))
def lamp(a,x,y,z):
    # Find an underside over the original point. Chains only span air.
    for j in range(y+1,min(y+8,len(a))):
        if not a[j,z,x]:continue
        top=j
        while top<len(a) and name(a[top,z,x])=='chain':top+=1
        if top==len(a) or not (support(a[top,z,x]) or (top>j and name(a[top,z,x]).endswith('_fence'))):return False
        a[y,z,x]=p.block('lantern',hanging='true',waterlogged='false')
        a[y+1:j,z,x]=p.block('chain',axis='y',waterlogged='false')
        return True
    return False

def relight(a):
    h,d,w=a.shape
    lights=np.array([name(i)=='lantern' for i in range(len(p.palette))])[a]
    for y,z,x in zip(*np.where(lights)):
        was=p.palette[a[y,z,x]]['Properties'].get('hanging')=='true'
        a[y,z,x]=0
        if was and lamp(a,x,y,z):continue
        # Raise a standing lantern under its nearest beam, or omit it if exposed.
        for j in range(y+1,min(y+5,h-1)):
            if a[j,z,x]:break
            if j>=3 and lamp(a,x,j,z):break
    return a

def furnish(a,i):
    from cv2 import erode
    h,d,w=a.shape
    room={12:('yuanzhuo','jiutan',7),8:('fangzhuo','qhc_2x',3),7:('fangzhuo','qhc_2x',2),16:('yuanzhuo','qhc_2x',3),
          18:('fangzhuo','jiutan',2),31:('fangzhuo','bijia',4),4:('fangzhuo','bijia',4),14:('fangzhuo','shuanpan',2),
          3:('yuanzhuo','qhc_2x',3),5:('fangzhuo','bijia',2),42:('yuanzhuo','qhc_2x',4),24:('fangzhuo','qhc_2x',1),39:('fangzhuo','shuanpan',2)}
    counters={10:'huolu',11:'huolu',13:'jiutan',15:'qhc_1',23:'madai',27:'luokuanga',28:'luokuanga',25:'luokuanga',26:'luokuanga',38:'qhc_1',37:'jiutan',9:'qhc_1',6:'madai',30:'qhc_1',40:'qhc_1',41:'qhc_1'}
    if i not in room and i not in counters:return
    floor=np.array([support(k) and name(k)!='chain' or name(k) in ('bamboo_mosaic','white_terracotta','bricks') for k in range(len(p.palette))])[a]
    table,ornament,limit=room.get(i,('',counters.get(i),2))
    chair='zhuyi' if i in [7,16,18,24,42] else 'beikaomuyi'
    occupied=np.zeros((d,w),bool)
    for y in range(1,min(16,h-3)):
        clear=floor[y-1]&~a[y:y+3].any(axis=0)
        size=5 if table else 3
        good=erode(clear.astype('uint8'),np.ones((size,size),'uint8'),borderType=0,borderValue=0)>0
        good&=a[y+3:].any(axis=0)
        spots=sorted(zip(*np.where(good)),key=lambda q:abs(abs(q[1]-w/2)-w*.24)+abs(q[0]-d*.52))
        for z,x in spots:
            if occupied[z,x] or abs(x-w//2)<(6 if i==12 else 2):continue
            if table:
                a[y,z,x]=prop(table)
                a[y+1,z,x]=prop('qhc_2x' if i==12 and limit%3==0 else ornament)
                for dz,dx,face in [(0,-1,'east'),(0,1,'west'),(-1,0,'south'),(1,0,'north')]:
                    a[y,z+dz,x+dx]=prop(chair,face)
            else:a[y,z,x]=prop(ornament)
            occupied[max(0,z-5):z+6,max(0,x-5):x+6]=True
            limit-=1
            if not limit:return

def plot(i,turn,w,d):
    v,m,n,pal=region(loadplots()[i-1][2])
    ids=np.array([oriented(s,turn) for s in pal],np.uint16)
    a=np.rot90(np.where(m,ids[v],0),-turn//90,axes=(1,2)).copy()
    a=extend(extend(a,1,d),2,w)
    furnish(a,i)
    if i==12:
        assert not any('garden_' in name(k) for k in np.unique(a[:, :,w//2-4:w//2+5]))
    return relight(a)

def arena():
    a=p.arena()
    for x in (20,43):
        for z in (6,29):
            a[4,z,x]=prop('shidenga')
    for x in [4,7,56,59]:
        for z in [9,11,15,17,21,23]:
            if name(a[2,z,x])=='dark_oak_stairs' and not a[3,z,x]:
                a[2,z,x]=prop('zhuyi','east' if x<32 else 'west')
    return relight(a)


# Typed NBT for vanilla structure templates and a single Litematica region.
def utf(s):
    b=s.encode('utf8')
    return struct.pack('>H',len(b))+b
def field(t,key,v):return bytes([t])+utf(key)+v
def integer(key,n):return field(3,key,struct.pack('>i',n))
def text(key,s):return field(8,key,utf(s))
def listing(key,t,n,raw):return field(9,key,struct.pack('>Bi',t,n)+raw)
def xyz(x,y,z):return integer('x',x)+integer('y',y)+integer('z',z)+b'\0'
def palette_entry(k):
    s=p.palette[k]
    props=b''.join(text(a,b) for a,b in sorted(s['Properties'].items()))
    return text('Name',s['Name'])+(field(10,'Properties',props+b'\0') if props else b'')+b'\0'
def save(path,body):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(gzip.compress(b'\x0a\0\0'+body+b'\0',compresslevel=5,mtime=0))
def entity_entries(boats,template,displays):
    entities=list(displays)
    for x,y,z,kind,wood,yaw in boats:
        pos=struct.pack('>ddd',x,y,z)
        entity=text('id','minecraft:'+kind)+text('Type',wood)
        entity+=listing('Pos',6,3,pos)+listing('Rotation',5,2,struct.pack('>ff',yaw,0))+b'\0'
        entities.append(((x,y,z),entity))
    rows=[]
    for (x,y,z),entity in entities:
        if template:
            pos=struct.pack('>ddd',x,y,z)
            entity=listing('pos',6,3,pos)+listing('blockPos',3,3,struct.pack('>iii',int(x),int(y),int(z)))+field(10,'nbt',entity)+b'\0'
        rows.append(entity)
    return listing('entities' if template else 'Entities',10,len(rows),b''.join(rows))

def nbt(path,a,boats=(),*,displays=()):
    h,d,w=a.shape
    y,z,x=np.nonzero(a)
    keys,index=np.unique(a[y,z,x],return_inverse=True)
    index=index.ravel()
    # Place all solid supports first, then attached blocks. No air carving or block-entity data.
    order=np.argsort(np.array([not support(k) for k in keys],dtype='i1')[index],kind='stable')
    prefix=listing('pos',3,3,b'')
    rows=np.zeros(len(x),[('pos','S'+str(len(prefix))),('xyz','>i4',(3,)),('key','S8'),('index','>i4'),('end','u1')])
    rows['pos']=prefix
    rows['xyz']=np.stack([x,y,z],1)
    rows['key']=field(3,'state',b'')
    rows['index']=index
    body=integer('DataVersion',VERSION)+listing('size',3,3,struct.pack('>iii',w,h,d))
    body+=listing('palette',10,len(keys),b''.join(map(palette_entry,keys)))
    body+=listing('blocks',10,len(rows),rows[order].tobytes())+entity_entries(boats,True,displays)
    save(path,body)
def litematic(path,a,boats=(),*,displays=()):
    h,d,w=a.shape
    count=int(np.count_nonzero(a))
    keys=np.flatnonzero(np.bincount(a.ravel()))
    assert keys[0]==0
    ids=np.zeros(len(p.palette),np.uint16)
    ids[keys]=np.arange(len(keys))
    bits=max(2,(len(keys)-1).bit_length())
    words=np.zeros((bits*a.size+63)//64+1,dtype=np.uint64)
    data=a.ravel()
    for start in range(0,a.size,350000):
        val=ids[data[start:start+350000]].astype(np.uint64)
        pos=np.arange(start,start+len(val),dtype=np.uint64)*bits
        j=pos>>6;s=pos&63
        np.bitwise_or.at(words,j,val<<s)
        np.bitwise_or.at(words,j+1,val>>(64-s))
    packed=field(12,'BlockStates',struct.pack('>i',len(words)-1)+words[:-1].astype('>u8').tobytes())
    sub=field(10,'Position',xyz(0,0,0))+field(10,'Size',xyz(w,h,d))
    sub+=listing('BlockStatePalette',10,len(keys),b''.join(map(palette_entry,keys)))+packed
    sub+=entity_entries(boats,False,displays)+b''.join(listing(k,10,0,b'') for k in ('TileEntities','PendingBlockTicks','PendingFluidTicks'))+b'\0'
    meta=text('Name',path.stem)+text('Author','Xianmen')+text('Description','Qingxi 1.21.1')
    meta+=integer('RegionCount',1)+integer('TotalBlocks',count)+integer('TotalVolume',a.size)+field(10,'EnclosingSize',xyz(w,h,d))
    meta+=field(4,'TimeCreated',bytes(8))+field(4,'TimeModified',bytes(8))+b'\0'
    save(path,integer('Version',6)+integer('SubVersion',1)+integer('MinecraftDataVersion',VERSION)+field(10,'Metadata',meta)+field(10,'Regions',field(10,'Qingxi',sub)+b'\0'))
    # Check packed indices against every source block including word boundaries.
    for start in range(0,a.size,350000):
        expected=data[start:start+350000]
        off=np.arange(start,start+len(expected),dtype=np.uint64)*bits
        j=off>>6;s=off&63
        actual=((words[j]>>s)|(words[j+1]<<(64-s)))&((1<<bits)-1)
        assert np.array_equal(keys[actual],expected)

def lamps(a):
    loc=np.where(np.array([name(k)=='lantern' for k in range(len(p.palette))])[a])
    for y,z,x in zip(*loc):
        assert p.palette[a[y,z,x]]['Properties'].get('hanging')=='true'
        k=y+1
        while k<len(a) and name(a[k,z,x])=='chain':k+=1
        assert k<len(a) and (support(a[k,z,x]) or (k>y+1 and name(a[k,z,x]).endswith('_fence'))),(x,y,z)
    return len(loc[0])
manifest=[]
def collect(label,x,y,z,a,i):
    num=len(manifest)+1
    key=f'q{num:02}'
    h,d,w=a.shape
    assert w and d and h
    nbt(PART/(key+'.nbt'),a)
    filename=f'{num:02}-{label}.litematic'
    litematic(OUT/filename,a)
    manifest.append(dict(id=key,label=label,source=loadplots()[i-1][2] if i else 'city',origin=list(map(int,[x,y,z])),size=[w,h,d],blocks=int(np.count_nonzero(a)),lanterns=lamps(a),file=filename))

def street_details(land):
    # Paired consoles and benches sit outside the through lanes.
    for z in range(-169,191,32):
        if -48<z<32:continue
        for x,dx in [(-7,1),(6,-1)]:
            p.put(x,87,z,1,1,1,'polished_andesite')
            for j in [2,3]:
                p.put(x,87,z+j,1,1,1,prop('zhuyi','east' if dx==1 else 'west'))
            p.put(x,87,z+4,1,1,1,prop('qhc_1'))
    for x,z,kind in [(78,82,'dda_ba'),(82,93,'dda_ba'),(78,101,'zhiwu_inf_meihua'),
                     (156,57,'zhiwu_inf_shitou_2'),(184,57,'dda_ba'),(204,36,'dda_ba'),
                     (97,73,'shidenga'),(123,73,'shidenga'),(-9,14,'shidenga'),(9,14,'shidenga')]:
        y=land[z+p.L,x+p.L]+1
        if not p.city[y-p.B:y-p.B+6,z+p.L,x+p.L].any():
            p.put(x,y,z,1,1,1,prop(kind))
    # Line the broad east-west road, without filling the water gate or either bridge.
    for x in (-45,-35,42,68,94,110,176,193):
        z=5
        y=int(land[z+p.L,x+p.L])+1
        if p.city[y-p.B:y-p.B+6,z+p.L:z+p.L+3,x+p.L].any():continue
        p.put(x,y,z,1,5,1,'stripped_spruce_log')
        p.put(x,y+5,z,1,1,3,'dark_oak_planks')
        p.put(x,y+4,z+2,1,1,1,p.block('lantern',hanging='true'))
    # The gate lamps already hang below their beams.
    for i in np.flatnonzero(np.bincount(p.city.ravel())):
        if name(i).endswith('_leaves'):p.palette[i]['Properties']['persistent']='true'

def main():
    land=p.streets(plot,arena,collect)
    street_details(land)
    L,B=p.L,p.B
    collect('北水门',134,72,-206,p.city[72-B:90-B,L-206:L-197,L+134:L+157],0)
    collect('东水门',210,72,54,p.city[72-B:90-B,L+54:L+77,L+210:L+219],0)
    assert len(manifest)==68
    a=p.city[68-B:]
    a=a[:np.nonzero(a.any(axis=(1,2)))[0][-1]+1]
    # 32-block tiles avoid loading a multi-million-entry template in one tick.
    # Origin is the same northwestern corner as the complete Litematica projection.
    tile_blocks=0
    for z in range(0,448,32):
        for x in range(0,448,32):
            tile=a[:,z:z+32,x:x+32]
            tile=tile[:np.where(tile.any(axis=(1,2)))[0][-1]+1]
            tile_blocks+=np.count_nonzero(tile)
            nbt(PART/'city'/f'r{z//32:02}_c{x//32:02}.nbt',tile)
    assert tile_blocks==np.count_nonzero(a)
    print('City',a.shape,'lamps',lamps(a),flush=True)
    litematic(OUT/'qingxi.litematic',a)
    stats=Counter()
    for i,n in enumerate(np.bincount(a.ravel())):
        if n and i:stats[name(i)]+=int(n)
    print('Blocks',sum(stats.values()),'furniture',{k:v for k,v in stats.items() if k.startswith('garden')})
    (OUT/'manifest.json').write_text(json.dumps(dict(origin=[-224,68,-224],parts=manifest,counts=stats),ensure_ascii=False,indent=2),encoding='utf8')
if __name__=='__main__':main()

