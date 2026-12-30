package cn.xianmen.cultivation;

import java.util.*;
import com.kltyton.lumenfx.api.client.EffectHandle;
import com.kltyton.lumenfx.api.client.VfxEffects;
import dev.particlefxlib.api.client.Particles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import static cn.xianmen.cultivation.ElementCast.*;

final class ElementFx {
    private static final SequencedMap<Integer,ElementFx> ACTIVE=new LinkedHashMap<>();
    private final ClientLevel level;
    private final int id;
    private final Vec3 from,tip,to;
    private final double height;
    private final boolean impact;
    private int age;
    private EffectHandle handle;

    private ElementFx(ClientLevel level,CompoundTag tag,ElementFx old){
        this.level=level;
        id=tag.getInt("spell");
        impact=tag.getInt("phase")==IMPACT;
        Vec3 source=new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"));
        // Keep the launch grip through impact, even if the caster has turned.
        from=impact&&old!=null&&old.level==level&&old.id==id?old.from:
                CastMotion.origin(tag.getInt("elementFx"),id,source);
        tip=new Vec3(tag.getDouble("tx"),tag.getDouble("ty"),tag.getDouble("tz"));
        to=tip.add(0,-tag.getDouble("drop"),0);
        height=tag.getDouble("height");
    }
    static void receive(CompoundTag tag){
        var level=Minecraft.getInstance().level;
        if(level==null||!level.dimension().location().toString().equals(tag.getString("world")))return;
        int caster=tag.getInt("elementFx"),phase=tag.getInt("phase");
        if(!handles(tag.getInt("spell")))return;
        var fx=new ElementFx(level,tag,ACTIVE.get(caster));
        if(phase==PIERCE){fx.motes(5);return;}
        var old=ACTIVE.remove(caster);
        if(old!=null)old.close();
        if(phase==CANCEL)return;
        if(phase==MISS){fx.motes(4);return;}
        if(ACTIVE.size()>=24)ACTIVE.pollFirstEntry().getValue().close();
        ACTIVE.put(caster,fx);
        if(!fx.impact)return;
        fx.motes(fx.id==FIRE?22:14);
        Particles.orb().color(fx.id==FIRE?0xff8216:fx.id==ICE?0xaaf4ff:0xd489ff)
            .size(.68f).life(5).sizeOverLife(1,.15f).opacityOverLife(.86f,0).spawn(fx.to);
        String name=switch(fx.id){case FIRE->"fenxin";case ICE->"ningshuang";default->"jinglei";};
        var key=ResourceLocation.fromNamespaceAndPath("xianmen",name);
        if(VfxEffects.hasEffect(key))fx.handle=VfxEffects.spawn(level,key,fx.to,31L*caster+fx.id);
    }
    private void motes(int count){
        int color=id==FIRE?0xffb336:id==ICE?0x84efff:0xcb87ff;
        var orb=Particles.orb().color(color).size(id==FIRE?.09f:.07f).friction(.89f)
            .life(count<=5?5:id==FIRE?17:10).opacityOverLife(1,0).sizeOverLife(1,.2f);
        for(int i=0;i<count;i++){
            Vec3 radial=ElementMesh.radial(i*2.4);
            double rise=id==STORM?.03:.09+.035*(i%6);
            orb.velocity(radial.scale(.09+.047*(i%5)).add(0,rise,0)).spawn(to);
        }
    }
    private void close(){if(handle!=null)handle.close();}
    static void clear(){
        ACTIVE.values().forEach(ElementFx::close);
        ACTIVE.clear();
    }
    static void tick(ClientTickEvent.Post event){
        var level=Minecraft.getInstance().level;
        if(level==null){clear();return;}
        if(Minecraft.getInstance().isPaused())return;
        ACTIVE.entrySet().removeIf(entry->{
            var fx=entry.getValue();
            var caster=level.getEntity(entry.getKey());
            if(fx.level==level&&caster!=null&&caster.isAlive()&&++fx.age<(fx.impact?24:20))return false;
            fx.close();
            return true;
        });
    }
    static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||ACTIVE.isEmpty())return;
        var mc=Minecraft.getInstance();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var mesh=new ElementMesh(buffers.getBuffer(type),event.getPoseStack().last().pose(),event.getCamera().getPosition());
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var fx:ACTIVE.values()){
            if(fx.level!=mc.level)continue;
            double t=fx.age+partial;
            if(fx.id==STORM)mesh.storm(fx.to,t,fx.impact,fx.height);
            else{
                if(!fx.impact||t<5)mesh.stream(fx.from,fx.tip,fx.id,t,fx.impact);
                if(fx.impact&&fx.id==FIRE)mesh.lotus(fx.to,t);
                if(fx.impact&&fx.id==ICE)mesh.frost(fx.to,t);
            }
        }
        buffers.endBatch(type);
    }
}
