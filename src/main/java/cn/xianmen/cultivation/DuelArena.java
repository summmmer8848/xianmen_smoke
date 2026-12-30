package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/**
 * A presentation-only riverbank. It is drawn in the same local frame as the duel
 * projection, so it never edits terrain, creates entities, or changes collision.
 */
final class DuelArena {
    private static final int WATER=0x2d9eab, WATER_HOT=0x9ce8dc, REED=0x6e9d69,
        ROCK=0x6d7b83, MIST=0xcfe9e0, MOUNTAIN=0x536d76, INK=0x263947;
    private final DuelCamera c;
    private final Matrix4f pose;
    private final VertexConsumer out;
    private final Vec3 eye;
    private final float time;
    private DuelArena(DuelCamera c, Matrix4f pose, VertexConsumer out, Vec3 eye, float time){
        this.c=c; this.pose=pose; this.out=out; this.eye=eye; this.time=time;
    }
    static void draw(RenderLevelStageEvent e,DuelCamera c,DuelBout.View v,float t,float time){
        if(!v.boss().boss()||v.phase()==DuelBout.Phase.RESULT)return;
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var a=new DuelArena(c,e.getPoseStack().last().pose(),buffers.getBuffer(type),
            e.getCamera().getPosition(),time);
        a.scene(v,t);
        buffers.endBatch(type);
    }
    private void vertex(Vec3 p,int color,int alpha){
        out.addVertex(pose,(float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z))
            .setColor(color>>16&255,color>>8&255,color&255,alpha);
    }
    private void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int alpha){
        vertex(a,color,alpha); vertex(b,color,alpha); vertex(c,color,alpha); vertex(d,color,alpha);
    }
    private Vec3 p(double along,double lateral,double y){return c.a.add(c.forward.scale(along)).add(c.side.scale(lateral)).add(0,y,0);}
    private void ribbon(double along,double width,double y,int color,int alpha){
        Vec3 l=p(along,-width,y), r=p(along,width,y), l2=p(along+2.2,-width*1.04,y+.01), r2=p(along+2.2,width*1.04,y+.01);
        quad(l,r,r2,l2,color,alpha);
    }
    private void ring(double along,double lateral,double y,double radius,int color,int alpha){
        Vec3 center=p(along,lateral,y);
        for(int i=0;i<28;i++){
            double a=i*PI/14, b=(i+1)*PI/14;
            Vec3 x=center.add(c.side.scale(cos(a)*radius)).add(c.forward.scale(sin(a)*radius));
            Vec3 z=center.add(c.side.scale(cos(b)*radius)).add(c.forward.scale(sin(b)*radius));
            Vec3 x2=x.add(0,.025,0), z2=z.add(0,.025,0);
            quad(x,z,z2,x2,color,alpha);
        }
    }
    private void rock(double along,double lateral,double size){
        Vec3 q=p(along,lateral,.10);
        Vec3 l=q.add(c.side.scale(-size*.5)), r=q.add(c.side.scale(size*.5));
        quad(l,r,r.add(0,size*.35,0),l.add(0,size*.35,0),ROCK,210);
        quad(l.add(c.forward.scale(size*.25)),r.add(c.forward.scale(size*.25)),
            r.add(c.forward.scale(size*.25)).add(0,size*.28,0),l.add(c.forward.scale(size*.25)).add(0,size*.28,0),0x87969a,190);
    }
    private void reed(double along,double lateral,double height){
        Vec3 base=p(along,lateral,.08);
        for(int i=0;i<3;i++){
            double sway=sin(time*.05+i*1.7+along)*.16;
            Vec3 top=base.add(c.side.scale(sway+i*.035)).add(c.forward.scale(.1*i)).add(0,height*(.82+i*.07),0);
            Vec3 bend=base.add(c.side.scale(sway*.35)).add(0,height*.46,0);
            quad(base.add(c.side.scale(-.025)),base.add(c.side.scale(.025)),top.add(c.side.scale(.025)),top.add(c.side.scale(-.025)),REED,215);
            quad(bend.add(c.side.scale(-.018)),bend.add(c.side.scale(.018)),top.add(c.side.scale(.018)),top.add(c.side.scale(-.018)),0x9fc27a,170);
        }
    }
    private void farMountain(double lateral,double height,double width){
        Vec3 base=p(13,lateral,.2);
        Vec3 left=base.add(c.side.scale(-width*.5)), right=base.add(c.side.scale(width*.5));
        Vec3 peak=base.add(c.side.scale(width*.06)).add(0,height,0);
        quad(left,right,peak,peak.add(0,.06,0),MOUNTAIN,150);
        quad(left.add(0,.04,.2),peak.add(0,.04,.2),right.add(0,.04,.2),right.add(0,.04,.2),INK,75);
    }
    private void mist(double along,double lateral,double radius,double alpha){
        Vec3 q=p(along,lateral,1.2+sin(time*.03+along)*.08);
        ring(along,lateral,q.y-c.a.y,radius,MIST,(int)(alpha*(.72+.28*sin(time*.04))));
    }
    /** A low-opacity submerged silhouette translates the scroll reference into a readable river interaction. */
    private void waterShadow(double along,double lateral,double scale){
        Vec3 center=p(along,lateral,.083);
        for(int i=0;i<7;i++){
            double f=i/6.0;
            double sway=sin(time*.025+i*.8)*.16*scale;
            Vec3 q=center.add(c.forward.scale((f-.5)*2.8*scale)).add(c.side.scale(sway));
            double width=(.72-.07*i)*scale;
            Vec3 l=q.add(c.side.scale(-width)),r=q.add(c.side.scale(width));
            quad(l,r,r.add(c.forward.scale(.42*scale)),l.add(c.forward.scale(.42*scale)),0x1d3c5d,62);
        }
        ring(along,lateral,.09,1.22*scale,0xb7c6d4,42);
    }
    private void scene(DuelBout.View v,float t){
        // Near bank and a shallow river that cuts behind the Boss.
        ribbon(0,2.25,.035,0x304f4e,115);
        ribbon(2.2,2.05,.04,WATER,145);
        ribbon(4.4,1.88,.05,0x247b8b,155);
        ribbon(6.6,1.72,.06,0x1c627a,150);
        for(int i=0;i<7;i++){
            double along=1.2+i*.92;
            double lateral=sin(i*2.2)*.52;
            ring(along,lateral,.075,.22+.06*sin(time*.03+i),WATER_HOT,125);
        }
        rock(1.0,-2.0,.85); rock(2.5,-2.45,.62); rock(4.0,1.86,.70); rock(6.2,-1.78,.88);
        reed(.9,-2.62,1.15); reed(2.2,-2.72,.92); reed(4.9,1.72,1.22); reed(6.4,1.86,.98);
        farMountain(-4.9,2.8,5.4); farMountain(0.0,3.5,6.7); farMountain(5.0,2.45,4.6);
        mist(2.4,-1.1,1.15,100); mist(4.7,.92,1.35,92); mist(7.2,-.2,1.72,86);
        // The dragon is hinted below the waterline before its full body is revealed.
        waterShadow(5.4,.15,1.35);
        // A small ink boundary under the two combatants keeps their positions readable.
        ring(0,0,.085,1.18,0x9fc8b6,130); ring(8.0,0,.09,1.42,0x8ac9c1,120);
    }
}


