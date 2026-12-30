# Original model coordinates. Paired stair runs share only a landing, never a mezzanine.
# x,z is the front landing, y values are the actual walking floors in each projection.
FLIGHTS={
  '44':(30,32,[0,15,29,56,70]),
  '19':(14,11,[0,17]),
  '12':(16,14,[1,16,24,29,37]),
  '35':(10,10,[1,14,20]),
  '36':(19,16,[2,16,22,27]),
  '40':(11,12,[0,13,20]),
  '39':(9,13,[0,13]),
  '14':(10,10,[1,12]),
  '7':(8,7,[0,6,11,17]),
  '15':(13,9,[0,8]),
}
from preview import block as B
from doors import step
def staircase(k,a):
    if k not in FLIGHTS:return
    if k=='36':
        # The old two-wide west stair turned on the removed intermediate floor.
        # Retain a compact turning landing to reconnect both original flights.
        a[9,24:28,11:13]=B('mangrove_planks')
        a[10:13,24:28,11:13]=0
        a[10,26:28,12]=step('mangrove','east')
    x,z,ys=FLIGHTS[k]
    wood='mangrove' if k in ('44','36') else 'bamboo' if k in ('35','7') else 'spruce'
    floor=B(wood+'_planks')
    # Return runs alternate sides. All runs rise in two half-block steps per cell.
    for y in ys:
        a[y,z-1:z+1,x:x+4]=floor
        a[y+1:y+4,z-1:z+1,x:x+4]=0
    for low,high in zip(ys,ys[1:]):
        n=(high-low)//2
        h=low+n
        a[h,z+n+1:z+n+3,x:x+4]=floor
        a[h+1:h+4,z+n+1:z+n+3,x:x+4]=0
        for y in range(low+1,high+1):
            first=y<=h
            j=z+(y-low if first else n-(y-h)+1)
            p=x if first else x+2
            a[y+1:y+4,j,p:p+2]=0
            a[y,j,p:p+2]=step(wood,'south' if first else 'north')
            if not (a[y-1,j,p:p+2]).any():a[y-1,j,p:p+2]=B(wood+'_stairs',facing='north' if first else 'south',half='top',shape='straight',waterlogged='false')
        # Two timber columns support the turning landing, tucked against the return.
        for col in [x,x+3]:
            a[low+1:h,z+n+2,col]=B('stripped_'+('bamboo_block' if wood=='bamboo' else wood+'_log'),axis='y')

