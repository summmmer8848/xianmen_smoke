package cn.xianmen.residents;

import cn.xianmen.cultivation.*;
import cn.xianmen.core.Brush;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import static cn.xianmen.residents.Residents.*;

@Mod(value=ID,dist=Dist.CLIENT)
public class GuestBook {
    public interface PortraitView {}
    static ResourceLocation texture(String file){return ResourceLocation.fromNamespaceAndPath(ID,"textures/"+file+".png");}
    static final ResourceLocation PAPER=texture("gui/resident"), GREEN=texture("gardener"), BLUE=texture("healer"), APRICOT=texture("spring"),VIOLET=texture("clerk");
    public GuestBook(IEventBus bus){
        bus.addListener(GuestBook::renderers);
        Channel.receive=GuestBook::receive;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderGuiEvent.Pre e)->{
            if(Minecraft.getInstance().screen instanceof Page)e.setCanceled(true);
        });
    }
    static void renderers(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(CLERK.get(),Artist::new);e.registerEntityRenderer(SPRING.get(),Artist::new);e.registerEntityRenderer(GARDENER.get(),Artist::new);e.registerEntityRenderer(HEALER.get(),Artist::new);
    }
    static class Artist extends HumanoidMobRenderer<Resident,HumanoidModel<Resident>>{
        static HumanoidModel<Resident> model(){
            var mesh=HumanoidModel.createMesh(CubeDeformation.NONE,0);
            var head=mesh.getRoot().getChild("head");
            head.addOrReplaceChild("knot",CubeListBuilder.create().texOffs(0,36).addBox(-2,-11,0,4,3,4),PartPose.ZERO);
            head.addOrReplaceChild("pin",CubeListBuilder.create().texOffs(20,36).addBox(-4,-10,1,8,1,1),PartPose.ZERO);
            return new HumanoidModel<>(LayerDefinition.create(mesh,64,64).bakeRoot());
        }
        Artist(EntityRendererProvider.Context c){super(c,model(),.4f);}
        public ResourceLocation getTextureLocation(Resident entity){return entity.profile()==YAN?VIOLET:entity.profile()==CHUN?APRICOT:entity.profile()==LIN?GREEN:BLUE;}
        @Override protected void renderNameTag(Resident npc,Component text,PoseStack pose,MultiBufferSource buffers,int light,float partial){
            var mc=Minecraft.getInstance();
            if(mc.screen instanceof PortraitView||mc.options.hideGui||entityRenderDispatcher.distanceToSqr(npc)>24*24)return;
            Profile f=npc.profile();
            pose.pushPose();
            pose.translate(0,npc.getBbHeight()+.68,0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            float size=(float)Math.clamp(.0026*Math.sqrt(entityRenderDispatcher.distanceToSqr(npc)),.0032,.011);
            pose.scale(size,-size,size);
            Component title=Brush.title(f.name()+" · "+Dao.stage(f.stage()));
            Component role=Brush.subtitle(f.role()),path=Brush.subtitle(f.traits().path());
            var font=mc.font;
            int half=Math.max(60,Math.max(font.width(title)+10,font.width(role)+font.width(path)+18)/2);
            // Every quad occupies a disjoint rectangle. Coplanar translucent layers
            // used to alternate between foreground and background under shader packs.
            panel(pose,buffers,light,-half,-23,half,0,0xff18362f);
            panel(pose,buffers,light,-half,0,4-half,23,0xff18362f);
            panel(pose,buffers,light,half-4,0,half,23,0xff18362f);
            for(int line:new int[]{0,10,21})
                panel(pose,buffers,light,4-half,line,half-4,line+(line==0?1:2),0xff0a231e);
            label(pose,buffers,light,title,-half+4+font.width(title)/2,-20,0xfffff5d9);
            label(pose,buffers,light,role,-half+4+font.width(role)/2,-9,0xffc0daca);
            label(pose,buffers,light,path,half-4-font.width(path)/2,-9,0xfffff5d9);
            gauge(pose,buffers,light,half,1,"灵气",npc.mana(),npc.limit(),0xff267865);
            gauge(pose,buffers,light,half,12,"气血",Math.round(npc.getHealth()),Math.round(npc.getMaxHealth()),0xffab4835);
            pose.popPose();
        }
        private void gauge(PoseStack p,MultiBufferSource b,int light,int half,int y,String name,int n,int cap,int color){
            int x=4-half;

            int w=-2*x*Math.clamp(n,0,Math.max(0,cap))/Math.max(1,cap);
            if(w>0)panel(p,b,light,x,y,x+w,y+9,color);
            if(x+w < -x)panel(p,b,light,x+w,y,-x,y+9,0xff344d45);
            label(p,b,light,Component.literal(name+" "+n+"/"+cap),0,y+1,0xffffffff);
        }
        private void label(PoseStack p,MultiBufferSource b,int light,Component s,int x,int y,int c){
            var font=Minecraft.getInstance().font;
            p.pushPose();p.translate(0,0,1.25);
            font.drawInBatch(s,x-font.width(s)/2f,y,c,false,p.last().pose(),b,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,0xf000f0);p.popPose();
        }
        private void panel(PoseStack p,MultiBufferSource b,int light,int x,int y,int end,int bottom,int color){
            var out=b.getBuffer(net.minecraft.client.renderer.RenderType.textBackground());
            var m=p.last().pose();
            out.addVertex(m,x,y,0).setColor(color).setLight(0xf000f0);
            out.addVertex(m,x,bottom,0).setColor(color).setLight(0xf000f0);
            out.addVertex(m,end,bottom,0).setColor(color).setLight(0xf000f0);
            out.addVertex(m,end,y,0).setColor(color).setLight(0xf000f0);
        }
        @Override protected boolean shouldShowName(Resident entity){
            return !(Minecraft.getInstance().screen instanceof PortraitView)&&super.shouldShowName(entity);
        }
    }
    static void receive(CompoundTag tag){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        if(tag.isEmpty()){if(mc.screen instanceof Page)mc.setScreen(null);return;}
        if(!(mc.level.getEntity(tag.getInt("id")) instanceof Resident npc))return;
        if(tag.getBoolean("open"))mc.setScreen(new Page(npc,tag));
        else if(mc.screen instanceof Page pg&&pg.npc==npc){
            pg.school=tag;pg.prices();pg.token=tag.getInt("token");pg.pending=false;pg.age=0;pg.message=tag.getString("msg");
        }
    }
    public static class Page extends Screen implements PortraitView {
        static final int INK=0xff1e3731, JADE=0xff126150, BLUEINK=0xff4e645a, RED=0xff9e4735;
        static final String[] MENU={"人物详情","交易","交谈","门下"};
        boolean talking;
        final Resident npc;
        final Profile f;
        final Dao.Stats stats;
        final ItemStack[] costs,products;
        float ox,oy,s;
        int offset,token,tab,topic=-1,mx,my,age;
        boolean pending;
        String message="",tip="";
        CompoundTag school;
        Page(Resident npc,CompoundTag data){
            super(npc.getName());this.npc=npc;f=npc.profile();school=data;token=data.getInt("token");tab=-1;stats=f.stats();
            costs=new ItemStack[f.trades().length];products=new ItemStack[costs.length];
            for(int j=0;j<f.trades().length;j++)products[j]=f.trades()[j].result();
            prices();
        }
        void prices(){
            int[] bill=school.getIntArray("prices");
            for(int j=0;j<costs.length;j++){
                costs[j]=f.trades()[j].price();
                if(j<bill.length)costs[j].setCount(Math.max(1,bill[j]));
            }
        }
        @Override protected void init(){
            s=Math.min(width/476f,height/268f);
            ox=(width-448*s)/2;oy=(height-268*s)/2;
        }
        @Override public boolean isPauseScreen(){return false;}
        @Override public void tick(){
            if(++age>5900||npc.isRemoved()||!npc.isAlive()||minecraft.player==null||!minecraft.player.isAlive()||npc.distanceToSqr(minecraft.player)>25)super.onClose();
        }
        @Override public void removed(){if(minecraft.getConnection()!=null)Channel.request(-1,token);}
        boolean hover(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
        float ink(){return Math.clamp(.92f/s,.60f,.8f);}
        void text(GuiGraphics g,String t,int x,int y,int c){Brush.ink(g,font,t,x,y,c,ink(),0);}
        void center(GuiGraphics g,String t,int x,int y,int c){Brush.ink(g,font,t,x,y,c,ink(),1);}
        void right(GuiGraphics g,String t,int x,int y,int c){Brush.ink(g,font,t,x,y,c,ink(),2);}
        void box(GuiGraphics g,String t,int x,int y,int w,boolean selected,boolean enabled){
            int color=!enabled?0xffeaedee:selected?0x44bed8cc:hover(x,y,w,20)?0xffd7eee7:0x77fffdf5;
            g.fill(x,y,x+w,y+20,color);
            g.fill(x,y+19,x+w,y+20,selected?RED:0x68967452);
            center(g,t,x+w/2,y+6,!enabled?0xff74818a:selected?BLUEINK:INK);
        }
        static final int DW=552,DH=138,CHOICE=377;
        float ds(){return Math.min(1.18f,Math.min((width-14)/552f,(height-18)/158f));}
        int left(){return Math.round((width-DW*ds())/2);}
        int top(){return height-Math.round(DH*ds())-10;}
        int options(){return talking?f.topics().length+1:f==CHUN?4:3;}
        int optionY(int j){return (DH-options()*29)/2+j*29;}
        void backToMain(){talking=false;topic=-1;}
        @Override public void onClose(){
            if(tab>=0){tab=-1;backToMain();message="";}
            else if(talking)backToMain();
            else super.onClose();
        }
        void dialogue(GuiGraphics g,int x,int y){
            float z=ds(),ink=Math.min(1,.94f/z);int a=left(),b=top();
            mx=(int)((x-a)/z);my=(int)((y-b)/z);
            var p=g.pose();p.pushPose();p.translate(a,b,0);p.scale(z,z,1);
            Brush.lake(g,DW,DH);
            
            g.fill(365,12,366,DH-12,0x78d6c28a);g.fill(92,46,351,47,0x806baa99);
            g.fill(92,19,95,33,RED);
            Brush.ink(g,font,Brush.title(f.name()),102,21,INK,ink*1.1f,0);
            Brush.ink(g,font,Brush.subtitle(Dao.stage(f.stage())+"    ·    "+f.role()),348,21,JADE,ink,2);
            int v=60;
            for(var line:font.split(Component.literal(topic<0?f.greeting():f.topics()[topic][1]),(int)(254/ink))){
                p.pushPose();p.translate(94,v,0);p.scale(ink,ink,1);
                g.drawString(font,line,0,0,INK,false);p.popPose();v+=15;
            }
            Brush.ink(g,font,Brush.subtitle(talking?"闲谈    /    选择话题":"山门相逢"),94,114,BLUEINK,ink,0);
            for(int j=0;j<options();j++){
                int yy=optionY(j);
                boolean back=talking&&j==f.topics().length,on=hover(CHOICE,yy,161,24);
                String label=!talking?MENU[j]:back?"我没什么好讲":f.topics()[j][0];
                g.fill(CHOICE,yy,538,yy+24,on?JADE:topic==j?0x3380ad97:0x64fffdf6);
                g.fill(CHOICE,yy,CHOICE+2,yy+24,back?0xff94aba5:0xffd3b579);
                Brush.ink(g,font,(back?"‹   ":"›   ")+label,CHOICE+10,yy+8,on?0xffffefd0:JADE,ink,0);
            }
            p.popPose();
            InventoryScreen.renderEntityInInventoryFollowsMouse(g,a+Math.round(8*z),b-Math.round(13*z),
                a+Math.round(87*z),b+Math.round(130*z),Math.round(60*z),.04f,a+44*z,b+40*z,npc);
        }
        @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
            if(tab!=1)return false;
            offset=Math.clamp(offset-(int)Math.signum(dy),0,Math.max(0,f.trades().length-6));return true;
        }
        @Override public boolean mouseClicked(double x,double y,int button){
            if(button!=0)return false;
            if(tab<0){
                mx=(int)((x-left())/ds());my=(int)((y-top())/ds());
                for(int j=0;j<options();j++)if(hover(CHOICE,optionY(j),161,24)){
                    if(talking){if(j==f.topics().length)backToMain();else topic=j;}
                    else if(j==2)talking=true;
                    else tab=j;
                    return true;
                }
                return true;
            }
            mx=(int)((x-ox)/s);my=(int)((y-oy)/s);
            for(int j=0;j<(f==CHUN?4:3);j++)if(hover(126+50*j,4,48,25)){
                openTab(j);return true;
            }
            if(tab==0&&hover(344,231,91,24)){openTab(1);return true;}
            if(tab==0&&f==CHUN&&hover(14,231,92,24)){openTab(3);return true;}
            if(hover(408,11,23,21)){onClose();return true;}
            for(int j=0;j<3;j++){
                if(tab==3&&f==CHUN&&hover(216,161+j*24,214,20)){
                    int code=command(j);if(code>0&&!pending){pending=true;Channel.request(code,token);}return true;
                }
                 }
            if(tab==1)for(int j=offset;j<Math.min(offset+6,f.trades().length);j++){
                if(hover(215,56+(j-offset)*29,216,23)){
                    if(!pending&&f.trades()[j].owned(minecraft.player)>=costs[j].getCount()){
                        pending=true;Channel.request(j,token);
                    }
                    return true;
                }
            }
            return super.mouseClicked(x,y,button);
        }
        void begin(GuiGraphics g){g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(s,s,1);}
        void openTab(int j){
            if(j==2){tab=-1;talking=true;topic=-1;}
            else tab=j;
        }
        @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta){
            mx=(int)((mouseX-ox)/s);my=(int)((mouseY-oy)/s);tip="";
            if(tab<0){dialogue(g,mouseX,mouseY);return;}
            Brush.lake(g,width,height);begin(g);
            Brush.art(g,"seal",13,10,13,13);
            Brush.ink(g,font,Brush.title("山门相逢"),30,13,INK,ink()*1.16f,0);
            for(int j=0;j<(f==CHUN?4:3);j++){
                int x=126+50*j;
                if(tab==j)g.fill(x+14,24,x+34,25,RED);
                center(g,j==0?"详情":MENU[j],x+24,13,tab==j||hover(x,4,48,25)?RED:INK);
            }
            center(g,"×",419,16,hover(408,11,23,21)?RED:BLUEINK);
            Brush.ink(g,font,Brush.title(f.name()+"   ·   "+f.role()),16,41,INK,ink()*1.44f,0);
            text(g,Dao.stage(f.stage()),16,59,JADE);
            int cx=tab==0?222:101;
            Brush.art(g,"reflection",cx-78,189,156,28);
            g.pose().popPose();
            InventoryScreen.renderEntityInInventoryFollowsMouse(g,Math.round(ox+(cx-69)*s),Math.round(oy+51*s),
                Math.round(ox+(cx+69)*s),Math.round(oy+218*s),Math.round(65*s),.03f,
                ox+s*(cx+Math.clamp(mx-cx,-14,14)),oy+s*(134+Math.clamp(my-134,-5,7)),npc);
            begin(g);
            if(tab==0)attributes(g);
            else{
                bar(g,"生命",Math.round(npc.getHealth()),Math.round(npc.getMaxHealth()),222,0xffb44932);
                bar(g,"灵力",npc.mana(),npc.limit(),240,JADE);
                if(tab==1){
                    if(f.trades().length>6)right(g,"滚轮翻阅  "+(offset+1)+"–"+Math.min(offset+6,f.trades().length)+"/"+f.trades().length,402,16,JADE);
                    trade(g);
                }else orders(g);
            }
            g.pose().popPose();
            Brush.tooltip(g,font,tip,mouseX,mouseY);
        }
        void bar(GuiGraphics g,String key,int val,int max,int y,int c){
            text(g,key,17,y,INK);g.fill(42,y+2,113,y+7,0xffcadad4);
            g.fill(42,y+2,42+71*val/Math.max(1,max),y+7,c);right(g,val+" / "+max,185,y,INK);
        }
        void attributes(GuiGraphics g){
            int hp=Math.round(npc.getHealth()),max=Math.round(npc.getMaxHealth());
            text(g,"气血",16,81,INK);right(g,hp+" / "+max,76,81,INK);
            text(g,"灵力",89,81,INK);right(g,npc.mana()+" / "+npc.limit(),149,81,INK);
            g.fill(16,93,76,95,0x2a828675);g.fill(16,93,16+60*hp/Math.max(1,max),95,RED);
            g.fill(89,93,149,95,0x2a828675);g.fill(89,93,89+60*npc.mana()/Math.max(1,npc.limit()),95,JADE);
            String[] keys={"攻击力","术法增幅","每秒回灵","移速加成","闪避率","词条好感"};
            String[] vals={n(npc.getAttributeValue(Attributes.ATTACK_DAMAGE)),"+"+n(100*(stats.spell()-1))+"%",n(stats.regen()),"+"+n(100*(stats.speed()-1))+"%",n(100*stats.dodge())+"%",""+school.getInt("favor")};
            for(int j=0;j<keys.length;j++){
                int y=113+17*j;text(g,keys[j],16,y,INK);right(g,vals[j],149,y,JADE);
            }
            String hover=Brush.traits(g,font,f.traits(),16,213,27,mx,my,ink());
            if(!hover.isEmpty())tip=hover;
            if(f==CHUN)box(g,"门下派工   →",14,233,92,false,true);
            Brush.ink(g,font,Brush.subtitle("修行属性"),307,42,INK,ink()*1.16f,0);
            g.pose().pushPose();g.pose().translate(92,21,0);
            String radar=Folio.radar(g,font,f.axes(),f.axes(),mx-92,my-21,ink());
            g.pose().popPose();if(!radar.isEmpty())tip=radar;
            text(g,"近况",306,180,RED);
            String work=f==CHUN&&school.getBoolean("joined")?school.getString("state"):f.greeting();
            Brush.ink(g,font,work,306,198,INK,Math.min(ink(),124f/Math.max(1,font.width(work))),0);
            if(hover(305,193,126,18))tip=work;
            box(g,"查看交易   →",344,233,91,false,true);
        }
        static String n(double v){return java.math.BigDecimal.valueOf(Math.round(v*10),1).stripTrailingZeros().toPlainString();}
        int command(int row){
            if(!school.getBoolean("owner"))return 0;
            if(!school.getBoolean("joined"))return row==0?10:0;
            if(row==2)return 19;
            if(school.getBoolean("hungry"))return row==0?15:0;
            if(school.getInt("remaining")>0)return row==0?13:14;
            return row==0?11:school.getInt("delivered")>0?12:0;
        }
        void orders(GuiGraphics g){
            if(!school.getBoolean("owner")){center(g,"仅本宗掌门可派工",323,102,INK);return;}
            Brush.ink(g,font,Brush.subtitle(school.getString("rank")),217,47,JADE,ink(),0);
            right(g,"信任  "+school.getInt("trust"),428,47,INK);
            g.fill(216,63,430,64,0xffd2dfd6);
            if(!school.getBoolean("joined")){
                text(g,f.greeting(),216,81,BLUEINK);
                text(g,"邀请后入住弟子舍，首日口粮已备。",216,109,INK);
                text(g,"完成一批交货后转正。",216,128,INK);
            }else{
                String[] labels={"灵田","仓箱","已交批次","近况"};
                String[] values={school.getString("plot"),school.getString("chest"),""+school.getInt("delivered"),school.getString("state")};
                for(int j=0;j<4;j++){
                    text(g,labels[j],217,74+j*21,INK);right(g,values[j],428,74+j*21,JADE);
                }
            }
            for(int j=0;j<3;j++){
                int code=command(j);
                String label=switch(code){
                    case 10->"邀请春禾留下";case 11->"照料灵田  ·  一批三株";case 12->"连续照料  ·  两批六株";
                    case 13->school.getBoolean("blocked")?"重试":school.getBoolean("paused")?"继续工单":"暂停留守";
                    case 14->"取消并取回物资";case 15->"补给口粮";case 19->"刷新近况";default->"";
                };
                if(code>0)box(g,label,216,161+j*24,214,false,!pending);
            }
            center(g,message.isEmpty()?(school.getBoolean("carrying")?"随身青露草 × 3":""):message,323,242,BLUEINK);
        }
        void trade(GuiGraphics g){
            int discount=school.getInt("tradeDiscount");
            int[] bill=school.getIntArray("prices");
            Brush.ink(g,font,Brush.subtitle(discount==0?"交付":"交付  "+(discount<0?"+":"-")+Math.abs(discount)+"%"),217,40,JADE,ink(),0);
            if(discount>0&&hover(216,37,90,16))tip="同种物品的折扣零头自动累计，满一件抵扣";
            Brush.ink(g,font,Brush.subtitle("获得"),316,40,JADE,ink(),0);
            Brush.ink(g,font,Brush.subtitle("持有"),428,40,JADE,ink(),2);
            for(int j=offset;j<Math.min(offset+6,f.trades().length);j++){
                int y=56+29*(j-offset),n=f.trades()[j].owned(minecraft.player);
                boolean can=n>=costs[j].getCount();
                g.fill(215,y,431,y+23,hover(215,y,216,23)?0xffc5e5d5:(j%2==0?0x55dcece1:0x62fffef6));
                g.fill(213,y,215,y+23,can?JADE:0xffcba487);
                for(int k=0;k<2;k++){
                    ItemStack item=k==0?costs[j]:products[j];int x=k==0?217:316;
                    g.renderItem(item,x,y+3);g.renderItemDecorations(font,item,x,y+3);
                    g.pose().pushPose();g.pose().translate(x+19,y+8,0);g.pose().scale(.88f,.88f,1);
                    int id=cn.xianmen.core.Spirit.index(item);
                    String name=id<0?item.getHoverName().getString():cn.xianmen.core.Spirit.NAMES[id];
                    if(hover(x,y,75,23))tip=name+" × "+item.getCount();
                    text(g,font.plainSubstrByWidth(name,64),0,0,INK);g.pose().popPose();
                }
                boolean rebate=j<bill.length&&bill[j]==0;
                text(g,rebate?"返":"→",299,y+7,rebate?RED:JADE);
                if(rebate&&hover(216,y,96,23))tip="折扣抵满一件，本次出示后原物返还";
                right(g,n+" / "+costs[j].getCount(),427,y+7,can?JADE:RED);
            }
            center(g,message,322,237,JADE);
        }
    }
}
