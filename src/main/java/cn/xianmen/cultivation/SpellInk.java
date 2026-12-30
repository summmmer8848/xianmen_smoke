package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The six rows in an authorized spell atlas are separate glyphs, not film frames. */
final class SpellInk {
    private record Cast(int index,ClientLevel level,Entity caster,long born,Vec3 from,Vec3 to,Vec3[] trail){}
    private static Vec3 center(Entity caster,float partial){
        return caster.getPosition(partial).add(0,caster.getBbHeight()*.5,0);
    }
    private static final ArrayDeque<Cast> ACTIVE=new ArrayDeque<>();
    private static final ResourceLocation[] ICONS=paths("icon"),ATLAS=paths("atlas");
    private static ResourceLocation[] paths(String part){
        return Arrays.stream(SpellPort.ALL).map(s->ResourceLocation.fromNamespaceAndPath(
            "xianmen","textures/dao/"+part+"/"+s.path()+".png")).toArray(ResourceLocation[]::new);
    }
    // The original atlas indices are stable. The five imported entries use unused matching glyphs.
    private static final List<ResourceLocation> ART_ICONS=List.of("148","116","107","149","084").stream()
        .map(id->ResourceLocation.fromNamespaceAndPath("xianmen","textures/dao/icon/shufa_"+id+".png")).toList();
    static ResourceLocation icon(int index){
        return FiveArts.handles(index)?ART_ICONS.get(index-FiveArts.FIRST):ICONS[index];
    }
    static void add(CompoundTag msg){
        var world=Minecraft.getInstance().level;
        int index=msg.getInt("castFx");
        if(index<0||index>=ATLAS.length||world==null)return;
        if(FiveArts.handles(index)){ArtEffects.play(world,index,msg);return;}
        Vec3 from=new Vec3(msg.getDouble("x"),msg.getDouble("y"),msg.getDouble("z"));
        var caster=msg.contains("caster",3)?world.getEntity(msg.getInt("caster")):null;
        Vec3[] trail=null;
        if(SpellPort.ALL[index].shape().equals("STEP")){
            if(caster==null)return;
            trail=new Vec3[7];
            trail[0]=center(caster,1);
        }else if(caster instanceof AbstractClientPlayer p)
            from=SwordPath.finger(p.getEyePosition(),p.getViewVector(1),SwordPath.right(p.getViewYRot(1)),
                    p.getMainArm()==HumanoidArm.RIGHT?1:-1);
        if(ACTIVE.size()>=32)ACTIVE.removeFirst();
        ACTIVE.add(new Cast(index,world,caster,world.getGameTime(),from,
            new Vec3(msg.getDouble("tx"),msg.getDouble("ty"),msg.getDouble("tz")),trail));
    }
    static void clear(){ACTIVE.clear();ArtEffects.clear();}
    static void tick(){
        ArtEffects.tick();
        if(ACTIVE.isEmpty())return;
        var level=Minecraft.getInstance().level;
        if(level==null){clear();return;}
        long now=level.getGameTime();
        ACTIVE.removeIf(c->c.level!=level||now<c.born||now-c.born>=18
                ||c.caster!=null&&(!c.caster.isAlive()||level.getEntity(c.caster.getId())!=c.caster));
        if(Minecraft.getInstance().isPaused())return;
        for(var cast:ACTIVE){
            var trail=cast.trail;
            if(trail==null)continue;
            Vec3 at=center(cast.caster,1);
            // A teleport must not leave a streak between unrelated positions.
            if(at.distanceToSqr(trail[0])>36)Arrays.fill(trail,null);
            else System.arraycopy(trail,0,trail,1,trail.length-1);
            trail[0]=at;
        }
    }
    static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        ArtEffects.render(event);
        if(ACTIVE.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null){ACTIVE.clear();return;}
        var buffers=mc.renderBuffers().bufferSource();
        long now=mc.level.getGameTime();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera=event.getCamera();
        for(var cast:ACTIVE){
            if(cast.level!=mc.level||now<cast.born||now-cast.born>=18)continue;
            var spell=SpellPort.ALL[cast.index];
            if(cast.index>=SpellPort.FIRST)continue;
            float t=(now-cast.born+partial)/18f;
            float f=Math.min(1,t*2.5f);
            String shape=spell.shape();
            boolean firstPerson=camera.getEntity()==cast.caster&&!camera.isDetached();
            // HYBRID also uses WARD, and some BUFFs place a fixed FIELD.
            boolean follow=cast.caster!=null&&!firstPerson&&switch(shape){
                case "WARD" -> spell.mode().equals("BUFF");
                case "RESTORE" -> spell.mode().equals("HEAL")||spell.mode().equals("CLEANSE");
                case "STEP" -> true;
                default -> false;
            };
            assert !follow||!spell.mode().equals("HYBRID")&&!shape.equals("FIELD");
            Vec3 dst=follow?center(cast.caster,partial):cast.to;
            var type=RenderType.entityTranslucent(ATLAS[cast.index]);
            var out=buffers.getBuffer(type);
            float fade=Math.min(1,(1-t)*2);
            switch(shape){
                case "WARD","RESTORE" -> {
                    for(int j=0;j<4;j++){
                        double a=j*Math.PI/2+t*4;
                        glyph(event,out,dst.add(Math.sin(a),t*.85-.5,Math.cos(a)),.67f,shape.equals("WARD")?3:0,t*60,fade,false);
                    }
                }
                case "FIELD" -> glyph(event,out,dst.add(0,.12,0),Math.max(1,(float)spell.radius())*f,3,t*90,fade,true);
                case "STEP" -> {
                    if(firstPerson){
                        for(int i=0;i<6;i++)
                            glyph(event,out,cast.from.lerp(cast.to,i/6.),.56f,4,t*180,fade*(1-i/7f),false);
                        break;
                    }
                    assert cast.trail!=null&&cast.trail[0]!=null;
                    Vec3 previous=null;
                    for(int i=0;i<cast.trail.length-1&&cast.trail[i+1]!=null;i++){
                        Vec3 at=cast.trail[i+1].lerp(cast.trail[i],partial);
                        if(previous!=null&&at.distanceToSqr(previous)<.04)continue;
                        glyph(event,out,at,.56f,4,t*180,fade*(1-i/7f),false);
                        previous=at;
                    }
                }
                case "FALL" -> glyph(event,out,dst.add(0,9*(1-f),0),1.6f,1,-90,fade,false);
                default -> {
                    var a=cast.from.lerp(dst,f);
                    // Grow clear of the near hand before showing the full-size glyph.
                    float size=(shape.equals("SLASH")?1.45f:.85f)*Math.min(1,.16f+f*4);
                    if(f<1)glyph(event,out,a,size,1,shape.equals("SLASH")?t*180:0,fade,false);
                }
            }
            if(t>=.36f)glyph(event,out,dst,shape.equals("BURST")?2.4f:1.15f,2,t*45,fade,false);
            buffers.endBatch(type);
        }
    }
    private static void glyph(RenderLevelStageEvent event,VertexConsumer out,Vec3 at,float size,int row,float spin,float alpha,boolean ground){
        var pose=event.getPoseStack();
        var rel=at.subtract(event.getCamera().getPosition());
        pose.pushPose();pose.translate(rel.x,rel.y,rel.z);
        if(ground)pose.mulPose(Axis.XP.rotationDegrees(-90));
        else pose.mulPose(event.getCamera().rotation());
        pose.mulPose(Axis.ZP.rotationDegrees(spin));
        for(int i=0;i<4;i++){
            int x=i==1||i==2?1:0,y=i>=2?1:0;
            out.addVertex(pose.last().pose(),(2*x-1)*size,(2*y-1)*size,0).setColor(255,255,255,(int)(alpha*245))
                .setUv(x,(row+1-y)/6f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose.last(),0,0,1);
        }
        pose.popPose();
    }
}
