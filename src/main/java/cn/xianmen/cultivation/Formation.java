package cn.xianmen.cultivation;

import cn.xianmen.core.*;
import cn.xianmen.workshop.Workshop;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import static cn.xianmen.cultivation.Cultivation.*;

final class Formation {
    static final String[] LABEL={"聚灵","护山","五行","雷引","回春","挪移","润泽","困魔"};
    static final String[] INFO={"洞府境起辅助回灵","护持阵内的布阵者","五行轮转，灼烧、冰缓、击退、破甲、束缚","每五秒雷击阵中敌人","每秒回复自身气血","先立起点，再对另一阵眼点挪移，潜行往返","每五秒润泽周围耕地","令入阵之敌虚弱、迟缓"};
    static void act(ServerPlayer p,CompoundTag d,int id){
        if(id==9){d.remove("formation");sync(p,d,"已收阵，余灵保留");return;}
        if(id>8||id<0)return;
        if(id==0&&d.getInt("stage")<6){sync(p,d,"洞府境方可聚灵");return;}
        if(id==8){
            if(d.getInt("charge")>3540){sync(p,d,"阵法余灵已满");return;}
            if(!p.isCreative()&&Relics.counts(p)[5]==0){sync(p,d,"需要一枚雪花钱");return;}
            if(!p.isCreative())Relics.take(p,5,1);
            d.putInt("charge",d.getInt("charge")+60);
            sync(p,d,"续阵六十秒");return;
        }
        var w=p.serverLevel();var h=Xianmen.home(p);
        if(w.dimension()!=Level.OVERWORLD||!(p.pick(6,1,false) instanceof BlockHitResult hit)
            ||hit.getType()!=HitResult.Type.BLOCK||!Workshop.arrayReady(w,h,hit.getBlockPos())){
            sync(p,d,"请面向领地内四脚齐全的引流盘");return;
        }
        if(d.getInt("charge")<=0){sync(p,d,"请先注入雪花钱");return;}
        BlockPos at=hit.getBlockPos();
        var a=d.getCompound("formation");
        if(id==5&&a.getInt("type")==5&&at.asLong()!=a.getLong("pos")){
            a.putLong("exit",at.asLong());
        }else{
            a=new CompoundTag();a.putInt("type",id);a.putLong("pos",at.asLong());
            d.put("formation",a);
        }
        if(!h.school().getBoolean("attuned"+id)){
            Craft.ARRAY.award(h.school(),"array"+id);h.school().putBoolean("attuned"+id,true);Register.get(p).setDirty();
        }
        sync(p,d,id==5&&!a.contains("exit")?"阵首已定，再选另一处阵眼":LABEL[id]+"阵已开启");
    }
    static void pulse(ServerPlayer p,CompoundTag d){
        var w=p.serverLevel();var a=d.getCompound("formation");
        if(w.dimension()!=Level.OVERWORLD||d.getInt("charge")<=0||locked(p)||p.isSpectator())return;
        BlockPos at=BlockPos.of(a.getLong("pos"));
        int id=a.getInt("type");
        if(id==0&&d.getInt("stage")<6||id==5&&!a.contains("exit"))return;
        BlockPos to=BlockPos.of(a.getLong("exit"));
        if(id==5&&to.closerToCenterThan(p.position(),2)){var swap=to;to=at;at=swap;}
        if(!at.closerToCenterThan(p.position(),24)||!Workshop.arrayReady(w,Xianmen.home(p),at))return;
        var c=at.getCenter();boolean near=c.distanceToSqr(p.position())<64;
        int second=p.tickCount/20;
        if(id==5){
            if(!p.isShiftKeyDown()||c.distanceToSqr(p.position())>=4||a.getLong("next")>w.getGameTime()
                ||!Workshop.arrayReady(w,Xianmen.home(p),to)||!w.isEmptyBlock(to.above())||!w.isEmptyBlock(to.above(2)))return;
            a.putLong("next",w.getGameTime()+80);p.teleportTo(to.getX()+.5,to.getY()+1,to.getZ()+.5);
        }
        d.putInt("charge",d.getInt("charge")-1);
        for(int k=0;k<6;k++){
            double angle=k*Math.PI/3+second*.33;
            w.sendParticles(ParticleTypes.ENCHANT,c.x+2*Math.cos(angle),c.y+.6,c.z+2*Math.sin(angle),1,0,.25,0,.03);
        }
        if(id==0&&near&&d.getInt("stage")>=6)refill(p,3);
        if(id==1&&near)p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,50,0));
        if(id==4&&near)p.heal(1);
        if(id==6&&second%5==0){
            for(var b:BlockPos.betweenClosed(at.offset(-6,-1,-6),at.offset(6,1,6))){
                if(!w.hasChunkAt(b))continue;
                var s=w.getBlockState(b);
                if(s.is(Blocks.FARMLAND)&&s.getValue(FarmBlock.MOISTURE)<7)w.setBlock(b,s.setValue(FarmBlock.MOISTURE,7),2);
            }
        }
        if(id==7||((id==2||id==3)&&second%5==0)){
            int count=0;
            for(var e:w.getEntitiesOfClass(Mob.class,new AABB(at).inflate(8,4,8),m->m instanceof Enemy&&m.isAlive())){
                if(id==3){
                    e.hurt(w.damageSources().indirectMagic(p,p),8+rank(p)*2);
                    w.sendParticles(ParticleTypes.ELECTRIC_SPARK,e.getX(),e.getY()+1,e.getZ(),10,.2,1,.2,.03);
                }else if(id==7){
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,45,3));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,45,1));
                }else switch((second/5)%5){
                    case 0 -> e.igniteForSeconds(4);
                    case 1 -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,100,2));
                    case 2 -> e.push((e.getX()-c.x)*.2,.35,(e.getZ()-c.z)*.2);
                    case 3 -> e.hurt(w.damageSources().indirectMagic(p,p),12);
                    case 4 -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,80,9));
                }
                if(++count>=8)break;
            }
        }
    }
}
