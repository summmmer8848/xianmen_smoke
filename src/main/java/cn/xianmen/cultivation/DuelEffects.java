package cn.xianmen.cultivation;

import com.kltyton.lumenfx.api.client.EffectHandle;
import com.kltyton.lumenfx.api.client.VfxEffects;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static cn.xianmen.cultivation.DuelBout.*;

/** Presentation only. Never call the real-time spell/cost/damage pipeline from a trial. */
final class DuelEffects {
    private final DuelCamera camera;
    private final ArrayList<EffectHandle> flashes=new ArrayList<>();
    DuelEffects(DuelCamera camera){this.camera=camera;}
    private void play(SoundEvent event,float pitch,float volume){
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event,pitch,volume));
    }
    private void spark(String path,Vec3 at){
        var key=ResourceLocation.fromNamespaceAndPath("xianmen",path);
        if(VfxEffects.hasEffect(key)){
            var fx=VfxEffects.spawn(Minecraft.getInstance().level,key,at,camera.player.tickCount);
            if(fx!=null)flashes.add(fx);
        }
    }
    private void clear(){
        for(var fx:flashes)fx.close();
        flashes.clear();
    }
    void close(){clear();ArtEffects.endTrial();}
    void transition(View v){
        switch(v.phase()){
            case ENTER -> {close();play(SoundEvents.BEACON_ACTIVATE,1.45f,.4f);}
            case CHOOSE -> {close();play(SoundEvents.AMETHYST_BLOCK_CHIME,1.3f,.5f);}
            case CAST -> play(SoundEvents.RESPAWN_ANCHOR_CHARGE,1.45f,.48f);
            case VOLLEY -> {clear();if(v.art()!=Art.WARD)ArtEffects.endTrial();}
            case RETURN -> {ArtEffects.endTrial();play(SoundEvents.BELL_RESONATE,1.65f,.45f);}
            case RESULT -> {close();play(v.rival()==0?SoundEvents.PLAYER_LEVELUP:SoundEvents.AMETHYST_BLOCK_HIT,1,.55f);}
        }
    }
    private static boolean cross(int before,int now,int moment){return before<moment&&now>=moment;}
    void tick(View v,int before,int now){
        if(now<=before)return;
        if(v.phase()==Phase.CAST){
            Art a=v.art();
            if(cross(before,now,a.release)){
                if(a==Art.AZURE)play(SoundEvents.ENDER_DRAGON_FLAP,1.76f,.65f);
                else ArtEffects.trial(Minecraft.getInstance().level,camera.player.getId(),
                    a==Art.SUN?FiveArts.SUN:a==Art.STORM?FiveArts.STORM:FiveArts.WARD,
                    a==Art.WARD?camera.a:camera.b,camera.yaw);
            }
            if(a==Art.WARD)return;
            if(cross(before,now,a.contact-7))chime();
            if(a==Art.STORM&&(cross(before,now,a.contact-32)||cross(before,now,a.contact-16)))
                play(SoundEvents.LIGHTNING_BOLT_IMPACT,1.58f,.52f);
            if(cross(before,now,a.contact)){
                if(a==Art.AZURE)spark("ningshuang",camera.b.add(0,1.47,0));
                play(a==Art.SUN?SoundEvents.FIRECHARGE_USE:SoundEvents.LIGHTNING_BOLT_IMPACT,.88f,.72f);
            }
        }else if(v.phase()==Phase.VOLLEY){
            for(int i=0;i<2;i++){
                int hit=v.impact(i);
                if(cross(before,now,hit-12))play(SoundEvents.BLAZE_SHOOT,1.6f,.38f);
                if(cross(before,now,hit-7))chime();
                if(cross(before,now,hit+CONFIRM)){
                    switch(v.defense(i)){
                        case PARRY -> {
                            play(SoundEvents.SHIELD_BLOCK,1.74f,.94f);
                            play(SoundEvents.AMETHYST_BLOCK_HIT,1.9f,.85f);
                            spark("jinglei",camera.at(.94,0,1.27));
                        }
                        case DODGE -> play(SoundEvents.ENDER_DRAGON_FLAP,1.83f,.83f);
                        default -> {
                            play(SoundEvents.FIRECHARGE_USE,.73f,.78f);
                            spark("fenxin",camera.at(.24,0,1.2));
                        }
                    }
                }
            }
        }else if(v.phase()==Phase.RETURN){
            if(cross(before,now,13))play(SoundEvents.ENDER_DRAGON_FLAP,1.22f,.7f);
            if(cross(before,now,RETURN_HIT)){
                spark("jinglei",camera.b.add(0,1.18,0));
                play(SoundEvents.LIGHTNING_BOLT_IMPACT,.76f,.9f);
            }
        }
    }
    private void chime(){play(SoundEvents.AMETHYST_BLOCK_HIT,1.79f,.96f);}
    void render(RenderLevelStageEvent e,View v,float t){
        float time=camera.player.tickCount+e.getPartialTick().getGameTimeDeltaPartialTick(false);
        DuelArena.draw(e,camera,v,t,time);
        DuelGuardian.draw(e,camera,v,t,time);
        DuelMagic.draw(e,camera,v,t,time);
    }
}
