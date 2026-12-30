from city import *
from PIL import Image,ImageDraw,ImageFont
def report(vox,m):
    # Orthographic survey of the actual top non-light block per column.
    valid=np.array([v!=0 and N(v)!='light' for v in range(len(palette))])
    z=vox.shape[0]-1-valid[vox[::-1]].argmax(axis=0)
    top=vox[z,Z+L,X+L]
    colors=np.array([src.color(N(i)) for i in range(len(palette))])
    for j in np.unique(vox):
        n=N(j)
        if n=='grass_block':colors[j]=[129,160,103]
        if n=='smooth_stone':colors[j]=[210,204,181]
        if n=='polished_andesite':colors[j]=[163,161,145]
        if n=='polished_deepslate':colors[j]=[73,85,84]
        if n=='water':colors[j]=[70,152,167]
        if 'stone_brick' in n:colors[j]=[136,137,133]
        if 'cherry_leaves' in n:colors[j]=[245,169,182]
    grade=np.clip(np.diff(z,axis=1,prepend=z[:,:1])+np.diff(z,axis=0,prepend=z[:1]),-2,2)
    rgb=(colors[top]*(1+.095*grade[:,:,None]+.07*np.clip((z[:,:,None]-18)/22,0,1))).clip(0,255)
    pic=Image.fromarray(rgb.astype('uint8')).resize((1344,1344),0)
    pic.save(O/'三门闹市-鸟瞰.png')
    out=Image.new('RGB',(1440,1560),'#f8f5ea');out.paste(pic,(48,104))
    dr=ImageDraw.Draw(out,'RGBA')
    dr.text((48,22),'清溪城  /  三门闹市',fill='#1c4040',font=src.font(49,2))
    dr.text((1392,53),'北 ↑    448 × 448 格    ·    地坪 Y 86',anchor='rm',fill='#475d59',font=src.font(26,0))
    for o in lots:
        k=o['key']
        if o['kind'] not in ('gate','house','well','ship','bridge','stall'):continue
        xx=48+3*(L+o['x']+o['w']/2);yy=104+3*(L+o['z']+o['d']/2)
        if o['kind']=='stall':
            dr.ellipse((xx-7,yy-7,xx+7,yy+7),fill='#fbb64b',outline='#492811',width=2);continue
        label='西门' if k=='62' and o['x']<0 else {'hui':'宅','44':'城主府','well':'井','29':'花船','59':'演武场','2':'望楼','3':'池书宅','21':'桥'}.get(k,meta[k]['name'].split(' · ')[-1])
        color='#a33f2e' if k in ('well','44','29','ting') else '#193d3c'
        font=src.font(16 if k=='hui' else 20 if len(label)<4 else 18,2)
        width=dr.textlength(label,font=font)/2+6
        dr.rounded_rectangle((xx-width,yy-16,xx+width,yy+16),4,fill=color,outline='#eee9cb')
        dr.text((xx,yy-1),label,font=font,fill='#fff7dc',anchor='mm')
    dr.text((48,1493),'金点为摊位   /   宅为徽派民房   /   东、南、西门主街宽 9 格   /   支路宽 5 格   /   步道宽 3 格',font=src.font(25,0),fill='#22413e')
    out.save(O/'清溪城-街坊图.png')
    paths=rgb*.43
    paths[m]=[177,222,179]
    paths[m&(road>0)]=[255,197,87]
    Image.fromarray(paths.astype('uint8')).resize((1344,1344),0).save(O/'步行实测范围.png')

