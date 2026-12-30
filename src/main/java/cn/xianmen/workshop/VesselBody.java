package cn.xianmen.workshop;

import cn.xianmen.core.DaoCatalog;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.*;

final class VesselBody extends BlockEntity {
    static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,Workshop.ID);
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<VesselBody>> TYPE=TYPES.register("vessel_body",()->
        BlockEntityType.Builder.of(VesselBody::new,Kiln.ALCHEMY.get(),Kiln.SMITH.get()).build(null));
    private static final List<DaoCatalog.Appearance> POTS=styles(false),DINGS=styles(true);
    private static List<DaoCatalog.Appearance> styles(boolean smith){
        return DaoCatalog.VESSELS.stream().filter(s->s.id().contains("lian_dan_lu")!=smith).toList();
    }
    private int style;
    long hotUntil;
    VesselBody(BlockPos at,BlockState state){super(TYPE.get(),at,state);}
    private List<DaoCatalog.Appearance> styles(){return ((Kiln)getBlockState().getBlock()).forge?DINGS:POTS;}
    DaoCatalog.Appearance skin(){var list=styles();return list.get(Math.floorMod(style,list.size()));}
    void next(){
        style=(style+1)%styles().size();
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    @Override public boolean triggerEvent(int type,int value){
        if(type!=1)return super.triggerEvent(type,value);
        hotUntil=level.getGameTime()+25;
        return true;
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider provider){
        super.saveAdditional(tag,provider);tag.putInt("style",style);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider provider){
        super.loadAdditional(tag,provider);style=tag.getInt("style");
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider){return saveWithoutMetadata(provider);}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
