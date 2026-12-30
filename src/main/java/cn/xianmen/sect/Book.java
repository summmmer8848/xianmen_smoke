package cn.xianmen.sect;

import cn.xianmen.core.Craft;
import cn.xianmen.core.Brush;
import cn.xianmen.cultivation.Lineage;
import cn.xianmen.cultivation.Dao;
import cn.xianmen.cultivation.Folio;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value="xianmen_sect",dist=Dist.CLIENT)
public final class Book {
    static final KeyMapping VIEW=new KeyMapping("key.xianmen.sky",86,"key.categories.xianmen");
    static final KeyMapping KEY=new KeyMapping("key.xianmen.sect",75,"key.categories.xianmen");
    static final ResourceLocation PAPER=art("paper"),MOUNTAINS=art("mountains");
    static ResourceLocation art(String name){return ResourceLocation.fromNamespaceAndPath("xianmen_sect","textures/gui/"+name+".png");}
    public Book(IEventBus bus){
        NeoForge.EVENT_BUS.addListener(DeskArt::render);
        bus.addListener((RegisterKeyMappingsEvent e)->{e.register(KEY);e.register(VIEW);});
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e)->{
            if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES&&Minecraft.getInstance().screen instanceof Ledger l&&l.draft!=null&&!l.panel&&l.sky.ready())l.draft.draw(e);
        });
        NeoForge.EVENT_BUS.addListener((RenderHandEvent e)->{if(flying())e.setCanceled(true);});
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Pre e)->{if(flying())e.setCanceled(true);});
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e)->{
            var mc=Minecraft.getInstance();
            while(VIEW.consumeClick())if(mc.screen==null&&mc.player!=null&&!mc.player.isSpectator())Channel.request(34,0);
            while(KEY.consumeClick())if(mc.screen==null&&mc.player!=null&&!mc.player.isSpectator())open();
        });
        Channel.receive=tag->{
            var mc=Minecraft.getInstance();
            if(mc.level==null)return;
            if(tag.getBoolean("open")&&(mc.screen==null||mc.screen instanceof Ledger))mc.setScreen(new Ledger(tag));
            else if(mc.screen instanceof Ledger page)page.load(tag);
        };
    }
    public static boolean flying(){return Minecraft.getInstance().screen instanceof Ledger l&&l.sky!=null;}
    public static void open(){Channel.request(0,0);}
    static ItemStack stack(String id){return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));}
    static final class Ledger extends Screen implements cn.xianmen.residents.GuestBook.PortraitView {
        static final int INK=0xff203b34,BLUE=0xff45655c,JADE=0xff126150,MUTE=0xff495a52,
            RED=0xffac4831,RULE=0x48948364,GOLD=0xffb59765;
        static final String[] TABS={"山门","门人","仓库","宗务","经营","营建"};
        static final int[] PAGES={0,2,3,5,6,7};
        static final String[] NAMES={"林青禾","沈怀川","春禾","陆砚"};
        static final String[] ROLES={"灵植师","丹师","来访"};
        private final List<Hit> hits=new ArrayList<>();
        private ItemStack[] slots;
        private String[] labels;
        private final String[] missing=new String[Blueprint.ALL.length];
        private CompoundTag d;
        private int confirm,page,who,token,mx,my,waiting,notice,used,total;
        private int[] base,v;
        private float scale,ox,oy;
        private String tip="";
        private record Hit(int x,int y,int w,int h,int id){
            boolean has(int a,int b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
        }
        Sky sky;
        Draft draft;
        int scroll,siteIndex,siteOffset,refreshClock;
        boolean list=true;
        int pageSize(){return Math.max(1,(height-84)/21);}
        void choose(int id){
            boolean frame=!draft.pinned&&(draft.plan().grand()||Blueprint.ALL[id].grand());
            draft.choose(id);notice=0;
            if(frame)sky.frame(draft.plan());
            if(id<scroll)scroll=id;
            if(id>=scroll+pageSize())scroll=id-pageSize()+1;
        }
        void blueprint(){sky.frame(Blueprint.ALL[0]);list=true;scroll=0;draft=new Draft(net.minecraft.core.BlockPos.of(d.getLong("origin")));request(1);notice=0;hits.clear();}
        @Override public void mouseMoved(double x,double y){
            if(draft!=null&&!(list&&x<108)){draft.placed=false;draft.u=(float)(2*x/width-1);draft.v=(float)(1-2*y/height);}
        }
        void construct(){
            if(waiting==0&&draft.base!=null&&draft.pinned&&draft.reason.isEmpty()){
                waiting=80;Channel.build(token,new Blueprint.Site(draft.kind,draft.turn,draft.base));
            }
        }
        boolean panel=true;
        Ledger(CompoundTag tag){super(Component.literal("宗门簿"));load(tag);
            if(tag.contains("openSite")){
                page=7;siteIndex=tag.getInt("openSite");siteOffset=Math.max(0,siteIndex-7);
            }else if(b("aerial"))toggle();
        }
        void toggle(){
            if(sky==null){
                if(!b("inside")||!Sky.available()){
                    d.putString("msg","请在本宗领地内站稳后俯瞰");notice=60;return;
                }
                sky=new Sky(net.minecraft.core.BlockPos.of(d.getLong("origin")),d.getCompound("camera"));
                panel=false;hits.clear();confirm=0;
            }else if(panel){panel=false;hits.clear();confirm=0;}
            else {draft=null;hits.clear();sky.descend();}
        }
        @Override public void onClose(){if(draft!=null){draft=null;hits.clear();}else if(sky==null)super.onClose();else toggle();}
        @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
            if(sky!=null&&!panel&&(draft==null?button==0:button==1)){sky.drag(dx,dy);return true;}
            return super.mouseDragged(x,y,button,dx,dy);
        }
        @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
            if(panel&&page==7){
                siteOffset=Math.clamp(siteOffset-(int)Math.signum(dy),0,Math.max(0,d.getList("buildings",10).size()-6));return true;
            }
            if(draft!=null&&list&&x<108){scroll=Math.clamp(scroll-(int)Math.copySign(Math.max(1,Math.round(Math.abs(dy))),dy),0,Math.max(0,Blueprint.ALL.length-pageSize()));return true;}
            if(sky!=null&&!panel){sky.zoom(dy);return true;}
            return super.mouseScrolled(x,y,dx,dy);
        }
        void load(CompoundTag tag){
            if(tag.getBoolean("built")&&draft!=null){draft.pinned=false;draft.base=null;draft.placed=true;}
            d=tag;waiting=0;token=i("token");notice=60;
            base=d.getIntArray("base");v=d.getIntArray("values");
            slots=new ItemStack[i("size")];labels=new String[slots.length];used=0;total=0;
            for(Tag t:d.getList("slots",10)){
                var e=(CompoundTag)t;int n=e.getInt("slot");
                var s=stack(e.getString("item"));s.setCount(e.getInt("n"));
                slots[n]=s;used++;total+=s.getCount();
                labels[n]=e.getString("label").isEmpty()?s.getHoverName().getString():e.getString("label");
            }
            for(int j=0;j<missing.length;j++){
                if(b("creative")||Blueprint.ALL[j].grand()){missing[j]="";continue;}
                String need="";
                for(var cost:Blueprint.ALL[j].cost.entrySet()){
                    int left=cost.getValue();
                    for(var stack:slots)if(stack!=null&&stack.is(cost.getKey()))left-=stack.getCount();
                    if(left>0){
                        String label=cost.getKey().getDescription().getString();
                        need+="  "+label+" ×"+left;
                    }
                }
                missing[j]=slots.length==0?"请先绑定可用仓箱":need.isEmpty()?"":"尚缺"+need;
            }
            if(who==2&&!b("guest")||who==3&&!b("clerk"))who=0;
        }
        String stackLabel(net.minecraft.world.item.Item it){
            return it==net.minecraft.world.item.Items.SPRUCE_PLANKS?"云杉木板":it==net.minecraft.world.item.Items.COBBLESTONE?"圆石":it==Economy.stone()?"雪花钱":it.getDescription().getString();
        }
        int i(String key){return d.getInt(key);}
        String s(String key){return d.getString(key);}
        boolean b(String key){return d.getBoolean(key);}
        @Override protected void init(){
            scale=Math.min(width/398f,height/224f);
            
            ox=Math.round((width-384*scale)/2);oy=Math.round((height-224*scale)/2);
        }
        @Override public void renderBackground(GuiGraphics g,int x,int y,float dt){}
        @Override public boolean isPauseScreen(){return false;}
        @Override public void tick(){
            if(minecraft.player==null||!minecraft.player.isAlive()||sky!=null&&!sky.tick(!panel)){super.onClose();return;}
            if(panel&&(page==7||page==5||page==2)&&++refreshClock>=40&&waiting==0){refreshClock=0;request(1);}
            if(confirm>0)confirm--;
            if(notice>0)notice--;
            if(waiting>0&&--waiting==0){if(sky!=null)super.onClose();else open();}
        }
        @Override public void removed(){if(sky!=null)sky.restore(token);if(minecraft.getConnection()!=null)Channel.request(-1,token);}
        @Override public boolean keyPressed(int k,int scan,int mods){
            if(sky!=null&&sky.returning())return true;
            if(editingTask()){
                if(k==256||k==257||k==335)taskName.setFocused(false);
                else taskName.keyPressed(k,scan,mods);
                return true;
            }
            if(VIEW.matches(k,scan)){toggle();return true;}
            if(sky!=null&&!panel&&sky.ready()){
                if(k==87||k==65||k==83||k==68||k==268){sky.pan(k);return true;}
                if(k==66){if(draft==null)blueprint();else onClose();return true;}
                if(draft!=null){
                    if(k==82)draft.rotate();
                    else if(k==266||k==267)draft.lift(k==266?1:-1);
                    else if(k==256)onClose();
                    else if(k>=49&&k<49+Math.min(9,Blueprint.ALL.length))choose(k-49);
                    else if(k==262||k==263)draft.nudge(k==262?1:-1,0);
                    else if(k==264||k==265)draft.nudge(0,k==264?1:-1);
                    else if(k==257)construct();
                    return true;
                }
            }
            if(sky!=null&&!panel&&KEY.matches(k,scan)){select(0);return true;}
            if(KEY.matches(k,scan)||k==256){onClose();return true;}
            if(k==262||k==263||k>=49&&k<49+PAGES.length){
                int j=java.util.Arrays.binarySearch(PAGES,page);
                select(PAGES[k==262?(j+1)%6:k==263?(j+5)%6:k-49]);return true;
            }
            return super.keyPressed(k,scan,mods);
        }
        void select(int p){dragging=-1;editing=-1;panel=true;page=p;confirm=0;notice=0;hits.clear();request(1);}
        void request(int code){if(waiting==0){waiting=80;Channel.request(code,token);}}
        void upgradeStarter(int building){if(waiting==0){waiting=80;Channel.upgrade(token,building);}}
        @Override public boolean mouseClicked(double x,double y,int button){
            if(sky!=null&&sky.returning())return true;
            if(button!=0)return false;
            if(draft!=null&&waiting>0)return true;
            if(panel&&page==5&&taskName!=null){
                double u=(x-ox)/scale,v=(y-oy)/scale;
                boolean edit=u>=154&&u<369&&v>=51&&v<67;
                taskName.setFocused(edit);
                if(edit){taskName.mouseClicked(u,v,button);return true;}
            }
            boolean edge=sky!=null&&!panel;
            for(var h:hits)if(h.has(edge?(int)x:(int)((x-ox)/scale),edge?(int)y:(int)((y-oy)/scale))){
                int id=h.id();
                if(id==30&&confirm==0){confirm=60;return true;}
                confirm=0;
                if(id==-1)onClose();
                else if(id==-2)Folio.open();
                else if(id==-3)toggle();
                else if(id==-4)blueprint();
                else if(id==-5)draft.rotate();
                else if(id==-6)construct();
                else if(id==-7)onClose();
                else if(id==-8)list=!list;
                else if(id==-9)draft.lift(1);
                else if(id==-100)draft.lift(-1);
                else if(id==-102)Folio.openArts();
                else if(id==-101)cn.xianmen.core.InkClient.inscribe(s("name"));
                else if(id<=-10)choose(-10-id);
                else if(id>=2400&&id<2402)upgradeStarter(id-2400);
                else if(id>=1000)request(id);
                else if(id>=500&&id<600)orderClick(id);
                else if(id>=300&&id<340)request(id);
                else if(id==900){
                    var entries=d.getList("buildings",10);var pos=net.minecraft.core.BlockPos.of(d.getLong("origin"));
                    int size=18;
                    if(siteIndex==1)pos=net.minecraft.core.BlockPos.of(d.getLong("lodge"));
                    else if(siteIndex==0&&b("palace"))size=64;
                    if(siteIndex>=2&&siteIndex<entries.size()+2){
                        var a=entries.getCompound(siteIndex-2);pos=Sites.base(a);var plan=Blueprint.recorded(a);size=Math.max(plan.width,plan.depth);
                    }
                    toggle();if(sky!=null)sky.focus(pos,size);
                }
                else if(id>=200){siteIndex=id-200;hits.clear();}
                else if(id>=100){
                    if(id==102&&(page==0||!panel)&&b("guest"))who=2;
                    select(id-100);
                }
                else if(page==0&&id>=60&&id<=63){who=id-60;select(2);}
                else if(id>=40){who=id-40;if(page==2)dragging=who;else editing=-1;}
                else request(id);
                return true;
            }
            if(draft!=null&&draft.base!=null){
                draft.pinned=!draft.pinned;notice=0;
                return true;
            }
            return false;
        }
        float ink(){return panel?Math.clamp(.92f/scale,.53f,.73f):1;}
        void text(GuiGraphics g,String t,int x,int y,int c){Brush.ink(g,font,t,x,y,c,ink(),0);}
        void mid(GuiGraphics g,String t,int x,int y,int c){Brush.ink(g,font,t,x,y,c,ink(),1);}
        void end(GuiGraphics g,String t,int x,int y,int c){Brush.ink(g,font,t,x,y,c,ink(),2);}
        void title(GuiGraphics g,String t,int x,int y){
            Brush.ink(g,font,Brush.title(t),x,y,JADE,ink(),0);
        }
        void row(GuiGraphics g,String key,String value,int x,int right,int y){
            text(g,key,x,y,MUTE);end(g,value,right,y,INK);g.fill(x,y+12,right,y+13,RULE);
        }
        void bar(GuiGraphics g,int x,int y,int w,int value,int cap){
            g.fill(x,y,x+w,y+4,0xffd6e3e1);
            g.fill(x,y,x+(int)(w*Math.clamp(value/(double)Math.max(cap,1),0.,1.)),y+4,0xff4c998e);
        }
        boolean hit(int x,int y,int w,int h,int action){
            var area=new Hit(x,y,w,h,action);hits.add(area);return area.has(mx,my);
        }
        void button(GuiGraphics g,String t,int x,int y,int w,int action){
            boolean on=hit(x,y,w,16,action);
            boolean major=action==-3||action==-6||action==105;
            g.fill(x,y,x+w,y+16,on?JADE:major?RED:panel?0x62fffdf4:0xeff9f8eb);
            if(!major&&!on)g.fill(x+4,y+15,x+w-4,y+16,0x60877854);
            Brush.ink(g,font,t,x+w/2,y+4,on||major?0xfffdf9ec:JADE,Math.min(ink(),(w-4f)/Math.max(1,font.width(t))),1);
        }
        void begin(GuiGraphics g){g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);}
        @Override public void render(GuiGraphics g,int mouseX,int mouseY,float dt){
            mx=(int)((mouseX-ox)/scale);my=(int)((mouseY-oy)/scale);hits.clear();tip="";
            if(sky!=null&&!panel){
                if(!sky.ready())return;
                mx=mouseX;my=mouseY;
                if(draft==null){
                    Component name=Brush.title(s("name"));
                    int w=Math.min(135,font.width(name)+20);
                    g.fill(5,5,5+w,24,0xeef6f8ef);g.fill(5,5,7,24,JADE);
                    Brush.ink(g,font,name,14,11,INK,Math.min(1,115f/Math.max(1,font.width(name))),0);
                    button(g,"收回视角",width-69,6,63,-3);
                    button(g,"门人",6,height-23,47,102);
                    button(g,"仓库",57,height-23,47,103);
                    button(g,"经营",108,height-23,47,106);
                    button(g,"营建蓝图",width-81,height-23,75,-4);
                    return;
                }
                var plan=draft.plan();
                button(g,list?"蓝图清单  −":"蓝图清单  +",6,6,94,-8);
                if(list){
                    int max=Math.min(scroll+pageSize(),Blueprint.ALL.length);
                    for(int j=scroll;j<max;j++){
                        int y=26+(j-scroll)*21;var b=Blueprint.ALL[j];
                        button(g,b.name+"   "+b.width+"×"+b.depth,6,y,94,-10-j);
                        if(j==draft.kind)g.fill(6,y,9,y+16,JADE);
                    }
                    if(max<Blueprint.ALL.length||scroll>0)text(g,(scroll+1)+"–"+max+" / "+Blueprint.ALL.length,8,29+(max-scroll)*21,INK);
                }
                int x=width-187;
                if(plan.grand()){
                    int h=97;
                    g.fill(x,5,width-5,h,0xf3f9f7ed);
                    g.fill(x,5,x+2,h,0xffb7945e);
                    g.fill(x+5,9,x+65,63,0xffd9e9e5);
                    com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                    if(plan.large&&draft.kind!=9)g.blit(plan.image,x+7,10,56,52,0f,0f,224,208,224,208);
                    else g.blit(plan.image,x+6,14,58,44,0f,0f,768,576,768,576);
                    com.mojang.blaze3d.systems.RenderSystem.disableBlend();
                    title(g,plan.name+"  ·  "+(90*draft.turn)+"°",x+71,12);
                    text(g,plan.width+" × "+plan.depth+" × "+plan.height,x+71,25,INK);
                    text(g,plan.parts.size()+" 方块",x+71,38,MUTE);
                    if(draft.base!=null)text(g,"基底 Y "+draft.base.getY(),x+71,51,INK);
                    int col=x+32;
                    g.fill(x+6,66,width-11,67,0xffc8d7cf);
                    if(b("creative"))mid(g,"创造模式  ·  免材料",x+91,77,JADE);
                    else for(var cost:plan.cost.entrySet()){
                        int held=0;
                        for(var item:slots)if(item!=null&&item.is(cost.getKey()))held+=item.getCount();
                        mid(g,stackLabel(cost.getKey()),col,71,MUTE);
                        mid(g,held+" / "+cost.getValue(),col,84,held>=cost.getValue()?JADE:RED);
                        col+=59;
                    }
                    button(g,"升高",width-46,h+5,40,-9);
                    button(g,"降低",width-46,h+24,40,-100);
                }else{
                g.fill(x,5,width-5,missing[draft.kind].isEmpty()?38:52,0xeefbf9ec);
                title(g,plan.name+"  ·  门朝"+new String[]{"南","西","北","东"}[draft.turn],x+6,11);
                text(g,b("creative")?"创造模式  ·  免材料":font.plainSubstrByWidth(plan.price(),176),x+6,25,INK);
                if(!missing[draft.kind].isEmpty())text(g,font.plainSubstrByWidth(missing[draft.kind],176),x+6,39,RED);
                }
                String state=notice>0&&!s("msg").isEmpty()?s("msg"):draft.placed?"已落成":!draft.reason.isEmpty()?draft.reason:!draft.conflicts.isEmpty()?"红框覆盖 "+draft.conflicts.size()+" 格":draft.pinned?"位置已锁定":"可选地块";
                g.fill(5,height-24,13+font.width(state),height-6,0xeefbf9ee);
                text(g,state,9,height-19,draft.reason.isEmpty()?JADE:RED);
                button(g,"旋转",width-170,height-23,42,-5);
                button(g,waiting>0?"建造中":draft.pinned?"确认建造":"待定址",width-124,height-23,70,-6);
                button(g,"退出",width-50,height-23,44,-7);
                return;
            }
            Brush.lake(g,width,height);begin(g);
            Brush.art(g,"seal",12,9,11,11);
            title(g,"宗门簿",26,11);
            for(int j=0;j<TABS.length;j++){
                int x=73+39*j,tab=PAGES[j];
                boolean on=hit(x,5,38,21,100+tab);
                if(page==tab)g.fill(x+11,22,x+27,23,RED);
                Brush.ink(g,font,Brush.subtitle(TABS[j]),x+19,11,page==tab?RED:on?JADE:INK,ink()*1.12f,1);
            }
            mid(g,"刷新",329,11,hit(310,5,37,21,1)?RED:JADE);
            mid(g,"×",362,11,hit(351,5,23,21,-1)?RED:INK);
            switch(page){case 0->overview(g);case 2->people(g);case 3->storage(g);case 5->orders(g);case 6->business(g);case 7->buildings(g);}
            if(notice>0&&!s("msg").isEmpty()){
                int w=font.width(s("msg"))/2+9;
                int y=page==2||page==5?8:176;
                g.fill(192-w,y,192+w,y+16,0xfff7ebd4);mid(g,s("msg"),192,y+4,RED);
            }
            g.pose().popPose();
            Brush.tooltip(g,font,tip,mouseX,mouseY);
        }
        void buildings(GuiGraphics g){
            var entries=d.getList("buildings",10);
            int count=entries.size()+2;
            siteIndex=Math.min(siteIndex,count-1);
            siteOffset=Math.min(siteOffset,Math.max(0,count-8));
            strip(g,"建筑  "+count+"   ·   滚轮",12,32,106);
            for(int j=siteOffset;j<Math.min(count,siteOffset+8);j++){
                int y=50+(j-siteOffset)*20;
                String name=j==0?"大殿":j==1?"弟子舍":Blueprint.recorded(entries.getCompound(j-2)).name;
                if(j==siteIndex||hit(12,y,106,18,200+j))g.fill(12,y,118,y+18,j==siteIndex?0xffcbe4db:0xffe1eee6);
                text(g,(j+1)+"   "+name,18,y+5,j==siteIndex?JADE:INK);
            }
            split(g,122,32,210);
            if(siteIndex<2){
                boolean hall=siteIndex==0;
                strip(g,hall?"大殿  ·  宗门中枢":"弟子舍  ·  住宿与派工",130,32,239);
                row(g,hall?"大殿位置":"可用床位",hall?s("hall"):i("beds")+" 床",132,368,58);
                row(g,hall?"灵脉储量":"已入门",hall?i("qi")+" / 600":crew()+" 人",132,368,80);
                row(g,hall?"宗门仓箱":"春禾",hall?used+" / "+slots.length+" 格":b("joined")?"已入门":"待邀请",132,368,102);
                row(g,hall?"宗门等级":"陆砚",hall?rank():b("clerk")?"已入门":"待招募",132,368,124);
                int stage=i(hall?"hallStage":"lodgeStage");
                row(g,"建筑阶段",BuildingStages.name(stage),132,368,146);
                int construction=i("constructionBuilding");
                boolean busy=construction==(hall?0:1);
                if(construction>=0&&busy)text(g,b("constructionInterrupted")?"施工中断 · 先修复主体":"施工中 · "+i("constructionProgress")+" / "+i("constructionRequired"),132,160,RED);
                button(g,hall?"查看仓库":"门人名册",132,165,75,hall?103:102);
                button(g,hall?"宗门经营":"宗务",212,165,70,hall?106:105);
                button(g,"俯瞰定位",287,165,81,900);
                if(stage<BuildingStages.PRESTIGE&&!busy)button(g,"升级至"+BuildingStages.name(stage+1),132,185,75,2400+(hall?0:1));
                if(hall)button(g,"编辑牌匾",212,185,72,-101);
                text(g,"V 俯瞰 → B 营建",290,191,MUTE);
                return;
            }
            var a=entries.getCompound(siteIndex-2);int k=a.getInt("kind"),who=a.getInt("worker");
            var plan=Blueprint.recorded(a);int action=1000+16*(siteIndex-2);
            boolean loaded=a.getBoolean("loaded"),ok=a.getBoolean("intact"),pause=a.getBoolean("pause");
            strip(g,plan.name+"  ·  "+Sites.base(a).toShortString(),130,32,239);
            end(g,!loaded?"未加载":!ok?"已缺损":pause?"已暂停":"在册",365,36,ok?JADE:RED);
            if(!Sites.production(k)){
                row(g,"占地与高度",plan.width+" × "+plan.depth+" × "+plan.height,132,368,58);
                row(g,"主体方块",plan.parts.size()+" 块",132,368,80);
                row(g,"朝向",new String[]{"南","西","北","东"}[a.getInt("turn")],132,368,102);
                row(g,"落成日期","第 "+(1+a.getLong("day"))+" 天",132,368,124);
                row(g,"建筑阶段",BuildingStages.name(a.getInt("stage")),132,368,146);
                text(g,switch(k){
                    case 0->"木桶占用   "+a.getString("storage");
                    case 1->a.getBoolean("hanart")?"丹室 · 正中炼丹核心，东窗煎药":"熔炉槽位   "+a.getString("storage");
                    case 2->a.getBoolean("hanart")?"铸坊 · 中庭炼器核心，两侧设砧台":"工作台 · 前往作坊合成材料";
                    case 9->"别殿 · 沿石阶上行至议事长案";
                    case 10->"经阁 · 沿东梯登楼，二层设附魔台";
                    case 11->"演武 · 四隅观战，循铜纹登台";
                    default->"大型景观 · "+plan.name+" · 可定位巡查";
                },133,150,JADE);
                button(g,"俯瞰定位",132,191,72,900);
                button(g,k==0?"仓储盘点":k<3?"五艺工谱":"查看经营",210,191,75,k==0?103:k<3?-102:106);
                if(a.getInt("stage")<BuildingStages.PRESTIGE)button(g,"升级",290,191,78,action+10);
                else if(loaded&&!ok)button(g,"移除记录",290,191,78,action+4);
                return;
            }
            boolean farm=k==7;
            row(g,"值守弟子",who==0?"未分配":NAMES[Duties.member(who)],132,241,53);
            row(g,farm?"生长效率":"生产效率",a.getInt("speed")+"%",248,368,53);
            if(farm){
                row(g,"灵气浓度",i("qi")/6+"%",132,241,70);
                row(g,"水分",a.getInt("water")+"%",248,368,70);
                row(g,"温度",a.getInt("temp")+" ℃",132,241,87);
                row(g,"种植",cn.xianmen.core.Spirit.NAMES[a.getInt("crop")],248,368,87);
                text(g,a.contains("next")?"下茬改种 · "+cn.xianmen.core.Spirit.NAMES[a.getInt("next")]:"种植 "+a.getInt("beds")+"/"+plan.soil.size()+" · 仓箱取种，每株收三份",133,105,MUTE);
            }else{
                int mask=a.getInt("veins");var ore=new java.util.ArrayList<String>();
                for(int j=0;j<8;j++)if((mask&(1<<j))!=0)ore.add(Sites.ORE_NAMES[j]);
                String veins=ore.isEmpty()?"未探到额外矿脉":String.join("、",ore);
                text(g,"地下  "+font.plainSubstrByWidth(veins,195),133,71,JADE);
                if(hoverMine())tip=veins;
                text(g,"出产  煤、粗铁及已探明矿产 · 循环入仓",133,88,INK);
                text(g,"探测正下方 5×5 · 基础每 30 秒一份",133,105,MUTE);
            }
            int progress=a.getInt("work"),cap=farm?6000:3000;
            text(g,!loaded?"等待区块加载":!ok?"请修复结构":pause?"暂停":who==0?"请分配已入门弟子":a.getString("status"),133,121,JADE);
            end(g,"累计 "+a.getInt("total")+" 份",368,121,INK);
            bar(g,132,134,236,progress,cap);
            button(g,"春禾",132,145,53,action+1);button(g,"陆砚",190,145,53,action+2);
            button(g,"撤回",248,145,53,action);button(g,pause?"复工":"暂停",306,145,62,action+3);
            button(g,farm?"换种":"勘探",132,193,53,action+(farm?5:6));
            if(farm)button(g,"浇水",190,193,53,action+7);
            button(g,a.getInt("stage")<BuildingStages.PRESTIGE?"升级":"定位",248,193,53,a.getInt("stage")<BuildingStages.PRESTIGE?action+10:900);
            if(loaded&&!ok&&a.getInt("stage")>=BuildingStages.PRESTIGE)button(g,"移除记录",306,193,62,action+4);
        }
        boolean hoverMine(){return mx>=130&&mx<=370&&my>=68&&my<=84;}
        String rank(){return b("upgraded")?"小有名气":b("joined")?"重开山门":i("step")>=5?"初有生计":"破败仙门";}
        int jobs(){return i("delivered")+i("jobs");}
        int crew(){return (b("joined")?1:0)+(b("clerk")?1:0);}
        String qty(String k){return slots.length==0?"未连接":""+i(k);}
        void split(GuiGraphics g,int x,int y,int bottom){g.fill(x,y,x+1,bottom,RULE);}
        void strip(GuiGraphics g,String t,int x,int y,int w){
            g.fill(x,y+4,x+1,y+12,RED);Brush.ink(g,font,Brush.subtitle(t),x+5,y+4,INK,ink()*1.1f,0);
        }
        void overview(GuiGraphics g){
            Brush.art(g,"temple",-7,0,398,224);
            Component name=Brush.title(s("name"));
            Brush.ink(g,font,name,14,35,INK,Math.min(ink()*1.65f,90f/Math.max(1,font.width(name))),0);
            button(g,"题匾",103,31,28,-101);
            String master=rank()+"   ·   掌门 "+minecraft.player.getGameProfile().getName();
            Brush.ink(g,font,master,14,50,BLUE,Math.min(ink(),115f/Math.max(1,font.width(master))),0);
            strip(g,"门庭概况",14,67,110);
            row(g,"门人",crew()+" / "+(b("upgraded")?5:2)+" 人",14,125,85);
            row(g,"可用床位",i("beds")+" 床",14,125,101);
            row(g,"灵田",font.plainSubstrByWidth(s("plot").isBlank()?"未开垦":s("plot"),115),14,125,117);
            text(g,"灵脉",14,134,MUTE);end(g,i("qi")+" / 600",125,134,i("qi")<60?RED:JADE);
            bar(g,14,146,111,i("qi"),600);
            text(g,"大殿",14,160,JADE);
            Brush.ink(g,font,s("hall"),125,160,INK,Math.min(ink(),81f/Math.max(1,font.width(s("hall")))),2);
            strip(g,"值守门人",260,33,108);
            end(g,"共 "+memberCount()+" 人",369,37,JADE);
            for(int j=0;j<memberCount();j++){
                int y=51+14*j;
                boolean on=hit(259,y,111,14,60+j);
                text(g,NAMES[j],261,y+3,on?RED:INK);
                end(g,role(j)+"  ›",368,y+3,on?RED:JADE);
            }
            strip(g,"宗门仓库",260,109,108);
            end(g,slots.length==0?"未连接":used+" / "+slots.length+" 格",369,113,JADE);
            row(g,"雪花钱",qty("funds"),261,369,127);
            row(g,"口粮",qty("grain"),261,369,141);
            row(g,"交货批次",jobs()+" 批",261,369,155);
            row(g,"待领",i("pending")+" 组",261,369,169);
            button(g,sky==null?"俯瞰山门  V":"返回俯瞰",14,193,61,-3);
            button(g,"门人名册",80,193,48,102);
            button(g,"仓库",218,193,37,103);
            button(g,"经营账簿",260,193,49,106);
            button(g,"查看宗务",314,193,55,105);
        }
        void portrait(GuiGraphics g,LivingEntity entity,int x,int y,int size){
            if(entity==null){mid(g,"未在附近",x,y,MUTE);return;}
            g.pose().popPose();
            InventoryScreen.renderEntityInInventoryFollowsMouse(g,Math.round(ox+(x-44)*scale),Math.round(oy+(y-64)*scale),
                Math.round(ox+(x+44)*scale),Math.round(oy+(y+60)*scale),Math.round(size*scale),.025f,
                ox+scale*(x+Math.clamp(mx-x,-12,12)),oy+scale*(y+Math.clamp(my-y,-5,7)),entity);
            begin(g);
        }
        String role(int j){
            if(j==3)return i("jobs")==0?"试工仓管":"仓务弟子";
            if(j!=2||!b("joined"))return ROLES[j];
            return i("delivered")==0?"试工弟子":"灵植弟子";
        }
        private int dragging=-1;
        private static final int[] NODE_X={0,215,120,183,246,309,160,267};
        private static final int[] NODE_Y={0,62,92,92,92,92,124,124};
        private int memberCount(){return b("clerk")?4:b("guest")?3:2;}
        private int node(int x,int y){
            for(int j=1;j<8;j++)if(x>=NODE_X[j]&&x<NODE_X[j]+60&&y>=NODE_Y[j]&&y<NODE_Y[j]+24)return j;
            return -1;
        }
        @Override public boolean mouseReleased(double x,double y,int button){
            if(dragging>=0&&button==0){
                int n=dragging;dragging=-1;
                int role=node((int)((x-ox)/scale),(int)((y-oy)/scale));
                if(panel&&page==2&&role>=0)request(300+10*n+role);
                return true;
            }
            return super.mouseReleased(x,y,button);
        }
        void cards(GuiGraphics g){
            title(g,"门人名册",14,36);
            for(int j=0;j<memberCount();j++){
                int y=52+j*29;
                boolean on=hit(12,y,97,26,40+j);
                g.fill(12,y,109,y+26,who==j?0x508eb8a1:on?0x40aacbbd:0x4dfffef7);
                g.fill(12,y,14,y+26,i("npc"+j)>0?JADE:GOLD);
                text(g,NAMES[j],17,y+3,INK);
                end(g,Dao.stage(new int[]{3,7,1,2}[j]),105,y+3,BLUE);
                text(g,role(j),17,y+15,MUTE);
                end(g,Duties.OFFICES[i("office"+j)],105,y+15,JADE);
                if(on)tip="位置  "+(s("pos"+j).isEmpty()?"未加载":s("pos"+j))+"  ·  功绩 "+i("merit"+j)+"  已领奖励 "+i("paid"+j)+" 件";
            }
            split(g,114,34,211);
        }
        void people(GuiGraphics g){
            cards(g);
            text(g,"拖动左侧门人到职位",121,36,MUTE);
            button(g,"卸任",326,33,43,300+who*10);
            g.fill(195,33,295,50,0xff244f4e);
            var master="宗主  "+minecraft.player.getGameProfile().getName();
            Component leader=Brush.subtitle(master);
            Brush.ink(g,font,leader,245,37,0xffffe5a1,Math.min(ink(),94f/Math.max(1,font.width(leader))),1);
            g.fill(245,50,246,86,GOLD);g.fill(150,86,340,87,GOLD);
            g.fill(190,119,298,120,GOLD);g.fill(245,87,246,120,GOLD);
            g.fill(190,120,191,124,GOLD);g.fill(297,120,298,124,GOLD);
            for(int j=1;j<=7;j++){
                int x=NODE_X[j],y=NODE_Y[j];
                if(j>=2&&j<=5)g.fill(x+30,86,x+31,92,GOLD);
                boolean over=node(mx,my)==j;
                g.fill(x,y,x+60,y+24,over?0xffcde4d4:0xa1fbfcf3);
                g.renderOutline(x,y,60,24,over?GOLD:0x7398a398);
                Brush.ink(g,font,Brush.subtitle(Duties.OFFICES[j]),x+30,y+3,JADE,ink(),1);
                var names=new ArrayList<String>();
                for(int n=0;n<memberCount();n++)if(i("office"+n)==j)names.add(NAMES[n]);
                if(!names.isEmpty()){
                    mid(g,names.getFirst()+(names.size()>1?" +"+(names.size()-1):""),x+30,y+14,INK);
                    if(over)tip=String.join("、",names);
                }
            }
            var a=d.getCompound("duty"+who);
            String status=a.isEmpty()?"待派工":a.getString("title")+" · "+a.getString("status");
            int assigned=-1;var sites=d.getList("buildings",10);
            for(int j=0;j<sites.size();j++)if(sites.getCompound(j).getInt("worker")==Duties.worker(who)){
                assigned=j;status=Blueprint.recorded(sites.getCompound(j)).name+" · "+sites.getCompound(j).getString("status");
            }
            text(g,NAMES[who]+"  "+font.plainSubstrByWidth(status,195),122,154,INK);
            button(g,"安排宗务",121,169,62,501);
            if(assigned>=0)button(g,"撤回值守",188,169,69,1000+16*assigned);
            else{
                button(g,"派去灵田",188,169,60,502);button(g,"派去矿区",253,169,60,503);
            }
            button(g,"交谈",318,169,51,10+who);
            button(g,"招募与晋级",13,190,94,106);
            if(who==2){
                if(!b("joined"))button(g,"邀请春禾",121,191,80,20);
                else if(b("hungry"))button(g,"补给口粮",121,191,80,25);
                else if(i("remaining")>0){
                    button(g,b("blocked")?"重试":b("paused")?"继续":"暂停",121,191,56,23);
                    button(g,"撤单返料",182,191,67,24);
                    text(g,s("state"),254,195,JADE);
                }else{
                    button(g,"照料一批",121,191,68,21);
                    if(i("delivered")>0)button(g,"连续两批",195,191,68,22);
                }
            }else if(who==3)button(g,"安排仓务交货",121,191,100,29);
            else text(g,"门人可值守生产建筑，也可承接自拟宗务。",121,195,MUTE);
            if(dragging>=0){
                g.fill(mx+5,my+5,mx+58,my+21,0xf5244f4e);
                mid(g,NAMES[dragging],mx+31,my+9,0xffffe5ad);
            }
        }
        void dispatch(int kind){
            var entries=d.getList("buildings",10);
            for(int j=0;j<entries.size();j++){
                var site=entries.getCompound(j);
                if(site.getInt("kind")==kind&&site.getInt("worker")==0&&site.getBoolean("intact")){
                    request(1000+j*16+new int[]{8,9,1,2}[who]);return;
                }
            }
            d.putString("msg","没有已加载且空闲的"+Blueprint.ALL[kind].name);notice=55;
        }
        private net.minecraft.client.gui.components.EditBox taskName;
        private int editing=-1,kind,site,seconds;
        private final String[] items={"",""};
        private final int[] amount={0,0};
        void loadOrder(){
            var a=d.getCompound("duty"+who);
            editing=who;kind=a.getInt("mode");seconds=a.isEmpty()?15:a.getInt("duration");
            var entries=d.getList("buildings",10);site=-1;
            if(a.contains("site"))for(int j=0;j<entries.size();j++)
                if(entries.getCompound(j).getLong("base")==a.getLong("site"))site=j;
            items[0]=a.getString("cost");items[1]=a.getString("reward");
            amount[0]=a.getInt("need");amount[1]=a.getInt("pay");
            taskName=new net.minecraft.client.gui.components.EditBox(font,159,55,203,14,Component.literal("宗务名称"));
            taskName.setMaxLength(24);taskName.setTextColor(INK);taskName.setBordered(false);
            taskName.setHint(Component.literal("输入要交办的任务"));taskName.setValue(a.getString("title"));
        }
        @Override public boolean charTyped(char c,int mods){
            if(editingTask())return taskName.charTyped(c,mods);
            return super.charTyped(c,mods);
        }
        boolean editingTask(){return panel&&page==5&&taskName!=null&&taskName.isFocused();}
        void orderClick(int id){
            if(waiting>0)return;
            switch(id){
                case 501 -> {editing=-1;select(5);}
                case 502,503 -> dispatch(id==502?7:8);
                case 510 -> kind=(kind+1)%Duties.WORK.length;
                case 511 -> site=(site+2)%(d.getList("buildings",10).size()+1)-1;
                case 512 -> seconds=seconds>=300?5:seconds<30?seconds+5:seconds+30;
                case 520,521,522,523,524,525,526,527 -> {
                    int r=(id-520)/4,op=(id-520)%4;
                    if(op==1||op==2){
                        var options=new LinkedHashSet<String>();
                        for(var stack:slots)if(stack!=null&&!stack.isEmpty())options.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                        for(var stack:minecraft.player.getInventory().items)if(!stack.isEmpty())options.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                        options.addAll(List.of("minecraft:cobblestone","minecraft:oak_log","minecraft:bread","xianmen_cultivation:low_stone","minecraft:iron_ingot","minecraft:diamond"));
                        var choices=new ArrayList<>(options);int old=choices.indexOf(items[r]);
                        items[r]=choices.get(Math.floorMod(old<0?0:old+(op==1?-1:1),choices.size()));
                        if(amount[r]==0)amount[r]=1;
                    }else if(!items[r].isEmpty())amount[r]=Math.clamp(amount[r]+(op==0?-1:1)*(hasShiftDown()?8:1),0,64);
                }
                case 530,531 -> {
                    waiting=80;
                    Channel.decree(new Channel.Decree(token,who,taskName.getValue(),id==531?-1:kind,site,seconds,items[0],amount[0],items[1],amount[1]));
                    if(id==531)editing=-1;
                }
                case 532 -> {taskName.setValue("");taskName.setFocused(true);}
            }
        }
        void orders(GuiGraphics g){
            cards(g);
            if(editing!=who)loadOrder();
            var a=d.getCompound("duty"+who);
            title(g,"宗务  /  "+NAMES[who],122,36);
            end(g,a.isEmpty()?"拟定新任务":a.getString("status"),370,36,JADE);
            text(g,"任务名",122,55,MUTE);
            g.fill(154,51,369,67,0xaffffdf5);g.fill(154,66,369,67,taskName.isFocused()?JADE:RULE);
            if(taskName.isFocused())taskName.render(g,mx,my,0);
            else text(g,taskName.getValue().isEmpty()?"输入要交办的任务":taskName.getValue(),159,55,taskName.getValue().isEmpty()?MUTE:INK);
            var entries=d.getList("buildings",10);
            if(site>=entries.size())site=-1;
            String where=site<0?"宗门大殿":Blueprint.recorded(entries.getCompound(site)).name+" · "+(site+1);
            button(g,Duties.WORK[kind]+"  ›",122,73,65,510);
            button(g,where+"  ›",191,73,112,511);
            button(g,seconds+" 秒  ›",307,73,62,512);
            for(int r=0;r<2;r++){
                int y=98+24*r,b=520+4*r;
                text(g,r==0?"材料":"奖励",122,y+4,INK);
                button(g,"‹",150,y,15,b+1);button(g,"›",265,y,15,b+2);
                if(!items[r].isEmpty()){
                    var item=stack(items[r]);g.renderItem(item,169,y);
                    text(g,font.plainSubstrByWidth(stackLabel(item.getItem()),78),188,y+4,JADE);
                    if(mx>=168&&mx<265&&my>=y&&my<y+16)tip=item.getHoverName().getString()+"  ·  "+items[r];
                }else mid(g,"不需要",215,y+4,MUTE);
                button(g,"−",285,y,19,b);mid(g,"× "+amount[r],326,y+4,INK);button(g,"+",350,y,19,b+3);
            }
            text(g,new String[]{"前往目标后返回大殿复命","到达指定地点后留守","到达指定地点后研修，功绩加倍"}[kind],122,146,JADE);
            text(g,"结算扣大殿库存，奖励归门人。数量为零则免。",122,159,MUTE);
            text(g,"‹ › 选仓箱或行囊物品，Shift 加减 8 件",122,171,MUTE);
            button(g,"门人名册",13,191,94,102);
            button(g,a.getBoolean("active")?"修改并重派":"发布任务",122,191,87,530);
            button(g,"清空标题",214,191,74,532);
            if(!a.isEmpty())button(g,a.getBoolean("active")?"撤销任务":"清除记录",293,191,76,531);
        }
        void storage(GuiGraphics g){
            title(g,"宗门仓库",15,39);end(g,s("chest").isEmpty()?"未绑定":"大殿  "+s("chest"),369,39,BLUE);
            if(slots.length==0)mid(g,s("chest").isEmpty()?"暂无仓箱":"仓箱暂不可用",192,102,MUTE);
            else{
                int top=slots.length==27?72:54;
                for(int j=0;j<slots.length;j++){
                    int x=15+j%9*20,y=top+j/9*19;
                    boolean hover=mx>=x&&my>=y&&mx<x+19&&my<y+18;
                    g.fill(x,y,x+19,y+18,hover?0xffceebe5:0x65fdfaf0);g.renderOutline(x,y,19,18,hover?JADE:RULE);
                    if(slots[j]!=null){
                        g.renderItem(slots[j],x+1,y+1);g.renderItemDecorations(font,slots[j],x+1,y+1);
                        if(hover)tip=labels[j]+" × "+slots[j].getCount();
                    }
                }
                row(g,"占用格数",used+" / "+slots.length,208,369,57);
                row(g,"库存",total+" 件",208,369,75);
                row(g,"雪花钱",qty("funds"),208,369,93);
                row(g,"口粮",qty("grain"),208,369,111);
                row(g,"圆石",qty("rocks"),208,369,129);
                text(g,b("near")?"可开箱存取":"请靠近仓箱存取",208,149,MUTE);
            }
            text(g,"待领 "+i("pending")+" 组",16,193,INK);
            button(g,"补粮一份",88,189,63,26);button(g,"拨款至多12",156,189,63,27);
            button(g,"领取物资",224,189,64,3);button(g,"打开仓箱",293,189,76,2);
        }
        void business(GuiGraphics g){
            boolean up=b("upgraded"),clerk=b("clerk");
            strip(g,up?"小有名气":"晋级条件",14,36,172);
            strip(g,"收支明细",198,36,172);
            end(g,"第 "+(i("days")+1)+" 日",365,40,BLUE);
            split(g,192,36,208);
            row(g,"正式弟子",i("formal")+" / "+(up?5:2),16,183,57);
            row(g,"床位",i("beds")+" 床",16,183,73);
            row(g,"累计交货",jobs()+(up?" 批":" / 5"),16,183,89);
            row(g,"仓内雪花钱",qty("funds")+(up?"":" / 12"),16,183,105);
            row(g,"口粮 / 圆石",qty("grain")+" / "+qty("rocks"),16,183,121);
            String status=!b("pairDone")?"需春禾连续交付两批":!clerk?"需两床、仓内一份口粮":i("jobs")==0?"陆砚试工需仓内八块圆石":up?"日耗一份口粮和一枚雪花钱":"晋级后每日维护一枚雪花钱";
            text(g,status,15,140,MUTE);
            if(!clerk)button(g,"招募陆砚",15,156,168,28);
            else if(b("starved")||b("due"))button(g,"补缴口粮或维护费",15,156,168,32);
            else button(g,"交圆石 8  ·  入库雪花钱 2",15,156,168,29);
            if(up){
                button(g,b("auto")?"关闭自动交货":"开启自动交货",15,193,85,31);
                button(g,"留圆石 "+i("reserve")+" >",105,193,78,33);
                if(mx>=105&&mx<183&&my>=193&&my<209)tip="自动交货保留圆石，点击切换 0 / 16 / 32 / 64";
            }
            else button(g,confirm>0?"确认扣除十二枚雪花钱":"晋级小有名气",15,193,168,30);
            var log=d.getList("ledger",10);
            if(log.isEmpty()){
                text(g,"尚无收支记录",201,63,MUTE);

            }
            for(int j=0;j<Math.min(6,log.size());j++){
                var r=log.getCompound(j);int y=58+15*j;
                text(g,r.getInt("day")+"日",201,y,MUTE);
                text(g,r.getString("title"),233,y,INK);
                int delta=r.getInt("amount");end(g,delta>0?"+"+delta:delta==0?"—":""+delta,367,y,delta<0?RED:JADE);
            }
            String when=!clerk?"招募后开始经营日结":b("starved")?"陆砚缺粮，日结暂停":b("due")?"维护费不足，暂停仓务":"距日结 "+((24000-i("elapsedBusiness")+1199)/1200)+" 分钟";
            text(g,when,200,157,b("starved")||b("due")?RED:JADE);
            if(clerk&&!b("starved")&&!b("due"))end(g,"背包雪花钱 "+i("bagStone"),367,157,MUTE);
            button(g,"补粮一份",200,193,78,26);button(g,"拨款至多12",285,193,82,27);
        }
    }
}
