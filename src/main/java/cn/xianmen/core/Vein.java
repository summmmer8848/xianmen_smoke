package cn.xianmen.core;

import net.minecraft.server.level.ServerLevel;

public final class Vein {
    private Vein(){}
    public static int read(ServerLevel w,Register.Home h){
        var d=h.school();long now=w.getGameTime();
        if(!d.contains("pulse")){
            d.putLong("pulse",now);d.putInt("qi",360);Register.world(w).setDirty();
        }
        long elapsed=(now-d.getLong("pulse"))/1200;
        if(elapsed>0){
            d.putLong("pulse",d.getLong("pulse")+elapsed*1200);
            d.putInt("qi",Math.min(600,d.getInt("qi")+12*(int)Math.min(elapsed,30)));
            Register.world(w).setDirty();
        }
        return d.getInt("qi");
    }
    public static boolean spend(ServerLevel w,Register.Home h,int cost){
        int q=read(w,h);
        if(cost<0||q<cost)return false;
        h.school().putInt("qi",q-cost);Register.world(w).setDirty();return true;
    }
}
