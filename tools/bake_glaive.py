"""Usage: python bake_glaive.py <extracted case folder> <assets/xianmen>
Python 3.12, numpy, ufbx 0.0.13. No FBX dependency at runtime.
"""
from pathlib import Path
import sys, shutil, struct
import numpy as np
import ufbx

case, assets = map(Path, sys.argv[1:])
out = assets / 'glaive'
out.mkdir(parents=True, exist_ok=True)
scene = ufbx.load_file(str(next((case/'Ani').glob('*四连击.FBX'))))
names = [n.name for n in scene.nodes]
anim = scene.anim
assert scene.settings.frames_per_second == 30 and anim.time_end == 7
frames = []
for i in range(211):
    sample = scene.evaluate(anim, i/30)
    nodes = list(sample.nodes)
    frames.append([list(n.node_to_world) for n in nodes])
    del nodes, sample
world = np.array(frames)

# FBX X, -Y, Z -> model X, -Z, Y. Strip horizontal root travel.
def bone(name):
    return world[:, names.index('Bip001 '+name)]
def pos(name):
    return bone(name)[:, 3]
def unit(v):
    return v / np.linalg.norm(v,axis=1)[:,None]
hip = pos('Pelvis')
prop = bone('Prop1')
down = unit(hip-pos('Neck'))
across = unit(pos('L UpperArm')-pos('R UpperArm'))
# The UE skeleton's Trail socket is 140.175 cm along Prop1 local +Z.
# Store the bisector, anatomical hinge axis and signed flexion independently.
# Both adjacent FBX bones share local Z. Keep its orientation even at full extension.
directions,hinges,flexions=[],[],[]
for side,arm in [('R',True),('L',True),('R',False),('L',False)]:
    names3 = ('UpperArm','Forearm','Hand') if arm else ('Thigh','Calf','Foot')
    a,b,c = [pos(side+' '+k) for k in names3]
    upper,lower = unit(b-a),unit(c-b)
    axis = unit(bone(side+' '+names3[0])[:,2]) * (1 if arm else -1)
    dot=lambda a,b: np.sum(a*b,axis=1)
    angle=np.arctan2(dot(np.cross(upper,lower),axis),dot(upper,lower))
    # Avoid inverted inside faces on thick block limbs. Limit hyperextension.
    angle=np.clip(angle,np.radians(-102 if arm else 0),np.radians(0 if arm else 112))
    directions.append(unit(upper+lower))
    hinges.append(axis)
    flexions.append(angle)
tracks=[down,across,-bone('Head')[:,0],bone('Head')[:,2],*directions,
        prop[:,2],prop[:,0],*hinges,unit(pos('L Thigh')-pos('R Thigh'))]
xyz=np.stack(tracks,axis=1)[:,:,[0,2,1]] * [1,-1,1]
# Foot heights provide the airborne phase without importing world travel.
floor=np.minimum(pos('R Foot')[:,2],pos('L Foot')[:,2])
lift=np.clip((floor-20)*.069,0,7.5)
data=np.column_stack((lift,xyz.reshape(211,-1),*flexions))
assert data.shape==(211,50)
assert np.isfinite(data).all()
with (out/'four.bin').open('wb') as f:
    f.write(b'GLV2')
    f.write(data.astype('>f4').tobytes())
    for name in ['dg1','dg2','Trail_01']:
        src = ufbx.load_file(str(case/'Mesh'/(name+'.FBX')))
        mesh = src.meshes[0]
        uv = mesh.vertex_uv
        triangles = []
        for face in mesh.faces:
            for k in range(1,face.num_indices-1):
                for idx in [0,k,k+1]:
                    j = face.index_begin+idx
                    x,y,z = mesh.vertices[mesh.vertex_indices[j]]
                    u,v = uv.values[uv.indices[j]]
                    triangles.append((x,y,z,u,1-v))
        assert len(triangles)==3*mesh.num_triangles
        f.write(struct.pack('>i',len(triangles)))
        f.write(np.array(triangles,dtype='>f4').tobytes())
        del uv,mesh,src
tex=assets/'textures/glaive/source'
tex.mkdir(parents=True,exist_ok=True)
for original,local in [('Ink_016_tex','ink016'),('A_026','a026'),('Trail73','trail_alpha')]:
    shutil.copyfile(case/'Texture'/(original+'.PNG'),tex/('source_'+local+'.png'))
