"""Build HanArt 64 for NeoForge 1.21.1 and Continuity NeoForged 3.0.15. Run with the original zip or its directory."""
from pathlib import Path
import json,sys,zipfile,re,collections,hashlib
source=Path(sys.argv[1])
if source.is_dir():source=source/'HanArt_tex_1.0.5_64.zip'
dest=Path(sys.argv[2]) if len(sys.argv)>2 else Path(__file__).resolve().parents[1]/'pack/resourcepacks/HanArt-Xianmen-64.zip'
assert source.resolve()!=dest.resolve()
root='assets/minecraft/'
ct=root+'optifine/ctm/'
sprite='block/hanart_ctm/'
def data(d):return json.dumps(d,ensure_ascii=False,indent=2).encode()
def canon(n):return n.replace('cracked deepslate_bricks','cracked_deepslate_bricks').replace('4_Normal.png','4_n.png')
def convert(raw,name):
    props=dict(re.findall(r'^(\w+)=(.*)',raw.decode('utf8').replace('\r',''),re.M))
    local=name[len(ct):].rsplit('/',1)[0]+'/'
    if local=='cracked_deepslate_bricks/':props['matchBlocks']='minecraft:cracked_deepslate_bricks'
    if name.endswith('smooth_stone_slab_side.properties'):
        props.pop('matchBlocks')
        props['matchTiles']='smooth_stone_slab_side'
    for key in ('matchTiles','connectTiles'):
        if key in props:
            props[key]=' '.join(('minecraft:'+sprite+local+t[2:-4] if t.startswith('./') else t) for t in props[key].split())
    seq=[]
    for token in props['tiles'].split():
        # The tall grass rules have "10<default>" and "9<default>" as a single token.
        # Both digits refer to supplied paired textures.
        m=re.fullmatch(r'(\d+)(?:-(\d+)|<default>)?',token)
        assert m,token
        seq.extend(range(int(m[1]),int(m[2] or m[1])+1))
    ids=['minecraft:'+sprite+local+str(j) for j in seq]
    props['tiles']=' '.join(ids)
    if props['method']=='repeat':assert int(props['width'])*int(props['height'])==len(ids)
    if props['method']=='overlay':assert len(ids)==17
    methods[props['method']]+=1
    for tile in ids:required.add(root+'textures/'+tile.split(':')[1]+'.png')
    return ''.join(f'{k}={v}\n' for k,v in props.items()).encode()
methods=collections.Counter()
required=set()
files={}
pngs={}
with zipfile.ZipFile(source) as original:
    for f in original.infolist():
        n=canon(f.filename)
        if f.is_dir() or not (n.startswith(root) or n in ('pack.mcmeta','pack.png')):continue
        assert re.fullmatch('[a-z0-9/._-]+',n) and '..' not in n
        raw=original.read(f)
        if n=='pack.mcmeta':
            raw=data({'pack':{'pack_format':34,'description':'INFITE_HanArt 64× · 1.21.1 NeoForge · 连续纹理'}})
        # The old facing selector is ignored for stone. Use the original vanilla rotation variants.
        if n==root+'blockstates/stone.json':continue
        if n in (root+'models/block/template_cauldron_level1.json',root+'blockstates/grass_path.json'):continue
        if n==root+'blockstates/grass.json':n=root+'blockstates/short_grass.json'
        if n.startswith(ct):
            if n.endswith('.zip'):continue
            if n.endswith('.properties'):
                raw=convert(raw,n)
                # I6 treats "9<default>" and "10<default>" as a fallback to the base sprite.
                # Keep the paired alternate textures available in the optional version.
                if '/ctm/tall/' in n:
                    files['hanart_optional/'+n]=raw
                    raw=re.sub(rb'minecraft:block/hanart_ctm/tall/(?:9|10)(?=\n)',b'<default>',raw)
                    assert b'<default>' in raw
                # I6 splits "minecraft:cracked deepslate_bricks" at the space.
                # Its first matching rule on normal deepslate uses the cracked tiles.
                if n.endswith('/deepslate_bricks/deepslate_bricks.properties'):
                    files['hanart_optional/'+n]=raw
                    raw=raw.replace(b'/deepslate_bricks/',b'/cracked_deepslate_bricks/')
                # In I6 these two selectors do not exist. Keep the repaired variants
                # outside the scanned directory so they cannot replace the legacy pattern.
                if n.endswith(('/cracked_deepslate_bricks.properties','/smooth_stone_slab_side.properties')):
                    n='hanart_optional/'+n
            elif n.endswith('.png'):n=root+'textures/'+sprite+n[len(ct):]
        if n.endswith('.png'):pngs[n]=hashlib.sha256(raw).digest()
        assert n not in files
        files[n]=raw
    for parent in ('miji_oak_leaves','miji_oak_leaves2','block_noao'):
        files.setdefault(root+'models/block/'+parent+'.json',data({'parent':'minecraft:block/block','ambientocclusion':parent!='block_noao','textures':{'particle':'#all'}}))
    for j in range(6):
        n=root+'models/block/grass'+(str(j) if j else '')+'.json'
        v=json.loads(files[n])
        if 'particle' not in v['textures']:
            v['textures']['particle']='block/grass'
            files[n]=data(v)
    # The block and the inventory item were both renamed to short_grass in 1.20.3.
    files[root+'models/item/short_grass.json']=data({'parent':'minecraft:item/generated','textures':{'layer0':'minecraft:block/grass'}})
    files[root+'hanart_compat.json']=data({'name':'INFITE_HanArt','format':1})
assert methods=={'repeat':54,'random':17,'overlay':3} and required<=files.keys(),required-files.keys()
tmp=dest.with_suffix('.zip.tmp')
with zipfile.ZipFile(tmp,'w') as out:
    for n,raw in sorted(files.items()):
        out.writestr(zipfile.ZipInfo(n),raw,compress_type=zipfile.ZIP_DEFLATED)
with zipfile.ZipFile(tmp) as check:
    assert check.testzip() is None
    assert all(hashlib.sha256(check.read(k)).digest()==v for k,v in pngs.items())
tmp.replace(dest)
print(dest,'72 default and 2 optional',dict(methods),len(required),'unique CTM tiles,',len(pngs),'PNG contents unchanged',hashlib.sha256(dest.read_bytes()).hexdigest())
