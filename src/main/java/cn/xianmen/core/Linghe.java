package cn.xianmen.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;

public final class Linghe extends PathfinderMob {
    static final float HEIGHT=4.4f;
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"xianmen");
    static final DeferredHolder<EntityType<?>,EntityType<Linghe>> TYPE=TYPES.register("linghe",()->
        EntityType.Builder.of(Linghe::new,MobCategory.CREATURE).sized(1.35f,HEIGHT).eyeHeight(4.15f)
            .passengerAttachments(HEIGHT*38/59.48f).updateInterval(1).clientTrackingRange(10).build("xianmen:linghe"));

    static void register(IEventBus bus,DeferredRegister.Items items){
        TYPES.register(bus);
        var egg=items.register("linghe_spawn_egg",()->new DeferredSpawnEggItem(TYPE,0xf4f3ea,0xb82128,new Item.Properties()));
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS)e.accept(egg.get());
        });
        bus.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH,36).add(Attributes.MOVEMENT_SPEED,.20)
            .add(Attributes.STEP_HEIGHT,1).add(Attributes.SAFE_FALL_DISTANCE,128).build()));
    }

    private Linghe(EntityType<? extends Linghe> type,Level level){super(type,level);}

    static final int FORWARD=1, BACK=2, LEFT=4, RIGHT=8, UP=16, DOWN=32;
    private int keys,lastInput;
    private float bank,oldBank,flight,oldFlight;

    @Override protected InteractionResult mobInteract(Player p,InteractionHand hand){
        if(!isAlive()||isVehicle()||isPassenger()||p.isPassenger()||p.isSpectator()||p.isSecondaryUseActive())
            return InteractionResult.PASS;
        if(!level().isClientSide){
            if(!p.startRiding(this))return InteractionResult.FAIL;
            getNavigation().stop();
            setYRot(p.getYRot());
            yBodyRot=yHeadRot=getYRot();
            keys=0;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private Vec3 exit(Player rider){
        for(int radius=1;radius<=2;radius++)for(int[] offset:DismountHelper.offsetsForDirection(getDirection())){
            var pos=blockPosition().offset(radius*offset[0],0,radius*offset[1]);
            Vec3 point=DismountHelper.findSafeDismountLocation(rider.getType(),level(),pos,true);
            if(point!=null&&!getBoundingBox().intersects(rider.getDimensions(Pose.STANDING).makeBoundingBox(point)))return point;
        }
        return null;
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider){
        Vec3 point=rider instanceof Player p?exit(p):null;
        return point!=null?point:super.getDismountLocationForPassenger(rider);
    }

    void control(Player rider,int next){
        if(getFirstPassenger()!=rider||!isAlive()||(next&~63)!=0)return;
        boolean pressed=(next&DOWN)!=0&&(keys&DOWN)==0;
        keys=next;
        lastInput=tickCount;
        if(pressed&&onGround()&&exit(rider)!=null)rider.stopRiding();
    }

    private int axis(int positive,int negative){
        return ((keys&positive)!=0?1:0)-((keys&negative)!=0?1:0);
    }

    // The server moves the mount. Clients only send key changes, never vehicle coordinates.
    @Override public void travel(Vec3 input){
        if(!(getFirstPassenger() instanceof Player rider)){
            super.travel(input);
            return;
        }
        if(!level().isClientSide){
            if(tickCount-lastInput>15)keys=0;
            int lift=axis(UP,DOWN);
            boolean flying=!onGround()||lift>0;
            setYRot(Mth.wrapDegrees(getYRot()+axis(RIGHT,LEFT)*(flying?4.5f:6f)));
            yHeadRot=yBodyRot=getYRot();
            float yaw=getYRot()*Mth.DEG_TO_RAD;
            double speed=axis(FORWARD,BACK)*(flying?.54:.19);
            if(speed<0)speed*=.55;
            double vertical=flying?lift*.32:-.08;
            if(getY()+getBbHeight()>=level().getMaxBuildHeight())vertical=Math.min(0,vertical);
            Vec3 target=new Vec3(-Mth.sin(yaw)*speed,vertical,Mth.cos(yaw)*speed);
            Vec3 velocity=getDeltaMovement().lerp(target,flying?.32:.6);
            if(!flying)velocity=velocity.with(net.minecraft.core.Direction.Axis.Y,-.08);
            setDeltaMovement(velocity);
            move(MoverType.SELF,velocity);
            // Keep a walking rider on the next tread, without pulling a flying bird down.
            if(!flying&&!onGround()&&velocity.horizontalDistanceSqr()>1.e-5
                && !level().noCollision(this,getBoundingBox().move(0,-maxUpStep(),0))){
                move(MoverType.SELF,new Vec3(0,-maxUpStep(),0));
            }
            resetFallDistance();
            rider.resetFallDistance();
        }
        calculateEntityAnimation(false);
    }

    public float bank(float partial){return Mth.lerp(partial,oldBank,bank);}
    public float wingBeat(float partial){return Mth.cos((tickCount-start+partial)*(Mth.TWO_PI/24));}
    public float flight(float partial){return Mth.lerp(partial,oldFlight,flight);}

    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new WaterAvoidingRandomStrollGoal(this,.65){
            @Override public boolean canUse(){
                return tickCount>300 && !isVehicle() && !level().isNight() && super.canUse();
            }
        });
    }

    // Animation clocks belong to each client-side entity, never the shared renderer.
    String clip="idle",previous="idle";
    int start,previousStart,transition;
    private int airborne,stepUntil;

    @Override public void tick(){
        Vec3 before=position();
        super.tick();
        boolean air=!onGround()&&!isInWaterOrBubble()&&!isInLava()&&!isPassenger();
        if(air&&!isVehicle()&&!isNoAi()&&getDeltaMovement().y<-.12){
            setDeltaMovement(getDeltaMovement().multiply(1,.6,1));
            resetFallDistance();
        }
        if(!level().isClientSide)return;
        // Stationary NoAI mobs may never receive a ground flag from movement.
        if(air && isNoAi())air=level().noCollision(this,getBoundingBox().move(0,-.05,0));
        int wasAirborne=airborne;
        airborne=air?airborne+1:0;
        if(isVehicle())yBodyRot=yHeadRot=getYRot();
        float turn=Mth.wrapDegrees(yBodyRot-yBodyRotO);
        oldBank=bank;
        oldFlight=flight;
        flight=Mth.approach(flight,airborne>3?1:0,.16f);
        bank=Mth.lerp(.28f,bank,flight*Mth.clamp(turn/4.5f,-1,1));
        int age=tickCount-start;
        Vec3 delta=position().subtract(before);
        double rise=delta.y;
        boolean stepping=onGround()&&wasAirborne<=3&&oldFlight==0&&hurtTime==0&&!isInLiquid()
            &&delta.horizontalDistanceSqr()>1.e-5&&delta.horizontalDistanceSqr()<1
            &&Math.abs(rise)>.025&&Math.abs(rise)<=maxUpStep()+.01;
        String next;
        if(airborne>3){
            next=bank>.23f?"turn_right":bank< -.23f?"turn_left":"fly";
        }else if(stepping){
            stepUntil=tickCount+6;
            next=rise>0?"step_up":"step_down";
        }else if(clip.startsWith("step_")&&tickCount<stepUntil&&hurtTime==0&&!isInLiquid()){
            next=clip;
        }else if(walkAnimation.speed()>.04f||isInWaterOrBubble()||hurtTime>0)next="walk";
        else if(level().isNight()&&!isVehicle()){
            next=clip.equals("sleep")||clip.equals("sleep_in")&&age>=48?"sleep":"sleep_in";
        }else if(clip.equals("sleep")||clip.equals("sleep_out")&&age<48)next="sleep_out";
        else if(!isVehicle()&&(clip.equals("idle")&&age>=288||clip.equals("one_leg")&&age<100))next="one_leg";
        else next="idle";
        // The first six seconds loop upright. Keep the rider clear of the preening arc.
        if(next.equals(clip)&&!(isVehicle()&&clip.equals("idle")&&age>=120))return;
        previous=clip;
        previousStart=start;
        transition=tickCount;
        if(!(airborne>3&&isFlight(clip)))start=tickCount;
        clip=next;
    }

    static boolean isFlight(String clip){return clip.equals("fly")||clip.startsWith("turn_");}
}
