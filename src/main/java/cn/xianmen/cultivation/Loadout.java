package cn.xianmen.cultivation;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;

public final class Loadout {
    private Loadout(){}
    static final int SIZE=8, PAGES=25, TOTAL=SIZE*PAGES, MANUALS=6;
    static final int PAGE=20000, EDIT=21000, TOGGLE=80000;

    public interface Data {
        int getInt(String key);
        int[] getIntArray(String key);
        void putInt(String key,int value);
        void putIntArray(String key,int[] value);
        void remove(String key);
        boolean contains(String key);
    }
    private record Saved(CompoundTag tag) implements Data {
        public int getInt(String key){return tag.getInt(key);}
        public int[] getIntArray(String key){return tag.getIntArray(key);}
        public void putInt(String key,int value){tag.putInt(key,value);}
        public void putIntArray(String key,int[] value){tag.putIntArray(key,value);}
        public void remove(String key){tag.remove(key);}
        public boolean contains(String key){return tag.contains(key);}
    }
    static void normalize(CompoundTag d,int end){Rules.normalize(new Saved(d),end);}
    static boolean edit(CompoundTag d,int code,int end){return Rules.edit(new Saved(d),code,end);}
    static int active(CompoundTag d,int id){return Rules.active(new Saved(d),id);}
    static boolean equippedSpell(CompoundTag d,int id){return Rules.equippedSpell(new Saved(d),id);}
    static int hearts(CompoundTag d){
        return active(d,0)+active(d,1)+active(d,2);
    }
    static int[] current(CompoundTag d){
        int start=d.getInt("wheelPage")*SIZE;
        return Arrays.copyOfRange(d.getIntArray("wheelSlots"),start,start+SIZE);
    }

    public static final class Rules {
        private Rules(){}
        public static int limit(Data d){
            return new Realms.Pair(d.getInt("stage"),d.getInt("martial")).manualLimit();
        }
        private static boolean known(Data d,int id,int end){
            return id>=MANUALS&&id<end&&d.getInt("book"+id)>0;
        }
        private static boolean contains(int[] a,int start,int end,int id){
            for(int i=start;i<end;i++)if(a[i]==id)return true;
            return false;
        }

        // Presence of the arrays distinguishes an intentionally empty loadout from legacy data.
        public static void normalize(Data d,int end){
            int page=d.getInt("wheelPage");
            d.putInt("wheelPage",page>=0&&page<PAGES?page:0);
            boolean legacy=!d.contains("wheelSlots");
            int[] slots=Arrays.copyOf(d.getIntArray("wheelSlots"),TOTAL);
            if(legacy){
                for(int i=0;i<SIZE;i++)slots[i]=d.getInt("slot"+i);
            }
            for(int i=0;i<TOTAL;i++){
                int id=slots[i];
                if(!known(d,id,end)||contains(slots,i-i%SIZE,i,id))slots[i]=0;
            }
            if(legacy&&Arrays.stream(slots).allMatch(id->id==0)){
                for(int i=0,id=MANUALS;id<end&&i<SIZE;id++)if(known(d,id,end))slots[i++]=id;
            }
            d.putIntArray("wheelSlots",slots);
            for(int i=0;i<SIZE;i++)d.remove("slot"+i);

            int[] old=d.contains("manuals")?d.getIntArray("manuals"):
                new int[]{d.getInt("heart")-1,d.getInt("art")-1};
            int[] manuals=new int[Math.min(MANUALS,limit(d))];
            int count=0;
            for(int id:old){
                if(count==manuals.length)break;
                if(id>=0&&id<MANUALS&&d.getInt("book"+id)>0&&!contains(manuals,0,count,id))
                    manuals[count++]=id;
            }
            d.putIntArray("manuals",Arrays.copyOf(manuals,count));
            d.remove("heart");
            d.remove("art");
        }

        public static int active(Data d,int id){
            int[] a=d.getIntArray("manuals");
            return contains(a,0,Math.min(a.length,limit(d)),id)?d.getInt("book"+id):0;
        }
        public static boolean equippedSpell(Data d,int id){
            int start=d.getInt("wheelPage")*SIZE;
            int[] slots=d.getIntArray("wheelSlots");
            return id>=MANUALS&&start>=0&&start<=slots.length-SIZE&&contains(slots,start,start+SIZE,id);
        }

        // Called only for the open, stage-matched view. An existing spell moves within its page.
        public static boolean edit(Data d,int code,int end){
            if(code>=PAGE&&code<PAGE+PAGES){
                d.putInt("wheelPage",code-PAGE);
                return true;
            }
            if(code>=EDIT&&code<EDIT+TOTAL*256){
                int pos=(code-EDIT)/256,id=(code-EDIT)%256;
                if(pos/SIZE!=d.getInt("wheelPage")||id!=0&&!known(d,id,end))return false;
                int[] slots=d.getIntArray("wheelSlots");
                int start=pos-pos%SIZE;
                for(int i=start;i<start+SIZE;i++)if(slots[i]==id)slots[i]=0;
                slots[pos]=id;
                d.putIntArray("wheelSlots",slots);
                return true;
            }
            if(code<TOGGLE||code>=TOGGLE+MANUALS)return false;
            int id=code-TOGGLE;
            if(d.getInt("book"+id)<=0)return false;
            int[] a=d.getIntArray("manuals");
            for(int i=0;i<a.length;i++)if(a[i]==id){
                System.arraycopy(a,i+1,a,i,a.length-i-1);
                d.putIntArray("manuals",Arrays.copyOf(a,a.length-1));
                return true;
            }
            if(a.length>=limit(d))return false;
            a=Arrays.copyOf(a,a.length+1);
            a[a.length-1]=id;
            d.putIntArray("manuals",a);
            return true;
        }
    }
}
