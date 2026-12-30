"""Compare the generated files with the user's original HanArt zip. Python 3.10+."""
from pathlib import Path
from collections import Counter
from zipfile import ZipFile
from hashlib import sha256
import json,re,sys
src=Path(sys.argv[1])
dest=Path(sys.argv[2])
def digest(data):return sha256(data).hexdigest()
def images(z):
 return Counter(digest(z.read(p)) for p in z.namelist() if p.endswith('.png'))
with ZipFile(src) as a,ZipFile(dest) as b:
 assert b.testzip() is None
 assert json.loads(b.read('pack.mcmeta'))['pack']['pack_format']==34
 assert images(a)==images(b)
 for p in a.namelist():
  if p.endswith(('.jem','.png.mcmeta')) and '/ctm/' not in p:assert a.read(p)==b.read(p),p
 def props(z,n):
  return dict(re.findall(r'^(\w+)=(.*)',z.read(n).decode('utf-8').replace('\r',''),re.M))
 root='assets/minecraft/'
 c=root+'optifine/ctm/'
 def rules(z):
  return {n:props(z,n) for n in z.namelist() if n.startswith(c) and n.endswith('.properties')}
 original=rules(a);active=rules(b)
 assert len(original)==74 and len(active)==72
 unique=set()
 for n,p in original.items():
  n=n.replace('cracked deepslate_bricks','cracked_deepslate_bricks')
  repaired='hanart_optional/'+n
  migrated=props(b,repaired) if repaired in b.namelist() else active[n]
  assert p['method']==migrated['method']
  for key in p.keys()-{'tiles','matchBlocks','matchTiles','connectTiles'}:assert p[key]==migrated[key],n
  tokens=p['tiles'].replace('<default>','').split()
  order=[]
  for t in tokens:
   ids=t.split('-')
   order.extend(range(int(ids[0]),int(ids[-1])+1))
  tiles=migrated['tiles'].split()
  assert len(order)==len(tiles)
  for idx,sprite in zip(order,tiles):
   path=root+'textures/'+sprite.removeprefix('minecraft:')+'.png'
   assert b.read(path)==a.read(n.rsplit('/',1)[0]+f'/{idx}.png'),(path,n)
   unique.add(path)
 assert len(unique)==516
 for n,p in active.items():
  # Validate the actual selectors and slot order too, including the I6 precedence cases.
  op=original[n]
  assert p['method']==op['method']
  for key in ('matchBlocks','faces','layer','connectBlocks','tintBlock','tintIndex','linked','symmetry','height','width'):
   assert op.get(key)==p.get(key),(n,key)
  for key in ('matchTiles','connectTiles'):
   tokens=op.get(key,'').split()
   expected=['minecraft:block/hanart_ctm/'+n[len(c):].rsplit('/',1)[0]+'/'+t[2:-4] if t.startswith('./') else t for t in tokens]
   assert p.get(key,'').split()==expected,(n,key)
  if 'hanart_optional/'+n in b.namelist():
   paired=props(b,'hanart_optional/'+n)['tiles']
   if '/ctm/tall/' in n:
    assert p['tiles']==paired.rsplit(' ',1)[0]+' <default>',n
   else:assert p['tiles']==paired.replace('/deepslate_bricks/','/cracked_deepslate_bricks/'),n
  for tile in p['tiles'].split():
   if tile=='<default>':continue
   assert root+'textures/'+tile.removeprefix('minecraft:')+'.png' in b.namelist()
 assert b.read(root+'blockstates/short_grass.json')==a.read(root+'blockstates/grass.json')
 assert json.loads(b.read(root+'models/item/short_grass.json'))['textures']['layer0']=='minecraft:block/grass'
 assert b.read(root+'textures/block/grass.png')==a.read(root+'textures/block/grass.png')
 for n in b.namelist():
  if n.endswith('.json') and n.startswith(root):json.loads(b.read(n).decode('utf-8-sig'))
 print('Verified',len(original),'rules migrated,',len(active),'enabled,',dict(Counter(q['method'] for q in active.values())),len(unique),'tiles,',sum(images(a).values()),'PNG,',sum(n.endswith('.jem') for n in b.namelist()),'CEM')
 print('sha256',digest(dest.read_bytes()))
