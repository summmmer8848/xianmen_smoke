package cn.xianmen.sect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.RenderItemInFrameEvent;

/** Only our marked, upward-facing desk displays use these miniature block materials. */
final class DeskArt {
    private final RenderItemInFrameEvent event;
    private final PoseStack pose;
    private DeskArt(RenderItemInFrameEvent e){event=e;pose=e.getPoseStack();}
    static void render(RenderItemInFrameEvent e){
        var frame=e.getItemFrameEntity();
        if(!frame.isInvisible()||frame.getDirection()!=Direction.UP)return;
        var item=e.getItemStack();
        var mark=item.get(DataComponents.CUSTOM_MODEL_DATA);
        if(mark==null||mark.value()!=816794)return;
        var art=new DeskArt(e);
        e.setCanceled(true);
        art.pose.pushPose();
        art.pose.mulPose(Axis.XP.rotationDegrees(180));
        art.pose.translate(0,0,.006f);
        art.pose.scale(1/32f,1/32f,1/32f);
        if(item.is(Items.WRITABLE_BOOK))art.book();
        else art.scroll();
        art.pose.popPose();
    }
    private void part(Block block,float x,float y,float z,float w,float d,float h){
        pose.pushPose();
        pose.translate(x-w/2,y-d/2,z);
        pose.scale(w,d,h);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,
            event.getMultiBufferSource(),event.getPackedLight(),OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    private void book(){
        pose.mulPose(Axis.ZP.rotationDegrees(-11));
        part(Blocks.BLUE_TERRACOTTA,0,0,0,24,17,1);
        part(Blocks.DARK_OAK_PLANKS,0,0,1,1,17,1);
        for(int s:new int[]{-1,1}){
            pose.pushPose();
            pose.translate(0,0,1);
            pose.mulPose(Axis.YP.rotationDegrees(-s*7));
            part(Blocks.SMOOTH_SANDSTONE,5.6f*s,0,0,10.8f,16,1.6f);
            for(int i=0;i<4;i++)part(Blocks.GRAY_TERRACOTTA,s*(2+i*2),i%2,1.61f,.32f,10-i%2*2,.08f);
            pose.popPose();
        }
        part(Blocks.RED_WOOL,0,-6,2,.7f,9,.25f);
    }
    private void scroll(){
        pose.mulPose(Axis.ZP.rotationDegrees(14));
        part(Blocks.SMOOTH_SANDSTONE,0,0,0,16,19,.45f);
        for(int s:new int[]{-1,1}){
            part(Blocks.DARK_OAK_PLANKS,s*8,0,.5f,1.6f,23,1.6f);
            part(Blocks.BIRCH_PLANKS,s*8,0,0,3,19,3);
            for(int t:new int[]{-1,1})part(Blocks.GOLD_BLOCK,s*8,t*10,0,2,1,2);
        }
        for(int i=0;i<5;i++)part(Blocks.BROWN_TERRACOTTA,4-i*2,2-i%2,.45f,.36f,10+i%2*2,.1f);
        part(Blocks.RED_CONCRETE,-4,-6,.45f,2,2,.1f);
    }
}
