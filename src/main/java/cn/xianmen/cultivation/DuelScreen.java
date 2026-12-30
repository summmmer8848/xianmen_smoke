package cn.xianmen.cultivation;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import org.lwjgl.glfw.GLFW;
import static cn.xianmen.cultivation.DuelBout.*;
import static cn.xianmen.cultivation.DuelWire.*;

/** Non-pausing combat controls and client lifetime. The world stays live during a choice. */
final class DuelScreen extends Screen {
    private static final KeyMapping OPEN=new KeyMapping("key.xianmen.duel",GLFW.GLFW_KEY_G,"key.categories.xianmen");
    private static boolean steady;
    private static DuelScreen active;
    private final Set<Integer> held=new HashSet<>();
    private final DuelHud hud=new DuelHud();
    final DuelCamera camera;
    private final DuelEffects fx;
    private long match;
    private View state;
    private int received, lastCue=-1, waiting, localBeat=-1, alert;
    private boolean closed;
    private int focus;
    static void install(IEventBus bus){
        bus.addListener((RegisterKeyMappingsEvent e)->e.register(OPEN));
        DuelWire.client=DuelScreen::receive;
        var events=NeoForge.EVENT_BUS;
        events.addListener(DuelScreen::update);
        events.addListener((RenderGuiEvent.Pre e)->{if(current()!=null)e.setCanceled(true);});
        events.addListener((RenderHandEvent e)->{if(current()!=null)e.setCanceled(true);});
        events.addListener((RenderNameTagEvent e)->{
            var d=current();
            if(d!=null&&e.getEntity()==d.camera.player)e.setCanRender(TriState.FALSE);
        });
        events.addListener((ViewportEvent.ComputeFov e)->{
            var d=current();
            if(d!=null&&e.usedConfiguredFov()&&d.camera.owns())e.setFOV(d.camera.fov());
        });
        events.addListener((ClientPlayerNetworkEvent.LoggingOut e)->{if(active!=null)active.release(false);});
        events.addListener((RenderLevelStageEvent e)->{
            var d=current();
            if(d!=null&&e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)
                d.fx.render(e,d.state,d.age()+e.getPartialTick().getGameTimeDeltaPartialTick(false));
        });
        events.addListener(DuelPose::before);
    }
    static DuelScreen current(){return active!=null&&Minecraft.getInstance().screen==active?active:null;}
    private DuelScreen(Report m){
        super(Component.literal("演武台 · 法术切磋"));
        camera=new DuelCamera(m.origin(),m.target());
        fx=new DuelEffects(camera);
        accept(m);
    }
    private static void receive(Report m){
        var mc=Minecraft.getInstance();
        if(m.view()==null){
            if(active!=null&&active.match==m.match()){
                var d=active;
                d.release(false);
                if(mc.screen==d)mc.setScreen(null);
            }
            return;
        }
        if(active!=null&&mc.screen==active){
            if(m.match()==active.match||m.match()>active.match&&m.view().phase()==Phase.ENTER)
                active.accept(m);
            return;
        }
        if(m.view().phase()!=Phase.ENTER||m.view().age()!=0)return;
        if(mc.screen!=null||mc.level==null||mc.player==null||mc.getCameraEntity()!=mc.player
                ||mc.player.position().distanceToSqr(m.origin())>1||Folio.awaitingChoices()){
            new Command(m.match(),0,Op.LEAVE,0,0).send();
            return;
        }
        var d=new DuelScreen(m);
        active=d;
        mc.setScreen(d);
        d.camera.start(d.state,steady);
    }
    private void accept(Report m){
        View next=m.view();
        if(m.match()==match&&(next.serial()<state.serial()
                ||next.serial()==state.serial()&&next.age()<state.age()))return;
        if(m.match()!=match||next.serial()!=state.serial()){
            received=camera.player.tickCount;
            match=m.match(); waiting=alert=0; localBeat=lastCue=-1;
            fx.transition(next);
            if(next.phase()==Phase.CHOOSE)focus=0;
        }else if(next.age()>state.age()){
            received=camera.player.tickCount;
        }
        state=next;
    }
    int age(){return Math.max(lastCue,state.displayAge(camera.player.tickCount-received));}
    View view(){return state;}
    static boolean stable(){return steady;}
    private static void update(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        while(OPEN.consumeClick()){
            if(mc.screen==null&&mc.player!=null&&mc.level!=null&&mc.getOverlay()==null
                    &&mc.getCameraEntity()==mc.player&&!Folio.awaitingChoices()){
                new Command(0,0,Op.OPEN,0,0).send();
            }
        }
        var d=active;
        if(d==null)return;
        if(mc.screen!=d){d.release(true);return;}
        if(mc.player!=d.camera.player||mc.level!=d.camera.player.level()||!d.camera.owns()
                ||!mc.player.isAlive()||mc.player.tickCount-d.received>85||Folio.awaitingChoices()){
            d.onClose();return;
        }
        if(mc.isPaused())return;
        if(d.alert>0)d.alert--;
        if(d.waiting>0)d.waiting--;
        int now=d.age();
        d.camera.tick(d.state,steady,now);
        d.fx.tick(d.state,d.lastCue,now);
        d.lastCue=Math.max(now,d.lastCue);
    }
    private void release(boolean tell){
        if(closed)return;
        closed=true;
        if(active==this)active=null;
        camera.restore();
        KeyMapping.releaseAll();
        if(tell&&Minecraft.getInstance().getConnection()!=null)new Command(match,0,Op.LEAVE,0,0).send();
        fx.close();
    }
    @Override public void removed(){release(true);}
    @Override public boolean isPauseScreen(){
        var mc=Minecraft.getInstance();
        return !mc.isWindowActive()&&mc.options.pauseOnLostFocus;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        hud.draw(this,g,font,width,height,mx,my,age()+delta,focus,localBeat,alert);
    }
    private void send(Op op,int beat){
        new Command(match,state.serial(),op,beat,age()).send();
    }
    private void choose(int i){
        if(waiting>0||state.phase()!=Phase.CHOOSE)return;
        focus=i;
        Art art=Art.values()[i];
        if(art.cost>state.mana()){alert=34;return;}
        waiting=12;send(Op.valueOf(art.name()),0);
    }
    private void input(Op op){
        int beat=0,hit;
        if(state.phase()==Phase.CAST&&state.art()!=Art.WARD&&op==Op.BOOST)hit=state.art().contact;
        else if(state.phase()==Phase.VOLLEY&&op!=Op.BOOST){
            beat=age()<state.impact(0)?0:1;
            hit=state.impact(beat);
        }else return;
        if(age()<hit-LEAD||age()>=hit||localBeat==beat)return;
        localBeat=beat;send(op,beat);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if(!held.add(key))return true; // GLFW repeat must not parry the next projectile.
        if(key==GLFW.GLFW_KEY_TAB){steady=!steady;return true;}
        if(state.phase()==Phase.RESULT){
            if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER)send(Op.RETRY,0);
        }else if(state.phase()==Phase.CHOOSE){
            if(key>=GLFW.GLFW_KEY_1&&key<=GLFW.GLFW_KEY_4)choose(key-GLFW.GLFW_KEY_1);
            else if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_A)focus=(focus+3)%4;
            else if(key==GLFW.GLFW_KEY_RIGHT||key==GLFW.GLFW_KEY_D)focus=(focus+1)%4;
            else if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER)choose(focus);
        }else if(key==GLFW.GLFW_KEY_F)input(Op.BOOST);
        else if(key==GLFW.GLFW_KEY_SPACE)input(Op.DODGE);
        else if(key==GLFW.GLFW_KEY_K)input(Op.PARRY);
        return true;
    }
    @Override public boolean keyReleased(int key,int scan,int mods){held.remove(key);return true;}
    @Override public boolean mouseClicked(double x,double y,int button){
        int buttonId=hud.hit(width,height,x,y,state.phase());
        if(button==0&&buttonId==DuelHud.EXIT){onClose();return true;}
        if(button==0&&buttonId==DuelHud.STEADY){steady=!steady;return true;}
        if(state.phase()==Phase.CHOOSE&&button==0&&buttonId>=0&&buttonId<4)choose(buttonId);
        else if(state.phase()==Phase.RESULT&&button==0&&buttonId==DuelHud.RETRY)send(Op.RETRY,0);
        else if(state.phase()==Phase.CAST&&button==0)input(Op.BOOST);
        else if(state.phase()==Phase.VOLLEY){
            if(button==1||button==0&&buttonId==DuelHud.PARRY)input(Op.PARRY);
            else if(button==0)input(Op.DODGE);
        }
        return true;
    }
}
