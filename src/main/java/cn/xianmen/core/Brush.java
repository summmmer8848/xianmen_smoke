package cn.xianmen.core;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import cn.xianmen.cultivation.Lineage;

public final class Brush {
    private Brush(){}
    private static final ResourceLocation TITLE=ResourceLocation.parse("xianmen:title");
    private static final ResourceLocation SUBTITLE=ResourceLocation.parse("xianmen:subtitle");

    public static Component title(String text){return title(Component.literal(text));}
    public static Component subtitle(String text){return subtitle(Component.literal(text));}
    public static Component title(Component text){return styled(text,TITLE);}
    public static Component subtitle(Component text){return styled(text,SUBTITLE);}
    private static Component styled(Component text,ResourceLocation id){
        // Keep explicit fonts (including icon glyphs) and never mutate a shared translation.
        if(text==null||!Style.DEFAULT_FONT.equals(text.getStyle().getFont()))return text;
        return text.copy().withStyle(style->style.withFont(id));
    }
    public static void ink(GuiGraphics g,Font font,Component t,int x,int y,int color,float ratio,int align){
        g.pose().pushPose();
        g.pose().translate(x,y+4*(1-ratio),0);
        g.pose().scale(ratio,ratio,1);
        g.drawString(font,t,-align*font.width(t)/2,0,color,false);
        g.pose().popPose();
    }
    // Size the paper independently from its ink. Anchors are in the paper's coordinates.
    public static void ink(GuiGraphics g,Font font,String t,int x,int y,int color,float ratio,int align){
        g.pose().pushPose();
        g.pose().translate(x,y+4*(1-ratio),0);
        g.pose().scale(ratio,ratio,1);
        g.drawString(font,t,-align*font.width(t)/2,0,color,false);
        g.pose().popPose();
    }
    public static void art(GuiGraphics g,String name,int x,int y,int w,int h){
        tile(g,name,x,y,w,h,0,0,1,1);
    }
    public static void tile(GuiGraphics g,String name,int x,int y,int w,int h,int col,int row,int columns,int rows){
        var id=ResourceLocation.fromNamespaceAndPath("xianmen","textures/gui/qingzhu/"+name+".png");
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blit(id,x,y,w,h,(float)col,(float)row,1,1,columns,rows);
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }
    public static void lake(GuiGraphics g,int width,int height){
        art(g,"lake",0,0,width,height);
    }
    private static final String[] FIELDS={"阵营","炼丹","炼器","体质","灵根"};
    public static String traits(GuiGraphics g,Font f,Lineage data,int x,int y,int step,int mx,int my,float ratio){
        String tip="";
        for(int j=0;j<FIELDS.length;j++){
            int a=x+j*step;
            boolean on=mx>=a&&mx<a+step-2&&my>=y&&my<y+18;
            g.fill(a,y,a+step-2,y+18,on?0xff235950:0xffe0ebe4);
            g.fill(a+4,y+17,a+step-6,y+18,on?0xffdaa955:0xff90aba1);
            ink(g,f,FIELDS[j],a+(step-2)/2,y+5,on?0xffffedbd:0xff225f58,ratio,1);
            if(on)tip=data.detail(j);
        }
        return tip;
    }
    public static void tooltip(GuiGraphics g,Font f,String tip,int x,int y){
        if(!tip.isEmpty())g.renderComponentTooltip(f,tip.lines().map(s->(Component)Component.literal(s)).toList(),x,y);
    }
}
