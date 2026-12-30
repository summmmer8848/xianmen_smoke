package test.xm;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod("xmduelcheck")
public final class DuelProbe {
    final String mode=System.getProperty("duel.probe","play");
    int age,t,after,round,cycles;
    boolean opened,entered,exited,retry,action;
    float yaw,pitch;
    double expectedX=240.5;
    volatile boolean resLoaded;
    volatile double mana;
    volatile net.minecraft.world.phys.Vec3 home;
    int outside;
    net.minecraft.world.phys.Vec3 fixedEye;
    boolean waitingClose;
    int endWait;
    volatile boolean checkSession;
    double firstEye,midEye;
    String key;
    volatile String fail="";
    volatile boolean validated;
    volatile IronGolem witness;
    volatile float health;
    String last="";
    int observed=-1,priorAge=-1,serial=-1;
    boolean reached(int time){return priorAge<time&&time<=observed;}
    CameraType original;
    int frames;
    private final boolean capture=Boolean.getBoolean("duel.capture");
    private int firstTick=-1,videoFrames,repeats;
    private java.nio.ByteBuffer pixels;
    private java.nio.channels.FileChannel movie;
    public DuelProbe(){
        NeoForge.EVENT_BUS.addListener(this::tick);
        if(capture)NeoForge.EVENT_BUS.addListener(this::frame);
    }
    // Read the test client's own main framebuffer only. This never captures a desktop.
    void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post e){
        if(!fail.isEmpty()||!entered||exited)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.screen==null||!mc.screen.getClass().getSimpleName().equals("DuelScreen"))return;
        var rt=mc.getMainRenderTarget();
        try{
            if(firstTick<0){
                firstTick=mc.player.tickCount;
                pixels=java.nio.ByteBuffer.allocateDirect(rt.width*rt.height*4);
                movie=java.nio.channels.FileChannel.open(mc.gameDirectory.toPath().resolve("trial.rgba"),
                    java.nio.file.StandardOpenOption.WRITE,java.nio.file.StandardOpenOption.CREATE_NEW);
                log("capture start "+rt.width+"x"+rt.height+" 30fps rgba bottom-up");
            }
            int index=(int)((mc.player.tickCount-firstTick+e.getPartialTick().getGameTimeDeltaPartialTick(false))*1.5);
            if(index<videoFrames)return;
            check(pixels.capacity()==rt.width*rt.height*4,"capture size changed");
            com.mojang.blaze3d.systems.RenderSystem.bindTexture(rt.getColorTextureId());
            pixels.clear();
            org.lwjgl.opengl.GL11.glGetTexImage(org.lwjgl.opengl.GL11.GL_TEXTURE_2D,0,
                org.lwjgl.opengl.GL11.GL_RGBA,org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE,pixels);
            repeats+=index-videoFrames;
            while(videoFrames<=index){
                pixels.rewind();
                while(pixels.hasRemaining())movie.write(pixels);
                videoFrames++;
            }
        }catch(Exception ex){fail=ex.toString();}
    }
    static void check(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    static void log(String s){System.out.println("DUEL "+s);}
    void snap(Minecraft mc,String name){
        Screenshot.grab(mc.gameDirectory,String.format("%03d-",frames++)+name+".png",mc.getMainRenderTarget(),msg->{});
    }
    static Object read(Object obj,String name)throws Exception{
        var method=obj.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(obj);
    }
    static int n(Object obj,String name)throws Exception{return (int)read(obj,name);}
    void server(Minecraft mc,Consumer<ServerPlayer> cb){
        var srv=mc.getSingleplayerServer();
        srv.execute(()->{
            try{cb.accept(srv.getPlayerList().getPlayers().getFirst());}
            catch(Throwable err){fail=err.toString();err.printStackTrace();}
        });
    }
    static double mana(ServerPlayer p){
        return p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
            .getCompound("xianmen_dao").getDouble("mana");
    }
    // Built in the isolated flat test world only, never in gameplay.
    static void put(ServerLevel w,int x,int y,int z,Block b){
        var state=b.defaultBlockState();
        if(b instanceof LeavesBlock)state=state.setValue(LeavesBlock.PERSISTENT,true);
        w.setBlock(new BlockPos(240+x,-60+y,245+z),state,2);
    }
    static void court(ServerLevel w){
        for(int x=-16;x<=16;x++)for(int z=-16;z<=16;z++){
            int d=Math.max(Math.abs(x),Math.abs(z));
            int r2=x*x+z*z;
            Block stone=d==16||d==13?Blocks.POLISHED_BLACKSTONE:
                d==15?Blocks.RED_NETHER_BRICKS:
                r2>=80&&r2<94?Blocks.CUT_COPPER:
                d<=12&&(Math.abs(x)==4||z==0)?Blocks.POLISHED_DEEPSLATE:
                d<=12?Blocks.STONE_BRICKS:Blocks.POLISHED_ANDESITE;
            put(w,x,-1,z,stone);
            if(d==16){
                int k=Math.abs(x)==16?z:x;
                if(k%4==0){
                    put(w,x,0,z,Blocks.CHISELED_STONE_BRICKS);
                    put(w,x,1,z,Blocks.LANTERN);
                }else put(w,x,0,z,Blocks.STONE_BRICK_SLAB);
            }
        }
        for(int i=-3;i<=3;i++){
            for(int side=0;side<2;side++){
                int cx=side==0?i*8:24+Math.abs(i)%2*4,cz=side==0?26+Math.abs(i)%3*3:i*8;
                int h=6+Math.floorMod(i+side,4);
                for(int y=0;y<h;y++)put(w,cx,y,cz,Blocks.CHERRY_LOG);
                for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=-2;y<=2;y++){
                    if(x*x+z*z+y*y*4>17+Math.floorMod(x*31+y*13+z*17+i*3,5))continue;
                    put(w,cx+x,h+y,cz+z,(i+side)%3==0?Blocks.AZALEA_LEAVES:Blocks.CHERRY_LEAVES);
                }
            }
        }
        for(int x=-11;x<=11;x++){
            for(int z=19;z<=23;z++){
                put(w,x,0,z,Blocks.POLISHED_BLACKSTONE);
                if(Math.abs(x)%4==0&&z%2==1&&z!=21){
                    for(int y=1;y<=6;y++)put(w,x,y,z,Blocks.STRIPPED_MANGROVE_LOG);
                    put(w,x,1,z,Blocks.POLISHED_DEEPSLATE);
                }
                if(Math.abs(x)>2&&z==22)for(int y=1;y<=5;y++)
                    put(w,x,y,z,(y==3||y==4)&&x%2!=0?Blocks.OCHRE_FROGLIGHT:Blocks.MANGROVE_PLANKS);
            }
            put(w,x,6,19,Blocks.CRIMSON_PLANKS);
            put(w,x,5,19,Blocks.STRIPPED_MANGROVE_LOG);
            if(Math.abs(x)%4==2)put(w,x,4,19,Blocks.SHROOMLIGHT);
        }
        for(int x=-13;x<=13;x++)for(int z=16;z<=26;z++){
            int ridge=Math.min(5-Math.abs(z-21),13-Math.abs(x));
            int y=6+(ridge+1)/2+(Math.abs(x)>=12?1:0);
            put(w,x,y,z,Blocks.DEEPSLATE_TILES);
            if(ridge==0)put(w,x,y+1,z,Blocks.DEEPSLATE_TILE_SLAB);
            if(ridge==5)put(w,x,y+1,z,Blocks.WAXED_WEATHERED_CUT_COPPER);
        }
        for(int z=-13;z<=13;z++){
            for(int y=0;y<=4;y++)if((z+12)%6==0)put(w,18,y,z,Blocks.STRIPPED_MANGROVE_LOG);
            put(w,18,5,z,Blocks.MANGROVE_PLANKS);
            for(int x=16;x<=20;x++)put(w,x,(x==18?7:6),z,Blocks.DEEPSLATE_TILES);
            if((z+9)%6==0){put(w,18,4,z,Blocks.CHAIN);put(w,18,3,z,Blocks.SHROOMLIGHT);}
        }
    }
    void prepare(ServerPlayer p){
        var world=p.serverLevel();
        home=p.position();
        if(mode.equals("controls")){
            var data=p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                .getCompound("xianmen_dao");
            data.putInt("stage",1);data.putDouble("mana",13);
            check(mana(p)==13,"test mana setup");
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
        }
        p.teleportTo(world,240.5,-59,240.5,0,3);
        boolean scene=mode.equals("scene");
        if(scene)court(world);
        world.setDayTime(scene?11700L:12330L);
        world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,p.server);
        world.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,p.server);
        world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,p.server);
        witness=EntityType.IRON_GOLEM.create(world);
        witness.setNoAi(true);witness.setPersistenceRequired();witness.moveTo(scene?226:243.0,-60,scene?237.0:250.0,180,0);
        world.addFreshEntity(witness);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
        if(mode.equals("resume")){
            // A solid side wall forces the normal shot to shorten. The forward lane remains clear.
            for(int y=-60;y<=-54;y++)for(int z=230;z<=255;z++)
                world.setBlock(new BlockPos(237,y,z),Blocks.STONE_BRICKS.defaultBlockState(),2);
        }
        mana=mana(p);health=p.getHealth();
    }
    static void press(Screen s,int key){s.keyPressed(key,0,0);s.keyReleased(key,0,0);}
    void checkCamera(Minecraft mc){
        check(mc.getCameraEntity()==mc.player&&mc.options.getCameraType()==original,"camera restore");
        check(!mc.options.hideGui,"hideGui");
        check(Math.abs(mc.player.getYRot()-yaw)<.1&&Math.abs(mc.player.getXRot()-pitch)<.1,"look changed");
        check(mc.player.getMainHandItem().is(Items.DIAMOND_SWORD),"lost item");
        check(!mc.options.keyAttack.isDown()&&!mc.options.keyUse.isDown(),"stuck key");
        try{
            var fx=Class.forName("cn.xianmen.cultivation.ArtEffects").getDeclaredField("LIVE");
            fx.setAccessible(true);
            check(((Collection<?>)fx.get(null)).isEmpty(),"lingering Photon effect");
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    void finish(Minecraft mc){
        if(++after==3){
            if(movie!=null){
                try{movie.close();}catch(Exception e){throw new IllegalStateException(e);}
                log("capture end frames="+videoFrames+" duplicate="+repeats);
            }
            checkCamera(mc);
            server(mc,p->{
                check(!cn.xianmen.cultivation.Cultivation.inDuel(p),"session leak");
                // A chunk may unload after the initial teleport. Verify the current entity with that UUID.
                var entity=p.serverLevel().getEntity(witness.getUUID());
                log("witness reloaded="+(entity!=witness)+" original="+witness.getRemovalReason()+" current="+entity);
                check(entity instanceof IronGolem other&&other.isAlive()&&other.getHealth()==100
                    &&!other.isOnFire(),"bystander missing or changed: "+entity);
                check(p.getHealth()==health,"player changed "+p.getHealth()+" vs "+health);
                check(p.getMainHandItem().getDamageValue()==0,"item worn");
                check(mana(p)>=mana,"mana consumed");
                log("actual mana "+mana+" to "+mana(p));
                check(p.position().distanceToSqr(expectedX,-60,240.5)<.04,"player moved "+p.position());
                validated=true;
            });
        }
        if(after==7)snap(mc,"restored");
        if(after>=16&&validated){
            if(mode.equals("stress"))log("cycle "+(cycles+1)+" restored "+original+" via "+key);
            log("COMPLETE "+mode+" frames="+frames+" health="+health+" witness=100 preserved");mc.stop();}
    }
    void play(Minecraft mc,Screen s,Object v,String phase,int a)throws Exception{
        if(phase.equals("ENTER")&&a==12)snap(mc,"intro");
        if(phase.equals("CHOOSE")&&reached(capture?(round==1?44:21):9)){
            check(mc.getCameraEntity()!=mc.player,"camera not attached");
            if(round==1)snap(mc,"select");
            if(round==2){
                check(n(v,"life")==100&&n(v,"rival")==114&&n(v,"counters")==1,"counter outcome "+v);
            }
            if(round==3)check(n(v,"life")==100&&n(v,"rival")==67&&n(v,"dodges")==1,"mixed "+v);
            if(round==4)check(n(v,"life")==90&&n(v,"rival")==67,"ward "+v);
            if(round==5)check(n(v,"life")==54&&n(v,"rival")==2,"three pulses "+v);
            press(s,switch(round){case 1,5 -> 49;case 2 -> 50;case 3 -> 52;case 4 -> 51;default -> throw new IllegalStateException("extra turn");});
        }
        if(phase.equals("CAST")){
            int h=switch(round){case 1,5->29;case 2->30;case 4->54;default->0;};
            if(h>0&&a==h-5)snap(mc,"boost"+round);
            if(h>0&&reached(h-4)){log("input boost round="+round+" age="+a);press(s,70);}
            if(a==11||a==21||a==27||a==33||a==40||a==53||a==59)snap(mc,"cast"+round+"-"+a);
        }
        if(phase.equals("VOLLEY")){
            int h0=round%2==0?30:36,h1=round%2==0?64:62;
            if(round<=2&&reached(h0-2)){log("input one round="+round+" age="+a);press(s,round==1?75:32);}
            if(round<=2&&reached(h1-2)){log("input two round="+round+" age="+a);press(s,75);}
            if(round==4&&reached(h0-8))press(s,75);
            if(a==h0-13||a==h0-6||a==h0-2||a==h0+3||a==h1-5||a==h1-2||a==h1+5)snap(mc,"volley"+round+"-"+a);
        }
        if(phase.equals("RETURN")&&(a==11||a==19||a==26))snap(mc,"return"+a);
        if(phase.equals("RESULT")&&reached(14)){
            snap(mc,"win");
            check(n(v,"life")==54&&n(v,"rival")==0&&n(v,"boosts")==4&&n(v,"parries")==3,"result "+v);
        }
        if(phase.equals("RESULT")&&reached(capture?49:27)){exited=true;press(s,256);}
    }
    void leave(Screen s){
        exited=true;
        press(s,256);
    }
    void stress(Minecraft mc,Screen s,String phase,int a){
        int branch=cycles%4;
        if(phase.equals("ENTER")){
            if(a==5)firstEye=mc.getCameraEntity().getX();
            if(a==15)midEye=mc.getCameraEntity().getX();
            if(branch==0&&a>=8){if(cycles==0)snap(mc,"early");leave(s);}
        }
        if(phase.equals("CHOOSE")&&a>=6&&!action){
            action=true;
            if(cycles==1){
                snap(mc,"shoulder");
                log("entry x at ticks 5,15,30 = "+firstEye+", "+midEye+", "+mc.getCameraEntity().getX());
                check(Math.abs(firstEye-midEye)>.8,"entry camera frozen between packets");
            }
            if(branch==1)leave(s);
            else press(s,branch==2?51:52);
        }
        if(phase.equals("CAST")&&a>=25&&branch==2){
            if(cycles==2)snap(mc,"interrupted_storm");
            leave(s);
        }
        if(phase.equals("VOLLEY")&&a>=31&&branch==3){
            if(cycles==3)snap(mc,"interrupted_volley");
            leave(s);
        }
    }
    void nextCycle(Minecraft mc){
        if(++after==3){
            checkCamera(mc);
            checkSession=false;
            server(mc,p->{
                check(!cn.xianmen.cultivation.Cultivation.inDuel(p),"session remains "+cycles);
                check(p.getHealth()==health&&p.position().distanceToSqr(240.5,-60,240.5)<.04,"world state");
                checkSession=true;
            });
        }
        if(after>=8&&checkSession){
            log("cycle "+(cycles+1)+" restored "+original+" via "+key);
            if(cycles==2||cycles==3)snap(mc,"restored"+cycles);
            cycles++;
            after=0; action=false; entered=false;exited=false;t=87;
            checkSession=false;
        }
    }
    void loss(Minecraft mc,Screen s,Object v,String phase,int a)throws Exception{
        if(phase.equals("CHOOSE")&&a==8){
            if(!retry)press(s,49);
            else{
                check(round==1&&n(v,"life")==100&&n(v,"rival")==172&&n(v,"mana")==2
                    &&n(v,"parries")==0,"retry failed "+v);
                snap(mc,"restarted");leave(s);
            }
        }
        if(phase.equals("RESULT")&&a==15){
            check(n(v,"life")==0&&n(v,"rival")==115&&round==3,"loss "+v);
            snap(mc,"defeat");retry=true;press(s,257);
        }
    }
    void resume(Minecraft mc,Screen s,String phase,int a){
        check(mc.getCameraEntity().getX()>238,"camera inside/beyond wall");
        if(waitingClose){check(++endWait<48,"did not close "+cycles);return;}
        if(phase.equals("CHOOSE")&&a>=10&&!action){
            action=true;
            snap(mc,"wall"+cycles);
            switch(cycles){
                case 0 -> press(s,50);
                case 1 -> {
                    waitingClose=true;
                    server(mc,p->p.serverLevel().setBlock(new BlockPos(240,-59,244),Blocks.BRICKS.defaultBlockState(),3));
                }
                case 2 -> {
                    waitingClose=true;expectedX=241.5;
                    server(mc,p->p.teleportTo(p.serverLevel(),expectedX,-60,240.5,0,3));
                }
                case 3 -> {
                    waitingClose=true;
                    server(mc,p->{
                        p.serverLevel().getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,p.server);
                        p.setGameMode(GameType.SURVIVAL);
                        check(p.hurt(p.damageSources().generic(),4),"expected real damage");
                        check(p.getHealth()<health&&!cn.xianmen.cultivation.Cultivation.inDuel(p),"real damage swallowed");
                        log("external damage "+health+" to "+p.getHealth());
                        health=p.getHealth();
                    });
                }
            }
        }
        if(phase.equals("CAST")&&a>=23&&!retry){
            retry=true;
            snap(mc,"beforeReload");
            mc.reloadResourcePacks().whenComplete((nothing,err)->{
                if(err!=null)fail=err.toString();
                resLoaded=true;
            });
        }
        if(retry&&resLoaded&&cycles==0&&mc.getOverlay()==null){
            snap(mc,"afterReload");
            waitingClose=true;
            mc.getConnection().sendCommand("xianmen duel stop");
        }
    }
    void resumeNext(Minecraft mc){
        if(++after==5){
            checkCamera(mc);
            checkSession=false;
            server(mc,p->{
                check(!cn.xianmen.cultivation.Cultivation.inDuel(p),"session active "+cycles);
                if(cycles==1)p.serverLevel().removeBlock(new BlockPos(240,-59,244),false);
                checkSession=true;
            });
        }
        if(after>=14&&checkSession){
            snap(mc,"outside"+cycles);
            log("recovered "+cycles+" position "+mc.player.position()+" health "+health);
            cycles++;
            after=endWait=0;
            action=entered=waitingClose=checkSession=false;t=87;
            if(cycles==4)exited=true;
        }
    }
    static void click(Screen s,int dx,int bottom,int button){
        double scale=Math.min(s.width/960.,s.height/540.);
        s.mouseClicked(s.width*.5+dx*scale,s.height-bottom*scale,button);
    }
    void controls(Minecraft mc,Screen s,Object v,String phase,int a)throws Exception{
        if(phase.equals("CHOOSE")){
            if(round==1){
                if(a==4)press(s,258); // steady camera
                if(a==19){
                    fixedEye=mc.getCameraEntity().position();
                    snap(mc,"fixed");
                    click(s,105,71,0);
                }
            }else if(round==2){
                check(n(v,"life")==100&&n(v,"mana")==1&&n(v,"rival")==107&&n(v,"counters")==0,"mouse "+v);
                if(a==6)press(s,51); // no mana
                if(a==12){snap(mc,"low");press(s,68);press(s,257);} // next is Ward
            }else{
                check(round==3&&n(v,"life")==95&&n(v,"dodges")==1&&n(v,"parries")==2
                    &&n(v,"counters")==0,"held K "+v);
                if(a==8){
                    s.keyReleased(75,0,0);
                    click(s,411,16,0);exited=true;
                }
            }
        }
        if(phase.equals("CAST")){
            check(mc.getCameraEntity().position().distanceTo(fixedEye)<.02,"steady camera drift");
            if(round==1&&a==51)click(s,0,58,0);
            if(round==2&&a==19)snap(mc,"ward");
        }
        if(phase.equals("VOLLEY")){
            if(round==1&&a==32)click(s,0,268,0);
            if(round==1&&a==60)click(s,0,268,1);
            if(round==2&&(a==28||a==62))s.keyPressed(75,0,0); // repeat without release
            if(round==2&&a==69)snap(mc,"held");
        }
    }
    void explore(Minecraft mc)throws Exception{
        outside++;
        if(outside==1){
            checkCamera(mc);
            check(mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE),"armor");
            server(mc,p->{
                check(mana(p)==13&&p.getHealth()==health,"real stats");
                log("actual mana "+mana+" to "+mana(p)+" health "+health+" preserved");
                check(!cn.xianmen.cultivation.Cultivation.inDuel(p),"session not released");
            });
            snap(mc,"normal");
        }
        if(outside==3)KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(75));
        if(outside==14){
            check(mc.screen!=null&&mc.screen.getClass().getSimpleName().equals("Ledger"),"K failed "+mc.screen);
            snap(mc,"ledger");mc.screen.onClose();
        }
        if(outside==19){
            check(mc.screen==null,"ledger did not close");
            mc.setWindowActive(true);
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.InputEvent.Key(67,0,1,0));
        }
        if(outside==25){
            check(mc.screen!=null&&mc.screen.getClass().getSimpleName().equals("SpellWheel"),"C failed "+mc.screen);
            snap(mc,"wheel");mc.screen.keyReleased(67,0,0);
        }
        if(outside==29){
            check(mc.screen==null,"wheel did not close");
            KeyMapping.click(mc.options.keySwapOffhand.getKey());
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.InputEvent.Key(70,0,1,0));
        }
        if(outside==37){
            check(mc.player.getOffhandItem().is(Items.DIAMOND_SWORD),"F failed with empty wheel");
            server(mc,p->p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("xianmen_cultivation:moon_glaive")))));
        }
        if(outside==45)KeyMapping.click(mc.options.keyAttack.getKey());
        if(outside==52){
            var map=Class.forName("cn.xianmen.cultivation.GlaiveComboFx").getDeclaredField("ACTIVE");
            map.setAccessible(true);
            check(((Map<?,?>)map.get(null)).containsKey(mc.player.getId()),"left click glaive");
            snap(mc,"glaive");log("K/C/F and air glaive OK");
        }
        if(outside==77)server(mc,p->p.teleportTo(p.serverLevel(),home.x,home.y,home.z,0,3));
        if(outside==109)KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(86));
        if(outside==149){
            check(cn.xianmen.sect.Book.flying()&&mc.getCameraEntity()!=mc.player,"V failed at "+home);
            snap(mc,"aerial");mc.screen.onClose();
        }
        if(outside==193){
            if(mc.screen!=null)mc.screen.onClose();
            check(mc.getCameraEntity()==mc.player&&mc.options.getCameraType()==original,"V restore");
            snap(mc,"after_aerial");log("V return OK");
        }
        if(outside>=205){log("COMPLETE controls frames="+frames);mc.stop();}
    }
    void battle(Minecraft mc)throws Exception{
        var s=mc.screen;
        check(mc.getCameraEntity()!=mc.player,"missing projection camera");
        boolean enteredBefore=entered;entered=true;
        Object v=read(s,"view");String phase=read(v,"phase").toString();
        round=n(v,"round");int a=n(s,"age");
        boolean start=serial!=n(v,"serial")||!enteredBefore;
        serial=n(v,"serial");
        priorAge=start?-1:observed;
        check(a>=priorAge,"rewound "+a+" after "+priorAge);
        observed=a;
        if(observed==priorAge)return;
        if(!last.equals(v.toString())){
            last=v.toString();
            if(start||n(v,"age")%10==0||phase.equals("RESULT")&&a<3)log(last+" local="+a);
        }
        if(a>135)throw new IllegalStateException("waiting "+v);
        switch(mode){
            case "stress" -> stress(mc,s,phase,a);
            case "loss" -> loss(mc,s,v,phase,a);
            case "resume" -> resume(mc,s,phase,a);
            case "controls" -> controls(mc,s,v,phase,a);
            case "boss_jiaolong" -> boss(mc,s,v,phase,a,"JIAO_LONG");
            case "boss_shanjun" -> boss(mc,s,v,phase,a,"SHAN_JUN");
            default -> play(mc,s,v,phase,a);
        }
    }
    void boss(Minecraft mc,Screen s,Object v,String phase,int a,String expected)throws Exception{
        check(read(v,"boss").toString().equals(expected),"wrong boss "+v);
        if(phase.equals("ENTER")&&a==12)snap(mc,expected.toLowerCase()+"-intro");
        if(phase.equals("CHOOSE")&&a>=8&&!exited){
            snap(mc,expected.toLowerCase()+"-choose");
            exited=true;s.onClose();
            log("boss identity and HUD OK "+expected);
        }
    }
    void open(Minecraft mc){
        if(mode.equals("stress"))mc.options.setCameraType(CameraType.values()[cycles%3]);
        original=mc.options.getCameraType();
        yaw=mc.player.getYRot();pitch=mc.player.getXRot();
        key=mode.equals("stress")&&cycles%2==1?"command":"G";
        if(mode.equals("boss_jiaolong")){key="command boss jiaolong";mc.getConnection().sendCommand("xianmen duel boss jiaolong");}
        else if(mode.equals("boss_shanjun")){key="command boss shanjun";mc.getConnection().sendCommand("xianmen duel boss shanjun");}
        else if(key.equals("command"))mc.getConnection().sendCommand("xianmen duel");
        else KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(71));
        log("requested "+key+" "+mc.player.position()+" camera "+original);
    }
    void tick(ClientTickEvent.Post ignored){
        var m=Minecraft.getInstance();
        try{
            check(fail.isEmpty(),fail);
            if(++age%200==0)log(mode+" tick="+age+" screen="+m.screen);
            if(age>3750)throw new IllegalStateException("timeout "+m.screen);
            if(!opened&&m.screen instanceof TitleScreen&&m.getOverlay()==null){
                opened=true;
                m.createWorldOpenFlows().createFreshLevel("DuelCheck",
                    new LevelSettings("DuelCheck",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(424242L,false,false),a->a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),m.screen);
                return;
            }
            if(mode.equals("controls")&&exited&&m.level!=null&&m.player!=null){explore(m);return;}
            if(m.screen!=null){
                String name=m.screen.getClass().getSimpleName();
                if(name.equals("DuelScreen")){battle(m);return;}
                if(name.equals("Naming"))for(var child:m.screen.children())if(child instanceof EditBox box)box.setValue("演武台");
                if(name.equals("Rite"))press(m.screen,32);
                if(name.equals("EntryScreen")||name.equals("Naming"))press(m.screen,257);
                return;
            }
            if(!opened||m.level==null||m.player==null||m.getOverlay()!=null||m.isPaused())return;
            if(waitingClose&&mode.equals("resume")){resumeNext(m);return;}
            if(exited){
                if(mode.equals("stress")&&cycles<19)nextCycle(m);
                else finish(m);
                return;
            }
            check(!entered,"exited prematurely "+last);
            if(++t==35)server(m,this::prepare);
            if(t==80)snap(m,"world");
            if(t==88)open(m);
            if(t==115)snap(m,"noentry");
            if(t==165)throw new IllegalStateException("could not open "+m.player.position()+" ground="+m.player.onGround());
        }catch(Throwable e){
            log("FAIL "+e);e.printStackTrace();
            if(m.player!=null)snap(m,"failure");m.stop();
        }
    }
}
