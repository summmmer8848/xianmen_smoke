package cn.xianmen.workshop;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import static cn.xianmen.workshop.Kiln.*;
import cn.xianmen.core.Spirit;
import cn.xianmen.core.Brush;

@Mod(value="xianmen_workshop",dist=Dist.CLIENT)
public final class Crucible {
    public Crucible(net.neoforged.bus.api.IEventBus bus){
        bus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e)->e.register(Vessel.TYPE.get(),Page::new));
        bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e)->
            e.registerBlockEntityRenderer(VesselBody.TYPE.get(),ctx->(body,dt,pose,buffers,light,overlay)->{
                if(body.getLevel()==null)return;
                long tick=body.getLevel().getGameTime();
                pose.pushPose();
                pose.translate(.5,0,.5);
                cn.xianmen.core.DaoModel.get("vessel/"+body.skin().id()).draw(pose,buffers,light,
                    tick<body.hotUntil?"working":"idle",((tick%24000)+dt)/20,2.25f);
                pose.popPose();
            }));
        NeoForge.EVENT_BUS.addListener(Crucible::tooltip);
    }
    static void tooltip(ItemTooltipEvent e){
        var it=e.getItemStack().getItem();
        String id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).toString();
        if(!id.startsWith("xianmen"))return;
        String lore=switch(id){
            case "xianmen_cultivation:stele"->"灵碑照见先天八系灵根。|金 · 木 · 水 · 火 · 土 · 风 · 冰 · 雷";
            case "xianmen_workshop:alchemy_core"->"炉藏草木气，凝露可成丹。|十八丹方 · 异火可选";
            case "xianmen_workshop:smith_core"->"铜骨纳真火，百炼铸灵令。|十种器谱 · 法宝与饰品";
            case "xianmen_workshop:azure_fire"->"净莲生碧焰 · 每炉一份|速度 +50% · 丹效 30% 并清毒 · 灵令 +9% 与护甲 +2";
            case "xianmen_workshop:sun_fire"->"金乌引天火 · 每炉一份|速度 +100% · 丹效 40% 并抗火 30 秒 · 灵令 +12% 与幸运 +3";
            case "xianmen:seal"->"一印承山门，万事系掌中。|宗门簿 · 门人、经营、仓储与营建";
            case "xianmen_farming:herb"->"叶凝晨露，可入两方。|玉露丹、归元丹 · 每炉两株";
            default->"";
        };
        int n=Spirit.index(e.getItemStack()),tint=fire(e.getItemStack());
        if(n>=0&&n<10)lore=Spirit.LORE[n]+"|灵田播种 · 两株配糖炼制"+Spirit.NAMES[n+10];
        if(n>=10&&n<20)lore=FIRES[tint]+" · "+effect(n-6,tint)+"|右键服用 · 共用冷却 10 秒";
        if(n>=20&&n<25)lore="主世界矿脉 · 可找沈怀川兑换雪花钱|两枚配金锭炼制"+Spirit.NAMES[n+5];
        if(n>=25)lore=FIRES[tint]+" · "+effect(n-11,tint)+"|"+(n==27||n==28?"右键佩戴 · J 页点击卸下":"法宝 · 仅主手或副手持有时生效");
        if(id.startsWith("xianmen_workshop:")&&lore.isEmpty())for(int k=0;k<4;k++)for(int t=0;t<3;t++)if(it==result(k,t))
            lore=new String[]{"一滴玉露，养尽枯荣。","清气归元，灵海再盈。","一令镇岳，护持真身。","轻云随步，行若流风。"}[k]+" · "+FIRES[t]+"|"+effect(k,t)+(k<2?" · 共用冷却 10 秒":"");
        if(n==25)lore+="|右键 · 随身洞府，通往末影箱";
        if(n==26)lore+="|右键 · 扇动离火";
        if(n==29)lore+="|右键 · 御雷腾空";
        int grade=grade(e.getItemStack());
        if(e.getItemStack().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().contains("xianmen_grade"))
            e.getToolTip().add(Component.literal(GRADE[grade-1]+" · "+(n>=10&&n<20?"药效 "+(60+10*(grade-1))+" 秒":"灵蕴 "+grade+" 阶")).withColor(0xe9bb63));
        if(!lore.isEmpty())for(String line:lore.split("[|]"))e.getToolTip().add(Component.literal(line).withColor(0x91daca));
    }
    static final class Page extends net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<Vessel> {
        static final int INK=0xff203f46,JADE=0xff227567,RED=0xffad4434;
        int scroll;
        Page(Vessel m,net.minecraft.world.entity.player.Inventory inv,Component title){
            super(m,inv,title);imageWidth=310;imageHeight=212;
        }
        @Override protected void renderLabels(GuiGraphics g,int a,int b){}
        void txt(GuiGraphics g,String s,int u,int v,int color){g.pose().pushPose();g.pose().translate(leftPos+u,topPos+v,0);g.pose().scale(.88f,.88f,1);g.drawString(font,s,0,0,color,false);g.pose().popPose();}
        void rect(GuiGraphics g,int x,int y,int w,int h,int c){g.fill(leftPos+x,topPos+y,leftPos+x+w,topPos+y+h,c);}
        @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
            if(x>=leftPos&&x<leftPos+109&&y>=topPos+22&&y<topPos+199){scroll=Math.clamp(scroll-(int)(Math.signum(dy)*Math.max(1,Math.round(Math.abs(dy)))),0,menu.count()-4);return true;}
            return super.mouseScrolled(x,y,dx,dy);
        }
        @Override public boolean mouseClicked(double a,double b,int button){
            int u=(int)a-leftPos,v=(int)b-topPos;
            if(button==0&&u>=0&&u<310&&v>=0&&v<212&&menu.getCarried().isEmpty()){
                if(u>=287&&v<=21){onClose();return true;}
                int code=-1;
                if(u>=6&&u<100&&v>=28&&v<196&&menu.left()<0)code=20+scroll+(v-28)/42;
                if(v>=100&&v<118&&u>=119&&u<202&&menu.left()<0)code=6;
                if(v>=100&&v<118&&u>=208&&u<295)code=menu.left()==0?8:7;
                if(code!=-1){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,code);return true;}
            }
            return super.mouseClicked(a,b,button);
        }
        @Override public void render(GuiGraphics g,int x,int y,float dt){
            super.render(g,x,y,dt);renderTooltip(g,x,y);
            if(x-leftPos>=216&&x-leftPos<284&&y-topPos>=5&&y-topPos<23){
                int u=leftPos+165,v=topPos+22;
                g.pose().pushPose();g.pose().translate(0,0,380);
                g.fill(u,v,u+117,v+88,0xfffdf7e8);
                for(int i=0;i<9;i++){
                    int a=u+6+21*(i%3),b=v+4+21*(i/3);
                    g.fill(a,b,a+20,b+20,(menu.mask()&(1<<i))!=0?0xffb6dacd:0xffedb7a3);
                    g.renderItem(new ItemStack(i==4?(menu.forge()?Items.SMITHING_TABLE:Items.FURNACE):i%2==0?Items.STONE_BRICKS:Items.COBBLESTONE),a+2,b+2);
                }
                g.drawString(font,Brush.subtitle("核心下层"),u+7,v+71,INK,false);g.pose().popPose();
            }
        }
        @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my){
            boolean forge=menu.forge();int k=menu.kind(),t=menu.tier(),left=menu.left();
            Brush.lake(g,width,height);
            rect(g,0,0,310,212,0x72fffdf4);rect(g,2,2,106,208,0x3378a993);
            rect(g,5,10,2,11,RED);
            Brush.ink(g,font,Brush.title(forge?"炼器谱":"丹方录"),leftPos+11,topPos+11,INK,1,0);txt(g,(scroll+1)+"–"+(scroll+4)+" / "+menu.count(),62,11,JADE);
            for(int j=0;j<4;j++){
                int i=scroll+j,y=28+42*j,a=menu.kind(i);
                boolean pick=menu.recipe()==i;
                rect(g,7,y,91,39,pick?0xff20604e:mx>=leftPos+7&&mx<leftPos+98&&my>=topPos+y&&my<topPos+y+39?0xfffdf5df:0x65f7faf3);
                if(pick)rect(g,7,y,2,39,0xffc49354);
                g.renderItem(new ItemStack(result(a,t)),leftPos+13,topPos+y+11);
                Brush.ink(g,font,Brush.subtitle(NAMES[a]),leftPos+34,topPos+y+8,pick?0xffffe5aa:INK,.94f,0);txt(g,FIRES[t]+" · "+time(a,t)+"秒",34,y+22,pick?0xffddf7f0:JADE);
            }
            rect(g,101,28,2,165,0xffc2d2ca);rect(g,101,28+scroll*165/menu.count(),2,660/menu.count(),0xff688d80);
            txt(g,menu.rank()+"品"+(forge?"器师":"丹师")+" · 成率 "+menu.odds()+"%",115,11,JADE);
            txt(g,"基座 "+Integer.bitCount(menu.mask())+"/9",223,11,menu.mask()==511?JADE:RED);txt(g,"×",291,11,INK);
            rect(g,118,24,178,1,0xffbdd0c9);
            txt(g,"主材",120,33,INK);txt(g,"辅材",151,33,INK);txt(g,"可选",182,33,INK);txt(g,"成品",268,33,JADE);
            for(int i=0;i<40;i++){
                var slot=menu.getSlot(i);int a=slot.x,b=slot.y;
                int pad=i<4?4:1;
                rect(g,a-pad,b-pad,16+2*pad,16+2*pad,i==3?0xffffe8b9:i>=31?0xffd8e6df:0xffe6ece7);
                if(i<4)g.renderOutline(leftPos+a-pad,topPos+b-pad,24,24,i==3?0xffb59351:0x9886a99e);
            }
            var r=materials(k,t);
            for(int i=0;i<3;i++)if(!menu.getSlot(i).hasItem()&&i!=2){
                int u=121+i*31;
                g.renderItem(new ItemStack(r[i==0?0:i+1]),leftPos+u,topPos+52);
                g.pose().pushPose();g.pose().translate(0,0,220);
                rect(g,u-2,50,20,20,0xa5e4eee6);txt(g,i==0?"2":"1",u+12,63,INK);
                g.pose().popPose();
            }
            if(t==0)txt(g,"异火",183,56,JADE);
            int total=time(k,t);
            rect(g,209,58,47,3,0xffc3d3c9);
            if(left>=0)rect(g,209,58,47*(total-left)/total,3,JADE);
            txt(g,">",254,55,JADE);txt(g,(left<0?total:left)+" 秒",217,46,INK);
            txt(g,RATE[t]+"%",217,65,JADE);
            txt(g,menu.state()==2?"材料尚未齐备":effect(k,t),119,82,menu.state()==2?RED:INK);
            rect(g,119,100,83,17,0xffd9e9e3);rect(g,208,100,87,17,menu.mask()==511?0xff27685f:0xff956550);
            txt(g,left<0?"配齐材料":NAMES[k],141,104,INK);
            txt(g,menu.mask()!=511?"基座未成":left==0?"收取成品":left>0?"炼制中":forge?"开铸":"开炉",231,104,0xfffff3dc);
        }
    }
}
