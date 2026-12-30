package cn.xianmen.sect;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.player.*;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

// A local camera anchor. Never added to the world or sent to the server.
final class Sky {
    private static final int LIMIT=cn.xianmen.core.Register.GRAND_RADIUS;
    private final Minecraft mc=Minecraft.getInstance();
    private final LocalPlayer player=mc.player;
    private final RemotePlayer eye;
    private final CameraType previous=mc.options.getCameraType();
    private final BlockPos home;
    private double slopeY;
    private final float yaw=player.getYRot();
    // Keep the ground within the terrain renderer's far plane at short view distances.
    private final double maxRadius=Math.min(168,14.0*mc.options.getEffectiveRenderDistance());
    private double angle,tilt=78,radius=maxRadius,targetAngle,targetTilt=78,targetRadius=maxRadius;
    private double panX,panZ=5.5,goalX,goalZ=5.5;
    private double vx,vz;
    private final Vec3 start;
    private int phase;
    private static final int DURATION=16;
    private final double defaultRadius=Math.min(76,maxRadius);
    static boolean available(){
        var mc=Minecraft.getInstance();var p=mc.player;
        return p!=null&&mc.getCameraEntity()==p&&p.onGround()&&!p.isPassenger()&&!p.isSleeping()&&!p.isSpectator()&&p.hurtTime==0;
    }
    Sky(BlockPos home,net.minecraft.nbt.CompoundTag saved){
        this.home=home;
        slopeY=home.getY();
        if(Math.max(Math.abs(player.getX()-home.getX()),Math.abs(player.getZ()-home.getZ()))>24){
            slopeY=player.getY();
            goalX=panX=player.getX()-home.getX();goalZ=panZ=player.getZ()-home.getZ();
        }
        // Begin over the player's column, above the roof, with no doorway waypoint.
        int top=mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,player.getBlockX(),player.getBlockZ());
        start=new Vec3(player.getX(),Math.max(top+1,player.getY()+1),player.getZ());
        eye=new RemotePlayer(mc.level,new GameProfile(UUID.randomUUID(),"SectCamera"));
        boolean resume=saved.contains("radius");
        radius=targetRadius=resume?Mth.clamp(saved.getFloat("radius"),14,maxRadius):defaultRadius;
        if(resume)tilt=targetTilt=Mth.clamp(saved.getFloat("pitch"),35f,86f);
        angle=targetAngle=yaw+Mth.wrapDegrees((resume?saved.getFloat("yaw"):152)-yaw);
        eye.moveTo(start.x,start.y,start.z,yaw,65);
        eye.setOldPosAndRot();eye.yHeadRotO=eye.yHeadRot=yaw;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(eye);
        if(resume){
            phase=DURATION;
            tick(false);
            eye.setOldPosAndRot();eye.yHeadRotO=eye.yHeadRot;
        }
    }
    private static final int RETURN_TICKS=14;
    private Vec3 departure;
    private int elapsed;
    private float exitYaw,exitPitch,deltaYaw;
    boolean returning(){return departure!=null;}
    boolean ready(){return phase==DURATION&&!returning();}
    void descend(){
        if(returning())return;
        departure=eye.position();
        exitYaw=eye.getYRot();exitPitch=eye.getXRot();
        deltaYaw=Mth.wrapDegrees(player.getYRot()-exitYaw);
    }
    private boolean descendTick(){
        if(elapsed>=RETURN_TICKS)return false;
        double t=++elapsed/(double)RETURN_TICKS,blend=t*t*(3-2*t);
        // Keep the camera above the roof during horizontal travel; never reverse accumulated turns.
        Vec3 end=player.position();
        double xz=1-(1-blend)*(1-blend);
        Vec3 pos=departure.lerp(end,xz);
        double y=Mth.lerp(blend,departure.y,end.y);
        eye.setOldPosAndRot();
        eye.setPos(pos.x,y,pos.z);
        eye.setYRot((float)(exitYaw+deltaYaw*blend));
        eye.yHeadRotO=eye.yHeadRot;eye.yHeadRot=eye.getYRot();
        eye.setXRot((float)Mth.lerp(blend,exitPitch,player.getXRot()));
        return true;
    }
    void drag(double dx,double dy){
        if(ready()){targetAngle-=dx*.55;targetTilt=Mth.clamp(targetTilt+dy*.32,35,86);}
    }
    void frame(Blueprint plan){
        vx=vz=0;
        if(!plan.large){
            if(Math.abs(goalX)<10&&Math.abs(goalZ)<18){goalX=plan.large?0:37;goalZ=plan.large?84+plan.d:66;}
            targetRadius=Math.min(maxRadius,Math.max(32,plan.width*1.65));targetTilt=60;return;
        }
        // Keep a remote work site under the cursor when opening or changing plans.
        if(Math.abs(goalX)<10&&Math.abs(goalZ)<18){goalX=plan.large?0:37;goalZ=plan.large?84+plan.d:66;}
        targetAngle+=Mth.wrapDegrees(158-targetAngle);targetTilt=62;
        targetRadius=Math.min(maxRadius,plan.height*1.25+Math.max(plan.width,plan.depth)*.72);
    }
    void focus(BlockPos pos,int size){
        goalX=Mth.clamp(pos.getX()-home.getX(),-LIMIT,LIMIT);goalZ=Mth.clamp(pos.getZ()-home.getZ(),-LIMIT,LIMIT);
        targetRadius=Math.min(maxRadius,Math.max(22,size*1.5));targetTilt=62;vx=vz=0;
    }
    void zoom(double delta){if(ready())targetRadius=Mth.clamp(targetRadius-delta*Math.max(2,targetRadius*.08),14,maxRadius);}
    void pan(int key){
        if(key==268){vx=vz=goalX=0;goalZ=5.5;targetRadius=defaultRadius;targetTilt=78;targetAngle+=Mth.wrapDegrees(152-targetAngle);}
    }
    private int held(int key){return InputConstants.isKeyDown(mc.getWindow().getWindow(),key)?1:0;}
    private void move(boolean enabled){
        int f=enabled?held(87)-held(83):0,r=enabled?held(68)-held(65):0;
        double a=Math.toRadians(angle),speed=(.45+radius*.018)/Math.max(1,Math.hypot(f,r));
        vx+=(-speed*(Math.sin(a)*f+Math.cos(a)*r)-vx)*.42;
        vz+=( speed*(Math.cos(a)*f-Math.sin(a)*r)-vz)*.42;
        goalX=Mth.clamp(goalX+vx,-LIMIT,LIMIT);
        goalZ=Mth.clamp(goalZ+vz,-LIMIT,LIMIT);
    }
    boolean tick(boolean controls){
        if(mc.player!=player||mc.level!=eye.level()||mc.getCameraEntity()!=eye||player.hurtTime>0||
           !player.onGround()||player.isPassenger()||player.isSleeping()||player.isSpectator()||
           Math.abs(player.getBlockX()-home.getX())>LIMIT||Math.abs(player.getBlockZ()-home.getZ())>LIMIT)return false;
        if(returning())return descendTick();
        move(controls&&ready()&&mc.isWindowActive());
        phase=Math.min(phase+1,DURATION);
        angle+=(targetAngle-angle)*.31;tilt+=(targetTilt-tilt)*.31;radius+=(Math.min(maxRadius,targetRadius)-radius)*.31;
        double t=phase/(double)DURATION;
        double blend=t*t*(3-2*t);
        double h=Math.toRadians(angle),v=Math.toRadians(tilt),r=radius*Math.cos(v);
        panX+=(goalX-panX)*.25;panZ+=(goalZ-panZ)*.25;
        var column=home.offset(Mth.floor(panX),0,Mth.floor(panZ));
        if(mc.level.hasChunkAt(column)){
            int y=mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column.getX(),column.getZ());
            if(y>mc.level.getMinBuildHeight()){
                double target=Math.abs(y-home.getY())<12?home.getY():y;
                slopeY+=Mth.clamp((target-slopeY)*.16,-4,4);
            }
        }
        Vec3 focus=Vec3.atBottomCenterOf(home).add(panX,slopeY-home.getY()+.5,panZ);
        Vec3 dst=focus.add(Math.sin(h)*r,Math.sin(v)*radius,-Math.cos(h)*r);
        // Clear the roof vertically before easing into the final orbit.
        Vec3 pos=start.lerp(dst,blend*blend);
        pos=new Vec3(pos.x,Mth.lerp(blend,start.y,dst.y),pos.z);
        eye.setOldPosAndRot();
        eye.setPos(pos.x,pos.y,pos.z);
        eye.setYRot((float)Mth.lerp(blend,yaw,angle));
        eye.yHeadRotO=eye.yHeadRot;eye.yHeadRot=eye.getYRot();
        eye.setXRot((float)Mth.lerp(blend,65.,tilt));
        return true;
    }
    void restore(int token){
        if(mc.getConnection()!=null&&phase==DURATION)
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Channel.Camera(token,(float)angle,(float)tilt,(float)radius));
        if(mc.getCameraEntity()==eye)mc.setCameraEntity(mc.player);
        mc.options.setCameraType(previous);
    }
}
