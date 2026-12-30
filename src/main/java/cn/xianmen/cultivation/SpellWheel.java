package cn.xianmen.cultivation;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import cn.xianmen.core.Brush;

final class SpellWheel extends Screen {
    private static final int SIZE=8;
    private static int selected=-1, sequence;
    private final int token=++sequence;
    private final KeyMapping hold,cast;
    private int[] ids;
    private int page;
    private boolean requested;

    SpellWheel(KeyMapping hold,KeyMapping cast){
        super(Component.literal("招式轮盘"));
        this.hold=hold;
        this.cast=cast;
    }
    static int selected(){return selected;}
    static void reset(){selected=-1;selectedSlots=null;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        if(!requested){
            requested=true;
            Channel.request(Channel.WHEEL,token);
        }
    }
    void load(CompoundTag tag){
        if(tag.getInt("wheel")!=token)return;
        page=tag.getInt("wheelPage");
        ids=slots(tag.getIntArray("learned"),page,false);
        validate(page,ids);
    }
    private static final int PAGES=25;
    private static int selectedPage;
    private static int[] selectedSlots;
    private static int[] slots(int[] raw,int page,boolean all){
        if(page<0||page>=PAGES||raw.length!=(all?SIZE*PAGES:SIZE))return null;
        int[] result=new int[SIZE];
        for(int i=0;i<SIZE;i++){
            int id=raw[(all?page*SIZE:0)+i];
            if(id>=6&&id<Scripture.BOOKS.length)result[i]=id;
        }
        return result;
    }
    private static void validate(int page,int[] current){
        if(page!=selectedPage||!java.util.Arrays.equals(current,selectedSlots))reset();
    }
    // A layout update can arrive after the player closes the configuration screen.
    static void syncView(CompoundTag tag,Screen screen){
        if(!tag.contains("wheelSlots"))return;
        int p=tag.getInt("wheelPage");
        int[] current=slots(tag.getIntArray("wheelSlots"),p,true);
        validate(p,current);
        if(screen instanceof SpellWheel wheel&&wheel.ids!=null){
            wheel.page=p;
            wheel.ids=current;
        }
    }
    static boolean canUse(net.minecraft.client.Minecraft mc){
        return mc.isWindowActive()&&mc.getOverlay()==null&&mc.level!=null&&mc.player!=null
            &&mc.player.isAlive()&&!mc.player.isSpectator();
    }
    private boolean active(){
        return minecraft.screen==this&&canUse(minecraft);
    }
    // Screen opening clears key mappings. Only matching release events commit a selection.
    @Override public void tick(){
        if(!active())onClose();
    }
    private void finish(){
        if(active()){
            var mouse=minecraft.mouseHandler;
            var window=minecraft.getWindow();
            int id=hover(mouse.xpos()*width/window.getScreenWidth(),mouse.ypos()*height/window.getScreenHeight());
            if(id>0){
                selected=id;
                selectedPage=page;
                selectedSlots=ids;
            }
        }
        onClose();
    }
    @Override public boolean keyReleased(int k,int scan,int mods){
        if(hold.matches(k,scan)){finish();return true;}
        return super.keyReleased(k,scan,mods);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(hold.matchesMouse(button)){finish();return true;}
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==1&&!hold.matchesMouse(button)){reset();onClose();}
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        return true;
    }
    private int radius(){return Math.round(192*Math.min(width/960f,height/540f));}
    static int sector(double dx,double dy,int dead,int count){
        if(count<=0||dx*dx+dy*dy<=dead*dead)return -1;
        return Math.floorMod((int)Math.floor(Math.atan2(dx,-dy)*count/(2*Math.PI)+.5),count);
    }
    static {
        assert sector(0,0,30,8)==-1 && sector(30,0,30,8)==-1;
        assert sector(0,-80,30,8)==0 && sector(80,0,30,8)==2;
        assert sector(-80,0,30,8)==6 && sector(0,80,30,1)==0;
        assert sector(0,80,30,0)==-1;
    }
    private int hover(double x,double y){
        if(ids==null)return -1;
        int i=sector(x-width/2,y-height/2,radius()/3,SIZE);
        return i<0?-1:ids[i];
    }
    private static String name(int id){return Scripture.BOOKS[id].name();}
    static void ring(GuiGraphics g,int x,int y,int sector,boolean dark){
        Brush.art(g,dark?"ring1":"ring0",x-168,y-168,336,336);
        if(sector<0)return;
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(sector*45));
        Brush.art(g,dark?"fan1":"fan0",-64,-168,128,108);
        g.pose().popPose();
    }
    static void icon(GuiGraphics g,int id,int x,int y,int size){
        int n=switch(id){
            case 6,7,8,9,10,11->id-6;
            case 16->6;
            case 18->7;
            case 12,13,14,15->id-4;
            default->5;
        };
        if(id>=SpellPort.FIRST&&id!=16&&id!=18){
            g.blit(SpellInk.icon(id-SpellPort.FIRST),x,y,size,size,0f,0f,1,1,1,1);
        }else Brush.tile(g,"spells",x,y,size,size,n%4,n/4,4,3);
    }
    private void label(GuiGraphics g,String s,int x,int y,int color,float size,int max){
        Brush.ink(g,font,s,x,y-4,color,Math.min(size,(float)max/Math.max(1,font.width(s))),1);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        float scale=Math.min(width/960f,height/540f);
        int focus=sector(mx-width/2,my-height/2,radius()/3,SIZE);
        int hot=hover(mx,my),white=0xfffff6df,gold=0xffffd887;
        g.fill(0,0,width,height,0x47072122);
        g.pose().pushPose();
        g.pose().translate(width*.5f,height*.5f,0);
        g.pose().scale(scale,scale,1);
        ring(g,0,0,focus,true);
        boolean empty=true;
        for(int i=0;i<SIZE;i++){
            int id=ids==null?0:ids[i];
            double a=i*Math.PI/4;
            int x=(int)Math.round(111*Math.sin(a)),y=-(int)Math.round(111*Math.cos(a));
            int color=focus==i?Folio.INK:id==selected?gold:white;
            if(id>0){
                empty=false;
                int r=focus==i?24:21;
                icon(g,id,x-r,y-r-6,2*r);
            }else label(g,"＋",x,y-5,color,1.5f,23);
            label(g,""+(i+1),x-21,y-25,color,.92f,11);
            label(g,id==0?"空位":name(id),x,y+27,color,1.1f,55);
        }
        label(g,"第 "+(page+1)+" 页",0,-25,white,1,86);
        label(g,ids==null?"读取中":empty?"尚未装配":hot>0?name(hot):"保留原选择",0,0,white,1.7f,103);
        label(g,hot>0?"灵气 "+Scripture.BOOKS[hot].cost()+" · 冷却 "+Scripture.BOOKS[hot].cooldown()+" 秒":
                selected<0?"未选招式":"已选 "+name(selected),0,26,gold,1,98);
        g.fill(-174,-205,174,-181,0xe30e2a25);
        label(g,"松开 "+hold.getTranslatedKeyMessage().getString()+" 选定   "+cast.getTranslatedKeyMessage().getString()
            +" 释放   右键清除   Esc 取消",0,-193,white,1.05f,322);
        g.pose().popPose();
    }
}
