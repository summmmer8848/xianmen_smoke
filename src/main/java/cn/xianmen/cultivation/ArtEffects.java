package cn.xianmen.cultivation;

import com.lowdragmc.photon.client.fx.BlockEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.fx.FXRuntime;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Client-only. Asset lookup and NBT decoding are delegated to Photon's reload-aware cache. */
final class ArtEffects {
    private record Playing(ClientLevel level,int caster,int index,Vec3 at,long born,long expires,FXRuntime runtime,boolean trial){}
    private static final ArrayDeque<Playing> LIVE=new ArrayDeque<>();
    private static final Set<ResourceLocation> WARNED=new HashSet<>();
    static void play(ClientLevel level,int index,CompoundTag msg) {play(level,index,msg,false);}
    static void trial(ClientLevel level,int caster,int art,Vec3 at,float yaw){
        var data=new CompoundTag();
        data.putString("world",level.dimension().location().toString());
        data.putInt("caster",caster);data.putFloat("yaw",yaw);
        data.putDouble("tx",at.x);data.putDouble("ty",at.y);data.putDouble("tz",at.z);
        play(level,FiveArts.FIRST+art,data,true);
    }
    static void endTrial(){
        LIVE.removeIf(effect->{
            if(!effect.trial)return false;
            if(!effect.runtime.isDestroyed())effect.runtime.destroy(true);
            return true;
        });
    }
    private static void play(ClientLevel level,int index,CompoundTag msg,boolean trial) {
        if(!level.dimension().location().toString().equals(msg.getString("world")))return;
        var at=new Vec3(msg.getDouble("tx"),msg.getDouble("ty"),msg.getDouble("tz"));
        if(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(at)>64*64)return;
        var key=ResourceLocation.fromNamespaceAndPath("xianmen","arts/"+FiveArts.KEYS.get(index-FiveArts.FIRST));
        var fx=FXHelper.getFX(key);
        if(fx==null){
            if(WARNED.add(key))com.mojang.logging.LogUtils.getLogger().warn("Missing Photon art {}",key);
            return;
        }
        int caster=msg.getInt("caster");
        boolean field=SpellPort.ALL[index].friendRange()>0;
        if(field)LIVE.removeIf(old->{
            if(old.caster!=caster||old.index!=index||old.trial!=trial)return false;
            old.runtime.destroy(true);return true;
        });
        while(LIVE.size()>=24)LIVE.removeFirst().runtime.destroy(true);
        var block=BlockPos.containing(at);
        var exec=new BlockEffectExecutor(fx,level,block);
        exec.setCheckState(false);exec.setAllowMulti(true);
        exec.setOffset(at.subtract(Vec3.atCenterOf(block)).add(0,.02,0).toVector3f());
        exec.setRotation(new Quaternionf().rotationY((float)Math.toRadians(-msg.getFloat("yaw"))));
        exec.start();
        var runtime=exec.getRuntime();
        if(runtime!=null)LIVE.add(new Playing(level,caster,index,at,level.getGameTime(),level.getGameTime()+SpellPort.ALL[index].duration()+4,runtime,trial));
    }
    static void render(RenderLevelStageEvent event){
        if(LIVE.isEmpty())return;
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var effect:LIVE){
            int art=effect.index-FiveArts.FIRST;
            if(effect.level==level&&(art==FiveArts.SUN||art==FiveArts.STORM))
                GrandSky.render(event,effect.at,art==FiveArts.SUN,level.getGameTime()-effect.born+partial);
        }
    }
    static void tick(){
        if(LIVE.isEmpty())return;
        var level=Minecraft.getInstance().level;
        LIVE.removeIf(old->{
            if(old.runtime.isDestroyed()||!old.runtime.isAlive())return true;
            var caster=level==old.level?level.getEntity(old.caster):null;
            if(caster!=null&&caster.isAlive()&&level.getGameTime()<old.expires)return false;
            old.runtime.destroy(true);return true;
        });
    }
    static void clear(){
        for(var old:LIVE)if(!old.runtime.isDestroyed())old.runtime.destroy(true);
        LIVE.clear();WARNED.clear();
    }
}
