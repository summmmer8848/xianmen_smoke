"""Orthographic planning sheets. The same block plans drive the later exports."""
from shops import b, g, OUT, PLANS, plan, palette
import numpy as np

def orthographic(a,goods,side,cx,bottom,S=38):
    h,d,w=a.shape
    W,H=[(w,h),(d,h),(w,d)][side]
    left=cx-W*S//2
    top=bottom-H*S
    b.grid(left,top,W*S,H*S,S)
    def cell(x,y,z):
        return [(w-1-x,h-1-y),(d-1-z,h-1-y),(w-1-x,d-1-z)][side]
    def xy(x,y,z):
        c,r=cell(x,y,z)
        return left+c*S,top+r*S
    def box(l,t,r,u,color,stroke=None):
        b.box((X+round(l*S),Y+round(t*S),X+round(r*S),Y+round(u*S)),color,stroke)
    def col(rgb,f=1):
        return tuple(np.clip(rgb*f,0,255).astype(int))
    def spot(l,t,r,u,color):
        b.g.ellipse((X+round(l*S),Y+round(t*S),X+round(r*S),Y+round(u*S)),color)
    cells=np.argwhere(a)
    for y,z,x in sorted(cells,key=lambda k:(-k[1],k[2],k[0])[side]):
        X,Y=xy(int(x),int(y),int(z))
        k=a[y,z,x]
        n=g.name(k)
        pr=palette[k]['Properties']
        rgb=b.color(n)
        for prefix,color in [('bamboo','cba351'),('spruce','956538'),('jungle','ae7252'),('orange','da782e'),('cyan','3e8b8b'),('birch','dab675'),('oak','bb8a52'),('waxed','468476')]:
            if n.startswith(prefix):rgb=np.array(list(bytes.fromhex(color)),float)
        depth=(z/d,(w-1-x)/w,(h-1-y)/h)[side]
        base=col(rgb,1-.26*depth)
        dark=col(rgb,.64-.18*depth)
        if n.endswith('fence'):
            box(.35,0,.65,1,base,dark)
        elif n=='lantern':
            box(.46,0,.54,.23,b.INK)
            box(.23,.19,.77,.86,'#674530')
            box(.27,.27,.73,.75,'#ffbf4c')
            box(.4,.29,.59,.69,'#fff2bf')
            box(.45,.84,.55,1,b.RED)
        elif n.endswith('wall_banner'):
            box(.08,0,.92,1 if side==2 else 1.65,base,dark)
            box(.21,.1,.25,.84 if side==2 else 1.5,'#f4d797')
        elif n.endswith('leaves') or 'vines' in n:
            for j in range(7):
                l=(j*11%7)/10;t=(j*7%9)/13
                box(l,t,l+.38,t+.39,['#859953','#557749','#6a8348'][j%3])
            if 'vines' in n:spot(.2,.45,.38,.63,'#eaad44')
        elif n.startswith('potted') or n in ('flower_pot','brewing_stand','sea_pickle'):
            box(.29,.65,.71,.98,'#a7563c')
            box(.24,.59,.76,.71,'#ce805c')
            if n!='flower_pot':
                box(.46,.23,.54,.62,'#487648')
                spot(.2,.25,.56,.51,'#809c59')
                spot(.49,.18,.84,.44,'#548244')
                spot(.29,.05,.59,.33,'#f7c865' if x%2 else '#cf6962')
        elif n.startswith('garden_'):
            if 'zhuyi' in n or 'zhuo' in n:
                for l in (.12,.74):box(l,.4,l+.13,1,dark)
                box(.04,.30,.96,.52,base)
                if 'zhuyi' in n:box(.12,.08,.89,.25,base)
            else:
                c='#487f93' if 'qhc' in n else '#a25a33'
                spot(.17,.24,.83,1,c);box(.35,.08,.65,.41,c)
                box(.29,.06,.71,.15,'#ecddbe')
        elif n.endswith('carpet') and side!=2:box(0,.87,1,1,base)
        elif n.endswith('stairs') and side!=2:
            box(0,.5,1,1,base,dark)
            box(.25,0,1,.5,base,dark)
        else:
            l,t,r,u=0,0,1,1
            if side!=2 and n.endswith(('_slab','_trapdoor')) and pr.get('open')!='true':
                thickness=.5 if n.endswith('slab') else .2
                if pr.get('half',pr.get('type'))=='top':u=thickness
                else:t=1-thickness
            box(l,t,r,u,base,dark)
            if n=='barrel':
                for j in (.14,.8):box(0,j,1,j+.08,'#563f30')
            if n.endswith('trapdoor'):
                for j in (.25,.5,.75):box(j,t,j+.02,u,dark)
            if n=='bookshelf':
                for j in range(5):box(.1+j*.16,.16,.22+j*.16,.83,[b.INK,b.GOLD,b.RED][j%3])
    if side==0:
        for x,y,z,item,wall in goods:
            X,Y=xy(x,y,z)
            if wall:
                box(.07,.04,.93,.88,'#ebc481','#734e34')
                box(.14,.11,.86,.81,'#985334')
                if 'pickaxe' in item:
                    b.line((X+11,Y+26,X+23,Y+13),'#edb25d',3)
                    b.line((X+12,Y+12,X+22,Y+11,X+27,Y+20),'#75dfcd',4)
                else:spot(.31,.27,.68,.64,'#ffd47b')
            else:
                off=.5 if palette[a[y,z,x]]['Properties'].get('type')=='bottom' else 0
                box(.05,off-.22,.95,off+.03,'#ecd2a5','#734e34')
                box(.30,off-.18,.70,off-.04,b.RED)
    b.line((left-5,bottom+1,left+W*S+5,bottom+1),b.GOLD,2)

def sheets():
    OUT.mkdir(exist_ok=True)
    for offset in (0,5):
        b.page('0'+str(offset//5+1),'清溪城  ·  檐下十铺','格线为一格，器物和展示盘用符号标注','第二稿     /     独立摊位',h=1950,w=1900)
        for x,t in [(104,'摊名与构造'),(822,'临街立面'),(1222,'侧立面'),(1617,'屋顶俯视')]:
            b.txt(x,228,t,27,b.PAL,2,'lm' if x==104 else 'mm')
        for j in range(5):
            i=offset+j+1
            a,s=plan(i)
            title,w,d,h,refs,note=PLANS[i-1]
            y=265+j*309
            b.line((72,y,1828,y),b.GRID,2)
            b.badge(113,y+83,str(i),r=25)
            b.txt(161,y+83,title,43,b.INK,1)
            b.txt(91,y+150,f'面宽 {w}    进深 {d}    总高 {h}',25,b.GOLD,2)
            b.txt(91,y+204,note,24,b.PAL)
            b.txt(91,y+253,'参考图   '+refs,21,b.RED)
            for k,cx in enumerate((822,1222,1617)):orthographic(a,s,k,cx,y+285)
        b.im.save(OUT/f'plans-{offset//5+1}.png')

if __name__=='__main__':sheets()
