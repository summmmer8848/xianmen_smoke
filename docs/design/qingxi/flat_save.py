"""Compile the approved city projection into a new, self-contained Java 1.21.1 save."""
from collections import Counter, defaultdict
import math, struct, sys, time, uuid, zlib
from pathlib import Path
import numpy as np
import plates as b
from game import field, integer, text, listing, utf, save, VERSION

SOURCE = b.D/'market-v2/qingxi-market-v2.litematic'
R = 272
SPAWN = (0, 87, -242)
NOW = int(time.time())
END = b'\0'

def compound(key, *fields):
    return field(10, key, b''.join(fields)+END)

def byte(key,n):
    return field(1,key,struct.pack('>b',n))

def long(key,n):
    return field(4,key,struct.pack('>q',n))

def strings(key,values):
    return listing(key,8,len(values),b''.join(map(utf,values)))

def objects(key,values):
    return listing(key,10,len(values),b''.join(v+END for v in values))

def properties(values):
    return b''.join(text(k,v) for k,v in values.items())

def level(folder,template):
    # Only the NeoForge version list comes from the isolated runtime. Never copy player data.
    mods=b.read_nbt(template)['fml']['LoadingModList']
    assert any(m['ModId']=='xianmen' for m in mods)
    layers=[text('block','minecraft:'+n)+integer('height',h)
            for n,h in [('bedrock',1),('stone',147),('dirt',2),('grass_block',1)]]
    flat=compound('settings',objects('layers',layers),text('biome','minecraft:plains'),
                  strings('structure_overrides',[]),byte('lakes',0),byte('features',0))
    dims=compound('minecraft:overworld',text('type','minecraft:overworld'),
                  compound('generator',text('type','minecraft:flat'),flat))
    for dim,settings,biome in [('the_nether','nether','multi_noise'),('the_end','end','the_end')]:
        source=compound('biome_source',text('type','minecraft:'+biome),
                        text('preset','minecraft:nether') if settings=='nether' else b'')
        dims+=compound('minecraft:'+dim,text('type','minecraft:'+dim),
                       compound('generator',text('type','minecraft:noise'),text('settings','minecraft:'+settings),source))
    world=compound('WorldGenSettings',long('seed',528361),byte('generate_features',0),
                   byte('bonus_chest',0),compound('dimensions',dims))
    rules=dict.fromkeys(('doDaylightCycle','doWeatherCycle','doMobSpawning','doTraderSpawning',
                         'doPatrolSpawning','doFireTick','doInsomnia','doVinesSpread','mobGriefing'),'false')
    rules.update(disableRaids='true',spawnRadius='0',randomTickSpeed='0',spawnChunkRadius='1')
    # The mod auto-builds an estate on uninitialized worlds and before tick 1200.
    data=compound('Data',text('LevelName','清溪城 · 花市水岸'),integer('DataVersion',VERSION),
        compound('Version',text('Name','1.21.1'),integer('Id',VERSION),text('Series','main'),byte('Snapshot',0)),
        byte('WasModded',1),strings('ServerBrands',['neoforge']),text('forgeLifecycle','stable'),
        integer('version',19133),byte('initialized',1),long('Time',12000),long('DayTime',4000),
        long('LastPlayed',NOW*1000),integer('GameType',1),byte('Difficulty',0),byte('allowCommands',1),
        integer('SpawnX',SPAWN[0]),integer('SpawnY',SPAWN[1]),integer('SpawnZ',SPAWN[2]),
        field(5,'SpawnAngle',struct.pack('>f',0)),compound('GameRules',properties(rules)),
        compound('DragonFight',byte('NeedsStateScanning',1),byte('DragonKilled',0),
                 byte('PreviouslyKilled',0),byte('IsRespawning',0)),
        strings('enabled_features',['minecraft:vanilla']),world,
        compound('DataPacks',strings('Enabled',['vanilla','mod_data']),strings('Disabled',['bundle','trade_rebalance'])))
    save(folder/'level.dat',data+compound('fml',objects('LoadingModList',[properties(m) for m in mods])))

def terrain():
    city,_,names,pal=b.load_region(SOURCE,full_city=True)
    assert names[0]=='air' and city[0].all()
    def sid(name,**props):
        state={'Name':'minecraft:'+name}
        if props:state['Properties']=props
        if state not in pal:pal.append(state)
        return pal.index(state)
    stone,dirt,grass=sid('stone'),sid('dirt'),sid('grass_block')
    z,x=np.mgrid[-R:R,-R:R]
    edge=np.maximum(np.maximum(-224-x,x-223),np.maximum(-224-z,z-223))
    # Only blend the skirt outside the original 448 x 448 model.
    contour=np.interp(x,[-115,-73,-48,45,118],[102,100,86,86,75])
    surface=(86+(contour-86)*np.clip(1-edge/42,0,1)).round().astype(int)
    grid=np.zeros((112,2*R,2*R),np.uint16)  # Y 64..175
    for y in range(64,103):
        grid[y-64]=np.select([surface>y+2,surface>y,surface==y],[stone,dirt,grass])
    grid[4:104,R-224:R+224,R-224:R+224]=city
    grid[22,(abs(x)<=8)&(edge>0)&(abs(z)<=247)]=sid('polished_andesite')
    # Leave a clear approach. Plant clustered, colour-related drifts on open grass only.
    top=len(grid)-1-(grid[::-1]!=0).argmax(axis=0)
    is_grass=np.array([s['Name']=='minecraft:grass_block' for s in pal])
    free=is_grass[grid[top,z+R,x+R]]&(edge<=0)&(top<=38)&(abs(x)>9)
    free|=is_grass[grid[top,z+R,x+R]]&(z>=-247)&(z<-224)&(abs(x)>=10)&(abs(x)<=23)
    sets=[['white_tulip','pink_tulip','allium'],['cornflower','oxeye_daisy','azure_bluet'],
          ['poppy','orange_tulip','dandelion'],['lily_of_the_valley','blue_orchid','red_tulip']]
    rng=np.random.default_rng(9021)
    count=Counter()
    for iz,ix in rng.permutation(np.argwhere(free))[::61]:
        if not free[iz,ix]:continue
        family=sets[(int(ix)//31+int(iz)//43+int(rng.integers(2)))%4]
        for dz,dx in [(0,0),*rng.integers([-2,-3],[3,4],size=(8,2))]:
            j,k=iz+dz,ix+dx
            if not free[j,k] or abs(top[j,k]-top[iz,ix])>1:continue
            flower=str(rng.choice(family,p=[.55,.30,.15]))
            grid[top[j,k]+1,j,k]=sid(flower)
            free[j,k]=False
            count[flower]+=1
    assert len(count)==12 and sum(count.values())>1500
    assert not grid[23:25,R-242:R-180,R-1:R+2].any()
    print('Flowers:',sum(count.values()),dict(count),flush=True)
    return grid,pal,[sid('bedrock'),stone,dirt,grass]

def palette_state(s):
    props=s.get('Properties',{})
    return text('Name',s['Name'])+(compound('Properties',properties(props)) if props else b'')

def section(y,vox,states):
    keys,indices=np.unique(vox,return_inverse=True)
    data=objects('palette',[states[i] for i in keys])
    if len(keys)>1:
        # Anvil pads each long, unlike the contiguous bitstream in a Litematic.
        bits=max(4,(len(keys)-1).bit_length())
        width=64//bits
        n=math.ceil(4096/width)
        v=np.zeros(n*width,np.uint64)
        v[:4096]=indices.ravel()
        packed=np.bitwise_or.reduce(v.reshape(n,width)<<(np.arange(width,dtype=np.uint64)*bits),axis=1)
        data+=field(12,'data',struct.pack('>i',n)+packed.astype('>u8').tobytes())
    return byte('Y',y)+compound('block_states',data)+compound('biomes',strings('palette',['minecraft:plains']))

def block_entity(name):
    if name.endswith('_hanging_sign'):return 'hanging_sign'
    if name.endswith('_sign'):return 'sign'
    if name.endswith('_banner'):return 'banner'
    if name.endswith('_bed'):return 'bed'
    if name.endswith('_shulker_box'):return 'shulker_box'
    if name=='dragon_head':return 'skull'
    if name in ('barrel','beacon','bell','blast_furnace','brewing_stand','campfire','chest','chiseled_bookshelf',
                'comparator','daylight_detector','decorated_pot','dispenser','enchanting_table','ender_chest',
                'furnace','hopper','jukebox','lectern','smoker'):return name
    return ''

def vector(key,values,t=5):
    return listing(key,t,len(values),struct.pack('>'+('f' if t==5 else 'd')*len(values),*values))

def entities():
    source=b.read_nbt(SOURCE,full_city=True)['Regions']['Qingxi']['Entities']
    chunks=defaultdict(list)
    for i,e in enumerate(source):
        x,y,z=np.add(e['Pos'],[-224,68,-224])
        identity=uuid.uuid5(uuid.NAMESPACE_URL,'xianmen:qingxi/market_v2/'+str(i))
        raw=text('id',e['id'])+field(11,'UUID',struct.pack('>i',4)+identity.bytes)
        raw+=vector('Pos',[x,y,z],6)+vector('Rotation',e.get('Rotation',[0,0]))+vector('Motion',[0,0,0],6)
        if 'transformation' in e:
            raw+=compound('transformation',*(vector(k,v) for k,v in e['transformation'].items()))
            if 'item' in e:
                raw+=compound('item',text('id',e['item']['id']),integer('count',1))+text('item_display',e['item_display'])
            else:raw+=compound('block_state',palette_state(e['block_state']))
        else:
            assert e['id'] in ('minecraft:boat','minecraft:chest_boat')
            raw+=text('Type',e['Type'])
        chunks[math.floor(x/16),math.floor(z/16)].append(raw)
    assert len(source)==147
    for (x,z),items in chunks.items():
        yield x,z,integer('DataVersion',VERSION)+field(11,'Position',struct.pack('>iii',2,x,z))+objects('Entities',items)

def chunks(grid,pal,base):
    states=[palette_state(s) for s in pal]
    types=[block_entity(s['Name'].split(':')[1]) for s in pal]
    has=np.array(list(map(bool,types)))
    layers=np.full((8,16,16,16),base[1],np.uint16)
    layers[0,0]=base[0]
    lower=[section(i-4,a,states) for i,a in enumerate(layers)]
    for cx in range(-R//16,R//16):
        for cz in range(-R//16,R//16):
            x,z=cx*16,cz*16
            col=grid[:,z+R:z+R+16,x+R:x+R+16]
            sections=lower+[section(i+4,a,states) for i,a in enumerate(col.reshape(-1,16,16,16)) if a.any()]
            tiles=[]
            for j,v,u in np.argwhere(has[col]):
                kind=types[col[j,v,u]]
                tile=text('id','minecraft:'+kind)+integer('x',x+u)+integer('y',j+64)+integer('z',z+v)
                if kind=='decorated_pot':tile+=strings('sherds',['minecraft:brick']*4)
                tiles.append(tile)
            raw=integer('DataVersion',VERSION)+integer('xPos',cx)+integer('zPos',cz)+integer('yPos',-4)
            raw+=text('Status','minecraft:full')+long('LastUpdate',12000)+long('InhabitedTime',0)
            raw+=objects('sections',sections)+objects('block_entities',tiles)+byte('isLightOn',0)
            raw+=objects('block_ticks',[])+objects('fluid_ticks',[])+compound('structures',compound('starts'),compound('References'))
            yield cx,cz,raw

def regions(path,records):
    path.mkdir()
    files={}
    for x,z,data in records:
        region=files.setdefault((x//32,z//32),bytearray(8192))
        payload=zlib.compress(b'\x0a\0\0'+data+END,3)
        size=(len(payload)+5+4095)//4096
        offset=len(region)//4096
        i=4*((x%32)+32*(z%32))
        assert 0<size<256 and not any(region[i:i+4])
        struct.pack_into('>I',region,i,(offset<<8)|size)
        struct.pack_into('>I',region,i+4096,NOW)
        region.extend(struct.pack('>IB',len(payload)+1,2)+payload)
        region.extend(bytes(-(len(region))%4096))
    for (x,z),data in files.items():
        (path/f'r.{x}.{z}.mca').write_bytes(data)

def build(out,template):
    out.mkdir(parents=True,exist_ok=False)
    grid,pal,base=terrain()
    regions(out/'region',chunks(grid,pal,base))
    regions(out/'entities',entities())
    level(out,template)
    print(out,'ready',flush=True)

if __name__=='__main__':
    build(Path(sys.argv[1]),Path(sys.argv[2]))
