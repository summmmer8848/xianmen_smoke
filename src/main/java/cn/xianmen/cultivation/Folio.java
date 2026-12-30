package cn.xianmen.cultivation;

import net.minecraft.client.Minecraft;
import cn.xianmen.core.Brush;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.*;
import java.util.*;
import static cn.xianmen.cultivation.Dao.*;

@Mod(value="xianmen_cultivation",dist=Dist.CLIENT)
public class Folio extends Screen {
    private static final KeyMapping WARD=new KeyMapping("key.xianmen.ward",90,"key.categories.xianmen");
    private static final KeyMapping WIND=new KeyMapping("key.xianmen.wind",88,"key.categories.xianmen");
    private static final KeyMapping KEY=new KeyMapping("key.xianmen.dao",74,"key.categories.xianmen");
    static final int JADE=0xff26594b, RED=0xff973926, INK=0xff2c3029;
    private static final KeyMapping WHEEL=new KeyMapping("key.xianmen.wheel",67,"key.categories.xianmen");
    private static final KeyMapping CAST=new KeyMapping("key.xianmen.cast",70,"key.categories.xianmen");
    private static net.minecraft.nbt.CompoundTag pendingChoice;
    private static boolean receivedProfile;
    public static boolean awaitingChoices(){return !receivedProfile||pendingChoice!=null;}
    private final DaoPage sheet=new DaoPage(new KeyMapping[]{WHEEL,CAST},this::onClose);

    public Folio(IEventBus bus){
        this();
        bus.addListener(Folio::register);
        DuelScreen.install(bus);
        NeoForge.EVENT_BUS.addListener(Folio::key);
        NeoForge.EVENT_BUS.addListener(Folio::keyboard);
        NeoForge.EVENT_BUS.addListener(Folio::mouse);
        NeoForge.EVENT_BUS.addListener(Folio::logout);
        bus.addListener(ReadingRenderer::properties);
        bus.addListener(SwordRenderer::register);
        bus.addListener(SwordRenderer::layers);
        bus.addListener(SwordRenderer::shaders);
        NeoForge.EVENT_BUS.addListener(CastMotion::tick);
        NeoForge.EVENT_BUS.addListener(SwordRenderer::hand);
        NeoForge.EVENT_BUS.addListener(SwordRenderer::render);
        NeoForge.EVENT_BUS.addListener(SpellInk::render);
        NeoForge.EVENT_BUS.addListener(ElementFx::render);
        NeoForge.EVENT_BUS.addListener(ElementFx::tick);
        NeoForge.EVENT_BUS.addListener(GlaiveComboFx::hand);
        NeoForge.EVENT_BUS.addListener(GlaiveComboFx::tick);
        NeoForge.EVENT_BUS.addListener(SpiritMantle::model);
        NeoForge.EVENT_BUS.addListener(SpiritMantle::draw);

        Channel.receive=tag->{
            if(tag.contains("nextBook"))BookReading.clientNext=tag.getInt("nextBook");
            if(tag.contains("castMotion")){CastMotion.receive(tag);return;}
            if(tag.contains("sword")){SwordRenderer.receive(tag);return;}
            if(tag.contains("wheel")){
                if(Minecraft.getInstance().screen instanceof SpellWheel wheel)wheel.load(tag);
                return;
            }
            if(tag.contains("glaiveCombo")){GlaiveComboFx.receive(tag);return;}
            if(tag.contains("elementFx")){ElementFx.receive(tag);return;}
            if(tag.contains("castFx")){SpellInk.add(tag);return;}
            if(tag.contains("meter")){cn.xianmen.core.Hud.mana=tag.getInt("meter");cn.xianmen.core.Hud.cap=tag.getInt("limit");
                return;}
            Screen screen=Minecraft.getInstance().screen;
            SpellWheel.syncView(tag,screen);
            if(tag.getBoolean("choiceView")){
                cn.xianmen.core.Hud.realm=tag.getString(tag.getInt("stage")==0&&tag.getInt("martial")>0?"martialName":"stageName");
                receivedProfile=true;
                pendingChoice=Entries.pending(tag)?tag:null;
                if(screen instanceof EntryScreen choice){
                    if(pendingChoice==null)Minecraft.getInstance().setScreen(null);
                    else if(!choice.refresh(tag))Minecraft.getInstance().setScreen(new EntryScreen(tag));
                }
            }
            if(screen instanceof Folio f)f.sheet.load(tag);
        };
    }
    public static void openArts(){var screen=new Folio();screen.sheet.openArts();Minecraft.getInstance().setScreen(screen);}
    public static void open(){Minecraft.getInstance().setScreen(new Folio());}
    private Folio(){super(Component.literal("人物道途"));}
    static void register(RegisterKeyMappingsEvent e){
        e.register(KEY);e.register(WARD);e.register(WIND);e.register(WHEEL);e.register(CAST);
    }
    static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        pendingChoice=null;receivedProfile=false;
        SpellWheel.reset();SwordRenderer.clear();ElementFx.clear();GlaiveComboFx.clear();CastMotion.clear();SpellInk.clear();
    }
    public static boolean wheeling(){return Minecraft.getInstance().screen instanceof SpellWheel;}
    private static void openWheel(){
        var mc=Minecraft.getInstance();
        if(!awaitingChoices()&&mc.screen==null&&SpellWheel.canUse(mc))mc.setScreen(new SpellWheel(WHEEL,CAST));
    }
    static void keyboard(InputEvent.Key e){
        if(CAST.matches(e.getKey(),e.getScanCode()))
            handleCast(e.getAction(),Minecraft.getInstance().options.keySwapOffhand.matches(e.getKey(),e.getScanCode()));
        if(e.getAction()==1&&WHEEL.matches(e.getKey(),e.getScanCode()))openWheel();
    }
    static void mouse(InputEvent.MouseButton.Post e){
        if(CAST.matchesMouse(e.getButton()))
            handleCast(e.getAction(),Minecraft.getInstance().options.keySwapOffhand.matchesMouse(e.getButton()));
        if(e.getAction()==1&&WHEEL.matchesMouse(e.getButton()))openWheel();
    }
    // Input events run after click queuing and before vanilla handles keybinds.
    static void handleCast(int action,boolean sharesSwap){
        var mc=Minecraft.getInstance();
        while(CAST.consumeClick()){}
        if(awaitingChoices()||mc.screen!=null||mc.player==null||SpellWheel.selected()<0)return;
        if(sharesSwap)while(mc.options.keySwapOffhand.consumeClick()){}
        if(action==1&&mc.isWindowActive()&&mc.getOverlay()==null&&mc.player.isAlive()&&!mc.player.isSpectator()){
            // Flush this frame's aim before the cast, even between movement packets.
            if(SpellWheel.selected()==6||ElementCast.handles(SpellWheel.selected()))mc.player.connection.send(
                    new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(
                            mc.player.getYRot(),mc.player.getXRot(),mc.player.onGround()));
            Channel.request(Channel.CAST,SpellWheel.selected());
        }
    }
    static void key(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        if(pendingChoice!=null){
            if(mc.player!=null&&mc.player.isAlive()&&!mc.player.isSpectator()&&mc.level!=null
                    &&mc.getOverlay()==null&&(mc.screen==null||mc.screen instanceof Folio||mc.screen instanceof SpellWheel))
                mc.setScreen(new EntryScreen(pendingChoice));
            while(KEY.consumeClick()){}while(WARD.consumeClick()){}while(WIND.consumeClick()){}while(WHEEL.consumeClick()){}
            return;
        }
        // Native press events open the wheel. Discard queued clicks without reopening it.
        while(WHEEL.consumeClick()){}
        while(WARD.consumeClick())if(mc.screen==null&&mc.player!=null)Channel.request(201,0);
        while(WIND.consumeClick())if(mc.screen==null&&mc.player!=null)Channel.request(202,0);
        while(KEY.consumeClick())if(mc.screen==null&&mc.player!=null&&!mc.player.isSpectator())mc.setScreen(new Folio());
    }
    @Override protected void init(){
        sheet.resize(width,height);
        Channel.request(0,0);
    }
    @Override public void removed(){if(Minecraft.getInstance().getConnection()!=null)Channel.request(-1,0);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean keyPressed(int k,int scan,int mods){
        if(KEY.matches(k,scan)||k==256){onClose();return true;}
        return super.keyPressed(k,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        return sheet.click(x,y,button)||super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        return sheet.scroll(x,y,vertical)||super.mouseScrolled(x,y,horizontal,vertical);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta){
        sheet.render(g,width,height,mouseX,mouseY);
    }

    // Also used by the residents' GuestBook.
    public static String radar(GuiGraphics g,net.minecraft.client.gui.Font font,int[] v,int[] base,int mx,int my,float ratio){
        String tip="";
        int max=Arrays.stream(v).max().orElse(10);
        int limit=Math.max(20,((max+9)/10)*10);
        final int cx=277,cy=98;
        int[] xs=new int[5],ys=new int[5];
        for(int ring=1;ring<=5;ring++){
            for(int j=0;j<5;j++){
                double a=j*Math.PI*2/5, radius=ring==5?43.*v[j]/limit:ring*10.75;
                xs[j]=cx+(int)Math.round(radius*Math.sin(a));
                ys[j]=cy-(int)Math.round(radius*Math.cos(a));
                if(ring==4)line(g,cx,cy,xs[j],ys[j],0x80af925b);
            }
            if(ring==5){
                for(int y=cy-43;y<cy+44;y++){
                    double lo=999,hi=-999;
                    for(int j=0;j<5;j++){
                        int k=(j+1)%5;
                        if((ys[j]>y)==(ys[k]>y))continue;
                        double x=xs[j]+(double)(xs[k]-xs[j])*(y-ys[j])/(ys[k]-ys[j]);
                        lo=Math.min(lo,x);hi=Math.max(hi,x);
                    }
                    if(hi>lo)g.fill((int)Math.ceil(lo),y,(int)Math.ceil(hi),y+1,0x8067b799);
                }
            }
            for(int j=0;j<5;j++){
                int k=(j+1)%5;
                line(g,xs[j],ys[j],xs[k],ys[k],ring==5?JADE:0x99aaa98b);
                if(ring==5)g.fill(xs[j]-1,ys[j]-1,xs[j]+2,ys[j]+2,RED);
            }
        }
        int[] lx={277,322,309,246,232},ly={41,63,139,139,63};
        for(int j=0;j<5;j++){
            String label=AXES[j]+" "+v[j];
            Brush.ink(g,font,label,lx[j],ly[j],INK,ratio,1);
            if(Math.abs(mx-lx[j])<=17&&my>=ly[j]-3&&my<=ly[j]+10||Math.abs(mx-xs[j])<=3&&Math.abs(my-ys[j])<=3)
                tip=AXES[j]+" · 永久 "+base[j]+"  装备 +"+(v[j]-base[j])+"  图轴上限 "+limit;
        }
        return tip;
    }
    static void line(GuiGraphics g,int x,int y,int toX,int toY,int color){
        int n=Math.max(1,Math.max(Math.abs(toX-x),Math.abs(toY-y)));
        for(int j=0;j<n;j++){
            int a=x+Math.round((toX-x)*j/(float)n),b=y+Math.round((toY-y)*j/(float)n);
            g.fill(a,b,a+1,b+1,color);
        }
    }
}
