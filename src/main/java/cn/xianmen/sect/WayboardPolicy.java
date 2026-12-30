package cn.xianmen.sect;

public final class WayboardPolicy {
    // Only working buildings. The four imported test structures keep their original geometry.
    public static boolean functional(int kind){
        return switch(kind){
            case 0,1,2,7,8,9,10,11,12,13 -> true;
            default -> false;
        };
    }
}
