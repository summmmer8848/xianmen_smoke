package cn.xianmen.cultivation;

import cn.xianmen.core.Linghe;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Player-model pixels, with the hip fixed to the feather surface. */
final class CranePose {
    static GlaiveRig.Pose sample(PlayerModel<?> m,Linghe bird,float partial,boolean slim,boolean busy){
        float air=bird.flight(partial), roll=-bird.bank(partial)*.48f;
        float beat=bird.wingBeat(partial);
        float pitch=.105f+air*(.21f+.032f*beat);
        float breath=Mth.sin((bird.tickCount+partial)*.09f)*.013f;
        var hips=new Vec3(8*Mth.sin(roll),12.35+air*(.48+1.2*beat)+8*(1-Mth.cos(roll)),0);
        var rotation=new Quaternionf().rotateZ(roll*1.12f).rotateX(pitch+breath);
        var body=new GlaiveRig.Joint(hips.subtract(GlaiveRig.transform(rotation,0,12,0)),rotation);
        var head=new GlaiveRig.Joint(body.pivot(),new Quaternionf().rotationZYX(roll*.45f,m.head.yRot,m.head.xRot+.04f*air));
        return new GlaiveRig.Pose(body,head,
            arm(body,m.rightArm,-1,slim,busy),arm(body,m.leftArm,1,slim,busy),
            leg(hips,-1,roll,air),leg(hips,1,roll,air),null);
    }

    private static GlaiveRig.Limb leg(Vec3 hips,int side,float roll,float air){
        var tilt=new Quaternionf().rotateZ(roll);
        // Lift the knees just above the coverts and keep the shins pointing forward.
        var hip=hips.add(GlaiveRig.transform(tilt,side*(2.45-.55*air),0,0));
        float spread=.65f-.07f*air;
        return new GlaiveRig.Limb(hip,tilt.rotateY(-side*spread).rotateX(-1.41f),.42f,6);
    }

    private static GlaiveRig.Limb arm(GlaiveRig.Joint body,ModelPart arm,int side,boolean slim,boolean busy){
        var shoulder=body.point(side*(slim?5.5:6),2,0);
        var q=busy?new Quaternionf().rotationZYX(arm.zRot,arm.yRot,arm.xRot):new Quaternionf().rotateZ(-side*.08f);
        return new GlaiveRig.Limb(shoulder,q,0,4.5);
    }
}
