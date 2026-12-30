package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import static cn.xianmen.cultivation.DuelBout.*;
import static cn.xianmen.cultivation.DuelPose.ease;
import static java.lang.Math.*;

/** Swept projectile ribbons and moving seals in the same coordinates as the camera.
 *  All primitives are rebuilt from the current action time. No world entities or orphan trails. */
final class DuelMagic {
    private static final int JADE=0x12dbd5,ICE=0xa5fffb,FIRE=0xff390f,GOLD=0xffc241,
        TIDE=0x43d8d3,TIDE_HOT=0xb5fff2,INK_WATER=0x173f46;
    private static final Vec3 UP=DuelCamera.UP;
    private final DuelCamera c;
    private final Matrix4f pose;
    private final VertexConsumer buffer;
    private final Vec3 eye;
    private final float time;
    private DuelMagic(DuelCamera c,Matrix4f pose,VertexConsumer buffer,Vec3 eye,float time){
        this.c=c;this.pose=pose;this.buffer=buffer;this.eye=eye;this.time=time;
    }
    static void draw(RenderLevelStageEvent e,DuelCamera camera,View v,float t,float time){
        if(v.phase()==Phase.RESULT)return;
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.lightning();
        var magic=new DuelMagic(camera,e.getPoseStack().last().pose(),buffers.getBuffer(type),e.getCamera().getPosition(),time);
        magic.scene(v,t);
        buffers.endBatch(type);
    }
    private void vertex(Vec3 p,int col,int a){
        buffer.addVertex(pose,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
            .setColor(col>>16&255,col>>8&255,col&255,a);
    }
    private void ray(Vec3 a,Vec3 b,double width,int col,double alpha){
        if(width<.001||alpha<=0)return;
        Vec3 d=b.subtract(a);
        Vec3 n=eye.subtract(a).cross(d).normalize().scale(width);
        int value=(int)(255*min(1,alpha));
        vertex(a.subtract(n),col,value);vertex(b.subtract(n),col,value);
        vertex(b.add(n),col,value);vertex(a.add(n),col,value);
    }
    private Vec3 polar(Vec3 at,Vec3 u,Vec3 v,double r,double angle){
        return at.add(u.scale(cos(angle)*r)).add(v.scale(sin(angle)*r));
    }
    private void ring(Vec3 at,Vec3 u,Vec3 v,double radius,double start,double arc,int steps,double thick,int rgb,double alpha){
        Vec3 p=polar(at,u,v,radius,start);
        for(int i=1;i<=steps;i++){
            Vec3 next=polar(at,u,v,radius,start+i*arc/steps);
            ray(p,next,thick,rgb,alpha);
            p=next;
        }
    }
    private void seal(Vec3 at,Vec3 u,Vec3 v,double r,int rgb,double alpha,boolean ornate){
        if(r<=.025||alpha<.01)return;
        double rot=time*.028;
        ring(at,u,v,r,rot,2*PI,40,.019,rgb,alpha*.96);
        for(int i=0;i<8;i++){
            double a=i*PI/4+rot;
            ray(polar(at,u,v,r*.9,a),polar(at,u,v,r*1.08,a),.023,0xffe7a7,alpha);
            if(ornate)ray(polar(at,u,v,r*.81,a),polar(at,u,v,r*.81,a+PI*.75),.011,rgb,alpha*.69);
        }
        for(int i=0;i<4;i++)ring(at,u,v,r*.87,i*PI/2-rot,.39*PI,8,.012,0xffedb7,alpha*.80);
    }
    private void orb(Vec3 p,double r,int rgb,int hot){
        if(r<.015)return;
        Vec3 d=p.subtract(eye).normalize(),u=d.cross(UP).normalize(),v=u.cross(d).normalize();
        // A radial falloff keeps the silhouette round even against a dark sky.
        for(int j=0;j<3;j++){
            double q=r*(j==0?1.93:j==1?.87:.37);
            int shade=j==0?rgb:j==1?hot:0xfff8d1;
            Vec3 a=p.add(u.scale(q));
            for(int i=1;i<=24;i++){
                Vec3 b=polar(p,u,v,q,i*PI/12);
                vertex(p,shade,j==0?184:255);vertex(a,shade,j==2?156:0);
                vertex(b,shade,j==2?156:0);vertex(p,shade,j==0?184:255);
                a=b;
            }
        }
        for(int i=0;i<3;i++){
            double angle=time*.21+i*PI*2/3;
            ring(p,u,v,r*(.82+.12*i),angle,PI*.43,9,.025,i==2?hot:rgb,1);
        }
        ray(p.add(u.scale(-r*2.1)),p.add(u.scale(r*2.1)),.012,hot,.88);
    }
    private Vec3 point(Vec3 a,Vec3 b,double k,double spin){
        return a.lerp(b,k).add(c.side.scale(spin*sin(PI*k))).add(0,.42*sin(k*PI),0);
    }
    private void bolt(Vec3 a,Vec3 b,float fraction,double curl,double r,int rgb,int hot){
        if(fraction<0||fraction>1.24)return;
        double k=fraction*(.71+.29*fraction);
        Vec3 p=point(a,b,k,curl);
        orb(p,r,rgb,hot);
        for(int j=-1;j<=1;j++){
            Vec3 last=p;
            for(int i=1;i<=16;i++){
                double f=i/16.,h=k-f*(.42-abs(j)*.08);
                if(h<0)break;
                double angle=f*7+time*.41;
                Vec3 q=point(a,b,h,curl).add(c.side.scale(j*.30*sin(angle)*f)).add(0,j*.31*cos(angle)*f,0);
                ray(last,q,(j==0?r*.36:r*.092)*(1-f),rgb,1-f*.83);
                if(j==0)ray(last,q,r*.106*(1-f),hot,1-f*.76);
                last=q;
            }
        }
    }
    private void burst(Vec3 p,float t,int col){
        if(t<0||t>=10)return;
        double fade=1-t/10.,r=1.53*(1-fade*fade);
        ring(p,c.side,UP,r,0,PI*2,36,.034*fade,col,fade);
        for(int j=0;j<21;j++){
            double a=j*2.4,span=r*(.68+.35*sin(j*11.2));
            Vec3 d=c.side.scale(cos(a)).add(0,sin(a),0).add(c.forward.scale(sin(j*6.43)));
            ray(p.add(d.scale(span*.63)),p.add(d.scale(span)),.034*fade,j%3==0?0xffebbe:col,fade);
        }
    }
    private void taiji(Vec3 at,double r,int col){
        ring(at,c.side,UP,r,0,PI*2,48,.028,col,.72);
        ring(at,c.side,UP,r*.5,PI/2,PI,24,.018,0xfff7dfb0,.9);
        ring(at,c.side,UP,r*.5,PI*1.5,PI,24,.018,0xff173f46,.76);
        orb(at.add(c.side.scale(-r*.23)),r*.12,0xff102f37,0xfff1dbab);
        orb(at.add(c.side.scale(r*.23)),r*.12,0xfff1dbab,0xff102f37);
    }
    private void bagua(Vec3 at,double r,int col){
        ring(at,c.side,UP,r,0,PI*2,48,.022,col,.8);
        for(int i=0;i<8;i++){
            double a=i*PI/4+time*.025;
            Vec3 p=polar(at,c.side,UP,r*.75,a);
            ray(p.add(c.side.scale(-.22)),p.add(c.side.scale(.22)),.022,0xffe6c883,.8);
            if((i&1)==0)ray(p.add(UP.scale(.07)),p.add(UP.scale(.07)).add(c.side.scale(.16)),.026,col,.85);
            else {ray(p.add(UP.scale(.07)),p.add(UP.scale(.07)).add(c.side.scale(.07)),.026,col,.85);ray(p.add(UP.scale(-.07)),p.add(UP.scale(-.07)).add(c.side.scale(.07)),.026,col,.85);}
        }
    }
    private void beidou(Vec3 at,double r,int col){
        Vec3[] stars={c.side.scale(-.18).add(UP.scale(.28)),c.side.scale(.03).add(UP.scale(.31)),c.side.scale(.20).add(UP.scale(.19)),c.side.scale(.12).add(UP.scale(.02)),c.side.scale(.28).add(UP.scale(-.11)),c.side.scale(.46).add(UP.scale(-.18)),c.side.scale(.60).add(UP.scale(-.12))};
        for(int i=1;i<stars.length;i++)ray(at.add(stars[i-1].scale(r)),at.add(stars[i].scale(r)),.028,col,.88);
        for(Vec3 s:stars)orb(at.add(s.scale(r)),.075,col,0xfff5dcad);
    }
    private void ink(Vec3 at,double r,int col,double alpha){
        for(int i=0;i<5;i++){
            double a=time*.017+i*1.23;
            Vec3 q=at.add(c.side.scale(cos(a)*r*(.35+.1*i))).add(UP.scale(sin(a*1.7)*r*.22));
            ring(q,c.side,UP,r*(.32+.08*sin(i)),a,PI*.8,18,.035,col,alpha*(.7-.08*i));
        }
    }
    private void tide(Vec3 at,double r,double alpha){
        if(r<.02||alpha<.01)return;
        for(int i=0;i<5;i++){
            double q=r*(.42+i*.17),phase=time*.018+i*.91;
            ring(at,c.side,c.forward,q,phase,PI*(.62+.06*i),22,.018,TIDE,alpha*(.76-.09*i));
        }
        for(int i=0;i<3;i++){
            double a=time*.021+i*2.1;
            Vec3 base=at.add(c.side.scale(cos(a)*r*.66)).add(c.forward.scale(sin(a)*r*.66));
            ray(base,base.add(UP.scale(.35*r*(.7+.2*sin(i+time*.1)))),.028,TIDE_HOT,alpha*.66);
        }
    }
    private void waterBurst(Vec3 p,float t,int col){
        if(t<0||t>=11)return;
        double fade=1-t/11.,r=1.15*(1-fade*fade);
        ring(p,c.side,c.forward,r,0,PI*2,36,.028,col,fade);
        for(int j=0;j<18;j++){
            double a=j*2.4;
            Vec3 d=c.side.scale(cos(a)).add(c.forward.scale(sin(a))).add(UP.scale(.2+.25*sin(j*1.9)));
            ray(p.add(d.scale(r*.36)),p.add(d.scale(r*(.82+.22*sin(j*3.1)))),.033*fade,
                j%3==0?TIDE_HOT:col,fade);
        }
        tide(p,r*1.6,fade*.82);
    }
    private void scene(View v,float t){
        float reappear=v.phase()==Phase.ENTER?ease(t/15):1;
        Vec3 p=c.a.add(shift(v,t)),b=c.b;
        seal(p.add(0,.045,0),c.side,c.forward,1.02*reappear,JADE,.55,false);
        seal(b.add(0,.048,0),c.side,c.forward,1.23*reappear,FIRE,.79,false);
        if(v.boss()==BossKind.JIAO_LONG){
            taiji(b.add(0,1.35,0),1.42,TIDE); ink(b.add(0,1.8,0),1.5,INK_WATER,.78);
            tide(b.add(0,.08,0),1.65,.8); tide(c.a.add(c.forward.scale(2.4)),1.05,.55);
        }
        if(v.boss()==BossKind.SHAN_JUN){bagua(b.add(0,.08,0),1.42,0xe2a94f);beidou(b.add(0,2.25,0),1.35,0xffd47b);ink(b.add(0,1.8,0),1.7,0x5b332b,.72);}
        // Sun wheel behind the guardian. The inner bands predict the two casting hands.
        Vec3 halo=b.add(c.forward.scale(.59)).add(0,1.96,0);
        ring(halo,c.side,UP,1.01*reappear,0,2*PI,48,.014,GOLD,.61);
        for(int j=0;j<3;j++)ring(halo,c.side,UP,.92*reappear,time*.018+j*2.094,1.49,10,.021,FIRE,.78);
        if(v.phase()==Phase.CAST||v.phase()==Phase.RETURN){
            if(v.art()==Art.AZURE)taiji(p.add(0,1.3,0),.7,JADE);
            if(v.art()==Art.SUN)bagua(p.add(0,.1,0),1.05,GOLD);
            if(v.art()==Art.STORM)beidou(p.add(0,2.1,0),.8,0x716bff);
            boolean counter=v.phase()==Phase.RETURN;
            int release=counter?13:v.art().release;
            int contact=counter?RETURN_HIT:v.art().contact;
            int color=counter?GOLD:v.art()==Art.SUN?0xff7928:v.art()==Art.STORM?0x716bff:JADE;
            float f=ease(t/9)*(1-ease((t-release)/9));
            Vec3 from=p.add(c.forward.scale(.88)).add(0,1.31,0);
            seal(from,c.side,UP,(counter?1.14:.76)*f,color,f,true);
            orb(from,.34*f,color,counter?0xfff5ba:ICE);
            if(counter||v.art()==Art.AZURE){
                Vec3 to=b.add(0,1.53,0);
                if(t<contact)bolt(from,to,(t-release)/(float)(contact-release),-.27,counter?.46:.29,color,counter?0xfff6a0:ICE);
                else burst(to,t-contact,color);
            }
        }
        if(v.phase()!=Phase.VOLLEY)return;
        boolean water=v.boss()==BossKind.JIAO_LONG;
        int attack=water?TIDE:FIRE, hot=water?TIDE_HOT:GOLD;
        for(int i=0;i<2;i++){
            float d=t-v.impact(i);
            if(d< -28||d>10)continue;
            double sign=i==0?1:-1;
            Vec3 from=b.subtract(c.forward.scale(.94)).add(c.side.scale(sign*.53)).add(0,i==0?1.93:2.24,0);
            float load=ease((d+27)/13)*(1-ease((d+12)/6));
            seal(from,c.side,UP,.64*load,attack,load,true);
            orb(from,.33*load,attack,hot);
            if(water)tide(from,.74*load,load);
            var result=v.defense(i);
            boolean dodge=result==Result.DODGE,parry=result==Result.PARRY;
            Vec3 to=c.at(parry?.86:.07,0,1.22);
            if(d<0||dodge)bolt(from,to,1+d/12,sign*.57,.32,attack,hot);
            if(!dodge){
                if(water)waterBurst(to,d,parry?GOLD:attack); else burst(to,d,parry?GOLD:attack);
            }
            if(parry||v.art()==Art.WARD&&!dodge){
                float glow=ease((d+4)/4)*(1-ease(d/8));
                seal(c.at(.88,0,1.24),c.side,UP,glow*.98,GOLD,glow,true);
            }
            if(dodge)for(int j=0;j<4;j++){
                double h=.35+j*.36;
                ray(c.at(-.02,0,h),p.add(0,h,0),.047,JADE,1-abs(d)/8);
            }
        }
    }
    private Vec3 shift(View v,float t){return DuelPose.shift(c,v,t);}
}

