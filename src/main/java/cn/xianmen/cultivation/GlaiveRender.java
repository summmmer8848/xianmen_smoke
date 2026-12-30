package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Render the existing stack and case mesh in one coordinate system, in either view. */
final class GlaiveRender {
    private static ResourceLocation tex(String name){
        return ResourceLocation.fromNamespaceAndPath("xianmen","textures/glaive/source/source_"+name+".png");
    }
    private static final RenderType RIBBON=RenderType.entityTranslucent(tex("trail_alpha"));
    private static final RenderType ARC=RenderType.entityTranslucent(tex("slash03"));
    private static final RenderType CHARGE=RenderType.eyes(tex("a026"));

    static void draw(AbstractClientPlayer player,ItemStack item,int stage,float age,GlaiveRig.Blade blade,
                     int side,boolean slim,boolean first,PoseStack stack,MultiBufferSource out,int light){
        stack.pushPose();
        Vec3 g=blade.grip();
        stack.translate(g.x,g.y,g.z);
        stack.mulPose(blade.rotation());
        float size=(float)(blade.scale()*16);
        stack.scale(size,size,size);
        stack.translate(0,(8-blade.gripY())/16,0);
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player,item,ItemDisplayContext.NONE,
                false,stack,out,light);
        stack.popPose();

        var clip=GlaiveSequence.clip(stage);
        float frame=clip.frame(age);
        if(frame<GlaiveSequence.TRAIL)return;
        float opacity=first?.86f:1;
        var pose=stack.last();
        // Replay a short section of the actual curve. No FPS-dependent world-space history.
        GlaiveRig.Blade prev=blade;
        VertexConsumer ribbon=out.getBuffer(RIBBON);
        int steps=first?16:12;
        for(int i=1;i<=steps;i++){
            float past=age-i*(first?.17f:.24f);
            if(past<0)break;
            var b=GlaiveRig.sample(clip.frame(past),side,slim).blade();
            if(first)b=b.firstPerson(side,GlaiveRig.supportWeight(clip.frame(past)));
            float u=(i-1f)/steps,v=i/(float)steps;
            vertex(pose,ribbon,prev.base(),u,1,opacity*(1-u));
            vertex(pose,ribbon,prev.tip(),u,0,opacity*(1-u));
            vertex(pose,ribbon,b.tip(),v,0,opacity*(1-v));
            vertex(pose,ribbon,b.base(),v,1,opacity*(1-v));
            prev=b;
        }
        if(stage==4&&frame>=GlaiveSequence.CHARGE&&frame<clip.flash()){
            float f=(frame-GlaiveSequence.CHARGE)/(clip.flash()-GlaiveSequence.CHARGE);
            mesh(pose,out.getBuffer(CHARGE),blade,2,opacity*.58f*(float)Math.sin(f*Math.PI));
        }
        if(frame>=clip.flash()){
            float fade=1-(age-clip.hit()+(stage<=2?1:stage==4?4:0))/(stage==4?7f:4.5f);
            if(fade>0)mesh(pose,out.getBuffer(ARC),blade,stage==4?1:0,opacity*fade*(first?.60f:1));
        }
    }
    private static void mesh(PoseStack.Pose pose,VertexConsumer out,GlaiveRig.Blade b,int id,float alpha){
        float[] data=GlaiveRig.MESHES[id];
        Vec3 y=b.axis(),x=b.across(),z=x.cross(y);
        // FBX discs lie in XY. Fit the outer radius to the real blade instead of the UE world origin.
        double unit=b.scale()*(31.475-b.gripY())/25.475*(id==2?.33:id==1?.365:.455);
        x=x.scale(unit); y=y.scale(unit);z=z.scale(unit);
        for(int i=0;i<data.length;i+=15){
            for(int k=0;k<4;k++){
                int j=i+Math.min(k,2)*5; // quad streams use a repeated last vertex per triangle
                Vec3 v=b.grip().add(x.scale(data[j])).add(y.scale(data[j+1])).add(z.scale(data[j+2]));
                vertex(pose,out,v,data[j+3],data[j+4],alpha);
            }
        }
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer out,Vec3 point,float u,float v,float alpha){
        out.addVertex(pose.pose(),(float)point.x,(float)point.y,(float)point.z)
                .setColor(255,255,255,Math.clamp((int)(255*alpha),0,255))
                .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0);
    }
}
