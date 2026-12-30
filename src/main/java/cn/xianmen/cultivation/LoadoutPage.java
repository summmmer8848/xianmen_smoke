package cn.xianmen.cultivation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/** Only server snapshots change the active wheel or equipped manuals. */
final class LoadoutPage {
    static final int SIZE=8, PAGES=25, PER_LEAF=9;
    private static int previousPage;
    private static int[] previousSlots;
    int page, slot=-1, limit, group, leaf;
    private int[] slots=new int[SIZE*PAGES];
    int[] manuals=new int[0];
    final List<Integer> books=new ArrayList<>(), spells=new ArrayList<>();
    final List<Integer> newBooks=new ArrayList<>(), local=new ArrayList<>(), extra=new ArrayList<>();

    void load(CompoundTag d){
        int next=Math.clamp(d.getInt("wheelPage"),0,PAGES-1);
        int[] updated=Arrays.copyOf(d.getIntArray("wheelSlots"),SIZE*PAGES);
        // Folio creates a new sheet on every open. Compare against the last server view.
        if(previousSlots!=null&&(previousPage!=next||!Arrays.equals(previousSlots,updated)))
            SpellWheel.reset();
        previousPage=next;
        previousSlots=updated;
        if(page!=next)slot=-1;
        page=next;
        slots=updated;
        manuals=d.getIntArray("manuals");
        limit=Math.max(1,d.getInt("manualLimit"));
        books.clear();
        spells.clear();
        newBooks.clear();
        local.clear();
        extra.clear();
        for(int id=0;id<Scripture.BOOKS.length;id++){
            // J 只展示已学习条目，功法与招式共用同一类别。
            if(Scripture.level(d,id)<=0)continue;
            if(id<6)books.add(id);
            else spells.add(id);
        }
    }
    boolean equipped(int id){
        for(int book:manuals)if(book==id)return true;
        return false;
    }
    int at(int index){
        int id=slots[page*SIZE+index];
        return id>=6&&id<Scripture.BOOKS.length?id:0;
    }
    int position(int id){
        for(int i=0;i<SIZE;i++)if(at(i)==id)return i;
        return -1;
    }
    int edit(int index,int id){return 21000+(page*SIZE+index)*256+id;}
    void show(int index){group=index;leaf=0;}
    List<Integer> entries(boolean wheel){
        return wheel?spells:books;
    }
    int pages(boolean wheel){
        return Math.max(1,(entries(wheel).size()+PER_LEAF-1)/PER_LEAF);
    }
    void turn(boolean wheel,int step){leaf=Math.floorMod(leaf+step,pages(wheel));}
}
