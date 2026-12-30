package cn.xianmen.cultivation;

import net.minecraft.client.gui.GuiGraphics;

/** A single winding dragon, painted in GUI pixels. The head and whiskers breathe with the spine. */
final class EntryArt {
    private EntryArt(){}
    private static int alpha(int color,int a){return color&0xFFFFFF|Math.clamp(a,0,255)<<24;}
    private static void dot(GuiGraphics g,int x,int y,int r,int c){g.fill(x-r,y-r,x+r+1,y+r+1,c);}
    private static void stroke(GuiGraphics g,int x,int y,int u,int v,int color){
        int n=Math.max(1,Math.max(Math.abs(u-x),Math.abs(v-y)));
        for(int i=0;i<=n;i++)dot(g,x+(u-x)*i/n,y+(v-y)*i/n,0,color);
    }
    static void diamond(GuiGraphics g,int x,int y,int r,int c){
        for(int i=-r;i<=r;i++){
            int w=r-Math.abs(i);
            g.fill(x-w,y+i,x+w+1,y+i+1,c);
        }
    }
    static void light(GuiGraphics g,int x,int y,int w,int h,int quality,double t){
        boolean red=quality==Entries.RED;
        int light=red?0xffff3220:0xffffb925;
        double wave=.5+.5*Math.sin(t*3);
        // A bright rim, soft falloff and scattered embers moving beyond the rim.
        for(int i=15;i>=1;i--){
            double k=1-i/16.;
            int power=(int)((red?166:139)*k*k*(.66+.34*wave));
            g.renderOutline(x-i,y-i,w+i*2,h+i*2,alpha(light,power));
        }
        for(int i=0;i<25;i++){
            double phase=(t*(.16+.03*(i%5))+i*.618)%1;
            int xx=x+(i*73%(w+26))-13;
            int yy=y+h+18-(int)((h+42)*phase);
            if(xx>x&&xx<x+w&&yy>y&&yy<y+h)continue;
            int c=alpha(red?0xffff9670:0xffffe594,(int)(Math.sin(phase*Math.PI)*240));
            if(i%4==0)diamond(g,xx,yy,2,c);else dot(g,xx,yy,0,c);
        }
        int center=x+w/2;
        for(int i=-4;i<=4;i++){
            int ray=center+i*w/10;
            int len=(int)((12+(i*i*7)%15)*(.6+.4*wave));
            g.fillGradient(ray-1,y-len,ray+2,y,alpha(light,0),alpha(light,80));
            g.fillGradient(ray-1,y+h,ray+2,y+h+len,alpha(light,80),alpha(light,0));
        }
    }
    private static final int DARK=0xff731612,RED=0xffda3421,BRIGHT=0xffff7942,
            GOLD=0xffffc159,BONE=0xffffedab,IVORY=0xfffff7cf;
    static void dragon(GuiGraphics g,int x,int y,int w,int h,double time){
        // A rounded path from a tapered tail under the seal, around the left and over the crown.
        double radius=14,arc=radius*Math.PI/2;
        double bottom=w-2*radius,left=h-2*radius,upper=w-2*radius-12;
        double length=bottom+left+upper+2*arc;
        int hx=0,hy=0;
        for(int layer=0;layer<2;layer++){
            for(int i=0;i<=(int)length;i+=2){
                double z=i,u,v,theta;
                if(z<bottom){u=w-radius-z;v=h;theta=Math.PI;}
                else if((z-=bottom)<arc){
                    double a=Math.PI/2+z/radius;u=radius+radius*Math.cos(a);v=h-radius+radius*Math.sin(a);theta=a+Math.PI/2;
                }else if((z-=arc)<left){u=0;v=h-radius-z;theta=-Math.PI/2;}
                else if((z-=left)<arc){
                    double a=Math.PI+z/radius;u=radius+radius*Math.cos(a);v=radius+radius*Math.sin(a);theta=a+Math.PI/2;
                }else{u=radius+z-arc;v=0;theta=0;}
                double nx=Math.sin(theta),ny=-Math.cos(theta);
                double shift=Math.sin(i*.062-time*2.2)*4+Math.cos(i*.026-time*1.4)*1.5;
                int ax=x+(int)Math.round(u+shift*nx),ay=y+(int)Math.round(v+shift*ny);
                int size=(int)Math.round(Math.min(4,i/18.)*(.87+.13*Math.cos(i*.071-time)));
                if(layer==0){
                    dot(g,ax,ay,size+2,DARK);
                    if(i%8==0&&size>=2){
                        int sx=ax+(int)(nx*(size+4)),sy=ay+(int)(ny*(size+4));
                        diamond(g,sx,sy,2,GOLD);
                        stroke(g,sx,sy,ax,ay,BRIGHT);
                    }
                    if(Math.abs(i-(int)(bottom+arc+left*.28))<=1||Math.abs(i-(int)(bottom+arc+left*.72))<=1){
                        stroke(g,ax,ay,ax-9,ay+7,GOLD);
                        stroke(g,ax-9,ay+7,ax-14,ay-2,GOLD);
                        for(int k=-1;k<=1;k++)stroke(g,ax-14,ay-2,ax-17+3*k,ay-6,BONE);
                    }
                }else{
                    dot(g,ax,ay,size,RED);
                    int bellyX=ax-(int)(nx*size),bellyY=ay-(int)(ny*size);
                    dot(g,bellyX,bellyY,1,i%6==0?BONE:GOLD);
                    if(i%4==0)diamond(g,ax,ay,size>2?1:0,i%8==0?GOLD:BRIGHT);
                    hx=ax;hy=ay;
                }
            }
        }
        head(g,hx,hy,time);
    }
    private static void head(GuiGraphics g,int x,int y,double t){
        // Forked antlers, a flame mane, jade pupil, teeth and two long curling whiskers.
        for(int i=0;i<2;i++){
            int u=x+i*5-6,v=y-5;
            stroke(g,u,v,u-6,v-7,GOLD);stroke(g,u-6,v-7,u-13,v-8-i*2,BONE);
            stroke(g,u-6,v-7,u-7,v-12,BONE);stroke(g,u,v,u-3,v-9,GOLD);
        }
        for(int j=-2;j<=2;j++){
            int v=y+3*j;
            stroke(g,x-3,y,x-17,v+j*2,RED);
            stroke(g,x-6,v,x-14,v+j,GOLD);
        }
        diamond(g,x,y,9,DARK);diamond(g,x,y,8,RED);
        g.fill(x+1,y-3,x+14,y+5,DARK);g.fill(x,y-3,x+13,y+2,BRIGHT);
        g.fill(x+2,y,x+13,y+2,GOLD);g.fill(x+9,y-4,x+14,y,BONE);dot(g,x+12,y-3,0,DARK);
        g.fill(x-1,y+5,x+12,y+7,GOLD);
        for(int i=4;i<=10;i+=5)g.fill(x+i,y+2,x+i+2,y+4,IVORY);
        diamond(g,x+1,y-2,3,BONE);diamond(g,x+2,y-2,1,0xff152820);
        stroke(g,x-6,y-7,x+5,y-4,GOLD);stroke(g,x-4,y-7,x+4,y-5,IVORY);
        stroke(g,x,y+6,x-4,y+12,BRIGHT);stroke(g,x+3,y+6,x+2,y+14,GOLD);
        for(int side:new int[]{1,-1}){
            int ox=x+11,oy=y;
            for(int i=1;i<=28;i++){
                double a=i*.125;
                int u=x+11+(int)(Math.sin(a)*9),v=y+side*(int)(i*.53+2*Math.sin(a+t*2));
                stroke(g,ox,oy,u,v,BONE);ox=u;oy=v;
            }
        }
    }
}
