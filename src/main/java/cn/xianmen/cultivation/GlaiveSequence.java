package cn.xianmen.cultivation;

/** Source frames are at 30 Hz. Slow down the very fast arcs, compress holds. */
final class GlaiveSequence {
    record Clip(int hit, float flash, float ground, int[] ticks, float[] frames) {
        int length(){ return ticks[ticks.length-1]; }
        float frame(float age){
            if(age<=0)return frames[0];
            for(int i=1;i<ticks.length;i++)if(age<=ticks[i])
                return frames[i-1]+(frames[i]-frames[i-1])*(age-ticks[i-1])/(ticks[i]-ticks[i-1]);
            return frames[frames.length-1];
        }
    }
    static final float TRAIL=2.13f, CHARGE=131.44f;
    static final int GRACE=10;
    private static final Clip[] CLIPS={
        new Clip(9,32.18f,33.43f,new int[]{0,5,8,9,11,14},new float[]{0,27,32.18f,33.43f,36,43}),
        new Clip(6,50.07f,51.55f,new int[]{0,4,5,6,9,12},new float[]{43,49,50.07f,51.55f,55,65}),
        new Clip(13,103.29f,-1,new int[]{0,4,8,11,13,14,17},new float[]{65,80,95,101,103.29f,105,116}),
        new Clip(16,165.18f,169.49f,new int[]{0,4,10,12,16,19,23},new float[]{116,131.44f,160,165.18f,169.49f,179,210})
    };
    static Clip clip(int stage){return CLIPS[stage-1];}
    int stage, target;
    long start;
    boolean struck;
    private final java.util.ArrayDeque<Integer> queue=new java.util.ArrayDeque<>(3);
    long age(long now){return now-start;}
    boolean expired(long now){return stage==0||age(now)<0||age(now)>clip(stage).length()+GRACE;}
    boolean press(long now,int id){
        if(!expired(now)&&(age(now)<clip(stage).length()||!queue.isEmpty())){
            if(queue.size()<3)queue.addLast(id);
            return false;
        }
        return begin(now,id);
    }
    private boolean begin(long now,int id){
        boolean reset=expired(now);
        if(reset)queue.clear();
        stage=reset?1:stage%4+1;
        start=now; target=id; struck=false;
        return true;
    }
    boolean advance(long now){
        return !queue.isEmpty() && age(now)>=clip(stage).length() && begin(now,queue.removeFirst());
    }
    boolean impact(long now){
        if(struck||age(now)<clip(stage).hit())return false;
        struck=true;
        return true;
    }
}
