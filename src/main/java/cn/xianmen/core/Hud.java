package cn.xianmen.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import static net.neoforged.neoforge.client.gui.VanillaGuiLayers.*;

public final class Hud {
    public static int mana,cap;
    public static String realm="";
    static int flags;
    static final int PAPER=0xfffbf5dc,GOLD=0xffedc37c,INK=0xd5183337;
    static final String[] steps={"掌门落款","初辟灵田","播下青露种","采收青露草","首批入库","修缮弟子舍","招募春禾","首份工单","连续两批","招募陆砚","小有名气","照见灵根","借物静修","丹火初成","开炉铸器"};
    static final String[] notes={"右键掌门印取名","持青玉灵锄右键泥土","持种子右键灵田","开白花后右键采收","持青露草右键大殿仓箱","补齐两块屋顶，屋内安床","与春禾交谈，选门下","派春禾照料一批灵田","派工连续两批","备两床和一份粮，经营招募","交货五批，仓备十二枚雪花钱","右键大殿测灵碑","按J借物静修，满10修为查看突破条件","在炼丹核心炼成丹药","在炼器核心铸成灵器"};
    static void reset(){flags=mana=cap=0;realm="";}
    static void layer(RenderGuiLayerEvent.Pre e){
        var mc=Minecraft.getInstance();var p=mc.player;var id=e.getName();
        if(p==null||p.isSpectator()||mc.options.hideGui)return;
        if(id.equals(PLAYER_HEALTH)||id.equals(FOOD_LEVEL)||id.equals(EXPERIENCE_BAR)||id.equals(EXPERIENCE_LEVEL)||id.equals(ARMOR_LEVEL))e.setCanceled(true);
        if(!id.equals(HOTBAR))return;
        e.setCanceled(true);
        if(mc.screen!=null&&!(mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen)&&!cn.xianmen.cultivation.Folio.wheeling())return;
        var g=e.getGuiGraphics();int x=g.guiWidth()/2-94,y=g.guiHeight()-24;
        for(int j=0;j<9;j++){
            var stack=p.getInventory().getItem(j);int a=x+21*j;
            boolean active=p.getInventory().selected==j;
            g.pose().pushPose();g.pose().translate(a+10,y+10,0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(45));
            g.fill(-8,-8,8,8,active?0xdd925138:0xc21b3731);
            g.renderOutline(-8,-8,16,16,active?GOLD:0xaeb4a075);
            if(active)g.renderOutline(-10,-10,20,20,GOLD);
            g.pose().popPose();
            if(!stack.isEmpty()){g.renderItem(stack,a+2,y+2);g.renderItemDecorations(mc.font,stack,a+2,y+2);}
        }
        var off=p.getOffhandItem();
        if(!off.isEmpty()){
            g.fill(x-27,y,x-6,y+21,INK);g.renderOutline(x-27,y,21,21,GOLD);
            g.renderItem(off,x-25,y+2);g.renderItemDecorations(mc.font,off,x-25,y+2);
        }
        if(!p.isCreative()&&p.getJumpRidingScale()==0){
            int food=p.getFoodData().getFoodLevel();
            g.fill(x,y-11,x+189,y-3,0x5a122524);
            g.fill(x+2,y-9,x+80,y-7,0xff405852);g.fill(x+2,y-9,x+2+(int)(78*p.experienceProgress),y-7,0xff84d7ad);
            g.fill(x+109,y-9,x+187,y-7,0xff654c38);g.fill(x+187-78*food/20,y-9,x+187,y-7,GOLD);
            String level=""+p.experienceLevel;g.drawString(mc.font,level,x+94-mc.font.width(level)/2,y-11,PAPER,true);
            g.drawString(mc.font,"阅",x-10,y-11,0xffa5ebc5,true);g.drawString(mc.font,"饱",x+191,y-11,GOLD,true);
        }
    }
    static void render(GuiGraphics g,Minecraft mc,String task){
        var p=mc.player;var f=mc.font;
        float zoom=Math.clamp(g.guiWidth()/790f,.66f,1.15f);
        g.pose().pushPose();g.pose().scale(zoom,zoom,1);
        int hp=(int)Math.ceil(p.getHealth()),max=(int)Math.ceil(p.getMaxHealth());
        for(int i=0;i<32;i++){
            int a=184*(32-i)/32;
            g.fillGradient(i*6,0,i*6+6,71,(a<<24)|0x091e1c,0x00091e1c);
        }
        String title=p.getGameProfile().getName();
        Brush.ink(g,f,Brush.subtitle(title),13,9,PAPER,Math.min(1,55f/Math.max(1,f.width(Brush.subtitle(title)))),0);
        Brush.ink(g,f,realm,73,9,GOLD,Math.min(.87f,46f/Math.max(1,f.width(realm))),0);
        String armor="甲 "+p.getArmorValue()+(p.getAbsorptionAmount()>0?"  护 +"+(int)p.getAbsorptionAmount():"");
        g.drawString(f,armor,125,9,PAPER,true);
        for(int j=0;j<2;j++){
            int y=25+13*j,n=j==0?hp:mana,m=j==0?max:cap,fill=m<=0?0:Math.clamp(Math.round(77f*n/m),0,77);
            int col=j==0?0xffef8365:0xff82ddbd;
            g.drawString(f,j==0?"命":"灵",13,y,col,true);
            g.fill(26,y+2,104,y+6,0xbe384742);
            if(fill>0){
                g.fill(26,y+2,26+fill,y+5,col);
                g.fill(25+fill,y+1,27+fill,y+6,0xffffe6ad);
            }
            String value=n+" / "+m;
            g.drawString(f,value,Math.max(109,150-f.width(value)),y,PAPER,true);
        }
        if(!task.isEmpty()){
            int id=0;while(id<steps.length&&(flags&(1<<id))!=0)id++;
            String titleText=id<steps.length?steps[id]:"诸事已毕";
            g.fill(0,53,127,70,0x99142724);g.fill(8,58,9,66,GOLD);
            g.drawString(f,Brush.subtitle(titleText),14,58,PAPER,true);
            g.drawString(f,"[H]",102,58,GOLD,true);
            String note=id<steps.length?notes[id]:"今日无事，且听松风";
            if(id>=5&&id<=10&&f.width(task)<125)note=task;
            float noteSize=Math.min(.86f,142f/Math.max(1,f.width(note)));
            g.fillGradient(0,70,Math.round(f.width(note)*noteSize)+21,86,0x99142724,0x88142724);
            Brush.ink(g,f,note,13,73,PAPER,noteSize,0);
        }
        g.pose().popPose();
    }
}
