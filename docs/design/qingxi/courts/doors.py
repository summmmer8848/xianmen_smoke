"""Small source-local repairs at actual door/landing coordinates in the originals."""
import numpy as np
from preview import block as B
from game import name as N
def step(m,f):return B(m+'_stairs',facing=f,half='bottom',shape='straight',waterlogged='false')
def repair(i,a,base):
    v=a[base:]
    if i==44:
        for j in range(4):
            face=np.rot90(v,j,axes=(1,2))
            for u in range(33,52):
                if N(face[1,18,u]).endswith('_door'):
                    face[1,17,u]=B('stone_slab',type='bottom',waterlogged='false')
                    face[2:4,17,u]=0
    if i in (3,25):
        for z,x in np.argwhere(np.array([N(int(e)).endswith('_door') for e in v[3].flat]).reshape(v[3].shape)):
            for d,f in [(-1,'east'),(1,'west')]:
                v[1:5,z,x+2*d]=0
                v[1:5,z,x+d]=0
                v[1,z,x+2*d]=step('spruce',f)
                v[1,z,x+d]=B('spruce_planks')
                v[2,z,x+d]=step('spruce',f)
    if i==4:
        # Open opposite entrance bays at the courtyard centre line.
        v[2:5,30:33,3:5]=0;v[2:5,30:33,75:77]=0
        v[1,30:33,2]=step('stone_brick','east')
        v[1,30:33,77]=step('stone_brick','west')
        v[2:4,30:33,5:20]=0
        v[2:4,30:33,65:75]=0
    if i==2:
        v[1:4,3:8,9:12]=0
        v[0,3:9,9:12]=B('spruce_planks')
    if i==17:
        v[1:4,8:10,2:4]=0
        v[0,8:10,2:4]=B('oak_planks')
    if i==9:
        v[1:4,9:12,15:18]=0
        v[0,9:12,15:18]=B('spruce_planks')
    if i==36:
        for z in [11,33]:
            v[1:4,z,18:20]=0
            v[0,z,18:20]=B('mangrove_planks')

