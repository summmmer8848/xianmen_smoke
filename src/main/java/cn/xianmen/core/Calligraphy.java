package cn.xianmen.core;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** One cached cutout per hall. Only the player's local fonts are used. */
final class Calligraphy {
    private record Entry(String title,ResourceLocation texture){}
    private static final Map<BlockPos,Entry> cache=new HashMap<>();
    private static final int W=432,H=144;
    private static Font face(String title){
        for(String font:new String[]{"华文行楷","STXingkai","方正启功行楷 简","行楷-简","楷体","KaiTi","Serif"}){
            Font f=new Font(font,Font.PLAIN,86);
            if(!f.getFamily(Locale.ROOT).equals("Dialog")&&f.canDisplayUpTo(title)<0)return f;
        }
        return null;
    }
    private static ResourceLocation bake(String title){
        var f=face(title);
        if(f==null||title.isBlank())return null;
        var sheet=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=sheet.createGraphics();
        try{
            // Stepped corners, gold key pattern and a dark lacquered ground.
            g.setPaint(new GradientPaint(0,4,new Color(0x193a38),0,H,new Color(0x100e15)));
            g.fillRect(8,18,W-16,H-36);g.fillRect(18,8,W-36,H-16);
            g.setColor(new Color(0xbb8742));
            g.fillRect(25,11,W-50,2);g.fillRect(25,H-13,W-50,2);
            g.fillRect(11,25,2,H-50);g.fillRect(W-13,25,2,H-50);
            var initial=g.getTransform();
            for(int sx:new int[]{-1,1})for(int sy:new int[]{-1,1}){
                g.setTransform(initial);g.translate(sx<0?W:0,sy<0?H:0);g.scale(sx,sy);
                g.setColor(new Color(0xf3c776));
                for(int i=0;i<4;i++)g.fillRect(8+i*4,20-i*4,5,5);
                g.fillRect(18,19,17,3);g.fillRect(18,19,3,17);
                g.fillRect(26,27,5,5);
            }
            g.setTransform(initial);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
            var outline=f.createGlyphVector(g.getFontRenderContext(),title).getOutline();
            var bounds=outline.getBounds2D();
            double s=Math.min(350/Math.max(bounds.getWidth(),1),86/Math.max(bounds.getHeight(),1));
            g.translate(W*.5,H*.5);g.scale(s,s);g.translate(-bounds.getCenterX(),-bounds.getCenterY());
            g.translate(1/s,2/s);g.setColor(new Color(0x5c2a12));g.fill(outline);
            g.translate(-1/s,-2/s);
            g.setPaint(new GradientPaint(0,(float)bounds.getMinY(),new Color(0xffedb2),0,(float)bounds.getMaxY(),new Color(0xe3a44b)));
            g.fill(outline);
        }finally{g.dispose();}
        NativeImage pixels=new NativeImage(W,H,false);
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            int a=sheet.getRGB(x,y);
            pixels.setPixelRGBA(x,y,(a&0xff00ff00)|((a&255)<<16)|((a>>>16)&255));
        }
        return Minecraft.getInstance().getTextureManager().register("xianmen_inscription",new DynamicTexture(pixels));
    }
    static void clear(){
        var textures=Minecraft.getInstance().getTextureManager();
        for(var e:cache.values())if(e.texture!=null)textures.release(e.texture);
        cache.clear();
    }
    static boolean draw(BlockPos at,String title,PoseStack pose,MultiBufferSource source){
        var e=cache.get(at);
        if(e==null||!title.equals(e.title)){
            if(e!=null&&e.texture!=null)Minecraft.getInstance().getTextureManager().release(e.texture);
            e=new Entry(title,bake(title));cache.put(at,e);
        }
        if(e.texture==null)return false;
        var buf=source.getBuffer(RenderType.text(e.texture));
        var matrix=pose.last().pose();
        buf.addVertex(matrix,-4.5f,1.5f,0).setColor(-1).setUv(0,0).setLight(0xf000f0);
        buf.addVertex(matrix,-4.5f,-1.5f,0).setColor(-1).setUv(0,1).setLight(0xf000f0);
        buf.addVertex(matrix,4.5f,-1.5f,0).setColor(-1).setUv(1,1).setLight(0xf000f0);
        buf.addVertex(matrix,4.5f,1.5f,0).setColor(-1).setUv(1,0).setLight(0xf000f0);
        return true;
    }
}
