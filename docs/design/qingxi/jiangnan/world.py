"""Generate a new 1.21.1 world without changing an existing save or player data."""
from city import *
import palace
from streets import stage,pairs,entries
from walk import summary,scan,types
from lighting import illuminate
TREADS=json.loads((D/'treads.json').read_text('utf8'))
from mapview import report
import gzip,struct,uuid,math,zipfile,shutil,zlib
TITLE='清溪城 · 江南府城'+os.environ.get('QINGXI_SUFFIX','')
def write_level(folder):
    original=Path('.modmind/minecraft/saves/QingxiCity/level.dat')
    if not original.exists():original=next(Path('.modmind/minecraft/saves').glob('*/level.dat'))
    fs.SPAWN=(0,87,242)
    fs.level(folder,original)
    path=folder/'level.dat'
    data=gzip.decompress(path.read_bytes())
    angle=g.field(5,'SpawnAngle',struct.pack('>f',0))
    assert data.count(angle)==1
    data=data.replace(angle,g.field(5,'SpawnAngle',struct.pack('>f',-180)))
    old=g.text('LevelName','清溪城 · 花市水岸')
    assert data.count(old)==1
    path.write_bytes(gzip.compress(data.replace(old,g.text('LevelName',TITLE)),mtime=0))
    saved=src.read_nbt(path)['Data']
    assert saved['LevelName']==TITLE and saved['SpawnY']==87 and saved['SpawnZ']==242 and saved['SpawnAngle']==-180 and 'Player' not in saved
def entities(source):
    chunks=collections.defaultdict(list)
    for i,e in enumerate(source):
        x,y,z=np.add(e['Pos'],[-224,68,-224]).tolist()
        identity=uuid.uuid5(uuid.NAMESPACE_URL,'xianmen:qingxi/jiangnan/'+str(i))
        raw=g.text('id',e['id'])+g.field(11,'UUID',struct.pack('>i',4)+identity.bytes)
        raw+=fs.vector('Pos',[x,y,z],6)+fs.vector('Rotation',e.get('Rotation',[0,0]))+fs.vector('Motion',[0,0,0],6)
        if 'transformation' in e:
            raw+=fs.compound('transformation',*(fs.vector(k,v) for k,v in e['transformation'].items()))
            if 'item' in e:raw+=fs.compound('item',g.text('id',e['item']['id']),g.integer('count',1))+g.text('item_display',e['item_display'])
            else:raw+=fs.compound('block_state',fs.palette_state(e['block_state']))
        elif e['id'] not in ('minecraft:boat','minecraft:chest_boat'):
            raw+=palace.extra(palace.source['decs'][i-len(displays)],False)
        else:
            assert e['id'] in ('minecraft:boat','minecraft:chest_boat')
            raw+=g.text('Type',e['Type'])
        chunks[math.floor(x/16),math.floor(z/16)].append(raw)
    for (x,z),items in chunks.items():
        yield x,z,g.integer('DataVersion',g.VERSION)+g.field(11,'Position',struct.pack('>iii',2,x,z))+fs.objects('Entities',items)
def grid():
    r=fs.R;z,x=np.mgrid[-r:r,-r:r]
    a=np.zeros((128,2*r,2*r),np.uint16)
    a[:20]=B('stone');a[20:22]=B('dirt');a[22]=flat
    a[4:,r-L:r+L,r-L:r+L]=city
    for u,v in [(abs(x),z),(abs(z-9),abs(x))]:
        approach=(u<=4)&(v>=224)&(v<255)
        a[22,approach]=B('smooth_stone');a[22,approach&(u==4)]=B('polished_deepslate')
    # Continue both water gates past the outer wall, then taper to shallow water well inside the save boundary.
    for width,dist in [(abs(x-132),-z-224),(abs(z-144),x-223)]:
        channel=(dist>=0)&(dist<41)&(width<=11-np.maximum(0,(dist-20)//2))
        a[17,channel]=B('gravel');a[18:21,channel]=water;a[21:23,channel]=0
    return a,[B('bedrock'),B('stone'),B('dirt'),flat]
def records(path):
    # Read each region's location table independently of the writer.
    import io
    for f in path.glob('r.*.mca'):
        _,rx,rz,_=f.name.split('.')
        data=f.read_bytes();occupied={0,1}
        for j in range(1024):
            entry=struct.unpack_from('>I',data,j*4)[0]
            if not entry:continue
            start,n=entry>>8,entry&255
            assert start+n<=len(data)//4096 and not occupied.intersection(range(start,start+n))
            occupied.update(range(start,start+n))
            size,ctype=struct.unpack_from('>IB',data,start*4096)
            assert ctype==2 and 0<size<=4096*n-4
            stream=zlib.decompress(data[start*4096+5:start*4096+4+size])
            # Use the project's typed NBT reader on the decompressed chunk (gzip wrapper).
            r=src.read_nbt(io.BytesIO(gzip.compress(stream,1)))
            yield int(rx)*32+j%32,int(rz)*32+j//32,r
def decode(save,a,count):
    lookup={(s['Name'],tuple(sorted(s.get('Properties',{}).items()))):j for j,s in enumerate(palette)}
    copy=np.zeros_like(a)
    ct=0;be=0;furnish=collections.Counter()
    for x,z,r in records(save/'region'):
        assert (x,z)==(r['xPos'],r['zPos']) and r['Status']=='minecraft:full' and r['DataVersion']==3955
        ct+=1;be+=len(r['block_entities'])
        for item in r['block_entities']:
            if item.get('Items') or item.get('front_text'):furnish[item['id']]+=1
        for part in r['sections']:
            y=part['Y']*16-64
            if y<0:continue
            b=part['block_states']
            lut=np.array([lookup[s['Name'],tuple(sorted(s.get('Properties',{}).items()))] for s in b['palette']],np.uint16)
            if len(lut)==1:out=lut[0]
            else:
                bits=max(4,(len(lut)-1).bit_length())
                width=64//bits
                ids=np.arange(4096,dtype=np.uint64)
                out=lut[(b['data'][ids//width]>>((ids%width)*bits))&((1<<bits)-1)].reshape(16,16,16)
            j=fs.R+z*16;i=fs.R+x*16
            copy[y:y+16,j:j+16,i:i+16]=out
    assert ct==(fs.R//8)**2
    assert np.array_equal(a,copy)
    assert furnish==collections.Counter(o['id'] for o in palace.source['tiles'])
    ids=set();furniture=collections.Counter()
    for x,z,r in records(save/'entities'):
        for e in r['Entities']:
            u,v,w=e['Pos'];assert math.floor(u/16)==x and math.floor(w/16)==z
            ids.add(tuple(e['UUID']))
            if e['id']=='minecraft:item_frame':
                assert e['Item']['count']==1 and all(math.floor(b)==e[k] for b,k in zip(e['Pos'],['TileX','TileY','TileZ']))
            if e['id']=='minecraft:armor_stand':assert len(e['ArmorItems'])==4
            furniture[e['id']]+=1
    for k,n in collections.Counter(o['id'] for o in palace.source['decs']).items():assert furniture[k]==n
    assert len(ids)==count
    print('region roundtrip',ct,be,len(ids),flush=True)
    return copy
def check(a):
    v=a[4:,fs.R-L:fs.R+L,fs.R-L:fs.R+L]
    m,details=summary(v)
    assert all(s['reached'] and not s['unreached'] for s in details)
    assert not a[23:26,fs.R+L-2:fs.R+243,fs.R-2:fs.R+3].any()
    assert (a[22,fs.R+L-2:fs.R+243,fs.R]==B('smooth_stone')).all()
    assert m[L-96:,L].all() and m[L+9,20:].all() and m[L+186:,L].all()
    assert {(o['key'],o['x'],o['z']) for o in lots if o['kind']=='gate'}=={('60',-11,191),('62',201,-2),('62',-224,-2)}
    assert np.all(a[22,fs.R+9,fs.R-250:fs.R-224]==B('smooth_stone'))
    assert m[L+5:L+14,:20].all()
    assert (v[Y+1:Y+9,L-218,L-50:L+50]!=0).all()
    for u in (-48,47):assert (v[Y+1:Y+9,L-218:L-202,L+u]!=0).all()
    assert (a[22,fs.R-255:fs.R-220,fs.R-4:fs.R+5]==flat).all()
    assert np.array_equal(primary==9,~bank&(((abs(X)<=4)&(Z>=-96))|(abs(Z-9)<=4)))
    for x,z,dx,dz,n in entries:
        assert all(m[L+z+dz*i,L+x+dx*i] for i in range(n+1)),(x,z,dx,dz)
    assert not ((primary>0)&~m&~((X>=107)&(X<=157)&(abs(Z-9)<=5))).any()
    assert np.all(v[Y,(primary>0)&~occupied&(edge==1)]==B('polished_deepslate'))
    assert not np.any(v[Y, (abs(X)<25)&(Z<-206)]==water)
    assert not np.any(v[Y, (X>190)&(abs(Z-9)<22)]==water)
    assert not np.any(v[Y, (abs(X)<25)&(Z>180)]==water)
    assert np.all(v[Y+1:Y+3,L-67:L-65,L+119:L+129]==0) or all(N(x) in ('air','light') for x in v[Y+1:Y+3,L-67:L-65,L+119:L+129].flat)
    assert m[L-67,L+117:L+130].all()
    assert not any(N(j) not in ('water','light','air') for j in np.unique(v[Y-2:Y+1,:L+144,L+137:L+142]))
    assert used['well']==5 and all(used['s'+str(i)]>=2 for i in range(1,11)) and used['red']>0 and used['ivory']>0
    _,walkable,_=scan(v,ceiling=80)
    stairs={}
    tab,directions=types()
    bridge_checks=0
    for o in lots:
        k=o['key'];x,z,w,d=[o[j] for j in ('x','z','w','d')]
        if o['kind']=='bridge':
            z0,x0=box(x,z,w,d)
            cross=m[z0,x0] if w>d else m[z0,x0].T
            assert cross[len(cross)//2-2:len(cross)//2+3].all()
            deck=v[Y:Y+11,z0,x0]
            if w<d:deck=np.rot90(deck,1,axes=(1,2))
            forward=1 if w>d else 2
            # Follow the deck, not the ground under it. Check both lips of every stair.
            for lane in range(deck.shape[1]//2-2,deck.shape[1]//2+3):
                previous=2
                for col in deck[:,lane,:].T:
                    i=max(j for j in range(8) if tab[col[j]]>0 and not tab[col[j+1:j+3]].any())
                    h=int(tab[col[i]])+2*i
                    face=directions[col[i]]
                    assert abs(h-int(face==forward)-previous)<=1,(k,lane,i)
                    previous=h-int(face==(forward+2)%4)
                    bridge_checks+=1
                assert abs(previous-2)<=1
        if o['kind']=='well':
            well=model(k,o['t']);assert np.array_equal(well[well!=0],v[Y:Y+len(well),L+z:L+z+d,L+x:L+x+w][well!=0])
            assert palette[v[Y,L+z+4,L+x+4]]['Properties']['waterlogged']=='true'
        if k not in TREADS:continue
        changes=TREADS[k]['replaced']
        stairs[k]=len(changes)
        for j,q,u in changes:
            depth,width=models[k].shape[1:]
            for _ in range(o['t']//90):
                q,u=u,depth-1-q
                depth,width=width,depth
            h=j+o['y']-86
            assert directions[v[Y+h,z+L+q,x+L+u]]>=0
            assert ((z+q+L)*448+x+u+L,2*h+2) in walkable,(k,j,q,u)
    assert sum(stairs.values())==234
    inn=models['12']
    for x,z in [(11,j) for j in [11,17,23,29]]+[(x,z) for x in [18,30] for z in [19,27]]:
        assert N(inn[2,z,x])=='stripped_spruce_log' and N(inn[3,z,x])=='sea_pickle'
    lights=illuminate(v,False)
    report(v,m)
    from audit import audit
    audit(v)
    dump('verification.json',dict(approaches=entries,pairs=pairs,bridgeSteps=bridge_checks,doors=sum(len(o['doors']) for o in details),paths=details,stairs=stairs,lighting=lights))
def build():
    stage();illuminate(city,True);verify_live()
    assert not set(meta)-set(used)
    boats=[(138.5,84.94,-168.5,'boat','spruce',0),(126.5,84.94,46.5,'chest_boat','oak',180),(160.5,84.94,147.5,'boat','bamboo',90)]
    lite=O/'QingxiJiangnan.litematic'
    g.litematic(lite,city[:np.where(city.any(axis=(1,2)))[0][-1]+1],[(x+224,y-68,z+224,k,w,r) for x,y,z,k,w,r in boats],displays=displays+list(palace.scenery()))
    palace.patch_lite(lite)
    payload=src.read_nbt(lite,full_city=True)['Regions']['Qingxi']['Entities']
    assert len(payload)==len(displays)+3+len(palace.source['decs'])
    a,base=grid()
    # Require every active block to be available from this local client or the installed project jar.
    candidates=list(Path('build/moddev/artifacts').glob('*client-extra*.jar'))+[Path('.modmind/minecraft/mods/modmind-current-project.jar')]
    candidates+=[Path(os.environ['APPDATA'])/'modmind/minecraft-runtime/game/versions/1.21.1/1.21.1.jar']
    assets=set()
    for f in candidates:
        if f.is_file():
            with zipfile.ZipFile(f) as z:assets.update(z.namelist())
    for j in np.unique(a):
        ns,n=palette[j]['Name'].split(':')
        assert 'assets/'+ns+'/blockstates/'+n+'.json' in assets,('missing block',ns,n)
    from tempfile import mkdtemp
    temp=Path(mkdtemp(prefix='Qingxi-',dir=O))
    fs.regions(temp/'region',palace.chunks(a,palette,base))
    fs.regions(temp/'entities',entities(payload))
    write_level(temp)
    check(decode(temp,a,len(payload)))
    verify_live()
    dump('manifest.json',dict(title=TITLE,origin=[-224,68,-224],ground=86,models=meta,instances=lots,counts=dict(used),lamps=pairs,roads=segments,entities=len(payload),blocks=int(np.count_nonzero(city))))
    with zipfile.ZipFile(O/'QingxiJiangnan.zip','w',zipfile.ZIP_DEFLATED) as f:
        for item in temp.rglob('*'):
            if item.is_file():f.write(item,'QingxiJiangnan/'+item.relative_to(temp).as_posix())
    target=O/'QingxiJiangnan'
    if target.exists():target=O/('QingxiJiangnan-'+temp.name)
    temp.rename(target)
    print('VERIFIED',target)
if __name__=='__main__':build()

