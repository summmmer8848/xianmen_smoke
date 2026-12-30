package cn.xianmen.sect;

import cn.xianmen.core.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** The server identifies a site by its registered position, never by player-authored text. */
final class Wayboard {
    static void install(ServerLevel w,CompoundTag tag,String key,int kind,Blueprint plan,BlockPos base,int turn){
        if(!WayboardPolicy.functional(kind)||tag.contains(key))return;
        boolean hall=plan==Blueprint.ALL[9];
        boolean rear=plan==Blueprint.ALL[13];
        int edge=hall?11:plan.d;
        var state=Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION,rear?8:0).rotate(Blueprint.ROT[turn]);
        for(int j=0;j<=Math.min(6,edge);j++)for(int x:new int[]{3,-3,2,-2,4,-4,1,-1}){
            if(Math.abs(x)>plan.w)continue;
            var at=base.offset(new BlockPos(x,hall?6:1,(rear?-1:1)*(edge-j)).rotate(Blueprint.ROT[turn]));
            if(w.getBlockEntity(at) instanceof SignBlockEntity existing
                &&existing.getPersistentData().contains("xianmenSite")
                &&existing.getPersistentData().getLong("xianmenSite")==base.asLong()){
                tag.putLong(key,at.asLong());return;
            }
            if(!w.isEmptyBlock(at)||!w.isEmptyBlock(at.above())||!state.canSurvive(w,at))continue;
            if(!w.setBlock(at,state,3)||!(w.getBlockEntity(at) instanceof SignBlockEntity sign))continue;
            sign.getPersistentData().putLong("xianmenSite",base.asLong());
            var text=new SignText().setMessage(0,Component.literal("◇ ─── ◇"))
                .setMessage(1,Component.literal(plan.name)).setMessage(2,Component.literal("右键管理"))
                .setColor(DyeColor.YELLOW).setHasGlowingText(true);
            sign.setText(text,true);sign.setText(text,false);sign.setWaxed(true);sign.setChanged();
            w.sendBlockUpdated(at,state,state,3);
            tag.putLong(key,at.asLong());return;
        }
    }
    static void main(ServerLevel w,Register.Home h){
        var tag=h.school();
        if(!tag.getBoolean("palace"))return;
        install(w,tag,"hallSign",9,Blueprint.ALL[9],h.center().below(5),0);
        install(w,tag,"lodgeSign",13,Blueprint.ALL[13],h.quartersOrigin().offset(0,0,12),0);
    }
    static void site(ServerLevel w,CompoundTag tag){
        install(w,tag,"sign",tag.getInt("kind"),Blueprint.recorded(tag),Sites.base(tag),tag.getInt("turn"));
    }
    static void migrate(ServerPlayer p,Register.Home h){
        if(h.school().getBoolean("wayboards"))return;
        var w=p.server.overworld();
        main(w,h);
        for(var item:Sites.sites(h))site(w,(CompoundTag)item);
        h.school().putBoolean("wayboards",true);Register.get(p).setDirty();
    }
    private static boolean matches(CompoundTag tag,String id,long pos){
        return tag.contains(id)&&tag.getLong(id)==pos;
    }
    static void use(PlayerInteractEvent.RightClickBlock e){
        if(!e.getLevel().getBlockState(e.getPos()).is(Blocks.DARK_OAK_SIGN))return;
        if(!(e.getEntity() instanceof ServerPlayer p)||p.serverLevel()!=p.server.overworld()||!p.canInteractWithBlock(e.getPos(),0))return;
        var h=Xianmen.home(p);if(h==null)return;
        var d=h.school();long pos=e.getPos().asLong();
        int index=matches(d,"hallSign",pos)?0:matches(d,"lodgeSign",pos)?1:-1;
        var sites=Sites.sites(h);
        for(int i=0;index<0&&i<sites.size();i++)if(WayboardPolicy.functional(sites.getCompound(i).getInt("kind"))&&matches(sites.getCompound(i),"sign",pos))index=i+2;
        if(index<0)return;
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        if(e.getHand()==InteractionHand.MAIN_HAND)Sect.action(p,0,0,null,null,index);
    }
}
