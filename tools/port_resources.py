"""Convert the authorized local JADX archive into client poses and server spell data."""
import base64, json, re, uuid, zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
source = root/'pack/reference/xunxian-0.3.0.zip'
output = root/'src/main/resources'
art = output/'assets/xianmen'
data = output/'xianmen/dao'


def dump(path, value):
    path.parent.mkdir(exist_ok=True, parents=True)
    if isinstance(value, bytes):
        path.write_bytes(value)
    else:
        path.write_text(json.dumps(value, ensure_ascii=False, separators=(',',':')), encoding='utf8')


def preview(name, model, image):
    def uid(s):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, name + '/' + str(s)))
    elements, nodes, roots = [], [], []
    for i,(bone,parent,pivot,rotation,boxes) in enumerate(model['bones']):
        group = dict(name=bone, origin=pivot, rotation=rotation, uuid=uid('b'+str(i)), children=[])
        (roots if parent < 0 else nodes[parent]['children']).append(group)
        nodes.append(group)
        for low, high, origin, angles, uv in boxes:
            faces = {}
            for side, face in zip(('north','south','east','west','up','down'),uv):
                faces[side] = {'uv':face[:4],'texture':0,'rotation':int(face[4])%360} if face else {'uv':[0,0,0,0],'texture':None}
            key = uid(len(elements))
            elements.append({'name':bone+'_'+str(len(elements)), 'uuid':key,'type':'cube','from':low,'to':high,
                'origin':origin, 'rotation':angles,'box_uv':False,'faces':faces})
            group['children'].append(key)
    w,h = model['image']
    result = dict(meta=dict(format_version='4.10', model_format='free',box_uv=False),name=name,
        resolution=dict(width=w,height=h), elements=elements, outliner=roots,
        textures=[dict(name=name+'.png',id='0',uuid=uid('texture'),width=w,height=h,uv_width=w,uv_height=h,
                       mode='bitmap',source='data:image/png;base64,'+base64.b64encode(image).decode())])
    assert elements and roots and len({e['uuid'] for e in elements})==len(elements)
    dump(root/'models/xunxian'/(name+'.bbmodel'),result)


with zipfile.ZipFile(source) as z:
    def raw(path):
        return z.read('src/main/resources/'+path)
    def read(path):
        return json.loads(raw(path+'.json'))
    def asset(path):
        return read('assets/xunxian/'+path)
    def texture(path):
        image=raw('assets/xunxian/textures/'+path+'.png')
        assert image[:8]==bytes.fromhex('89504e470d0a1a0a')
        return image

    lang=asset('lang/zh_cn')
    catalog=read('data/xunxian/beast/catalog')
    spells=read('data/xunxian/technique/spells')
    visuals=read('data/xunxian/technique/spell_visuals')
    assert len(spells)==len(visuals)==190
    for i,spell in enumerate(spells,1):
        key=spell['path']
        assert key=='shufa_%03d'%i and 1<=spell['tier']<=9 and spell['cooldown']%20==0
        spell['name']=lang['item.xunxian.'+key]
        spell['shape']=visuals[key]['shape']
        for dest,prefix in [('icon','gui/spell/'),('atlas','entity/spell/atlas/')]:
            dump(art/'textures/dao'/dest/(key+'.png'),texture(prefix+key))
    dump(data/'spells.json',{'entries':spells})

    for kind,expected in [('beast',132),('vessel',55)]:
        prefix='src/main/resources/assets/xunxian/models/entity/'+kind+'/'
        names=sorted(p[len(prefix):-5] for p in z.namelist() if p.startswith(prefix) and p.endswith('.json'))
        assert len(names)==expected
        rows=[]
        for name in names:
            assert re.fullmatch('[a-z0-9_]+',name)
            path=kind+'/'+name
            model=asset('models/entity/'+path)
            animation=asset('animations/'+path)
            image=texture(('entity/' if kind=='beast' else 'block/')+path)
            for i,(_,parent,pivot,rotation,cubes) in enumerate(model['bones']):
                assert -1<=parent<i and len(pivot)==len(rotation)==3
                assert all(len(box[4])==6 for box in cubes)
            model['clips']={k:a for k,a in animation.items() if k in ('idle','walk','run','attack','hurt','death','working')}
            for clip in model['clips'].values():
                for bone,channel,keys in clip[2]:
                    assert 0<=bone<len(model['bones']) and 0<=channel<=2 and keys
            dump(art/'dao'/kind/(name+'.json'),model)
            dump(art/'textures/dao'/kind/(name+'.png'),image)
            if name in ('an_huo_quan','jiu_wei_huo_hu','ba_ji_lian_dan_lu','ba_ji_lian_qi_ding'):
                preview(name,model,image)
            entry=catalog.get(name,{})
            label=lang.get(('entity.' if kind=='beast' else 'block.')+'xunxian.'+name,name)
            rows.append(dict(id=name,name=label,motion=entry.get('motion','ground'),tier=entry.get('tier',1),
                             bounds=entry.get('bounds',[1,2,1])))
        dump(data/(kind+'.json'),{'entries':rows})
        print(kind,len(rows),sum(1 for r in rows if r['name']==r['id']),'untranslated')
