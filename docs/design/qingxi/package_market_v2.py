"""Verify each pair against the built jar and package only the review files."""
import json
from collections import Counter
from zipfile import ZipFile, ZIP_DEFLATED
from water_v2 import OUT, QUAY, LEAVES, b, g, read, shop

def check_bloom(a,x,y,z):
    assert g.name(a[y+1,z,x])=='cactus_flower'
    center=shop.palette[a[y,z,x]]
    assert center['Name']=='minecraft:oxidized_copper_trapdoor'
    assert center['Properties'].items() >= {'half':'top','open':'false','waterlogged':'true'}.items()
    for dx,dz,face in LEAVES:
        leaf=shop.palette[a[y,z+dz,x+dx]]
        assert leaf['Name']=='minecraft:big_dripleaf'
        assert leaf['Properties']==dict(facing=face,waterlogged='true',tilt='none')
        assert g.name(a[y-1,z+dz,x+dx])=='clay'

def package():
    manifest=json.loads((OUT/'manifest.json').read_text('utf8'))
    review=json.loads((OUT/'review.json').read_text('utf8'))
    city=OUT/'qingxi-market-v2.litematic'
    a=read(city,True)
    blooms=review['water']['lotus']
    assert len(set(map(tuple,blooms)))==17
    for x,y,z in blooms:check_bloom(a,x+224,y-68,z+224)
    region=b.read_nbt(city,full_city=True)['Regions']['Qingxi']
    assert len(region['Entities'])==review['displays']+len(review['boats'])
    assert sum(e['id'] in ('minecraft:boat','minecraft:chest_boat') for e in region['Entities'])==3
    print('City: 17 trapdoors, 17 flowers, 68 radial leaves, 3 boats,',review['displays'],'displays')
    nbt=[]
    files=[city,OUT/'README.md',OUT/'review.json',OUT/'manifest.json',*sorted(OUT.glob('*.png'))]
    with ZipFile('build/libs/xianmen-0.1.0.jar') as jar:
        for k in [r['key'] for r in manifest]+['lotus','quay']:
            template=shop.PART/(k+'.nbt')
            assert jar.read(template.relative_to(g.ROOT).as_posix())==template.read_bytes()
            n=b.read_nbt(template)
            lite=OUT/(k+'-v2.litematic')
            model=b.read_nbt(lite)
            r=model['Regions']['Qingxi']
            assert list(r['Size'][axis] for axis in 'xyz')==n['size']
            assert len(n['blocks'])==model['Metadata']['TotalBlocks']
            assert r['Entities']==[e['nbt'] for e in n['entities']]
            voxels,_,_,states=b.load_region(lite)
            assert voxels.shape==tuple(n['size'][i] for i in (1,2,0))
            for e in n['blocks']:
                x,y,z=e['pos']
                assert states[voxels[y,z,x]]==n['palette'][e['state']]
            if k=='street':
                ids=Counter(e['id'] for e in r['Entities'])
                assert ids=={'minecraft:item_display':26,'minecraft:block_display':68}
            if k=='lotus':check_bloom(read(lite),1,1,1)
            if k=='quay':
                for p in QUAY:check_bloom(read(lite),*p)
            nbt.append(template)
            files.append(lite)
        for f in ('assets/xianmen/blockstates/cactus_flower.json','assets/xianmen/textures/item/cactus_flower.png',
                  'assets/xianmen/textures/block/cactus_whorl.png','assets/xianmen/models/block/cactus_flower.json'):
            assert jar.read(f)==(g.ROOT/f).read_bytes()
        assert 'cn/xianmen/core/CactusFlower.class' in jar.namelist()
    bundle=OUT.parent/'qingxi-market-v2.zip'
    with ZipFile(bundle,'w',ZIP_DEFLATED) as archive:
        for path in files:archive.write(path,path.name)
        for path in nbt:archive.write(path,path.relative_to(g.ROOT).as_posix())
    with ZipFile(bundle) as archive:
        assert archive.testzip() is None
        print(bundle.name,bundle.stat().st_size,Counter(k.rsplit('.',1)[-1] for k in archive.namelist()))

if __name__=='__main__':package()
