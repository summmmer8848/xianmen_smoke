from city import *
def survey(path):
    srcfile=src.read_nbt(path,full_city=True)['Regions']['Qingxi']
    names=np.array([o['Name'].split(':')[-1] for o in srcfile['BlockStatePalette']])
    words=srcfile['BlockStates'].astype(np.uint64)
    bits=max(2,(len(names)-1).bit_length())
    def plane(y):
        p=np.arange(y*448*448,(y+1)*448*448,dtype=np.uint64)*bits
        j=p>>6;s=p&63
        return names[(((words[j]>>s)|(words[j+1]<<(64-s)))&((1<<bits)-1)).reshape(448,448)]
    ground=plane(Y);empty=(ground=='grass_block')&(abs(X)<=210)&(abs(Z)<=198)
    for i in range(1,14):empty &= np.isin(plane(Y+i),['air','light'])
    big=empty.copy()
    for i in range(4):
        big &= np.roll(big,1,0)&np.roll(big,-1,0)
        big &= np.roll(big,1,1)&np.roll(big,-1,1)
    return dict(grass=int(empty.sum()),nineByNine=int(big.sum()))
if __name__=='__main__':
    old=survey(next(Path('build/qingxi-courts').glob('*/QingxiCourts.litematic')))
    new=survey(O/'QingxiLanes.litematic')
    print(old,new)
    dump('comparison.json',dict(before=old,after=new))
