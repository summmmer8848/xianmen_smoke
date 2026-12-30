"""Convert selected art only. Never run or include classes or external paths from an archive."""
from pathlib import Path
import hashlib,json,re,zipfile,sys
root=Path(__file__).resolve().parents[1]
out=root/'src/main/resources'
assets=out/'assets/xianmen'
cache=root/'build/hanart/textures'
cache.mkdir(parents=True,exist_ok=True)
def save(path,value):
    path.parent.mkdir(parents=True,exist_ok=True)
    if not isinstance(value,str):value=json.dumps(value,ensure_ascii=False,indent=2)
    path.write_text(value+'\n',encoding="utf8")
sets={
 ('hanart_mod','d6d0444c-Hanart_mod2.3.0.jar'):{
 'qhc_1':'青花长颈瓶','qhc_2x':'青花小瓷瓶','shidenga':'石庭灯','wapianaaa':'青瓦滴水檐','bijia':'悬毫笔架','pingfeng':'山水屏风','zuoshizhi':'左镇门狮','youshizhi':'右镇门狮','shenkan':'供奉神龛','sanyantongxuanding':'三焰通玄鼎','guzheng':'古筝','jiutan':'封泥酒坛','madai':'粮袋','luokuanga':'竹编箩筐','shuanpan':'算盘','huolu':'炭火炉',
 'zhuyi':'竹椅','beikaomuyi':'靠背木椅','fangzhuo':'方桌','yuanzhuo':'圆桌'},
 ('dj','a806804b-shidatianwang-1.jar'):{k:'护法天王 · '+n for k,n in zip('abcd','甲乙丙丁')},
 ('dda','806fc121-zhiwu.jar'):{'aa':'垂柳','ba':'庭竹'},
 ('zhiwu_inf','7531bff0-rain_mod.jar'):{'meihua':'庭梅','shitou_2':'山石','songshu_1':'云松'}}
labels={};manifest=[];files=set()
for (ns,filename),selection in sets.items():
    jar=root/'.modmind/attachments'/filename
    with jar.open('rb') as f:sha=hashlib.file_digest(f,'sha256').hexdigest()
    z=zipfile.ZipFile(jar)
    toml=z.read('META-INF/mods.toml').decode()
    assert 'modId="'+ns+'"' in toml and '[1.20.1]' in toml
    manifest.append(dict(file=filename,sha256=sha,namespace=ns,source='Minecraft 1.20.1 Forge 47',notice=toml.split('[[dependencies.')[0].strip(),assets=list(selection)))
    for key,name in selection.items():
        k='garden_'+ns+'_'+key
        labels[k]=name
        if key not in ('zhuyi','beikaomuyi','fangzhuo','yuanzhuo') and '--furniture-only' in sys.argv:continue
        source=json.loads(z.read(f'assets/{ns}/models/block/{key}.json'))
        assert len(source['children'])==1
        part=source['children']['part1']
        obj=z.read('assets/'+part['model'].replace(':','/')).decode().splitlines()
        textures={}
        for material,ref in part['textures'].items():
            tex=ref.split('/')[-1]
            assert re.fullmatch('[a-z0-9_]+',tex)
            dst=ns+'_'+tex
            if dst not in files:
                (cache/(dst+'.png')).write_bytes(z.read('assets/'+ref.replace(':','/textures/')+'.png'))
                files.add(dst)
            textures[material[1:]]='xianmen:block/court/'+dst
        positions=[list(map(float,j.split()[1:4])) for j in obj if j.startswith('v ')]
        lo=list(map(min,zip(*positions)));hi=list(map(max,zip(*positions)))
        scale={'songshu_1':.53,'qhc_2x':.78,'bijia':1.2}.get(key,1)
        # Normalise material keys, remove paths and scene metadata, centre sculptures on their base.
        lines=['mtllib '+k+'.mtl'];mtl=[];used={}
        for j in obj:
            if j.startswith('v '):
                xyz=list(map(float,j.split()[1:4]))
                if key!='wapianaaa':
                    xyz=[(v-(lo[i] if i==1 else (lo[i]+hi[i])/2))*scale+(0 if i==1 else .5) for i,v in enumerate(xyz)]
                lines.append('v %.6f %.6f %.6f'%tuple(xyz))
            elif j.startswith('usemtl '):
                t=textures[j[7:].strip()]
                if t not in used:
                    used[t]='t'+str(len(used))
                    mtl+=['newmtl '+used[t],'Ka 0 0 0','Kd 1 1 1','map_Kd '+t]
                lines.append('usemtl '+used[t])
            elif j.startswith('vt '):
                u,v=map(float,j.split()[1:3])
                lines.append('vt %.6f %.6f'%(max(0,min(1,u)),max(0,min(1,v))))
            elif j.startswith(('vn ','f ')):
                assert re.fullmatch('[vfneE0-9.+/ -]+',j)
                lines.append(j)
        assert used
        folder=assets/'models/block/court'
        save(folder/(k+'.obj'),'\n'.join(lines));save(folder/(k+'.mtl'),'\n'.join(mtl))
        model='xianmen:block/court/'+k
        save(folder/(k+'.json'),dict(loader='neoforge:obj',model='xianmen:models/block/court/'+k+'.obj',flip_v=part.get('flip_v',False),automatic_culling=False,emissive_ambient=False,render_type='minecraft:cutout',textures={'particle':next(iter(used))},ambientocclusion=False))
        save(assets/'blockstates'/(k+'.json'),{'variants':{'facing='+d:dict(model=model,y=90*((i+2)%4 if key=='beikaomuyi' else i)) for i,d in enumerate(('north','east','south','west'))}})
        ratio=round(.78/max(1,max(b-a for a,b in zip(lo,hi))*scale),4)
        gui=dict(rotation=[25,210,0],translation=[0,round(-6+ratio*8,3),0],scale=[ratio]*3)
        save(assets/'models/item'/(k+'.json'),{'parent':model,'display':{slot:gui for slot in ['gui','ground','fixed','thirdperson_righthand','thirdperson_lefthand','firstperson_righthand','firstperson_lefthand']}})
        save(out/'data/xianmen/loot_table/blocks'/(k+'.json'),dict(type='minecraft:block',pools=[dict(rolls=1,entries=[dict(type='minecraft:item',name='xianmen:'+k)],conditions=[dict(condition='minecraft:survives_explosion')])]))
for loc in ['zh_cn','en_us']:
    file=assets/'lang'/(loc+'.json')
    data=json.loads(file.read_text(encoding='utf8'))
    for k,n in labels.items():
        if '--furniture-only' not in sys.argv or k.endswith(('_zhuyi','_beikaomuyi','_fangzhuo','_yuanzhuo')):
            data['block.xianmen.'+k]=n
    save(file,data)
save(out/'xianmen/plans/court.txt','\n'.join(labels))
save(out/'META-INF/hanart-credits.json',dict(adaptation='Selected OBJ and diffuse maps adapted for 1.21.1. Geometry, material names, resolution and placement changed. No original classes included.',sources=manifest))
print(len(labels),'scenery assets',len(files),'diffuse maps')