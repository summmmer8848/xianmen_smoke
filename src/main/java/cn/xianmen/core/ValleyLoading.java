package cn.xianmen.core;

import cn.xianmen.sect.Valley;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Render only while the local server is creating the initial valley. */
final class ValleyLoading {
    private static LevelLoadingScreen loading;
    static void draw(ScreenEvent.Render.Post event){
        if(!(event.getScreen() instanceof LevelLoadingScreen screen)){loading=null;return;}
        int progress=Valley.progress;
        if(progress>=0)loading=screen;
        else if(loading==screen)progress=100;
        else return;
        var g=event.getGuiGraphics();
        var font=Minecraft.getInstance().font;
        int w=g.guiWidth(),h=g.guiHeight(),cx=w/2,y=h*3/4;
        double time=Util.getMillis()*.001;
        int wide=Math.max(w+12,h*16/9+14),high=wide*9/16;
        g.pose().pushPose();g.pose().translate(0,0,300);
        Brush.art(g,"lake",(w-wide)/2+(int)(5*Math.sin(time*.25)),(h-high)/2,wide,high);
        Brush.art(g,"temple",cx-h*2/3,0,h*4/3,h*3/4);
        g.fillGradient(0,0,w,h,0x00fffdf9,0x77f5fcf6);
        for(int i=0;i<24;i++){
            int x=(int)((i*157+time*(4+i%6))%w);
            int py=(int)(h-((time*9+71*i)%h));
            int glow=110+(int)(65*Math.sin(i+time*2));
            g.fill(x,py,x+1,py+1,(glow<<24)|0xffdf94);
        }
        String stage=progress<16?"勘定山势":progress<74?"预载山河":progress<100?"营造殿阁":"开山迎客";
        Brush.ink(g,font,Brush.title(stage),cx,y-21,0xff1b4539,1.2f,1);
        int r=Math.min(114,cx-25),end=cx-r+2*r*progress/100;
        g.fill(cx-r,y,cx+r,y+1,0x806d837e);
        g.fill(cx-r,y,end,y+1,0xff176954);
        int pulse=(int)(time*38%(2*r))+cx-r;
        g.fill(pulse-1,y-1,pulse+2,y+2,0xffae402a);
        Brush.ink(g,font,Brush.subtitle(progress==0?"正在勘定山势…":progress==100?"宗门已就，静候入山":(progress<74?"山河入卷   ":"正在营建宗门   ")+progress+"%"),cx,y+10,0xff28493e,.9f,1);
        g.pose().popPose();
    }
}
