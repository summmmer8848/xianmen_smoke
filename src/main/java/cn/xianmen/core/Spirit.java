package cn.xianmen.core;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import net.minecraft.world.level.material.PushReaction;

public final class Spirit {
    public static final String[] IDS={"star_orchid","ember_cap","moon_lotus","golden_root","wind_bell","ink_bamboo","thunder_vine","glass_fruit","frost_bloom","dragon_sun","star_pill","ember_pill","moon_pill","gold_pill","wind_pill","jade_pill","thunder_pill","glass_pill","frost_pill","dragon_pill","dark_iron","sun_copper","sky_jade","moon_silver","storm_crystal","iron_signet","sun_banner","sky_pendant","moon_band","storm_orb"}; 
    public static final String[] NAMES={"星露兰","赤焰芝","寒月莲","金穗参","风铃草","墨玉竹","紫雷藤","琉璃果","雪魄花","龙血葵","星辉丹","赤炎丹","月息丹","金刚丹","御风丹","玉骨丹","雷行丹","明心丹","雪隐丹","龙血丹","玄铁晶","赤阳铜","碧霄玉","月华银","紫雷晶","玄铁印","赤阳幡","碧霄佩","月华环","紫雷珠"};
    public static final String[] LORE={"兰心承星露，微光照夜途","赤盖生于地火，性烈而温","月下舒瓣，吐纳如潮","结穗似金，根须坚韧","轻叶随风，踏草无痕","玉节藏髓，生肌续骨","紫蔓蓄电，引雷入脉","果肉通透，涤去心尘","雪中独放，掩息藏形","花心如血，激荡气脉"};
    public static final String[] EFFECT={"夜视","力量","水下呼吸","抗性提升","迅捷","生命恢复","急迫","幸运","隐身","伤害吸收"};
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("xianmen");
    static final DeferredRegister.Items BLOCK_ITEMS=DeferredRegister.createItems("xianmen");
    public static final List<DeferredBlock<Bloom>> CROPS=new ArrayList<>();
    public static final List<DeferredBlock<Block>> ORES=new ArrayList<>();
    public static Item item(int i){return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("xianmen",IDS[i]));}
    public static int index(ItemStack s){
        if(s.isEmpty())return -1;
        var id=BuiltInRegistries.ITEM.getKey(s.getItem());
        return id.getNamespace().equals("xianmen")?Arrays.asList(IDS).indexOf(id.getPath()):-1;
    }
    static void init(IEventBus bus){
        for(int i=0;i<10;i++)CROPS.add(BLOCKS.registerBlock(IDS[i]+"_crop",Bloom::new,
            BlockBehaviour.Properties.of().noCollission().instabreak().noOcclusion().sound(SoundType.CROP).pushReaction(PushReaction.DESTROY)));
        for(int i=20;i<25;i++){
            var ore=BLOCKS.registerBlock(IDS[i]+"_ore",Block::new,BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE).strength(4,4));
            ORES.add(ore);BLOCK_ITEMS.registerSimpleBlockItem(ore);
        }
        CourtProp.register();
        CactusFlower.register();
        BLOCKS.register(bus);BLOCK_ITEMS.register(bus);
        bus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()==CreativeModeTabs.INGREDIENTS){
                for(int i=0;i<IDS.length;i++)e.accept(item(i));
                for(var o:ORES)e.accept(o.get());
            }
        });
    }
    public static final class Bloom extends Block {
        public static final IntegerProperty AGE=IntegerProperty.create("age",0,2);
        Bloom(Properties props){super(props);registerDefaultState(stateDefinition.any().setValue(AGE,0));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(AGE);}
        @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,net.minecraft.world.level.BlockGetter level,BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext context){
            int age=s.getValue(AGE);return Block.box(4-2*age,0,4-2*age,12+2*age,age==0?6:age==1?10:16,12+2*age);
        }
        @Override protected BlockState updateShape(BlockState s,Direction dir,BlockState adjacent,net.minecraft.world.level.LevelAccessor w,BlockPos pos,BlockPos other){
            if(dir==Direction.DOWN&&!adjacent.is(FIELD.get())&&!adjacent.is(Blocks.DIRT)&&!adjacent.is(Blocks.GRASS_BLOCK))return Blocks.AIR.defaultBlockState();
            return super.updateShape(s,dir,adjacent,w,pos,other);
        }
        @Override protected void tick(BlockState s,ServerLevel w,BlockPos pos,net.minecraft.util.RandomSource random){
            if(!w.getBlockState(pos.below()).is(FIELD.get())){w.destroyBlock(pos,true);return;}
            int age=s.getValue(AGE);
            if(age>=2)return;
            var h=Register.world(w).at(pos);
            if(h!=null&&Vein.spend(w,h,3))w.setBlock(pos,s.setValue(AGE,++age),2);
            if(age<2)w.scheduleTick(pos,this,900);
        }
        private static final java.util.function.Supplier<Block> FIELD=()->BuiltInRegistries.BLOCK.get(ResourceLocation.parse("xianmen_farming:field"));
    }
}
