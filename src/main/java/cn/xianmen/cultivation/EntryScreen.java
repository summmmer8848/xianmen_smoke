package cn.xianmen.cultivation;

import cn.xianmen.core.Brush;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.math.BigDecimal;

/** A choice is only complete after the server sends an updated snapshot. */
final class EntryScreen extends Screen {
    private static final int W=656,H=368,TOP=82,CARD_H=180;
    private static final int GOLD=0xffe5c588,PALE=0xfffff4d4,JADE=0xffb4ddcf,MUTE=0xff8aa99e;
    private final CompoundTag d;
    private final boolean legacy;
    private final int count,cardWidth,gap,revision;
    private int selected;
    private boolean busy;
    private float ox,oy,scale;
    private String tip;
    private boolean pointerMoved;
    private int originX=-1,originY;
    EntryScreen(CompoundTag data){
        super(Brush.title(data.getBoolean("rebirthPending")?"轮回传承":"先天命格"));
        d=data;
        legacy=d.getBoolean("rebirthPending");
        count=legacy?3:Entries.count(d);
        cardWidth=142;gap=17;
        selected=legacy?0:Math.clamp(d.getInt("entryLock")-1,-1,2);
        revision=d.getInt("entryRevision");
    }
    boolean refresh(CompoundTag next){
        if(next.getInt("entryRevision")!=revision)return false;
        busy=false;
        return true;
    }
    @Override protected void init(){
        scale=Math.min((float)width/W,(float)height/H);
        ox=(width-W*scale)/2;oy=(height-H*scale)/2;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean shouldCloseOnEsc(){return false;}
    private int start(int i){return (W-count*cardWidth-(count-1)*gap)/2+i*(cardWidth+gap);}
    private boolean over(double x,double y,int a,int b,int w,int h){return x>=a&&x<a+w&&y>=b&&y<b+h;}
    private int confirmX(){return legacy?250:330;}
    private void submit(boolean reroll){
        if(busy||reroll&&(legacy||d.getInt("entryRandomLeft")<=0))return;
        busy=true;
        Channel.request(reroll?Channel.REROLL+1+selected:legacy?Channel.INHERIT+selected:Channel.CHOOSE,revision);
    }
    private boolean canLock(){return !legacy&&d.getInt("entryRandomLeft")>0;}
    private void select(int i){
        if(legacy)selected=i;
        else if(canLock())selected=selected==i?-1:i;
    }
    @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
        if(button!=0||busy)return false;
        double x=(mouseX-ox)/scale,y=(mouseY-oy)/scale;
        for(int i=0;i<count;i++)if(over(x,y,start(i),TOP-(i==selected?8:0),cardWidth,CARD_H)){
            select(i);return true;
        }
        if(over(x,y,confirmX(),301,156,36)){submit(false);return true;}
        if(!legacy&&over(x,y,170,301,156,36)){submit(true);return true;}
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){minecraft.setScreen(new PauseScreen(true));return true;}
        if(busy)return true;
        if(key>=GLFW.GLFW_KEY_1&&key<GLFW.GLFW_KEY_1+count)select(key-GLFW.GLFW_KEY_1);
        else if((legacy||canLock())&&key==GLFW.GLFW_KEY_LEFT)selected=selected<0?2:(selected+count-1)%count;
        else if((legacy||canLock())&&key==GLFW.GLFW_KEY_RIGHT)selected=(selected+1)%count;
        else if(key==GLFW.GLFW_KEY_R)submit(true);
        else if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER)submit(false);
        else return super.keyPressed(key,scan,mods);
        return true;
    }
    private void label(GuiGraphics g,Component text,int cx,int cy,int width,float size,int color){
        int len=Math.max(1,font.width(text));
        float ratio=Math.min(size/9f,(float)width/len);
        g.pose().pushPose();
        g.pose().translate(cx-len*ratio*.5,cy-4.25*ratio,0);
        g.pose().scale(ratio,ratio,1);
        g.drawString(font,text,0,0,color,false);
        g.pose().popPose();
    }
    private void plain(GuiGraphics g,String s,int x,int y,int width,float size,int color){
        label(g,Component.literal(s),x,y,width,size,color);
    }
    private void button(GuiGraphics g,int x,String s,boolean primary,boolean hot,boolean enabled){
        enabled&=!busy;
        g.fill(x,308,x+156,333,enabled&&primary?(hot?0xffc46140:0xffaa3927):hot&&enabled?0x402e6257:0x18000000);
        label(g,Brush.subtitle(s),x+78,319,135,12,!enabled?MUTE:primary?PALE:JADE);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta){
        double mx=(mouseX-ox)/scale,my=(mouseY-oy)/scale;
        tip="";
        Brush.lake(g,width,height);
        g.fillGradient(0,0,width,height,0xf1131c1c,0xf5192c2a);
        g.pose().pushPose();
        g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        Brush.art(g,"seal",26,15,16,16);
        label(g,Brush.subtitle(legacy?"轮回传承":"先天命格"),68,23,48,11,PALE);
        label(g,Brush.title(legacy?"选择一项传承":"抽取先天词条"),W/2,32,176,14,PALE);
        String instruction=legacy?"保留当前境界，已学书目和装配位置不变":
            "确认后同时获得三个词条，重抽时可锁定一个。";
        plain(g,instruction,W/2,57,590,9,JADE);
        // Opening the screen centers the cursor on a card. Wait for intentional movement.
        if(originX<0){originX=mouseX;originY=mouseY;}
        if(Math.abs(mouseX-originX)+Math.abs(mouseY-originY)>2)pointerMoved=true;
        for(int i=0;i<count;i++){
            int top=TOP-(selected==i?8:0);
            card(g,i,pointerMoved&&over(mx,my,start(i),top,cardWidth,CARD_H));
        }
        String foot;
        if(legacy)foot=selected==2?"练气与武道的修为全部保留":"保留所选经验，练气与武道的修为减半";
        else foot=(selected<0?"":("已锁定「"+Entries.option(d,selected).name()+"」   ·   "))+
                (!canLock()?"本次重抽已用完":selected<0?"未锁定，重抽将更换全部词条":"重抽仅更换其余两项");
        plain(g,foot,W/2,282,590,10,JADE);
        button(g,confirmX(),busy?"正在结算":legacy?"确认继承":"确认命格   Enter",true,over(mx,my,confirmX(),301,156,36),true);
        if(!legacy)button(g,170,canLock()?"R   重抽一次   1 / 1":"重抽已用完",false,over(mx,my,170,301,156,36),canLock());
        plain(g,legacy?"数字键选择    Enter 确认":canLock()?"点击卡面或按 1 至 3 锁定，再次选择解锁":"按 Enter 确认本次命格",W/2,351,478,9,MUTE);
        g.pose().popPose();
        if(!tip.isBlank())tooltip(g,tip,mouseX,mouseY);
    }
    private void card(GuiGraphics g,int i,boolean hot){
        int x=start(i),y=TOP-(selected==i?8:0),w=cardWidth,cx=x+w/2;
        boolean chosen=selected==i;
        var e=legacy?null:Entries.option(d,i);
        if(!legacy&&e==null)return;
        int color=legacy?new int[]{0xffd8b47b,0xff91d7b3,0xffa2cafa}[i]:e.color();
        int art=legacy?5+i:e.grade()-1;
        g.fillGradient(x,y,x+w,y+CARD_H,0xff263835,0xff142322);
        Brush.tile(g,"cards",x,y+13,w,79,art%4,art/4,4,2);
        g.fill(x,y,x+w,y+14,0x25000000|(color&0xffffff));
        g.fill(x,y,x+w,y+1,color);
        if(chosen||hot)g.renderOutline(x-1,y-1,w+2,CARD_H+2,chosen?GOLD:color);
        plain(g,""+(i+1),x+10,y+8,12,9,PALE);
        plain(g,legacy?new String[]{"武技","心法","修行"}[i]:e.quality(),x+w-17,y+8,28,8,color);
        String name=legacy?new String[]{"招式经验","功法经验","修为"}[i]:e.name();
        label(g,Brush.title(name),cx,y+101,w-12,14,PALE);
        if(legacy){
            boolean full=i==2;
            String summary=full?"保留全部修为":"保留 "+d.getInt(i==0?"prevMoves":"prevManuals")+" 点经验";
            String practice="练气  "+amount(false,full)+"     武道  "+amount(true,full);
            plain(g,summary,cx,y+124,w-18,10,PALE);
            plain(g,practice,cx,y+140,w-16,9,JADE);
            if(hot)tip=name+"\n"+(i==0?"保留招式熟练度、武器熟练度与招式重数。":i==1?"保留运转功法积累的经验与功法重数。":"完整保留上世练气和武道修为。")+
                    "\n"+(full?"两类经验重置":"另一类经验重置，修为减半")+"\n"+practice+"\n已学书目与已装配的栏位保留。";
        }else{
            int n=0;
            var lines=font.split(Component.literal(e.effect()),w-14);
            for(var line:lines){
                if(n>=4)break;
                float ratio=Math.min(1f,(float)(w-14)/Math.max(1,font.width(line)));
                float top=y+132-(Math.min(4,lines.size())-1)*5.5f+n++*11;
                g.pose().pushPose();
                g.pose().translate(cx-font.width(line)*ratio*.5f,top-4*ratio,0);g.pose().scale(ratio,ratio,1);
                g.drawString(font,line,0,0,0xfff2ead0,false);
                g.pose().popPose();
            }
            if(hot)tip=e.name()+"  ·  "+e.quality()+"词条\n"+e.detail();
        }
        String action=legacy?chosen?"已选中":"选择":chosen?"已锁定":canLock()?"锁定":"待确认";
        plain(g,action,cx,y+CARD_H-15,w-20,10,chosen?PALE:color);
    }
    private String amount(boolean physical,boolean full){
        return BigDecimal.valueOf(Rebirth.inherited(d,physical,full)).stripTrailingZeros().toPlainString();
    }
    private void tooltip(GuiGraphics g,String s,int mouseX,int mouseY){
        int margin=4,pad=6;
        var lines=font.split(Component.literal(s),Math.min(232,width-2*margin-2*pad));
        int w=2*pad,h=2*pad+lines.size()*(font.lineHeight+3);
        for(var line:lines)w=Math.max(w,font.width(line)+2*pad);
        int x=mouseX+w+13<=width-margin?mouseX+13:mouseX-13-w;
        int y=mouseY+h+9<=height-margin?mouseY+9:mouseY-9-h;
        x=Math.clamp(x,margin,Math.max(margin,width-w-margin));y=Math.clamp(y,margin,Math.max(margin,height-h-margin));
        g.pose().pushPose();g.pose().translate(x,y,420);
        g.fill(-1,-1,w+1,h+1,0xff000000);
        g.renderOutline(-2,-2,w+4,h+4,0xff000000);
        for(int i=0;i<lines.size();i++)g.drawString(font,lines.get(i),pad,pad+i*(font.lineHeight+3),i==0?GOLD:0xfff0f0e8,false);
        g.pose().popPose();
    }
}
