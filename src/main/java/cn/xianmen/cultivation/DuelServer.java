package cn.xianmen.cultivation;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static cn.xianmen.cultivation.DuelBout.*;
import static cn.xianmen.cultivation.DuelWire.*;

/** Server-thread only. The opponent is a virtual training target, never a saved entity. */
final class DuelServer {
    private static final AtomicLong IDS=new AtomicLong();
    private static final Map<ServerPlayer,DuelServer> LIVE=new IdentityHashMap<>();
    private final DuelBout bout;
    private final long id=IDS.incrementAndGet();
    private final ServerLevel world;
    private final Vec3 origin, target;
    private final int slot;
    private final BossKind boss;

    private DuelServer(ServerPlayer p,Vec3 target,BossKind boss){
        world=p.serverLevel(); origin=p.position(); this.target=target; slot=p.getInventory().selected; this.boss=boss; this.bout=new DuelBout(boss);
    }
    static void init(IEventBus bus){
        bus.addListener(DuelServer::commands);
        bus.addListener(DuelServer::tick);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)LIVE.remove(p);
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)stop(p);
        });
        bus.addListener((ServerStoppedEvent e)->LIVE.clear());
    }
    private static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("xianmen").then(Commands.literal("duel")
            .executes(ctx->open(ctx.getSource().getPlayerOrException(),BossKind.NONE)?1:0)
            .then(Commands.literal("boss").then(Commands.literal("jiaolong").executes(ctx->open(ctx.getSource().getPlayerOrException(),BossKind.JIAO_LONG)?1:0)).then(Commands.literal("shanjun").executes(ctx->open(ctx.getSource().getPlayerOrException(),BossKind.SHAN_JUN)?1:0)))
            .then(Commands.literal("stop").executes(ctx->{stop(ctx.getSource().getPlayerOrException());return 1;}))));
    }
    static boolean playing(ServerPlayer p){return LIVE.containsKey(p);}
    static void stop(ServerPlayer p){
        DuelServer old=LIVE.remove(p);
        if(old!=null)Report.close(old.id).send(p);
    }
    private static boolean reject(ServerPlayer p,String reason){
        p.displayClientMessage(Component.literal("演武台 · "+reason),true);
        return false;
    }
    private static boolean solo(ServerPlayer p){
        return p.server.isSingleplayer()&&!p.server.isPublished()&&p.server.getPlayerCount()==1
            &&p.server.isSingleplayerOwner(p.getGameProfile());
    }
    private static boolean ready(ServerPlayer p){
        var d=Cultivation.data(p);
        return !d.getBoolean("training")&&!d.getBoolean("meditate")
                &&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&p.onGround()&&!p.isPassenger()&&!p.isSleeping()
                &&!p.isInWaterOrBubble()&&!p.isInLava()&&!p.isOnFire()&&!p.isUsingItem()&&p.hurtTime==0
                &&!p.getAbilities().flying&&!Cultivation.locked(p)&&!Practice.breathing(d);
    }
    private static boolean open(ServerPlayer p,BossKind boss){
        if(playing(p))return false;
        if(!solo(p))return reject(p,"仅限未对局域网开放的单人世界");
        if(!ready(p)||p.containerMenu!=p.inventoryMenu)return reject(p,"请先完成命格选择，收功并在安全地面站稳");
        if(Cultivation.data(p).contains("chant")||FiveArts.busy(p)||FlyingSword.busy(p)||GlaiveCombo.busy(p))
            return reject(p,"请等上一招收势后再试");
        Vec3 at=arena(p);
        if(at==null)return reject(p,"面向前方约 8 格的平坦空地，再开始试法");
        var fight=new DuelServer(p,at,boss);
        LIVE.put(p,fight);
        fight.report(p);
        return true;
    }
    private static boolean loaded(ServerLevel w,BlockPos a,BlockPos b){
        int minX=(Math.min(a.getX(),b.getX())-2)>>4, maxX=(Math.max(a.getX(),b.getX())+2)>>4;
        int minZ=(Math.min(a.getZ(),b.getZ())-2)>>4, maxZ=(Math.max(a.getZ(),b.getZ())+2)>>4;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(!w.getChunkSource().hasChunk(x,z))return false;
        return true;
    }
    // Sample only loaded ground. Never teleport the player or generate chunks for a cutaway.
    private static Vec3 arena(ServerPlayer p){
        ServerLevel w=p.serverLevel();
        for(int angle:new int[]{0,18,-18,36,-36}){
            Vec3 forward=Vec3.directionFromRotation(0,p.getYRot()+angle);
            for(int range:new int[]{9,8,7}){
                Vec3 end=p.position().add(forward.scale(range));
                BlockPos pos=BlockPos.containing(end);
                if(!loaded(w,p.blockPosition(),pos)||!w.getWorldBorder().isWithinBounds(pos))continue;
                var floor=w.clip(new ClipContext(end.add(0,1.51,0),end.add(0,-1.51,0),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                if(floor.getType()!=HitResult.Type.BLOCK)continue;
                Vec3 at=floor.getLocation();
                AABB body=new AABB(at.add(-.68,.03,-.68),at.add(.68,3.04,.68));
                if(!w.noCollision(body)||w.containsAnyLiquid(body)||!w.getEntitiesOfClass(LivingEntity.class,body).isEmpty())continue;
                if(clear(p,at))return at;
            }
        }
        return null;
    }
    private static boolean clear(ServerPlayer p,Vec3 at){
        return p.level().clip(new ClipContext(p.position().add(0,1.25,0),at.add(0,1.45,0),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private boolean valid(ServerPlayer p){
        return p.serverLevel()==world&&p.getInventory().selected==slot&&p.position().distanceToSqr(origin)<.16
            &&ready(p)&&solo(p)&&p.containerMenu==p.inventoryMenu;
    }
    private static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var fight=LIVE.get(p);
        if(fight==null)return;
        if(!fight.valid(p)||p.tickCount%10==0&&!clear(p,fight.target)){
            stop(p); reject(p,"场地或状态改变，已结束切磋"); return;
        }
        boolean changed=fight.bout.tick();
        var v=fight.bout.view();
        if(v.age()>=6000||v.phase()==Phase.RESULT&&v.age()>=600){stop(p);return;}
        if(changed||v.syncClock())fight.report(p);
    }
    private void report(ServerPlayer p){new Report(id,origin,target,bout.view()).send(p);}
    static void receive(ServerPlayer p,Command c){
        if(c.op()==Op.OPEN){if(c.match()==0)open(p,BossKind.NONE);return;}
        var fight=LIVE.get(p);
        if(fight==null||c.match()!=fight.id)return;
        if(c.op()==Op.LEAVE||!fight.valid(p)){stop(p);return;}
        var b=fight.bout;
        if(c.serial()!=b.view().serial())return;
        if(c.op()==Op.RETRY){
            if(b.view().phase()==Phase.RESULT){
                var fresh=new DuelServer(p,fight.target,fight.boss);
                LIVE.put(p,fresh);
                fresh.report(p);
            }
            return;
        }
        boolean changed=switch(c.op()){
            case AZURE,SUN,STORM,WARD -> b.choose(c.serial(),Art.valueOf(c.op().name()));
            case BOOST,DODGE,PARRY -> b.press(c.serial(),c.beat(),Input.valueOf(c.op().name()),c.stamp());
            default -> false;
        };
        if(changed)fight.report(p);
    }
}


