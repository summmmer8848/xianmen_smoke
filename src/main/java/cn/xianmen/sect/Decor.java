package cn.xianmen.sect;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;

/** Hanging decorations use vanilla support checks. They follow the template rotation
 * and break normally when the supporting wall or desk goes away. */
final class Decor {
    private final ServerLevel world;
    private final BlockPos origin;
    private final Rotation rotation;
    private Decor(ServerLevel w,BlockPos base,Rotation r){world=w;origin=base;rotation=r;}
    private BlockPos at(int x,int y,int z){return origin.offset(new BlockPos(x,y,z).rotate(rotation));}
    private void art(int x,int y,int z,Direction normal,String name){
        var pos=at(x,y,z);
        var registry=world.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT);
        var variant=registry.getHolder(net.minecraft.resources.ResourceKey.create(Registries.PAINTING_VARIANT,ResourceLocation.withDefaultNamespace(name)));
        if(variant.isEmpty())return;
        var p=new Painting(world,pos,rotation.rotate(normal),variant.get());
        if(p.survives())world.addFreshEntity(p);
    }
    private void desk(int x,int y,int z,boolean scroll){
        ornament(x,y,z,scroll?Items.FLOWER_BANNER_PATTERN:Items.WRITABLE_BOOK);
    }
    private void ornament(int x,int y,int z,Item item){
        var pos=at(x,y,z);
        if(!world.isEmptyBlock(pos)||!world.getEntitiesOfClass(ItemFrame.class,new AABB(pos)).isEmpty())return;
        var frame=new ItemFrame(world,pos,Direction.UP);
        if(!frame.survives())return;
        frame.setInvisible(true);
        var data=frame.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        data.putFloat("ItemDropChance",0f);
        frame.load(data);
        var stack=new ItemStack(item);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(816794));
        frame.setItem(stack,false);
        frame.setRotation(rotation.ordinal()*2);
        world.addFreshEntity(frame);
    }
    static void place(ServerLevel w,int kind,BlockPos origin,Rotation r){
        var room=new Decor(w,origin,r);
        switch(kind){
            case 9 -> {
                for(int s:new int[]{-1,1}){
                    room.art(7*s,8,-8,Direction.SOUTH,s>0?"match":"bust");
                    room.art(15*s,8,-8,Direction.SOUTH,s>0?"stage":"void");
                    for(int z:new int[]{-5,0,5}){
                        if(z!=5)room.desk(9*s,7,z-1,s>0);
                        room.desk(9*s,7,z+1,s<0);
                    }
                    for(int x:new int[]{7,15}){
                        room.desk(x*s-1,7,-7,false);
                        room.desk(x*s+1,7,-7,true);
                    }
                    room.art(19*s,7,0,s>0?Direction.WEST:Direction.EAST,s>0?"graham":"wanderer");
                }
            }
            case 0 -> {
                room.art(0,2,-2,Direction.SOUTH,"pool");
                for(int s:new int[]{-1,1})room.desk(s*5,2,5,s<0);
            }
            case 1,2 -> {
                room.art(0,3,-4,Direction.SOUTH,kind==1?"sunset":"courbet");
                for(int s:new int[]{-1,1})room.desk(3*s,2,3,s>0);
            }
            case 8 -> room.art(0,2,-6,Direction.SOUTH,"sea");
            case 10 -> {
                room.art(0,3,-6,Direction.SOUTH,"creebet");
                room.art(0,9,-4,Direction.SOUTH,"sunset");
                for(int s:new int[]{-1,1}){
                    room.desk(s*4,2,1,true);room.desk(s*4,2,2,false);
                }
            }
            case 13 -> room.art(0,2,1,Direction.NORTH,"pool");
        }
    }
}