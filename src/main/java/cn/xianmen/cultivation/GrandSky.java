package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** World-space cores for the two sky spells. Photon handles the seals, bloom, smoke and impact particles. */
final class GrandSky {
    // Two 256-sample luminance profiles per effect, taken from the source material's two noise maps.
    private static final byte[] NOISE=readNoise();
    private static byte[] readNoise(){
        try(var in=GrandSky.class.getResourceAsStream("/assets/xianmen/fx/arts/sky_profiles.bin")){
            if(in!=null){byte[] data=in.readNBytes(1024);if(data.length==1024)return data;}
        }catch(IOException ignored){}
        byte[] fallback=new byte[1024];new java.util.Random(19024L).nextBytes(fallback);return fallback;
    }
    private static double noise(int row,int pos){
        return (Byte.toUnsignedInt(NOISE[256*row+(pos&255)])-128)/128.0;
    }
    private final Matrix4f pose;
    private final VertexConsumer out;
    private final Vec3 eye;
    private final float gain;
    private GrandSky(Matrix4f pose,VertexConsumer out,Vec3 eye,float gain){
        this.pose=pose;this.out=out;this.eye=eye;this.gain=gain;
    }
    static void render(RenderLevelStageEvent event,Vec3 at,boolean sun,float age){
        if(age<0||age>=58)return;
        Vec3 eye=event.getCamera().getPosition().subtract(at);
        if(eye.lengthSqr()>64*64)return;
        var stack=event.getPoseStack();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.lightning();
        stack.pushPose();
        try{
            stack.translate(-eye.x,-eye.y,-eye.z);
            float intensity=(float)Math.clamp((eye.horizontalDistance()-.6)/5,.18,1);
            var g=new GrandSky(stack.last().pose(),buffers.getBuffer(type),eye,intensity);
            g.seal(age,sun);
            if(sun)g.pillar(age);else g.storm(age);
            buffers.endBatch(type);
        }finally{stack.popPose();}
    }
    private void vertex(Vec3 p,int rgb,int alpha){
        out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor((rgb>>16)&255,(rgb>>8)&255,rgb&255,alpha);
    }
    private void line(Vec3 a,Vec3 b,double half,int rgb,double opacity){
        int alpha=(int)(Math.clamp(gain*opacity,0,1)*255);
        if(alpha==0||half<.0005)return;
        Vec3 d=b.subtract(a);
        // Put the front of the quad toward the viewer even with face culling enabled.
        Vec3 axis=eye.subtract(a).cross(d).normalize().scale(half);
        Vec3 over=d.normalize().scale(Math.min(.026,half*.55));
        a=a.subtract(over); b=b.add(over);
        vertex(a.subtract(axis),rgb,alpha);vertex(b.subtract(axis),rgb,alpha);
        vertex(b.add(axis),rgb,alpha);vertex(a.add(axis),rgb,alpha);
    }
    private static Vec3 radial(double angle,double r,double h){
        return new Vec3(r*Math.cos(angle),h,r*Math.sin(angle));
    }
    private void seal(float t,boolean sun){
        double f=Math.clamp(t/10.,0,1),light=f*Math.clamp((58-t)/15.,0,1);
        double r=6*(1-Math.pow(1-f,3));
        int color=sun?0xff9b23:0x678aff;
        for(int j=0;j<2;j++){
            double y=j==0?.08:9.8;
            for(int i=0;i<72;i++){
                double a=i*Math.PI/36+t*(j==0?.015:-.023);
                double b=a+Math.PI/36;
                line(radial(a,r,y),radial(b,r,y),.026,color,light*.92);
                if(i%3==0)line(radial(a,r-.1,y),radial(a,r-(i%9==0?.66:.29),y),.037,color,light);
                if(i%9==0){
                    line(radial(a,r-.27,y),radial(a+Math.PI*.75,r-.27,y),.013,color,light*.8);
                    line(radial(a,r,y-.12),radial(a,r,y+.2),.048,0xfff7cf,light);
                }
            }
        }
    }
    private void pillar(float t){
        double front=24*Math.clamp((14-t)/5.,0,1);
        double f=Math.clamp((t-9)/4.,0,1)*Math.clamp((48-t)/12.,0,1);
        if(f<=0)return;
        Vec3 a=new Vec3(0,front,0),b=new Vec3(0,26,0);
        line(a,b,1.35*f,0xff4305,.26*f);line(a,b,.72*f,0xff7f09,.62*f);
        line(a,b,.34*f,0xffe373,.98*f);line(a,b,.115*f,0xfffce7,f);
        for(int j=0;j<6;j++){
            Vec3 last=null;
            for(int i=0;i<=44;i++){
                double y=front+(24-front)*i/44.;
                double angle=j*Math.PI/3+t*.125+y*.53;
                double radius=(1.02+Math.pow(Math.cos((y-5)*.34),2)*1.36+.16*noise(0,i*3+j*27+(int)t))*f;
                Vec3 p=radial(angle,radius,y);
                if(last!=null){
                    double q=.72+.28*noise(1,i*3+j*9+(int)(t*2));
                    line(last,p,.09*q,0xff4d04,.5*f);
                    line(last,p,.027*q,0xffc932,.95*f);
                }
                last=p;
            }
            double angle=j*Math.PI/3-t*.037;
            Vec3 low=radial(angle,4.6,front*.42),top=radial(angle,4.6,9.8);
            line(low,top,.045,0xff7e12,.7*f);line(low,top,.017,0xffefac,f);
        }
    }
    private void storm(float t){
        // Three independent hits. Keep each fork stable across frames while the discharge fades.
        for(int hit=0;hit<3;hit++){
            double u=t-(FiveArts.FIRST_THUNDER+hit*FiveArts.THUNDER_GAP);
            if(u < -2||u>=13)continue;
            double f=Math.clamp((13-u)/10,0,1);
            int seed=79*hit;
            Vec3 top=radial(hit*2.09,2.5,24);
            Vec3 mid=new Vec3(0,9.83,0);
            bolt(top,mid,seed,1.04,f);
            bolt(mid,new Vec3(0,.06,0),seed+12,1.4,f);
            for(int j=0;j<6;j++){
                double angle=j*Math.PI/3+hit*.71;
                Vec3 a=radial(angle,4.9,9.8),b=radial(angle+.2,4.3,.1);
                bolt(a,b,seed+37*j+17,.66,f*.97);
                bolt(b,new Vec3(0,.12,0),seed+j*29+11,.34,f*.74);
            }
        }
    }
    private void bolt(Vec3 a,Vec3 b,int seed,double scale,double f){
        Vec3 last=a;
        int steps=scale<.5?10:24;
        for(int i=1;i<=steps;i++){
            double t=(double)i/steps;
            double span=Math.sin(Math.PI*t)*Math.sqrt(scale);
            double dx=(noise(2,seed+3*i)+noise(3,seed+41*i)*.58)*span;
            double dz=(noise(3,seed+5*i+88)+noise(2,seed+i*23)*.59)*span;
            Vec3 p=a.lerp(b,t).add(dx,0,dz);
            line(last,p,.24*scale,0x4632ff,.26*f);
            line(last,p,.096*scale,0x358bff,.64*f);
            line(last,p,.031*scale,0xd7fcff,f);
            if(scale>=.5&&i%7==4){
                Vec3 fork=p;
                double angle=seed+i*2.2;
                for(int k=1;k<=5;k++){
                    Vec3 tip=fork.add(radial(angle+noise(3,k*67+seed),.38,-.34+.22*noise(2,i+seed+k*8)));
                    line(fork,tip,.065,0x6357ff,.44*f);line(fork,tip,.017,0xa4dfff,.93*f);fork=tip;
                }
            }
            last=p;
        }
    }
}
