package cn.xianmen.cultivation;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** Age zero is the start of the chant. All vectors are in world space. */
record SwordPath(Vec3 start, Vec3 forward, Vec3 right) {
    record Pose(Vec3 center,Vec3 axis,Vec3 side) {
        Vec3 point(double distance){return center.add(axis.scale(distance));}
    }
    static Vec3 right(float yaw){
        double a=toRadians(yaw);
        return new Vec3(-cos(a),0,-sin(a));
    }
    static Vec3 finger(Vec3 eye,Vec3 aim,Vec3 right,int hand){
        return eye.add(aim.scale(.56)).add(right.scale(.31*hand)).add(right.cross(aim).scale(-.29));
    }
    static Vec3 displayGrip(Vec3 eye,Vec3 aim,Vec3 right,int hand,double draw){
        return eye.add(aim.scale(.91-.13*draw)).add(right.scale(.29*hand))
                .add(right.cross(aim).scale(-.26));
    }
    Pose sample(double age,Vec3 focus){
        Vec3 up=right.cross(forward);
        SwordMotion motion=SwordMotion.at(age);
        Vec3 center=start.lerp(focus,motion.blend()).add(right.scale(motion.lateral()))
                .add(up.scale(motion.vertical())).add(forward.scale(motion.depth()));
        Vec3 axis=forward.add(right.scale(motion.yawSlope())).add(up.scale(motion.pitchSlope())).normalize();
        Vec3 x=right.subtract(axis.scale(right.dot(axis))).normalize();
        double roll=motion.roll();
        Vec3 side=x.scale(cos(roll)).add(x.cross(axis).scale(sin(roll)));
        return new Pose(center,axis,side);
    }
}
