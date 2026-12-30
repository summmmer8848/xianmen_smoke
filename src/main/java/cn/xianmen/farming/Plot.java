package cn.xianmen.farming;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;

final class Plot extends Block {
    static final BooleanProperty WET=BooleanProperty.create("wet");
    static final BooleanProperty FIRST=BooleanProperty.create("first");
    static final IntegerProperty AGE=IntegerProperty.create("age",0,7);
    Plot(Properties properties){
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE,0).setValue(FIRST,false).setValue(WET,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(AGE,FIRST,WET);
    }
    // Dry plots sleep until watered. A failed supply check retries once per minute.
    @Override protected void tick(BlockState s,ServerLevel w,BlockPos pos,RandomSource rng){
        int age=s.getValue(AGE);
        if(age<1 || age>=7) return;
        if(!s.getValue(FIRST)){
            if(!s.getValue(WET))return;
            if(age%2==0){
                var home=cn.xianmen.core.Register.world(w).at(pos);
                if(home!=null&&!cn.xianmen.core.Vein.spend(w,home,2)){
                    w.scheduleTick(pos,this,1200);return;
                }
            }
        }
        w.setBlock(pos,s.setValue(AGE,age+1),2);
        if(age<6) w.scheduleTick(pos,this,s.getValue(FIRST)?200:600);
    }
}
