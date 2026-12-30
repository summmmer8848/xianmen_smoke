package cn.xianmen.cultivation;

import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import static cn.xianmen.cultivation.DuelBout.*;

/** Poses the real player at render time. No movement, rotation or equipment packets. */
public final class DuelPose {
    private DuelPose(){}
    static float ease(float v){
        float x=Math.clamp(v,0f,1f);
        return x*x*(3-2*x);
    }
    static float arc(float t,float up,float down){
        return ease(1+t/up)*(1-ease(t/down));
    }
    static float reaction(View v,float t,Result result){
        if(v.phase()!=Phase.VOLLEY)return 0;
        for(int i=0;i<2;i++){
            float d=t-v.impact(i);
            if(d< -5||d>12)continue;
            Result r=v.defense(i);
            if(r==Result.EARLY)r=Result.NONE;
            if(r==result)return result==Result.NONE?arc(d-2,2,9):arc(d,5,9);
        }
        return 0;
    }
    static Vec3 shift(DuelCamera c,View v,float t){
        float dodge=reaction(v,t,Result.DODGE);
        float stagger=reaction(v,t,Result.NONE)*(v.art()==Art.WARD?.26f:1);
        float step=v.phase()==Phase.RETURN?arc(t-15,11,16):0;
        return c.side.scale(-dodge*.91).add(c.forward.scale(.36*step-.37*stagger-.29*dodge))
            .add(0,.16*dodge,0);
    }
    static void before(RenderPlayerEvent.Pre e){
        var d=DuelScreen.current();
        if(d==null||e.getEntity()!=d.camera.player)return;
        var p=d.camera.player;
        float f=e.getPartialTick();
        var offset=shift(d.camera,d.view(),d.age()+f);
        var pose=e.getPoseStack();
        pose.translate(offset.x,offset.y,offset.z);
        float body=Mth.rotLerp(f,p.yBodyRotO,p.yBodyRot);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.wrapDegrees(body-d.camera.yaw)));
    }
    public static boolean casting(AbstractClientPlayer p){
        var d=DuelScreen.current();
        return d!=null&&p==d.camera.player;
    }
    public static boolean apply(PlayerModel<?> m,AbstractClientPlayer p,float partial){
        var d=DuelScreen.current();
        if(d==null||p!=d.camera.player)return false;
        float t=d.age()+partial;
        var v=d.view();
        float breath=.04f*Mth.sin((p.tickCount+partial)*.126f);
        float wind=0,push=0,raise=0;
        if(v.phase()==Phase.CAST||v.phase()==Phase.RETURN){
            float release=v.phase()==Phase.RETURN?13:v.art().release;
            float k=t-release;
            wind=ease(t/7)*(1-ease((k+3)/4));
            push=ease((k+3)/4)*(1-ease((k-4)/10));
            if(v.phase()==Phase.CAST&&(v.art()==Art.STORM||v.art()==Art.SUN))raise=wind;
        }
        float evade=reaction(v,t,Result.DODGE),block=reaction(v,t,Result.PARRY);
        float hurt=reaction(v,t,Result.NONE);
        float kneel=v.phase()==Phase.RESULT&&v.life()==0?ease(t/7):0;
        float y=.24f+wind*.32f-push*.26f+evade*.65f;
        float bend=.05f+.18f*push-.23f*hurt+.42f*kneel+.24f*evade;
        m.body.setRotation(bend,y,-.24f*evade);
        m.head.setRotation(.02f+breath-.32f*raise-.21f*hurt+.55f*kneel,0,.16f*evade);
        m.rightArm.setRotation(-.47f+breath-.72f*wind-1.34f*raise-1.07f*push-1.02f*block+.59f*hurt,
                -.08f-.37f*wind+.21f*push+.52f*block,-.22f-.39f*wind-.94f*evade-.39f*block);
        m.leftArm.setRotation(-.78f-breath-.63f*wind-.75f*push-.69f*block+.64f*hurt,
                .06f-.29f*wind-.21f*push-.52f*block,.17f+.62f*push+.33f*block);
        m.leftLeg.setRotation(-.26f-.27f*push+.23f*evade,-.1f,-.1f);
        m.rightLeg.setRotation(.24f+.21f*push-.43f*evade,.24f,.13f);
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm);m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg);m.rightPants.copyFrom(m.rightLeg);
        return true;
    }
}
