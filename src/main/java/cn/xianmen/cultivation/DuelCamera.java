package cn.xianmen.cultivation;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import static cn.xianmen.cultivation.DuelBout.*;

/** Cameras are described in the duel's local frame. Positive lateral distance keeps
 *  the player on the left in every shot, including the reversal. */
final class DuelCamera {
    static final Vec3 UP=new Vec3(0,1,0);
    private final Minecraft mc=Minecraft.getInstance();
    final LocalPlayer player=mc.player;
    private final CameraType previous=mc.options.getCameraType();
    private final RemotePlayer eye;
    final Vec3 a,b,forward,side;
    final double range;
    final float yaw;
    private record Shot(Vec3 eye,Vec3 aim,double fov){
        Shot blend(Shot other,double t){
            return new Shot(eye.lerp(other.eye,t),aim.lerp(other.aim,t),Mth.lerp(t,fov,other.fov));
        }
    }
    private Shot current,from;
    private int blendTicks;
    private int lastSerial=-1;
    private boolean lastStable;

    DuelCamera(Vec3 a,Vec3 b){
        this.a=a;this.b=b;
        Vec3 d=b.subtract(a).multiply(1,0,1);
        range=d.length();forward=d.normalize();side=forward.cross(UP);
        yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        eye=new RemotePlayer(mc.level,new GameProfile(UUID.randomUUID(),"DuelCamera"));
    }
    Vec3 at(double along,double lateral,double y){
        return a.add(forward.scale(along)).add(side.scale(lateral)).add(0,y,0);
    }
    private Shot angle(double along,double lateral,double height,double focus,double lift,double lens){
        return new Shot(at(along,lateral,height),a.lerp(b,focus).add(0,lift,0),lens);
    }
    private Shot shoulder(){return angle(-2.48,2.73,1.83,.245,1.22,48);}
    private Shot wide(){return angle(.5,7.3,2.4,.4,1.28,51);}
    private Shot bossLow(){return angle(-1.22,6.55,.82,.34,1.62,50);}
    private Shot bossWide(){return angle(.65,10.6,3.15,.48,2.18,60);}
    private Shot bossReveal(){return angle(1.15,9.65,5.35,.43,1.48,57);}
    private static double smooth(double u){u=Math.clamp(u,0,1);return u*u*(3-2*u);}
    private Shot shot(View v,boolean stable,double t){
        if(stable)return angle(.45,8.1,2.38,.41,1.32,54);
        if(v.boss().boss()){
            switch(v.phase()){
                case ENTER -> {return bossReveal().blend(shoulder(),smooth(t/24));}
                case CHOOSE -> {return bossLow();}
                case VOLLEY -> {
                    double open=v.impact(0)-14, close=v.impact(1)+12;
                    double pull=smooth((t-open)/9)*(1-smooth((t-close)/11));
                    return bossLow().blend(bossWide(),pull);
                }
                case RETURN -> {return bossWide().blend(bossLow(),smooth((t-18)/16));}
                default -> { }
            }
        }
        return switch(v.phase()){
            case ENTER -> angle(1.35,7.8,4.7,.40,1.03,55).blend(shoulder(),smooth(t/24));
            case CHOOSE -> shoulder();
            case CAST -> switch(v.art()){
                case WARD -> angle(-1.7,4.5,1.22,.15,1.22,53);
                case AZURE -> angle(-1.0,4.35,1.48,.3,1.25,49).blend(
                        angle(1.2,6.1,1.8,.44,1.27,54),smooth((t-10)/21));
                case SUN,STORM -> {
                    // Reveal both the broad floor seal and the gate ten blocks overhead.
                    double end=v.art()==Art.SUN?42:56;
                    double lift=smooth((t-3)/16)*(1-smooth((t-end)/15));
                    yield wide().blend(angle(-1.9,11.2,4.3,.69,4.25,61),lift);
                }
            };
            case VOLLEY -> angle(-.8,6.35,1.75,.315,1.26,48);
            case RETURN -> angle(-2.45,3.72,1.04,.22,1.31,49).blend(
                    angle(1.2,6.65,1.4,.47,1.48,48),smooth((t-11)/14));
            case RESULT -> v.rival()==0?angle(-1.77,3.6,1.31,.22,1.04,45):wide();
        };
    }
    void start(View v,boolean stable){
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(eye);
        tick(v,stable,v.age());
        eye.setOldPosAndRot();
        eye.yHeadRotO=eye.yHeadRot;
    }
    boolean owns(){return mc.getCameraEntity()==eye;}
    double fov(){
        double aspect=(double)mc.getWindow().getWidth()/Math.max(1,mc.getWindow().getHeight());
        double base=current==null?54:current.fov;
        // Widen the vertical field only on narrow windows. Never write the user's option.
        return Math.min(88,Math.toDegrees(2*Math.atan(Math.tan(Math.toRadians(base*.5))*Math.max(1,1.64/aspect))));
    }
    private double reach(Vec3 aim,Vec3 pos){
        var hit=player.level().clip(new ClipContext(aim,pos,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,player));
        if(hit.getType()==HitResult.Type.MISS)return 1;
        return Math.max(0,(hit.getLocation().distanceTo(aim)-.23)/Math.max(.1,aim.distanceTo(pos)));
    }
    private Vec3 safe(Shot s){
        // Sample the center and near-plane corners. Try going above a low obstruction before
        // shortening the boom. A wall should never put the lens on the opponent's far side.
        Vec3 aim=s.aim, pos=s.eye;
        double f=reach(aim,pos);
        if(f<.86){
            Vec3 raised=pos.add(0,2.5,0);
            double g=reach(aim,raised);
            if(g>f+.12){pos=raised;f=g;}
        }
        Vec3 across=pos.subtract(aim).cross(UP).normalize().scale(.19);
        for(int x=-1;x<=1;x+=2)for(int y=-1;y<=1;y+=2){
            Vec3 corner=pos.add(across.scale(x)).add(0,y*.16,0);
            f=Math.min(f,reach(aim,corner));
        }
        return aim.lerp(pos,Math.max(.02,f));
    }
    void tick(View v,boolean stable,int age){
        // The server sends sparse snapshots. Interpolate the track from the same clock as the skills.
        Shot wanted=shot(v,stable,age);
        if(current==null)current=wanted;
        if(lastSerial!=v.serial()||stable!=lastStable){
            from=current; blendTicks=0; lastSerial=v.serial(); lastStable=stable;
        }
        current=from.blend(wanted,smooth(++blendTicks/(v.phase()==Phase.RETURN?7.:11.)));
        Vec3 pos=safe(current),to=current.aim.subtract(pos);
        float y=(float)Math.toDegrees(Math.atan2(-to.x,to.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance()));
        eye.setOldPosAndRot();eye.yHeadRotO=eye.yHeadRot;
        eye.setPos(pos.x,pos.y-eye.getEyeHeight(),pos.z);
        eye.setYRot(eye.getYRot()+Mth.wrapDegrees(y-eye.getYRot()));
        eye.yHeadRot=eye.getYRot();
        eye.setXRot(pitch);
    }
    void restore(){
        if(owns())mc.setCameraEntity(mc.player);
        if(mc.options.getCameraType()==CameraType.FIRST_PERSON)mc.options.setCameraType(previous);
    }
}
