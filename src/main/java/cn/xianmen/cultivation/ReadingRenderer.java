package cn.xianmen.cultivation;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

final class ReadingRenderer {
    static void properties(FMLClientSetupEvent event){
        event.enqueueWork(()->{
            var key=ResourceLocation.fromNamespaceAndPath("xianmen","reading_model");
            ItemPropertyFunction model=(stack,world,entity,seed)->{
                int book=BookReading.bookId(stack,BookReading.clientNext);
                return book<0?0:1+BookReading.tier(book);
            };
            ItemProperties.register(Items.BOOK,key,model);
            ItemProperties.register(Items.ENCHANTED_BOOK,key,model);
        });
    }
}