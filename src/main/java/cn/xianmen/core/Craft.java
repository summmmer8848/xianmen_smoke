package cn.xianmen.core;

import net.minecraft.nbt.CompoundTag;

public enum Craft {
    HERBS("灵植","plantXp","xianmen_farming:herb"),
    ALCHEMY("炼丹","pillXp","xianmen_workshop:pill"),
    SMITH("炼器","forgeXp","xianmen_workshop:plate"),
    TALISMAN("制符","charmXp","xianmen_workshop:charm"),
    ARRAY("布阵","arrayXp","xianmen_workshop:post");
    public final String name,key,icon;
    public static final int SKILLED=50;
    Craft(String n,String k,String i){name=n;key=k;icon=i;}
    public int xp(CompoundTag data){return data.getInt(key);}
    public boolean skilled(CompoundTag data){return xp(data)>=SKILLED;}
    public int award(CompoundTag data,String recipe){
        var learned=data.getCompound("patterns");
        boolean fresh=!learned.getBoolean(recipe)&&!(xp(data)>0&&recipe.equals(key));
        learned.putBoolean(recipe,true);data.put("patterns",learned);
        int next=xp(data)+(fresh?15:5);
        data.putInt(key,next);return next;
    }
    public int award(CompoundTag data){return award(data,key);}
}
