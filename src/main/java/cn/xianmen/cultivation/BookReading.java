package cn.xianmen.cultivation;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class BookReading {
    static int bookId(ItemStack stack,int fallback){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data!=null){
            var tag=data.copyTag();
            if(tag.contains("xianmen_book")){
                if(!tag.contains("xianmen_book",net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))return -1;
                int id=tag.getInt("xianmen_book");
                return id<0?fallback:id<Scripture.BOOKS.length?id:-1;
            }
        }
        return stack.is(Items.BOOK)||stack.is(Items.ENCHANTED_BOOK)?fallback:-1;
    }
    static int next(CompoundTag d){
        for(int i=0;i<Scripture.BOOKS.length;i++)
            if(Scripture.level(d,i)==0&&d.getInt("stage")>=Scripture.BOOKS[i].stage())return i;
        return -1;
    }
    static int tier(int id){
        if(id<6)return 0;
        return id>=SpellPort.FIRST?Math.clamp(SpellPort.ALL[id-SpellPort.FIRST].tier(),1,5)
                :Math.clamp(1+Dao.realm(Scripture.BOOKS[id].stage()),1,5);
    }

    static int clientNext=-1;

    static void use(PlayerInteractEvent.RightClickItem event){
        var player=event.getEntity();
        var stack=event.getItemStack();
        int id=player instanceof ServerPlayer p
                ?bookId(stack,next(Cultivation.data(p)))
                :bookId(stack,clientNext);
        if(id<0)return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if(!(player instanceof ServerPlayer p)||p.isSpectator()||Cultivation.locked(p))return;
        var d=Cultivation.data(p);
        if(Scripture.learn(p,d,id,true)){
            if(Entries.has(d,"scholar")&&p.getRandom().nextInt(20)==0)
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("书香门第 · 原书保留"),true);
            else stack.shrink(1);
        }
    }
}
