package cn.xianmen.core;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static java.lang.Math.*;

final class Rite extends Screen {
    static final ResourceLocation DAWN=ResourceLocation.fromNamespaceAndPath("xianmen","textures/gui/dawn.png");
    private final Runnable next;
    private int age;
    private PoseStack p;
    private VertexConsumer mesh;
    private static final int GOLD=0xe8b960,JADE=0x317973,IVORY=0xffefd0,WOOD=0x863e32;
    Rite(Runnable next){super(Component.literal("传印"));this.next=next;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}
    @Override public void tick(){
        if(minecraft.player==null||!minecraft.player.isAlive()){minecraft.setScreen(null);return;}
        age++;
        if(age==9)minecraft.player.playSound(SoundEvents.BELL_RESONATE,.44f,1.1f);
        if(age==91)minecraft.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,.85f,.85f);
        if(age>=152)onClose();
    }
    @Override public void onClose(){if(minecraft.screen==this)next.run();}
    @Override public boolean keyPressed(int k,int scan,int mods){
        if(k==32||k==256){onClose();return true;}
        return super.keyPressed(k,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==0&&x>width-75&&y>height-26){onClose();return true;}
        return false;
    }
    static float ease(float t,float a,float b){
        float f=Math.clamp((t-a)/(b-a),0,1);return f*f*(3-2*f);
    }
    private void v(float x,float y,float z,int c){mesh.addVertex(p.last().pose(),x,y,z).setColor(c|0xff000000);}
    private static int shade(int c,float k){
        return ((int)((c>>16&255)*k)<<16)|((int)((c>>8&255)*k)<<8)|(int)((c&255)*k);
    }
    // Centred cuboids in stage space. Upright Y, camera facing the positive Z side.
    private void box(double x,double y,double z,double w,double h,double d,int color){
        float l=(float)(x-w/2),r=(float)(x+w/2),b=(float)(y-h/2),t=(float)(y+h/2),n=(float)(z-d/2),f=(float)(z+d/2);
        int c=shade(color,.94f);
        v(l,b,f,c);v(r,b,f,c);v(r,t,f,c);v(l,t,f,c);
        c=shade(color,.72f);v(r,b,n,c);v(l,b,n,c);v(l,t,n,c);v(r,t,n,c);
        c=shade(color,.82f);v(r,b,f,c);v(r,b,n,c);v(r,t,n,c);v(r,t,f,c);
        c=shade(color,.77f);v(l,b,n,c);v(l,b,f,c);v(l,t,f,c);v(l,t,n,c);
        c=color;v(l,t,f,c);v(r,t,f,c);v(r,t,n,c);v(l,t,n,c);
        c=shade(color,.57f);v(l,b,n,c);v(r,b,n,c);v(r,b,f,c);v(l,b,f,c);
    }
    private void beam(Vector3f a,Vector3f b,float w,int col){
        Vector3f u=new Vector3f(b).sub(a);
        p.pushPose();p.translate(a.x,a.y,a.z);p.mulPose(new Quaternionf().rotationTo(0,1,0,u.x,u.y,u.z));
        box(0,u.length()/2,0,w,u.length()+.22,w,col);p.popPose();
    }
    private void stage(){
        for(int i=-6;i<=5;i++)box(0,-.8,i*5,180,1.55,4.94,i%2==0?0xaf7650:0xbd8557);
        box(0,0,0,61,.18,20,0x8c3d30);box(0,.1,0,60,.08,19,0xcca054);
        box(0,.16,0,59,.08,18,0xad5036);
        box(0,3,-23,180,6,2,0x622e28);box(0,6,-23,180,.55,2.5,GOLD);
        for(int side:new int[]{-1,1}){
            int x=side*31;
            for(int i=0;i<4;i++){
                int a=x+side*i*14;
                box(a,22,-18,5,44,5,WOOD);
                box(a,2,-18,6,4,6,0x484147);
                box(a,5,-18,5.4,.6,5.4,GOLD);
                box(a,36,-18,7,2,7,0x612b27);
                box(a,37,-18,9,1,7,GOLD);
                for(int j=0;j<4;j++)box(a+(j+1)*side*2.8,22,-20,.6,36,.7,0x66352a);
            }
            for(int j=0;j<6;j++)box(x+side*22,j*6+6,-20,44,.6,1,WOOD);
            x=side*24;
            box(x,35,-15,.3,11,.3,GOLD);
            box(x,28,-15,5.2,6,5.2,0xc34226);box(x,28,-15,5.5,4.8,5.5,0xff9641);
            box(x,28,-15,5.7,3.5,5.7,0xffcf65);
            for(int i:new int[]{-1,1})box(x,28+i*3,-15,4,.8,4,GOLD);
            box(x,22.8,-15,.65,4,.65,0xbf3f2a);
        }
        box(0,40,-18,165,6,5,0x5a2e23);box(0,37,-18,165,.6,5.2,GOLD);
        box(10,.55,0,15,.85,12,0xdfaf5a);box(10,.95,0,14,.5,11,0x704436);
        box(-11,.26,0,10,.08,12,0x772f24);
    }
    private void actor(boolean old,float t,float sx,float sy){
        int robe=old?0xe7ded0:0x447c84,trim=old?0x476462:0x243c50,skin=old?0xdba080:0xffc598;
        int hair=old?0xf4f0e7:0x282938;
        int sign=old?1:-1;
        float x=old?-11:10,hip=old?11:6;
        float bow=old?4+14*ease(t,32,84)-14*ease(t,97,129):17-13*ease(t,26,71)+17*ease(t,106,139);
        p.pushPose();p.translate(x,hip,0);p.mulPose(Axis.YP.rotationDegrees(sign*68));
        for(int i:new int[]{-1,1}){
            if(old){
                box(i*2,-5,0,3.9,9.5,4,trim);box(i*2,-10,.7,4,1.5,5,0x25343a);
            }else{
                box(i*2,-1,1.6,3.9,4.8,6,robe);
                box(i*2,-3.3,-1,3.95,2.85,10,trim);
                box(i*2,-3.3,-6.5,4,2.9,2.5,0x202e3d);
            }
        }
        if(old){box(0,-3.5,0,9,10,5.5,robe);box(0,-8.2,0,9.2,.8,5.7,trim);box(0,-4,2.9,1,9,.3,GOLD);}
        p.mulPose(Axis.XP.rotationDegrees(bow));
        box(0,6,0,8,12,4.6,robe);
        box(0,2,0,8.3,2,5,trim);box(0,2,2.6,2.4,1.5,.4,GOLD);
        for(int j=0;j<6;j++)box(-2.9+j*.84,11.5-j,2.37,1.8,1.18,.32,trim);
        for(int j=0;j<4;j++)box(2.9-j*.82,11.5-j,2.38,1.6,1.1,.3,IVORY);
        p.translate(0,12,0);
        p.mulPose(Axis.XP.rotationDegrees(old?12:6-18*ease(t,25,68)+19*ease(t,96,131)));
        box(0,4,0,8,8,8,skin);
        box(0,7.7,0,8.5,2.3,8.5,hair);box(0,4.4,-3,8.5,7.5,2.8,hair);
        box(0,9.6,-1,4,2.5,4,hair);box(0,8.95,-1,4.2,.6,4.2,GOLD);
        box(0,9.8,-1,7,.44,.5,old?GOLD:JADE);
        for(int i:new int[]{-1,1}){
            box(i*3.9,5,0,1,5,7.2,hair);box(i*3.68,5.25,3.8,1.4,3,1,hair);
            box(i*2,3.7,4.04,1.6,.78,.18,0x3a2824);
            box(i*2,4.86,4.12,2.65,.72,.34,hair);
            if(old)box(i*3.6,2,2.9,1.3,5,1.1,hair);
        }
        if(old){
            box(0,1,4,6,2.5,1.8,hair);box(0,-1,4.25,4.5,2.5,1.6,0xddd9cf);
            box(0,-3,4.7,3,2,1.3,hair);box(0,2.65,4.4,1.6,1.6,1,skin);
        }else box(0,1.5,4.1,1.6,.4,.1,0xad6454);
        p.popPose();
        float reach=old?1-ease(t,94,127):ease(t,24,79);
        for(int i:new int[]{-1,1}){
            float lean=10*(float)sin(toRadians(bow));
            var shoulder=new Vector3f(x+sign*(lean+i*1.65f),hip+10*(float)cos(toRadians(bow)),i*5.2f);
            var palm=new Vector3f(x+sign*5,hip+3,i*3).lerp(new Vector3f(sx-sign*1.55f,sy-(old?.4f:1.72f),i*1.55f),reach);
            var elbow=new Vector3f(shoulder).lerp(palm,.48f).add(0,-3.1f,0);
            beam(shoulder,elbow,3.9f,robe);
            var wrist=new Vector3f(elbow).lerp(palm,.72f);
            beam(elbow,wrist,4.1f,robe);beam(wrist,new Vector3f(elbow).lerp(palm,.85f),4.16f,trim);
            box(palm.x,palm.y,palm.z,2.45,1.55,2.4,skin);
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        float t=age+dt,pan=ease(t,0,148),close=ease(t,15,95)-ease(t,109,151)*.7f;
        int w=Math.max(width,Math.round(height*16/9f)),h=w*9/16;
        Brush.art(g,"lake",(width-w)/2,(height-h)/2,w,h);
        g.flush();
        RenderSystem.clear(256,Minecraft.ON_OSX);
        RenderSystem.enableDepthTest();
        p=g.pose();p.pushPose();
        float k=Math.min(height/47f,width/68f)*(1+.21f*close);
        p.translate(width*.5,height*.5,80);p.scale(k,-k,1);
        p.mulPose(Axis.XP.rotationDegrees(10-5*close));
        p.mulPose(Axis.YP.rotationDegrees(-10+16*pan));
        p.translate(0,-17.7,0);
        mesh=g.bufferSource().getBuffer(RenderType.gui());
        stage();
        float sx=-5+5*ease(t,31,85)+5*ease(t,94,129);
        float sy=19+2*ease(t,4,31)-5*ease(t,34,89)-3*ease(t,102,135);
        actor(true,t,sx,sy);actor(false,t,sx,sy);
        box(sx,sy,0,4,1.8,4,JADE);box(sx,sy-.72,0,4.1,.52,4.1,0xb13321);
        box(sx,sy+.91,0,4.15,.42,4.15,GOLD);box(sx,sy+1.45,0,2,.9,2,0x6ec5aa);
        box(sx,sy+2,0,2.65,.6,1.4,GOLD);box(sx,sy,2.02,1.1,1,.1,GOLD);
        p.popPose();g.bufferSource().endBatch();p=null;mesh=null;
        g.pose().pushPose();g.pose().translate(0,0,350);
        for(int i=0;i<47;i++){
            int px=(int)((i*719+5*sin(t*.03+i))%width);
            int py=(int)((i*233+height-t*(.08+i%3*.07))%height);
            g.fill(px,py,px+1,py+1,0xaaffdf8d);
        }
        int edge=Math.max(15,height/13);
        g.fill(0,0,width,edge,0xd3132e28);g.fill(0,height-edge,width,height,0xff162326);
        String line=t<21?"":t<84?"「 徒儿，接印。 」":t<142?"「 往后，这座山就交给你了。 」":"";
        Brush.ink(g,font,Brush.subtitle(line),width/2,height-edge/2-4,0xfffff4db,.94f,1);
        g.drawString(font,"空格  跳过",width-55,height-edge/2-4,0xffc7d3cf,false);
        int fade=(int)(255*(1-ease(t,0,13)+ease(t,138,152)));
        if(fade>0)g.fill(0,0,width,height,(fade<<24)|0x182223);
        g.pose().popPose();
    }
}
