package cn.xianmen.workshop;

import cn.xianmen.core.*;
import cn.xianmen.cultivation.Cultivation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.registries.*;
import static cn.xianmen.workshop.Kiln.*;

final class Vessel extends AbstractContainerMenu {
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,Workshop.ID);
    static final DeferredHolder<MenuType<?>,MenuType<Vessel>> TYPE=MENUS.register("vessel",()->new MenuType<>((id,inv)->new Vessel(id,inv,null),FeatureFlags.DEFAULT_FLAGS));
    final SimpleContainer inputs=new SimpleContainer(3),display=new SimpleContainer(1);
    final SimpleContainerData info=new SimpleContainerData(8);
    final BlockPos at;
    final ServerPlayer owner;
    final Kiln block;
    int last;
    Vessel(int id,Inventory inv,BlockPos at){
        super(TYPE.get(),id);this.at=at;owner=inv.player instanceof ServerPlayer p?p:null;
        block=at==null?null:(Kiln)owner.level().getBlockState(at).getBlock();
        for(int i=0;i<3;i++)addSlot(new Slot(inputs,i,121+i*31,52));
        addSlot(new Slot(display,0,269,52){
            public boolean mayPlace(ItemStack stack){return false;}
            public boolean mayPickup(Player p){return false;}
        });
        for(int i=0;i<36;i++)addSlot(new Slot(inv,(i+9)%36,124+(i%9)*19,126+i/9*19+(i>=27?3:0)));
        addDataSlots(info);if(owner!=null)sync();
    }
    boolean forge(){return info.get(0)==1;}
    int recipe(){return info.get(1);}
    int count(){return forge()?10:18;}
    int rank(){return Math.max(1,info.get(6));}
    int odds(){return left()<0?chance(kind(),rank(),tier()):info.get(7);}
    int kind(int n){if(forge()&&n>=7)return 25+n-7;if(!forge()&&n>=12)return 19+n-12;return n<2?(forge()?2:0)+n:(forge()?12:2)+n;}
    int kind(){return kind(recipe());}
    int tier(){
        if(left()>=0)return info.get(5);
        var fuel=inputs.getItem(2);
        return fuel.is(Workshop.item("workshop:azure_fire"))?1:fuel.is(Workshop.item("workshop:sun_fire"))?2:0;
    }
    int left(){return info.get(2);}
    int mask(){return info.get(3);}
    int state(){return info.get(4);}
    void sync(){
        var h=Xianmen.home(owner);if(h==null)return;
        var j=h.school().getCompound(job(at));
        info.set(0,block.forge?1:0);
        info.set(6,cn.xianmen.cultivation.Lineage.rank((block.forge?Craft.SMITH:Craft.ALCHEMY).xp(h.school())));
        info.set(2,j.isEmpty()?-1:j.getInt("left"));info.set(3,block.foundation(owner.serverLevel(),h,at));
        if(!j.isEmpty()){
            int k=j.getInt("kind");info.set(1,k>=25?k-18:k>=19?k-7:k<4?k%2:k-(block.forge?12:2));info.set(7,j.getInt("odds"));info.set(5,j.getInt("tier"));
        }
        if(left()==0&&display.isEmpty())display.setItem(0,product(j));
        if(left()!=0&&!display.isEmpty())display.clearContent();
        last=owner.tickCount;
    }
    @Override public void broadcastChanges(){
        if(owner!=null&&owner.tickCount-last>=5&&stillValid(owner))sync();
        super.broadcastChanges();
    }
    @Override public boolean stillValid(Player p){
        if(at==null)return true;
        return p==owner&&p.isAlive()&&p.mayBuild()&&!p.isSpectator()&&p.level()==owner.server.overworld()&&
            p.canInteractWithBlock(at,0)&&p.level().hasChunkAt(at)&&p.level().getBlockState(at).is(block)&&p.level().mayInteract(p,at)&&Xianmen.home(owner)!=null&&Xianmen.home(owner).contains(at);
    }
    @Override public void removed(Player p){
        super.removed(p);if(owner!=null)clearContainer(p,inputs);
    }
    @Override public void clicked(int index,int button,ClickType type,Player p){
        if(index==3){
            if(owner!=null&&(type==ClickType.PICKUP||type==ClickType.QUICK_MOVE))clickMenuButton(p,8);
            return;
        }
        super.clicked(index,button,type,p);
    }
    @Override public ItemStack quickMoveStack(Player player,int index){
        if(index<0||index>=slots.size()||index==3)return ItemStack.EMPTY;
        var slot=slots.get(index);var stack=slot.getItem();var copy=stack.copy();
        if(index<3){
            if(!moveItemStackTo(stack,4,40,true))return ItemStack.EMPTY;
        }else{
            var recipe=materials(kind(),tier());
            int slotId=stack.is(recipe[0])?0:stack.is(recipe[2])?1:(stack.is(Workshop.item("workshop:azure_fire"))||stack.is(Workshop.item("workshop:sun_fire")))?2:-1;
            if(slotId<0||!moveItemStackTo(stack,slotId,slotId+1,false))return ItemStack.EMPTY;
        }
        if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        return copy;
    }
    void fill(){
        var recipe=materials(kind(),tier());
        for(int j=0;j<2;j++){
            var target=inputs.getItem(j);var it=recipe[j==0?0:j+1];
            if(!target.isEmpty()&&!target.is(it))continue;
            for(var stack:owner.getInventory().items){
                int n=(j==0?2:1)-target.getCount();if(n<=0)break;
                if(!stack.is(it)||!target.isEmpty()&&!ItemStack.isSameItemSameComponents(target,stack))continue;
                var split=stack.split(Math.min(stack.getCount(),n));
                if(target.isEmpty()){target=split;inputs.setItem(j,target);}else target.grow(split.getCount());
            }
        }
        owner.getInventory().setChanged();inputs.setChanged();
    }
    boolean enough(){
        var r=materials(kind(),tier());
        return inputs.getItem(0).is(r[0])&&inputs.getItem(0).getCount()>=2&&inputs.getItem(1).is(r[2])&&(inputs.getItem(2).isEmpty()||tier()>0);
    }
    @Override public boolean clickMenuButton(Player p,int code){
        if(owner==null||!stillValid(p)||p.containerMenu!=this||Cultivation.locked(owner))return false;
        sync();info.set(4,0);
        if(code>=20&&code<20+count()&&left()<0){info.set(1,code-20);return true;}
        if(code==6&&left()<0){fill();return true;}
        if(mask()!=511){info.set(4,1);return false;}
        var h=Xianmen.home(owner);var d=h.school();
        if(code==8&&left()==0){
            var product=display.removeItemNoUpdate(0);
            if(product.isEmpty())return false;
            d.remove(job(at));
            Xianmen.give(owner,product);
            if(!product.is(Workshop.ASH.get())){
                (forge()?Craft.SMITH:Craft.ALCHEMY).award(d,"core"+kind());
                d.putBoolean(forge()?"smithDone":"brewDone",true);
            }else Xianmen.hint(owner,"火候未成，收回残渣");
            Xianmen.refresh(owner);sync();return true;
        }
        if(code!=7||left()!=-1)return false;
        if(!enough()){info.set(4,2);return false;}
        int fire=tier();
        int primary=forge()?Cultivation.forgeCost(owner):2;
        for(int j=0;j<(fire==0?2:3);j++)inputs.removeItem(j,j==0?primary:1);
        var process=new net.minecraft.nbt.CompoundTag();
        process.putInt("kind",kind());process.putInt("tier",fire);process.putInt("left",time(kind(),fire));
        int odds=chance(kind(),rank(),fire);
        process.putInt("odds",odds);
        process.putBoolean("failed",owner.getRandom().nextInt(100)>=odds);
        process.putInt("grade",Math.clamp(1+(owner.getRandom().nextInt(66)+5*(rank()-1)+fire*8)/30,1,4));
        d.put(job(at),process);Register.get(owner).setDirty();
        owner.serverLevel().blockEvent(at,block,1,0);owner.serverLevel().scheduleTick(at,block,20);sync();return true;
    }
}
