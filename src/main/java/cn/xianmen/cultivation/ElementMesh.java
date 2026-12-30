package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static java.lang.Math.*;
import static cn.xianmen.cultivation.ElementCast.*;

record ElementMesh(VertexConsumer out,Matrix4f pose,Vec3 camera) {
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final double TURN=2*PI;
    private static final int GOLD=0xff5a09,BLUE=0x298aff,VIOLET=0xa342ff;
    static Vec3 radial(double a){return new Vec3(cos(a),0,sin(a));}
    private static double sat(double x){return clamp(x,0,1);}
    private static double ease(double t){return 1-pow(1-sat(t),3);}
    private static Vec3 side(Vec3 axis){
        return axis.cross(abs(axis.y)>.96?new Vec3(1,0,0):UP).normalize();
    }
    private void point(Vec3 v,int rgb,double alpha){
        out.addVertex(pose,(float)(v.x-camera.x),(float)(v.y-camera.y),(float)(v.z-camera.z))
            .setColor(rgb>>16,rgb>>8&255,rgb&255,(int)(255*sat(alpha)));
    }
    private void strip(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int inner,int edge,double alpha,double rim){
        point(a,inner,alpha);point(b,inner,alpha);point(c,edge,rim);point(d,edge,rim);
    }
    private Vec3 normal(Vec3 a,Vec3 b){
        return b.subtract(a).cross(camera.subtract(a)).normalize();
    }
    private void streak(Vec3 a,Vec3 b,double width,int color,double alpha){
        Vec3 span=normal(a,b).scale(width);
        streak(a,b,span,span,color,alpha,alpha);
    }
    private void streak(Vec3 a,Vec3 b,Vec3 left,Vec3 right,int color,double start,double end){
        int core=color==GOLD?0xfff795:color==BLUE?0xe4ffff:0xfffaff;
        double rim=color==VIOLET?.52:.38;
        for(int sign=-1;sign<=1;sign+=2){
            Vec3 u=a.add(left.scale(sign*rim)),v=b.add(right.scale(sign*rim));
            point(a,core,start);point(b,core,end);point(v,color,.85*end);point(u,color,.85*start);
            point(u,color,.85*start);point(v,color,.85*end);
            point(b.add(right.scale(sign)),color,0);point(a.add(left.scale(sign)),color,0);
        }
    }
    // Clamp the miter at sharp bends and reuse a valid side for edge-on segments.
    private static Vec3 join(Vec3 in,Vec3 out){
        if(in.lengthSqr()==0)return out;
        if(out.lengthSqr()==0)return in;
        Vec3 sum=in.add(out);
        if(sum.lengthSqr()<1e-6)return in;
        Vec3 edge=sum.normalize().scale(min(1.35,2/sum.length()));
        assert edge.lengthSqr()<=1.35*1.35+1e-9;
        return edge;
    }
    private void ribbon(Vec3[] path,double w0,double w1,int color,double a0,double a1){
        int last=path.length-1;
        Vec3 first=normal(path[0],path[1]);
        boolean closed=path[0]==path[last];
        Vec3 start=closed?join(normal(path[last-1],path[0]),first):first;
        Vec3 edge=start.scale(w0),in=first;
        double alpha=a0;
        for(int i=1;i<=last;i++){
            double u=(double)i/last;
            Vec3 out=i<last?normal(path[i],path[i+1]):in;
            Vec3 next=i==last?(closed?start:in):join(in,out);
            Vec3 span=next.scale(w0+(w1-w0)*u);
            double fade=a0+(a1-a0)*u;
            streak(path[i-1],path[i],edge,span,color,alpha,fade);
            edge=span;alpha=fade;in=out;
        }
    }

    void stream(Vec3 grip,Vec3 target,int id,double t,boolean impact){
        Vec3 axis=target.subtract(grip).normalize(),right=side(axis),up=right.cross(axis);
        double length=grip.distanceTo(target);
        if(length<.1)return;
        double travel=impact?length:min(length,(t+.25)*speed(id));
        Vec3 tip=grip.add(axis.scale(travel));
        Vec3 tail=grip.lerp(tip,max(0,1-10/travel));
        double fade=impact?sat(1-t/5):1;
        boolean fire=id==FIRE;
        streak(tail,tip,fire?.19:.16,fire?GOLD:BLUE,fade);
        double span=tail.distanceTo(tip);
        int steps=max(1,(int)ceil(span*(fire?4:1.6)));
        for(int strand=0;strand<(fire?2:3);strand++){
            Vec3[] path=new Vec3[steps+1];
            path[0]=tail;
            for(int i=1;i<=steps;i++){
                double u=(double)i/steps;
                double angle=fire?strand*PI+u*span*1.85-t*.65:strand*TURN/3+.3*sin(8*u+t);
                double r=(fire?.51:.23)*pow(sin(PI*u),.48);
                path[i]=tail.lerp(tip,u).add(right.scale(r*cos(angle))).add(up.scale(r*sin(angle)));
            }
            double width=fire?.083:.045;
            ribbon(path,width,width,fire?GOLD:BLUE,fade*.55,fade);
        }
        if(!fire){
            double len=min(2.35,travel*.86);
            Vec3 base=tip.subtract(axis.scale(len));
            crystal(base,tip,.16*len,fade);
            for(int i=0;i<4;i++){
                Vec3 fin=base.add((i<2?right:up).scale((i%2==0?.32:-.32)*len));
                strip(tip,base.lerp(tip,.35),fin,fin,0xf6ffff,BLUE,fade,.65*fade);
                streak(fin,tip,.059,BLUE,fade);
            }
        }
    }

    void lotus(Vec3 at,double t){
        if(t>=17)return;
        for(int i=0;i<14;i++){
            boolean outer=i<8;
            double life=t-(i%3)*.46,open=ease(life/5);
            if(open<=0)continue;
            double fade=sat((16-life)/8);
            double angle=i*TURN/(outer?8:6)+.13*life;
            Vec3 dir=radial(angle),tangent=radial(angle+PI/2);
            Vec3 prev=at,wide=Vec3.ZERO;
            for(int j=1;j<=9;j++){
                double u=j/9.,curl=sin(PI*u);
                double h=(outer?1.35:2.25)+.3*sin(i*4+t*.48);
                Vec3 p=at.add(dir.scale(open*((outer?1.55:.67)*u+.35*curl)))
                    .add(0,open*h*u*u+.35*curl+u*life*.025,0)
                    .add(tangent.scale(.22*u*sin(8*u-life*.56+i)));
                Vec3 wing=tangent.scale(open*(outer?.54:.35)*pow(curl,.82));
                for(int s=-1;s<=1;s+=2)
                    strip(prev,p,p.add(wing.scale(s)),prev.add(wide.scale(s)),
                        j<6?0xffdf44:GOLD,j<7?0xdf2407:0x970a03,fade,.82*fade);
                if(i%2==0)streak(prev,p,.064*(1-u),GOLD,fade);
                prev=p;wide=wing;
            }
        }
    }

    private void crystal(Vec3 root,Vec3 tip,double radius,double alpha){
        Vec3 axis=tip.subtract(root).normalize(),x=side(axis),y=x.cross(axis);
        Vec3 shoulder=root.lerp(tip,.72);
        Vec3 prev=shoulder.add(x.scale(radius));
        for(int i=1;i<=6;i++){
            double a=TURN*i/6;
            Vec3 v=shoulder.add(x.scale(radius*cos(a))).add(y.scale(radius*sin(a)));
            int face=switch(i%3){case 0->0x217de2;case 1->0x71e5ff;default->0x3454b7;};
            strip(prev,v,root,root,face,0x9af5ff,alpha,alpha*.8);
            strip(prev,v,tip,tip,face,0xffffff,alpha,alpha);
            if(i%2==0)streak(root,v,.027,BLUE,alpha);
            streak(v,tip,.026,BLUE,alpha);
            prev=v;
        }
    }
    void frost(Vec3 at,double t){
        double fade=sat((22-t)/9);
        if(fade==0)return;
        for(int i=0;i<6;i++){
            double a=i*TURN/6;
            Vec3 dir=radial(a).scale(3.1*ease((t+.3)/6));
            streak(at,at.add(dir),.096,BLUE,fade);
            for(int j=1;j<=3;j++){
                Vec3 joint=at.add(dir.scale(.19*j+.11));
                for(int s=-1;s<=1;s+=2)
                    streak(joint,joint.add(radial(a+s*.75).scale(dir.length()*(.32-.057*j))),.052,BLUE,fade);
            }
        }
        for(int i=0;i<11;i++){
            double growth=ease((t+.5-i*.24)/5)*fade;
            if(growth<=0)continue;
            Vec3 tip=at.add(radial(i*2.4).scale((.28+.17*i)*growth))
                .add(0,(2.85-.19*i+.35*sin(i*3.7))*growth,0);
            crystal(at,tip,(.29-.012*i)*growth,fade);
        }
    }

    private void fork(Vec3 from,Vec3 to,double seed,double width,double alpha){
        Vec3[] path=new Vec3[8];
        path[0]=from;
        for(int i=1;i<=7;i++){
            Vec3 at=from.lerp(to,i/7.);
            if(i<7)at=at.add(radial(seed+4.31*i).scale(.17)).add(0,.19*sin(i*2.3+seed),0);
            path[i]=at;
        }
        ribbon(path,width,width*(1-7*.105),VIOLET,alpha,alpha);
    }
    void storm(Vec3 at,double t,boolean hit,double height){
        double fade=hit?sat((13-t)/7):.45+.5*sat(t/CHARGE);
        if(fade==0)return;
        double seed=floor(t*.67)*1.7;
        double r=RADIUS*(hit?ease((t+.2)/8):1);
        Vec3[] ring=new Vec3[hit?61:5];
        ring[0]=at.add(r,0,0);
        for(int i=1;i<=60;i++){
            double a=i*TURN/60;
            Vec3 dir=radial(a);
            double jag=hit&&i<60?.16*sin(i*4.3+seed):0;
            Vec3 p=hit&&i==60?ring[0]:at.add(dir.scale(r+jag)).add(0,abs(jag),0);
            if(!hit&&i%5==0)ribbon(ring,.055,.055,VIOLET,fade,fade);
            ring[hit?i:i%5]=p;
            if(i%10==0){
                if(hit)fork(p,p.add(dir.scale(.85)).add(0,1+.65*sin(i+seed),0),i+seed,.09,fade);
                else fork(p,at.add(0,.12,0),seed+i,.04,fade*sat(t/CHARGE));
            }
        }
        if(!hit){
            double lock=RADIUS*(1-sat(t/CHARGE));
            for(int i=0;i<6;i++){
                Vec3 dir=radial(i*TURN/6+t*.17);
                streak(at.add(dir.scale(lock)),at.add(dir.scale(lock+.45)),.09,VIOLET,fade);
            }
            return;
        }
        ribbon(ring,.155,.155,VIOLET,fade,fade);
        double flash=sat((7-t)/4)*(.8+.2*cos(t*3));
        if(flash<=0)return;
        Vec3[] bolt=new Vec3[18];
        bolt[0]=at;
        for(int i=1;i<=17;i++){
            double u=i/17.;
            Vec3 p=at.add(radial(i*2.68+seed).scale(min(1,height*u)*(.32+.22*sin(i*4.7))))
                .add(0,height*u,0);
            bolt[i]=p;
            if(i%3==1){
                Vec3 branch=p.add(radial(i+seed).scale(1.4+.09*i)).add(0,min(height*(1-u),1.75),0);
                fork(p,branch,i+seed,.14,flash);
                fork(branch,branch.add(radial(i+seed+.93)),i,.06,flash);
            }
        }
        ribbon(bolt,.43,.43*.58,VIOLET,flash,flash);
        ribbon(bolt,.19,.19*.5,0xffddff,flash,flash);
    }
}
