package cn.xianmen.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

/** Single-footprint architectural ornaments with directional, non-cubic geometry.
 * Only the bundled catalogue is read. No 1.20.1 Java code is loaded. */
final class CourtProp extends Block {
    static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    private final VoxelShape outline;
    private final boolean thin;
    static void register(){
        try(var reader=new BufferedReader(new InputStreamReader(
                CourtProp.class.getResourceAsStream("/xianmen/plans/court.txt"),StandardCharsets.UTF_8))){
            for(String id:reader.lines().toList()){
                if(!id.matches("garden_[a-z0-9_]+"))throw new IOException("Invalid catalogue entry");
                var settings=BlockBehaviour.Properties.of().strength(1.2f).noOcclusion().sound(SoundType.STONE);
                if(id.endsWith("shidenga")||id.endsWith("_huolu"))settings.lightLevel(s->14);
                var block=Spirit.BLOCKS.registerBlock(id,p->new CourtProp(p,id),settings);
                Spirit.BLOCK_ITEMS.registerSimpleBlockItem(block);
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    CourtProp(Properties properties,String name){
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH));
        thin=name.endsWith("_shuanpan")||name.endsWith("_guzheng")||name.endsWith("_bijia")||name.contains("garden_dda")||name.endsWith("_meihua");
        outline=name.endsWith("_wapianaaa")?box(0,0,0,16,12,16):
            thin?box(2,0,2,14,5,14):name.endsWith("_2x")?box(5,0,5,11,13,11):box(1,0,1,15,16,15);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){return defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());}
    @Override protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override protected BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return outline;}
    @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return thin?Shapes.empty():outline;}
}