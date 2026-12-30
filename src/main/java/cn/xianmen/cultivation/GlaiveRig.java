package cn.xianmen.cultivation;

import java.io.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Local PlayerModel pixels. X points to the player's left, Y down, -Z forward. */
final class GlaiveRig {
    private static final float[][] FRAMES=new float[211][50];
    static final float[][] MESHES=new float[3][];
    static {
        try(var in=new DataInputStream(new BufferedInputStream(GlaiveRig.class.getResourceAsStream("/assets/xianmen/glaive/four.bin")))){
            if(in.readInt()!=0x474c5632)throw new IOException("Unexpected glaive animation");
            for(float[] row:FRAMES)for(int i=0;i<row.length;i++)row[i]=in.readFloat();
            for(int j=0;j<MESHES.length;j++){
                int count=in.readInt();
                if(count<3||count%3!=0||count>4096)throw new IOException("Bad glaive mesh");
                float[] mesh=MESHES[j]=new float[count*5];
                for(int k=0;k<mesh.length;k++)mesh[k]=in.readFloat();
            }
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
    }
    record Joint(Vec3 pivot,Quaternionf rotation){
        // Decompose Rz * Ry * Rx, exactly as ModelPart.translateAndRotate composes it.
        Vector3f angles(){
            Matrix3f m=new Matrix3f().rotation(rotation);
            double c=Math.hypot(m.m00(),m.m01());
            float y=(float)Math.atan2(-m.m02(),c);
            if(c<1e-5)return new Vector3f(0,y,(float)Math.atan2(-m.m10(),m.m11()));
            return new Vector3f((float)Math.atan2(m.m12(),m.m22()),y,(float)Math.atan2(m.m01(),m.m00()));
        }
        Vec3 point(double x,double y,double z){
            var v=rotation.transform(new Vector3f((float)x,(float)y,(float)z));
            return pivot.add(v.x,v.y,v.z);
        }
    }
    record Blade(Vec3 grip,Vec3 axis,Vec3 across,double scale,double gripY){
        // The actual moon_glaive.json: wrap centre Y=6, blade root Y=21, tip X=4 Y=31.475.
        Vec3 edge(double height,double offset){return grip.add(axis.scale((height-gripY)*scale)).add(across.scale(offset*scale));}
        Vec3 tip(){return edge(31.475,-4);}
        Vec3 base(){return edge(21,0);}
        Quaternionf rotation(){return basis(across,axis);}
        // Project the same source pose onto the lower hand layer. The blade still
        // follows Prop1, but never points backwards through the player's camera.
        Blade firstPerson(int side,double support){
            double x=side*(.325-.225*support)-grip.x*.016;
            double y=-.345-(grip.y-6)*.014+.093*support;
            Vec3 g=new Vec3(x,Math.clamp(y,-.49,-.14),-.87+grip.z*.008-.30*support);
            Vec3 d=new Vec3(-.89*axis.x+side*(-.29+.86*support),
                    .42-.90*axis.y,.30*axis.z-.61).normalize();
            Vec3 lateral=perpendicular(new Vec3(-side,.07,0),d);
            Vec3 roll=perpendicular(new Vec3(-across.x,-across.y,across.z),d);
            // Keep the flat of the glaive readable even when the world blade is edge-on.
            return new Blade(g,d,perpendicular(lateral.scale(.78).add(roll.scale(.22)),d),.045,gripY);
        }
    }
    /** Two rigid segments with a common miter plane. Local coordinates are skin pixels. */
    record Limb(Vec3 origin,Quaternionf mid,double angle,double half){
        Quaternionf rotation(boolean lower){return new Quaternionf(mid).rotateX((float)(angle*(lower?.5:-.5)));}
        Vec3 hinge(){return origin.add(transform(rotation(false),0,half,0));}
        Vec3 end(){return origin.add(transform(mid,0,2*half*Math.cos(angle*.5),0));}
        Joint mount(double cx){
            Quaternionf q=rotation(true);
            return new Joint(end().subtract(transform(q,cx,2*half,0)),q);
        }
        Limb move(Vec3 delta){return new Limb(origin.add(delta),mid,angle,half);}
        double sole(){
            Quaternionf lower=rotation(true);
            return end().y+Math.abs(transform(lower,2,0,0).y)+Math.abs(transform(lower,0,0,2).y);
        }
    }
    // The camera hides the shoulder. Preserve the forearm length and wrist anchor,
    // then aim the upper sleeve through the lower edge of the view.
    static final double HAND_SCALE=.044;
    record ViewArm(Limb limb,double upperLength){}
    static ViewArm cameraArm(Limb source,Vec3 grip,int side){
        Vec3 shoulder=new Vec3(side*.48,Math.min(-.64,grip.y-.16),-.24);
        Vec3 forward=grip.subtract(shoulder).normalize();
        Vec3 outward=perpendicular(new Vec3(side*.74,-.55,0),forward);
        double swing=Math.min(-source.angle()*.35,.58);
        Vec3 fore=forward.scale(Math.cos(swing)).subtract(outward.scale(Math.sin(swing)));
        Vec3 elbow=grip.subtract(fore.scale(4.5*HAND_SCALE));
        Vec3 upper=elbow.subtract(shoulder);
        Vec3 x=forward.cross(outward);
        double bend=-Math.acos(Math.clamp(upper.normalize().dot(fore),-1,1));
        Quaternionf mid=basis(x,fore).rotateX((float)(-bend*.5));
        Vec3 start=grip.scale(1/HAND_SCALE).subtract(transform(mid,0,9*Math.cos(bend*.5),0));
        return new ViewArm(new Limb(start,mid,bend,4.5),upper.length()/HAND_SCALE);
    }
    static Vec3 transform(Quaternionf q,double x,double y,double z){
        Vector3f v=q.transform(new Vector3f((float)x,(float)y,(float)z));
        return new Vec3(v.x,v.y,v.z);
    }
    record Pose(Joint body,Joint head,Limb main,Limb other,Limb frontLeg,Limb otherLeg,Blade blade){}
    static Vec3 perpendicular(Vec3 x,Vec3 y){
        Vec3 z=x.cross(y);
        if(z.lengthSqr()<1e-6)z=(Math.abs(y.x)<.8?new Vec3(1,0,0):new Vec3(0,0,1)).cross(y);
        return y.cross(z).normalize();
    }
    static Quaternionf basis(Vec3 x,Vec3 y){
        x=perpendicular(x,y);
        return new Quaternionf().setFromNormalized(new Matrix3f(x.toVector3f(),y.toVector3f(),x.cross(y).toVector3f()));
    }
    private final float[] a,b;
    private final float t;
    private final int side;
    private GlaiveRig(float frame,int side){
        int i=Math.min(209,(int)frame);
        a=FRAMES[i];b=FRAMES[i+1];t=frame-i;this.side=side;
    }
    private float read(int i){return a[i]+(b[i]-a[i])*t;}
    private Vec3 vec(int index){
        int i=1+index*3;
        return new Vec3(side*read(i),read(i+1),read(i+2)).normalize();
    }
    private Limb limb(Vec3 origin,int track){
        Vec3 direction=vec(4+track);
        Vec3 hinge=vec(10+track).scale(side);
        return new Limb(origin,basis(hinge,direction),read(46+track),track<2?4.5:6);
    }
    private static double ease(double f){
        f=Math.clamp(f,0,1);
        return f*f*(3-2*f);
    }
    static double supportWeight(float frame){
        return ease((frame-102)/2)*ease((131-frame)/5)+ease((frame-153)/5);
    }
    private static Limb support(Limb arm,Blade blade,double weight){
        if(weight<=0)return arm;
        Vec3 rel=arm.origin.subtract(blade.grip);
        double t=rel.dot(blade.axis),d2=Math.max(0,rel.lengthSqr()-t*t);
        double reach=arm.origin.distanceTo(arm.end());
        double along=Math.clamp(t-Math.sqrt(Math.max(0,reach*reach-d2)),-blade.gripY-12,-3);
        Vec3 target=blade.grip.add(blade.axis.scale(along)).subtract(arm.origin);
        double len=target.length();
        if(len<1e-4)return arm;
        weight*=ease((14-len)/3);
        Vec3 d=target.normalize();
        var aim=new Quaternionf().rotationTo(arm.end().subtract(arm.origin).normalize().toVector3f(),d.toVector3f());
        var mid=new Quaternionf().slerp(aim,(float)weight).mul(arm.mid);
        double bend=-2*Math.acos(Math.clamp(len/9,.63,1));
        Vec3 shift=d.scale(weight*Math.clamp(len-9,0,1.4));
        return new Limb(arm.origin.add(shift),mid,arm.angle+(bend-arm.angle)*weight,4.5);
    }
    static Pose sample(float frame,int side,boolean slim){
        GlaiveRig r=new GlaiveRig(frame,side);
        Vec3 down=r.vec(0), across=r.vec(1).scale(side);
        Vec3 hips=r.vec(14);
        Limb leg=r.limb(hips.scale(-1.9),2);
        Limb leg2=r.limb(hips.scale(1.9),3);
        // Ground the lower sole, then retain the source clip's airborne clearance.
        double floor=Math.max(leg.sole(),leg2.sole());
        Vec3 hip=new Vec3(0,24.016-floor-r.read(0),0);
        Joint torso=new Joint(hip.subtract(down.scale(12)),basis(across,down));
        Joint head=new Joint(torso.pivot,basis(r.vec(3).scale(side),r.vec(2)));
        double shoulder=(slim?5.5:6)*side;
        Limb main=r.limb(torso.point(-shoulder,2,0),0);
        Limb other=r.limb(torso.point(shoulder,2,0),1);
        Vec3 axis=r.vec(8);
        double thrust=ease((frame-102)/2)*ease((131-frame)/5);
        Blade blade=new Blade(main.end(),axis,perpendicular(r.vec(9),axis),1,6+6.5*thrust);
        return new Pose(torso,head,main,support(other,blade,supportWeight(frame)),leg.move(hip),leg2.move(hip),blade);
    }
}
