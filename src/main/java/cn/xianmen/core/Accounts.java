package cn.xianmen.core;

import net.minecraft.nbt.*;

public final class Accounts {
    private Accounts(){}
    public static void record(CompoundTag d,String title,int delta){
        var log=d.getList("ledger",10);
        var row=new CompoundTag();
        row.putString("title",title);row.putInt("amount",delta);
        row.putInt("day",d.getInt("days")+1);
        log.add(0,row);while(log.size()>8)log.remove(log.size()-1);
        d.put("ledger",log);
    }
}
