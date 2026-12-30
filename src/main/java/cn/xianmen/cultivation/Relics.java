package cn.xianmen.cultivation;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.server.level.ServerPlayer;

final class Relics {
    static final String[] NAMES={"引气散","筑基丹","凝金丹","化婴丹","悟道丹","雪花钱","小暑钱","谷雨钱","灵脉结晶","金行精华","木行精华","水行精华","火行精华","土行精华","凝魂晶","悟道叶","回春丹","镇山印","离火珠","凝神簪","长生佩","流光镜","清心戒"};
    static final String[] IDS={"qi_powder","foundation_pill","core_pill","soul_pill","insight_pill","low_stone","mid_stone","high_stone","vein_crystal","metal","wood","water","fire","earth","soul_crystal","wisdom_leaf","heal_pill","seal","orb","pin","pendant","mirror","ring"};
    static final int[][] NEED={{0,1,5,4},{1,1,8,4,5,32},{2,1,9,2,10,2,11,2,12,2,13,2,6,8},
        {3,1,14,4,6,16},{4,1,15,8,7,4},
        {4,2,8,8,7,8},{4,3,14,8,7,16},{4,4,14,16,15,16,7,32},{4,6,8,32,14,32,15,32,7,64}};
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("xianmen_cultivation");
    static final List<DeferredItem<Item>> ALL=new ArrayList<>();
    static {
        for(String id:IDS)ALL.add(ITEMS.registerSimpleItem(id,new Item.Properties().stacksTo(ALL.size()<17?64:1)));
    }
    static void tab(BuildCreativeModeTabContentsEvent e){
        if(!e.getTabKey().location().toString().equals("minecraft:ingredients"))return;
        ALL.forEach(item->e.accept(item.toStack()));
        // BookReading consumes vanilla books with this stable ID, so expose the same stacks in creative.
        for(int id=0;id<Scripture.BOOKS.length;id++)e.accept(book(id));
        // The coin is registered by the xianmen item module, so add it to the same searchable tab.
        var gold=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.parse("xianmen:gold_essence_coin"));
        if(gold!=net.minecraft.world.item.Items.AIR)e.accept(gold.getDefaultInstance());
    }
    private static ItemStack book(int id){
        boolean technique=id>=SpellPort.FIRST;
        ItemStack stack=new ItemStack(technique?Items.ENCHANTED_BOOK:Items.BOOK);
        var tag=new CompoundTag();
        tag.putInt("xianmen_book",id);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME,Component.literal((technique?"招式书 · ":"功法书 · ")+Scripture.BOOKS[id].name()));
        return stack;
    }

    static int[] counts(ServerPlayer p){
        int[] a=new int[IDS.length];
        for(ItemStack s:p.getInventory().items) if(!s.isEmpty())
            for(int i=0;i<a.length;i++)if(s.is(ALL.get(i).get())) {a[i]+=s.getCount();break;}
        return a;
    }
    static void give(ServerPlayer p,int i,int count){
        p.getInventory().placeItemBackInInventory(new ItemStack(ALL.get(i).get(),count));
    }
    static void take(ServerPlayer p,int i,int n){
        for(ItemStack s:p.getInventory().items) if(s.is(ALL.get(i).get())){
            int amount=Math.min(s.getCount(),n);
            s.shrink(amount);n-=amount;if(n==0)return;
        }
        throw new IllegalStateException("Missing reserved item");
    }

    private static Item coin(int index){
        if(index<3)return ALL.get(5+index).get();
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.parse("xianmen:gold_essence_coin"));
    }
    static int[] coins(ServerPlayer p,int[] bag){
        int[] result={bag[5],bag[6],bag[7],0};
        Item gold=coin(3);
        for(var s:p.getInventory().items)if(!s.isEmpty()&&s.is(gold))result[3]+=s.getCount();
        return result;
    }
    // Simulate the debit and every stack of change before touching live inventory.
    // No placeItemBackInInventory here: overflows must never become world drops.
    static boolean pay(ServerPlayer p,int from,int count,int[] credit){
        Item source=coin(from);
        if(source==Items.AIR||count<=0)return false;
        var items=p.getInventory().items;
        ItemStack[] plan=items.toArray(ItemStack[]::new);
        for(int i=0;i<plan.length&&count>0;i++){
            var s=plan[i];
            if(s.isEmpty()||!s.is(source))continue;
            int debit=Math.min(count,s.getCount());
            plan[i]=s.copyWithCount(s.getCount()-debit);
            count-=debit;
        }
        if(count!=0)return false;
        for(int k=0;k<4;k++){
            int left=credit[k];
            if(left==0)continue;
            if(coin(k)==Items.AIR)return false;
            var target=new ItemStack(coin(k));
            for(int pass=0;pass<2&&left>0;pass++)for(int i=0;i<plan.length&&left>0;i++){
                var s=plan[i];
                if(pass==0?!ItemStack.isSameItemSameComponents(s,target):!s.isEmpty())continue;
                int n=Math.min(left,target.getMaxStackSize()-s.getCount());
                if(n<=0)continue;
                plan[i]=target.copyWithCount(s.getCount()+n);left-=n;
            }
            if(left>0)return false;
        }
        for(int i=0;i<plan.length;i++)if(plan[i]!=items.get(i))items.set(i,plan[i]);
        p.getInventory().setChanged();
        p.containerMenu.broadcastChanges();
        return true;
    }
}
