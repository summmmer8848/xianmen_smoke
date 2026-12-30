from city import *
# x,z is on the centreline. Direction points from the street into the entrance.
faces={'44':(1,-95,'N'),'3':(-172,-103,'N'),'6':(51,-166,'E'),'7':(51,-125,'E'),
'23':(-175,9,'S'),'26':(0,138,'E'),'17':(0,171,'E'),'22':(180,-192,'S'),'34':(173,-103,'N'),
'4':(-111,-67,'W'),'39':(-71,-81,'W'),'2':(-88,-31,'N'),'33':(-93,9,'N'),'30':(-158,9,'N'),
'12':(0,-67,'W'),'37':(-51,9,'N'),'15':(0,-16,'W'),'9':(73,-47,'N'),'25':(0,-81,'E'),
'14':(82,9,'N'),'24':(0,-27,'E'),'18':(93,9,'S'),'27':(0,75,'W'),'36':(177,-103,'S'),
'28':(179,9,'N'),'5':(-74,9,'S'),'8':(0,25,'W'),'31':(-45,97,'S'),'59':(0,44,'E'),
'38':(180,9,'S'),'42':(-83,139,'W'),'16':(117,-174,'W'),'35':(78,76,'S'),'41':(51,159,'E'),
'19':(177,76,'S'),'40':(177,160,'S'),'10':(0,115,'W'),'11':(0,135,'W'),'13':(0,163,'W')}
def front(o):
    k=o['key'];x=o['x'];z=o['z']
    if k=='hui':
        f='NESW'[o['t']//90]
        x+=o['w']//2;z+=o['d']//2
        dx,dz=dirs[f]
        for n in range(6,14):
            if primary[L+z-n*dz,L+x-n*dx]==5:
                return (x-(n+2)*dx,z-(n+2)*dz,f)
        raise ValueError(o)
    if k=='well':return {-173:(-169,-192,'S'),-118:(-114,40,'N'),91:(95,76,'N'),79:(83,-103,'N'),-64:(-60,168,'N')}[x]
    if k=='ting':return (-190,-192,'S') if x<0 else (188,76,'N')
    return faces[k]
dirs=dict(N=(0,-1),S=(0,1),E=(1,0),W=(-1,0))
def entrances():
    for o in lots:
        if o['kind'] not in ('house','well'):continue
        x,z,f=front(o);dx,dz=dirs[f];r=2 if o['key']=='44' else int(primary[L+z,L+x])//2
        yield o,x,z,dx,dz,r
def steps():
    # Project the thresholds of recessed shops over their shallow porches.
    for x,z,dx,dz,n,w in [(-7,25,-1,0,3,2),(-7,-16,-1,0,1,2),(93,16,0,1,4,2)]:
        for j in range(n):
            for i in range(-w,w+1):
                u=x+dx*j+dz*i;v=z+dz*j+dx*i
                assert city[Y,L+v,L+u]==flat,(u,v)
                occupied[L+v,L+u]=True
                city[Y,L+v,L+u]=B('chiseled_stone_bricks' if abs(i)==w and not j else 'stone_bricks')
    # Cap exposed ends of buried foundations with level stone, keeping existing treads.
    for o,x,z,dx,dz,r in entrances():
        if o['key'] not in ('12','9','36','35'):continue
        for i in range(-5,6):
            for j in (r+1,r+2,r+3):
                u,v=x+dx*j+dz*i,z+dz*j+dx*i
                if city[Y,L+v,L+u]==0:
                    city[Y,L+v,L+u]=B('stone_bricks' if j==r+3 else 'polished_andesite')
    city[Y,L+102:L+105,L-47:L-42]=B('stone_bricks')
    # A gated fence encloses the grower's plot, with a three-wide opening.
    for x in range(165,195):
        if abs(x-180)<2:continue
        at=(L-187,x+L)
        for y in range(1,5 if abs(x-180)==2 else 2):
            city[Y+y][at]=B('spruce_log',axis='y') if abs(x-180)==2 else B('spruce_fence',east='true',west='true',north='false',south='false',waterlogged='false')
    city[Y+5,L-187,L+177:L+184]=B('dark_oak_log',axis='x')
    city[Y+6,L-187,L+177:L+184]=B('stone_brick_slab',type='bottom',waterlogged='false')
    city[Y,L-187:L-182,L+179:L+182]=B('stone_bricks')

