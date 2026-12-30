"""Translate the supplied palace's original furnishings from 1.20.1 to the 1.21.1 save."""
from city import *
from flat_save import byte,integer,compound,text,strings,objects,vector
import gzip
source=json.loads((D/'furnishings.json').read_text('utf8'))
def offset(lite):
    o=next(o for o in lots if o['key']=='44')
    assert not o['t']
    return np.array([o['x'],o['y'],o['z']])+([L,-68,L] if lite else [0,0,0])
def stack(s):
    if not s:return b''
    assert s['id'].startswith('minecraft:')
    return text('id',s['id'])+integer('count',s['Count'])+(byte('Slot',s['Slot']) if 'Slot' in s else b'')
def extra(e,lite):
    v=b''
    for k in ('Facing','ItemRotation','ShowArms','Small','Invisible','NoBasePlate','Color'):
        if k in e:v+=byte(k,e[k])
    if 'Facing'in e:
        for name,n in zip(('TileX','TileY','TileZ'),offset(lite)):v+=integer(name,e[name]+n)
    if 'Item'in e:v+=compound('Item',stack(e['Item']))
    for k in ('ArmorItems','HandItems'):
        if k in e:v+=objects(k,[stack(t) for t in e[k]])
    if 'Age'in e and e['id']!='minecraft:item':v+=integer('Age',e['Age'])
    return v
def scenery():
    for e in source['decs']:
        pos=(offset(True)+e['Pos']).tolist()
        yield pos,text('id',e['id'])+vector('Pos',pos,6)+vector('Rotation',e['Rotation'])+extra(e,True)+b'\0'
def tiles(lite):
    for e in source['tiles']:
        x,y,z=(offset(lite)+[e[k] for k in 'xyz']).tolist()
        prefix=text('id',e['id'])+integer('x',x)+integer('y',y)+integer('z',z)
        more=b''
        if 'Items' in e:more+=objects('Items',[stack(s) for s in e['Items']])
        if 'front_text' in e:
            for key in ['front_text','back_text']:
                lines=[json.dumps(dict(text=json.loads(t)['text']),ensure_ascii=False) for t in e[key]['messages']]
                more+=compound(key,text('color','black'),strings('messages',lines))
        yield (x//16,z//16),prefix,more
def patch_lite(file):
    v=gzip.decompress(file.read_bytes())
    marker=objects('TileEntities',[])
    assert v.count(marker)==1
    v=v.replace(marker,objects('TileEntities',[a+b for _,a,b in tiles(True)]))
    file.write_bytes(gzip.compress(v,mtime=0))
def chunks(grid,pal,base):
    mapping=collections.defaultdict(list)
    for coord,prefix,more in tiles(False):mapping[coord].append((prefix,more))
    original=fs.block_entity
    fs.block_entity=lambda n:'skull' if n in ('skeleton_skull','creeper_head') else original(n)
    try:
        for x,z,data in fs.chunks(grid,pal,base):
            for a,b in mapping.pop((x,z),[]):
                assert data.count(a)==1
                data=data.replace(a,a+b)
            yield x,z,data
        assert not mapping
    finally:fs.block_entity=original
