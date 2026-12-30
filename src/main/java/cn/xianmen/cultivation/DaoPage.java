package cn.xianmen.cultivation;

import cn.xianmen.core.Spirit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import cn.xianmen.core.Brush;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** One sheet in 960 x 540 design units. All hit regions use the same transform as the ink. */
final class DaoPage {
    private static final Style TITLE=Style.EMPTY.withFont(ResourceLocation.parse("xianmen:title"));
    private static final Style SUB=Style.EMPTY.withFont(ResourceLocation.parse("xianmen:subtitle"));
    private static final Style BODY=Style.EMPTY.withFont(ResourceLocation.parse("minecraft:default"));
    private static final int INK=0xff2c3029, JADE=0xff25574c, SEAL=0xff9e3629, FAWN=0xff786344;
    private static final int GOLD=0xffb5975e, RULE=0x918f713e, IVORY=0xfffff5df, MUTED=0xff756d5e;
    private static final String[] TABS={"属性","功法","招式","突破"};
    private static final String[] COINS={"雪花钱","小暑钱","谷雨钱","金精铜钱"};
    private static final int[] FACE={Realms.value(0),Realms.value(1),Realms.value(2),Realms.value(3)};
    private static final String[] TOOLS={"技艺","五艺","阵图"};
    private final KeyMapping[] keys;
    private final Runnable close;
    private CompoundTag d;
    private int tab,tool=-1,craft,coin,count=1;
    private final LoadoutPage kit=new LoadoutPage();
    private int displayedStage,displayedMartial;
    private boolean displayedRitual;
    private int[] coins=new int[4],bag=new int[0];
    private String tip="",message="";
    private long until,tabChanged;
    private int slide;
    private float scale,ox,oy;
    private double mx,my;
    private int dragId=-1;
    private double dragX,dragY;
    private final List<Hit> hits=new ArrayList<>();
    private record Hit(int x,int y,int w,int h,int button,Runnable run){
        boolean contains(double u,double v){return u>=x&&u<x+w&&v>=y&&v<y+h;}
    }

    DaoPage(KeyMapping[] keys,Runnable close){
        this.keys=keys;
        this.close=close;
    }
    void openArts(){tool=1;}
    void resize(int w,int h){
        scale=Math.min(w/960f,h/540f);
        ox=(w-scale*960)/2;
        oy=(h-scale*540)/2;
        hits.clear();
    }
    void load(CompoundTag data){
        boolean first=d==null;
        boolean wasRefill=!first&&refillOnly();
        d=data;
        if(!first&&wasRefill!=refillOnly())count=1;
        coins=Arrays.copyOf(d.getIntArray("coins"),4);
        bag=d.getIntArray("bag");
        if(first) {
            while(coin<3&&coins[coin]==0)coin++;
            if(coins[coin]==0)coin=0;
        }
        kit.load(d);
        String notice=d.getString("message");
        if(!notice.isBlank())notifyPlayer(notice);
        clampCount();
    }
    void notifyPlayer(String text){
        message=text;
        until=System.currentTimeMillis()+3000;
    }
    private double val(String key){return d.getDouble(key);}
    private static String num(double n){
        if(!Double.isFinite(n))return "∞";
        if(n==Math.rint(n))return Long.toString((long)n);
        return BigDecimal.valueOf(n).setScale(6,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private void send(int code){
        if(displayedStage!=d.getInt("stage")||displayedMartial!=d.getInt("martial")
                ||displayedRitual!=d.getBoolean("active")){
            notifyPlayer("境界状态已更新，请重新确认");
            return;
        }
        if(d.getBoolean("active")&&code!=3){notifyPlayer("突破中，请静立");return;}
        Channel.request(code,d.getInt("stage"));
    }
    boolean click(double x,double y,int button){
        for(Hit hit:hits){
            if(button==hit.button&&hit.contains((x-ox)/scale,(y-oy)/scale)){
                hit.run.run();
                hits.clear();
                return true;
            }
        }
        return false;
    }
    private boolean over(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    private void hot(int x,int y,int w,int h,Runnable run){
        if(run!=null)hits.add(new Hit(x,y,w,h,0,run));
    }
    private void hint(int x,int y,int w,int h,String s){if(over(x,y,w,h))tip=s;}
    private void beginDrag(int id){if(tab==2&&id>=6){dragId=id;dragX=mx;dragY=my;}}
    private int wheelX(int i){return 453+(int)Math.round(114*Math.sin(i*Math.PI/4));}
    private int wheelY(int i){return 242-(int)Math.round(114*Math.cos(i*Math.PI/4));}
    private int wheelSlotAt(double x,double y){
        for(int i=0;i<8;i++){
            int sx=wheelX(i),sy=wheelY(i);
            if(x>=sx-6&&x<sx+60&&y>=sy-5&&y<sy+63)return i;
        }
        return -1;
    }
    private void finishDrag(){
        if(dragId<0)return;
        int id=dragId;
        dragId=-1;
        int slot=wheelSlotAt(mx,my);
        if(slot>=0)send(kit.edit(slot,id));
        else if(Math.hypot(mx-dragX,my-dragY)<6)equip(id);
    }
    private static Font font(){return Minecraft.getInstance().font;}

    // Anchor on the vertical centre. Measure the styled glyphs before fitting long names.
    private void ink(GuiGraphics g,String text,int x,int cy,int w,int color,int align,Style style,float size){
        if(text.isEmpty()||w<=0)return;
        var label=Component.literal(text).setStyle(style);
        int len=Math.max(1,font().width(label));
        size*=.74f;
        float f=Math.min(size/9f,(float)w/len);
        if(f<size/12f&&over(x,cy-8,w,16))tip=text;
        g.pose().pushPose();
        g.pose().translate(x+(w-len*f)*align*.5f,cy-4*f,0);
        g.pose().scale(f,f,1);
        g.drawString(font(),label,0,0,color,false);
        g.pose().popPose();
    }
    private void text(GuiGraphics g,String s,int x,int cy,int w,int color){
        ink(g,s,x,cy,w,color,0,BODY,14);
    }
    private void center(GuiGraphics g,String s,int x,int cy,int w,int color){
        ink(g,s,x,cy,w,color,1,BODY,14);
    }
    private void right(GuiGraphics g,String s,int x,int cy,int w,int color){
        ink(g,s,x,cy,w,color,2,BODY,14);
    }
    private void heading(GuiGraphics g,String s,int x,int cy,int w,boolean focus){
        int c=focus?SEAL:JADE;
        g.fill(x,cy-7,x+3,cy+7,focus?SEAL:GOLD);
        ink(g,s,x+10,cy,80,c,0,SUB,18);
        
    }
    private void button(GuiGraphics g,String s,int x,int y,int w,int h,boolean accent,Runnable run){
        boolean hovered=run!=null&&over(x,y,w,h);
        g.fill(x,y,x+w,y+h,run==null?0x18899995:accent?hovered?0xffbc4b2f:SEAL:hovered?0x30377662:0x44fffdf2);
        if(!accent&&run!=null)g.fill(x+5,y+h-1,x+w-5,y+h,hovered?JADE:0x4b648373);
        ink(g,s,x+4,y+h/2,w-8,run==null?MUTED:accent?IVORY:JADE,1,accent?SUB:BODY,accent?16:14);
        hot(x,y,w,h,run);
    }
    private void item(GuiGraphics g,ItemStack stack,int x,int y,int size){
        if(stack.isEmpty())return;
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(size/16f,size/16f,1);
        g.renderItem(stack,0,0);
        g.pose().popPose();
    }
    private final Growth healthFill=new Growth(),manaFill=new Growth(),qiFill=new Growth();
    private final Growth magicFill=new Growth(),martialFill=new Growth(),ritualFill=new Growth();

    // Only the painted width lags behind. First samples, losses and cap changes snap.
    private static final class Growth {
        private double from,target,capacity=-1;
        private long start;
        double sample(double value,double cap){
            long time=System.nanoTime();
            double t=Math.clamp((time-start)/160_000_000d,0,1);
            double shown=target-(target-from)*(1-t)*(1-t)*(1-t);
            if(cap!=capacity||value<target){
                capacity=cap;
                from=target=value;
                return value;
            }
            if(value>target){
                from=shown;
                target=value;
                start=time;
            }
            return shown;
        }
    }
    private static void bar(GuiGraphics g,int x,int y,int w,double now,double cap,int color){
        g.fill(x,y,x+w,y+4,0x388a7549);
        if(cap>0&&now>0)g.fill(x,y,x+Math.clamp(Math.round(w*now/cap),1,w),y+4,color);
    }
    void render(GuiGraphics g,int width,int height,int mouseX,int mouseY){
        hits.clear();
        tip="";
        mx=(mouseX-ox)/scale;
        my=(mouseY-oy)/scale;
        if(dragId>=0&&GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(),
                GLFW.GLFW_MOUSE_BUTTON_LEFT)==GLFW.GLFW_RELEASE)finishDrag();
        Brush.lake(g,width,height);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        Brush.art(g,"seal",39,20,24,24);
        ink(g,"人物道途",71,32,125,INK,0,TITLE,18);
        for(int j=0;j<4;j++){
            int n=j,x=338+j*74;
            boolean on=over(x,12,62,39);
            ink(g,TABS[j],x,32,62,tab==j?SEAL:on?JADE:INK,1,SUB,16);
            hot(x,12,62,39,()->focus(n));
        }
        // Only the underline eases in. Hit targets and layout switch immediately.
        double t=Math.clamp((System.nanoTime()-tabChanged)/160_000_000d,0,1);
        int underline=352+74*tab+(int)Math.round(slide*(1-t)*(1-t)*(1-t));
        g.fill(underline,45,underline+34,46,SEAL);
        ink(g,"×",904,26,38,over(904,7,38,38)?SEAL:INK,1,BODY,24);
        hot(904,7,38,38,close);
        if(d==null||Minecraft.getInstance().player==null)center(g,"正在展卷…",0,270,960,JADE);
        else{
            displayedStage=d.getInt("stage");
            displayedMartial=d.getInt("martial");
            displayedRitual=d.getBoolean("active");
            switch(tab){
                case 0 -> {
                    if(tool<0){portrait(g);attributes(g);}
                    else ancillary(g);
                }
                case 1 -> books(g);
                case 2 -> spells(g);
                case 3 -> progress(g);
            }
            if(until>System.currentTimeMillis()){
                ink(g,message,711,26,182,SEAL,1,BODY,14);
                hint(711,9,182,34,message);
            }
        }
        if(dragId>=0)SpellWheel.icon(g,dragId,(int)mx-15,(int)my-15,30);
        g.pose().popPose();
        if(!tip.isBlank())drawTip(g,width,height,mouseX,mouseY);
    }

    // Use GUI pixels after restoring the page transform. Measure the exact wrapped glyphs we draw.
    private void drawTip(GuiGraphics g,int width,int height,int mouseX,int mouseY){
        int margin=5,pad=6;
        int availableW=width-2*margin,availableH=height-2*margin;
        if(availableW<=2*pad||availableH<=2*pad)return;
        Font f=font();
        var lines=f.split(Component.literal(tip),Math.min(260,availableW-2*pad));
        if(lines.isEmpty())return;
        int widest=0,lineHeight=f.lineHeight+3;
        for(var line:lines)widest=Math.max(widest,f.width(line));
        int boxW=widest+2*pad,boxH=lines.size()*lineHeight+2*pad;

        int gap=Math.max(12,Math.round(32*scale));
        int above=mouseY-gap-margin,below=height-margin-mouseY-gap;
        int left=mouseX-gap-margin,right=width-margin-mouseX-gap;
        // Prefer clearing the entire hovered row. Use a side for tall tooltips.
        float vertical=Math.min((float)availableW/boxW,(float)Math.max(above,below)/boxH);
        float horizontal=Math.min((float)Math.max(left,right)/boxW,(float)availableH/boxH);
        boolean beside=vertical<1&&horizontal>vertical;
        float fit=Math.min(1f,Math.max(vertical,horizontal));
        if(fit<=0)return;
        int w=Math.min(availableW,(int)Math.ceil(boxW*fit));
        int h=Math.min(availableH,(int)Math.ceil(boxH*fit));
        int x=beside?(right>=left?mouseX+gap:mouseX-gap-w):mouseX-w/2;
        int y=beside?mouseY-h/2:(below>=above?mouseY+gap:mouseY-gap-h);
        x=Math.clamp(x,margin,width-margin-w);
        y=Math.clamp(y,margin,height-margin-h);
        g.pose().pushPose();
        g.pose().translate(x,y,400);
        g.pose().scale(fit,fit,1);
        g.fill(0,0,boxW,boxH,0xff000000);
        g.renderOutline(0,0,boxW,boxH,0xff000000);
        for(int i=0;i<lines.size();i++)
            g.drawString(f,lines.get(i),pad,pad+i*lineHeight,IVORY,false);
        g.pose().popPose();
    }

    private void focus(int index){
        tool=-1;details=false;showPurse=false;dragId=-1;
        if(index!=tab){
            kit.show(0);
            kit.slot=-1;
        }
        if(index!=tab){
            slide=18*Integer.signum(tab-index);
            tabChanged=System.nanoTime();
            tab=index;
        }
    }
    private void portrait(GuiGraphics g){
        var p=Minecraft.getInstance().player;
        int stage=d.getInt("stage"),martial=d.getInt("martial");
        String role=stage>0?(martial>0?"仙武双修":"练气士"):(martial>0?"武夫":"凡人");
        ink(g,p.getGameProfile().getName(),43,82,143,INK,0,TITLE,23);
        right(g,d.getString("sectName")+"   ·   "+role,186,82,130,JADE);
        for(int j=0;j<2;j++){
            boolean physical=j==1;
            int x=43+150*j;
            double need=val(physical?"martialNeed":"xpNeed"),now=progressValue(physical);
            text(g,(physical?"武道  ":"练气  ")+d.getString(physical?"martialName":"stageName"),x,113,79,INK);
            right(g,need>0?num(now)+" / "+num(need):"圆满",x+80,113,52,JADE);
            bar(g,x,125,132,now,need,physical?JADE:FAWN);
        }
        Brush.art(g,"reflection",310,389,340,60);
        g.pose().popPose();
        int x0=Math.round(ox+326*scale),x1=Math.round(ox+634*scale);
        int y0=Math.round(oy+105*scale),y1=Math.round(oy+445*scale);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g,x0,y0,x1,y1,Math.max(1,Math.round(154*scale)),.035f,
                (x0+x1)*.5f+(float)Math.clamp((mx-480)*scale,-18,18),
                (y0+y1)*.5f+(float)Math.clamp((my-240)*scale,-7,7),p);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);

        heading(g,"手持法宝",644,82,92,false);
        heading(g,"随身饰品",742,82,95,false);
        equipment(g,644,p.getMainHandItem(),"主手","主手 · 手持法宝生效",null);
        equipment(g,691,p.getOffhandItem(),"副手","副手 · 手持法宝生效",null);
        int mask=d.getInt("gear")|d.getInt("held");
        for(int j=0;j<3;j++){
            int id=new int[]{2,3,5}[j];
            boolean on=(mask&(1<<id))!=0;
            int owned=bag.length>17+id?bag[17+id]:0;
            equipment(g,742+j*46,on?Relics.ALL.get(17+id).toStack():ItemStack.EMPTY,
                    Relics.NAMES[17+id],Dao.AXES[Dao.BONUS[id]]+" +3 · "+(on?"点击卸下":"点击佩戴 · 行囊 "+owned+" 件"),()->send(10+id));
        }
        int charm=d.getInt("charm");
        boolean worn=charm==27||charm==28;
        equipment(g,880,worn?new ItemStack(Spirit.item(charm)):ItemStack.EMPTY,worn?Spirit.NAMES[charm]:"灵饰",
                worn?"点击卸下":"手持碧霄佩或月华环右键佩戴",worn?()->send(16):null);
        text(g,"悬停查看效果   ·   点击佩戴或卸下",644,183,270,FAWN);
        var traits=Lineage.player(d);
        heading(g,"先天资质",644,220,269,true);
        String[] names={"灵根","体质","种族","宗门","师傅","弟子","炼丹师","炼器师"};
        String[] values={Dao.roots(traits.roots()),Lineage.Body.values()[traits.body()].name,
            "人族 · "+traits.path(),d.getString("sectName"),d.getString("mentor"),d.getString("disciples"),"未入品","未入品"};
        for(int j=0;j<2;j++){
            int rank=d.getInt(j==0?"alchemyRank":"smithRank");
            if(rank>0&&rank<=9)values[6+j]="一二三四五六七八九".substring(rank-1,rank)+"品";
        }
        for(int j=0;j<8;j++)metric(g,names[j],644+j%2*146,248+j/2*20,values[j]);
        hint(644,238,128,20,traits.roots()==0?"灵根未测 · 前往大殿测灵碑":values[0]);
        hint(790,238,128,20,Lineage.GRADES[traits.grade()]+" · "+values[1]);
        hint(644,258,128,20,traits.detail(0));
    }
    private void equipment(GuiGraphics g,int x,ItemStack stack,String label,String help,Runnable action){
        boolean on=over(x,97,41,66);
        if(on)g.fillGradient(x,97,x+41,162,0x00377063,0x28377063);
        if(stack.isEmpty())center(g,"＋",x,121,41,MUTED);
        else item(g,stack,x+4,104,33);
        center(g,stack.isEmpty()?label:stack.getHoverName().getString(),x,151,41,on?SEAL:INK);
        if(on)tip=(stack.isEmpty()?label:stack.getHoverName().getString())+"\n"+help;
        hot(x,97,41,66,action);
    }
    private void attributes(GuiGraphics g){
        var p=Minecraft.getInstance().player;
        heading(g,"先天词条",43,155,118,true);
        right(g,"大道之基  "+d.getInt("daoBase"),168,155,148,FAWN);
        hint(168,144,148,22,foundationHelp());
        StringBuilder all=new StringBuilder();
        for(int i=0;i<3;i++){
            int x=40+i*96;
            var entry=Entries.get(d.getString(Entries.SLOTS[i]));
            if(entry==null)continue;
            Brush.tile(g,"ranks",x,174,86,18,0,entry.grade()-1,1,5);
            ink(g,entry.quality().substring(0,1),x+8,183,13,entry.grade()==5?IVORY:entry.ink(),1,BODY,12);
            ink(g,entry.name(),x+22,183,56,entry.grade()>=4?entry.ink():INK,1,SUB,13);
            String help=entry.name()+"  ·  "+entry.quality()+"\n"+entry.detail();
            if(!all.isEmpty())all.append("\n");
            all.append(help);
            hint(x,168,86,31,help+(d.getString("lastRest").isBlank()?"":"\n前世陨落于 "+d.getString("lastRest")));
        }
        pool(g,"寿元",218,healthFill,Math.round(p.getHealth()*10)/10.,p.getMaxHealth(),0xffa74739);
        pool(g,"灵气",240,manaFill,val("mana"),val("manaMax"),0xff438776);
        pool(g,"真气",262,qiFill,val("qi"),val("qiMax"),0xffb17d37);
        heading(g,"战斗属性",43,299,272,true);
        right(g,"攻击  "+num(val("attack"))+"    气血上限  "+num(p.getMaxHealth()),134,299,182,FAWN);
        String[] labels={"近战倍率","术法倍率","肉身减伤","防具护甲","移动速度","闪避概率","练气效率","武道效率","自然回灵","真气回复"};
        String[] stats={num(val("melee"))+"×",num(val("spell"))+"×",num(val("resist"))+"%",
            Integer.toString(p.getArmorValue()),num(val("speedPct"))+"%",num(val("dodgePct"))+"%",
            num(val("efficiency"))+"×",num(val("martialEfficiency"))+"×",num(val("natural"))+"/秒",
            val("breath")>0?"换气 "+num(val("breath"))+" 秒":d.getInt("martial")==0?"未入门":val("qiRegen")>0?num(val("qiRegen"))+"/秒":"主动换气"};
        for(int j=0;j<labels.length;j++)metric(g,labels[j],43+j%2*146,324+j/2*22+(j>=6?39:0),stats[j]);
        heading(g,"修炼属性",43,405,272,false);
        heading(g,"灵根亲和",644,349,272,false);
        heading(g,"武器熟练",644,431,272,false);
        int[] roots=Arrays.copyOf(d.getIntArray("rootPct"),5),skills=Arrays.copyOf(d.getIntArray("proficiency"),5);
        String[] types={"长兵","刀剑","拳掌","弓箭","奇门"};
        int[] colors={0xff805914,0xff376542,0xff24567a,0xffa03f2d,0xff715037};
        for(int j=0;j<5;j++){
            int x=644+56*j;
            text(g,Dao.ROOTS[j],x,378,18,colors[j]);
            right(g,d.getInt("root")==0?"未测":roots[j]+"%",x+17,378,31,JADE);
            bar(g,x,390,48,roots[j],100,colors[j]);
            text(g,types[j],x,460,22,FAWN);
            right(g,String.valueOf(skills[j]),x+22,460,26,INK);
        }
        hint(644,366,276,33,d.getInt("root")==0?"前往大殿测灵碑显现五行亲和度":"按所具灵根均分亲和度，异灵根也占份额");
        hint(644,447,276,28,"击败生灵时按武器累计熟练度，枪、戟、偃月刀和三叉戟计入长兵，术法计入奇门。");
        button(g,"前往修行  →",43,480,97,26,true,()->focus(3));
        button(g,"查看命格",152,480,91,26,false,()->details=!details);
        if(details){
            g.pose().pushPose();g.pose().translate(0,0,350);
            g.fill(319,141,641,399,0xf9f9f7ed);
            heading(g,"先天命格",340,166,270,true);
            int row=191;
            for(String line:all.toString().split("\n")){
                text(g,line,340,row,280,INK);row+=28;
            }
            button(g,"收起",441,361,78,26,false,()->details=false);
            g.pose().popPose();
        }
    }
    private String foundationHelp(){
        int pct=d.getInt("daoRate");
        return "大道之基只校验，不消耗，词条变化不会跌境。\n修为每增长 1 点获得 10，击杀获得 5，招式熟练度增长获得 1。\n当前获取加成 "+(pct>0?"+":"")+pct+"%";
    }
    private void pool(GuiGraphics g,String name,int cy,Growth fill,double now,double cap,int color){
        text(g,name,43,cy,37,INK);
        bar(g,81,cy-2,148,fill.sample(now,cap),cap,color);
        String s=cap>0?num(now)+" / "+num(cap):"无";
        right(g,s,233,cy,83,cap>0?color:MUTED);
        hint(43,cy-11,273,24,name+"  "+s);
    }
    private void metric(GuiGraphics g,String label,int x,int cy,String value){
        text(g,label,x,cy,59,INK);
        right(g,value,x+60,cy,67,JADE);
    }

    private int bookIndex;
    private boolean details;
    private void cover(GuiGraphics g,int id,int x,int y,int size){
        int sheet=switch(id){case 2->4;case 3->2;case 4->3;default->id;};
        Brush.art(g,"book"+sheet,x,y,size,Math.round(size*766f/792));
    }
    private void books(GuiGraphics g){
        int n=kit.books.size();
        heading(g,"已学功法",45,88,220,true);
        right(g,"共 "+n+" 部",181,88,84,FAWN);
        if(n==0){
            cover(g,0,282,55,396);
            center(g,"尚未习得功法",355,452,250,INK);
            center(g,"手持功法书，右键研读后可在此装备",288,480,384,JADE);
        }else{
            bookIndex=Math.floorMod(bookIndex,n);
            for(int i=0;i<n;i++){
                int k=i,id=kit.books.get(i),y=143+i*52;
                var b=Scripture.BOOKS[id];
                if(i==bookIndex||over(41,y-25,231,50)){
                    g.fill(41,y-25,272,y+25,0x193d8465);g.fill(41,y-21,43,y+21,JADE);
                }
                cover(g,id,41,y-27,54);
                ink(g,b.name(),98,y-9,111,INK,0,SUB,16);
                right(g,kit.equipped(id)?"已装备":"未装备",205,y-9,62,kit.equipped(id)?JADE:MUTED);
                text(g,b.hint(),98,y+10,171,FAWN);
                hot(41,y-25,231,50,()->bookIndex=k);
                hint(41,y-25,231,50,bookHelp(id));
            }
            int id=kit.books.get(bookIndex);
            var b=Scripture.BOOKS[id];
            boolean on=kit.equipped(id);
            cover(g,id,282,55,396);
            button(g,"〈",386,439,36,28,false,()->bookIndex--);
            button(g,"〉",538,439,36,28,false,()->bookIndex++);
            ink(g,b.name(),423,452,114,INK,1,TITLE,21);
            center(g,"第 "+(bookIndex+1)+" 卷    /    共 "+n+" 卷",405,480,150,FAWN);
            heading(g,"功法详情",686,88,222,true);
            ink(g,b.name(),686,137,220,INK,0,TITLE,22);
            text(g,b.hint(),686,176,226,INK);
            text(g,"修行门槛",686,208,84,MUTED);right(g,learningGate(b.stage()),780,208,130,JADE);
            text(g,"当前状态",686,235,84,MUTED);
            right(g,Scripture.level(d,id)+" 重 · "+(on?"已装备":"未装备"),780,235,130,JADE);
            button(g,on?"卸下功法":"装备功法",686,454,108,27,true,()->{
                if(!on&&kit.manuals.length>=kit.limit)notifyPlayer("位置已满，请先卸下一本");
                else send(80000+id);
            });
            text(g,on?"卸下后效果消失":"装备后立即生效",804,467,110,FAWN);
        }
        heading(g,"功法经验",45,431,220,false);
        right(g,d.getInt("methodXp")+" 点",152,431,113,FAWN);
        text(g,"装备功法后，每增长 1 点修为",45,459,225,INK);
        text(g,"积累 1 点功法经验。",45,478,223,INK);
        heading(g,"当前装备",686,288,224,false);
        right(g,kit.manuals.length+" / "+kit.limit+" 部",798,288,112,FAWN);
        for(int i=0;i<6;i++){
            int x=682+i*39,id=i<kit.manuals.length?kit.manuals[i]:-1;
            if(id>=0&&id<6){
                cover(g,id,x-5,310,51);
                hot(x,310,39,52,()->send(80000+id));
                hint(x,310,39,52,bookHelp(id)+"\n点击卸下");
            }else{
                g.renderOutline(x+4,318,29,36,0x448f875d);
                center(g,i<kit.limit?"＋":"锁",x,336,38,MUTED);
            }
        }
        text(g,"每提升一个大境界，可多装备一部功法。",686,394,229,FAWN);
    }
    private String learningGate(int stage){
        return Realms.display(Math.clamp(stage,0,Realms.LAST),false)+"起";
    }
    private String bookHelp(int id){
        var b=Scripture.BOOKS[id];
        if(id<6)return b.name()+"\n"+b.hint();
        int n=Scripture.level(d,id);
        return b.name()+" · "+(n==0?"未学习":n+"重")+"\n"+b.hint()+" · "+learningGate(b.stage())
                +"\n"+(n>=5?"已圆满":"每次释放 +1 点 · 每5点升一重")
                +"\n耗灵 "+b.cost()+" · 冷却 "+b.cooldown()+" 秒";
    }
    boolean scroll(double x,double y,double vertical){
        double u=(x-ox)/scale,v=(y-oy)/scale;
        if(d==null||vertical==0||tab!=2||u<40||u>=265||v<107||v>=500)return false;
        int pages=kit.pages(true);
        if(pages<=1)return false;
        kit.turn(true,(vertical>0?-1:1)*(Screen.hasShiftDown()&&pages>4?4:1));
        hits.clear();
        return true;
    }
    private void spells(GuiGraphics g){
        int page=kit.page;
        heading(g,"已学招式",45,88,208,true);
        right(g,"共 "+kit.spells.size()+" 式",148,88,106,FAWN);
        if(kit.spells.isEmpty())text(g,"研读招式书后可装入轮盘",45,135,213,MUTED);
        int current=kit.slot<0?0:kit.at(kit.slot);
        for(int i=0;i<LoadoutPage.PER_LEAF;i++){
            int k=kit.leaf*LoadoutPage.PER_LEAF+i,y=130+38*i;
            if(k>=kit.spells.size())break;
            int id=kit.spells.get(k),pos=kit.position(id);
            if(over(40,y-18,223,36)||id==current){
                g.fill(40,y-18,263,y+18,0x203d8465);g.fill(40,y-16,42,y+16,JADE);
                if(over(40,y-18,223,36))current=id;
            }
            SpellWheel.icon(g,id,53,y-13,26);
            ink(g,Scripture.BOOKS[id].name(),90,y,78,INK,0,SUB,15);
            text(g,Scripture.level(d,id)+" 重",173,y,31,FAWN);
            right(g,pos<0?"待装配":"第 "+(pos+1)+" 位",205,y,48,pos<0?MUTED:JADE);
            hot(40,y-18,223,36,()->beginDrag(id));
            hint(40,y-18,223,36,bookHelp(id));
        }
        if(kit.pages(true)>1){
            button(g,"上一卷",42,466,64,24,false,()->kit.turn(true,-1));
            center(g,(kit.leaf+1)+" / "+kit.pages(true),107,478,87,INK);
            button(g,"下一卷",194,466,64,24,false,()->kit.turn(true,1));
        }
        int focus=kit.slot;
        int hover=wheelSlotAt(mx,my);
        if(hover>=0){focus=hover;current=kit.at(hover);}
        SpellWheel.ring(g,480,266,focus,false);
        ink(g,"招 式 轮 盘",427,260,106,INK,1,TITLE,18);
        center(g,(page+1)+" / 25",451,284,58,INK);
        button(g,"〈",427,273,23,22,false,()->send(20000+Math.floorMod(page-1,25)));
        button(g,"〉",510,273,23,22,false,()->send(20000+(page+1)%25));
        for(int i=0;i<8;i++){
            int index=i,id=kit.at(i),clear=kit.edit(i,0);
            int x=wheelX(i),y=wheelY(i);
            if(id!=0)SpellWheel.icon(g,id,x+6,y+3,42);
            else center(g,"＋",x,y+22,54,FAWN);
            ink(g,""+(i+1),x-4,y,15,focus==i?SEAL:FAWN,1,SUB,13);
            center(g,id==0?"空位":Scripture.BOOKS[id].name(),x-10,y+54,74,focus==i?SEAL:INK);
            hot(x-6,y-5,66,68,()->kit.slot=index);
            if(id!=0)hits.add(new Hit(x-6,y-5,66,68,1,()->send(clear)));
            hint(x-6,y-5,66,68,id==0?"点击选择空位":bookHelp(id)+"\n左键选位 · 右键清空");
        }
        center(g,"左键选位，右键移除   ·   点击或拖动招式装配   ·   翻页即启用",297,477,366,MUTED);
        heading(g,"招式详情",689,88,220,true);
        if(current!=0){
            var b=Scripture.BOOKS[current];int level=Scripture.level(d,current);
            SpellWheel.icon(g,current,765,126,72);
            ink(g,b.name(),685,225,230,INK,1,TITLE,22);
            center(g,learningGate(b.stage())+"   ·   "+level+" 重",684,254,232,JADE);
            text(g,b.hint(),685,296,234,INK);
            text(g,"消耗灵气",685,350,97,FAWN);right(g,b.cost()+" 点",799,350,113,JADE);
            text(g,"施放冷却",685,374,97,FAWN);right(g,b.cooldown()+" 秒",799,374,113,JADE);
            int xp=Scripture.mastery(d,current);
            text(g,"熟练度",685,405,95,FAWN);right(g,level>=5?"已圆满":xp+" / "+5*level,793,405,119,JADE);
            bar(g,685,422,227,level>=5?1:xp,level>=5?1:5*level,JADE);
        }else{
            center(g,focus<0?"请选择轮盘位置":"第 "+(focus+1)+" 位 · 暂未装配",685,213,233,JADE);
            center(g,"同页招式不可重复",685,248,233,FAWN);
        }
        text(g,"按住 "+keys[0].getTranslatedKeyMessage().getString()+" 选招，松开后按 "+
                keys[1].getTranslatedKeyMessage().getString()+" 释放",685,477,232,JADE);
    }
    private void equip(int id){
        if(kit.slot<0){notifyPlayer("请先点击轮盘选位");return;}
        if(kit.position(id)>=0){notifyPlayer("本页已有此招，请先右键清空原位");return;}
        send(kit.edit(kit.slot,id));
    }
    private double progressValue(boolean martial){
        if(martial)return val("martialXp")+val("martialXpFraction");
        return val(d.getBoolean("active")?"reserve":"xp")+val("xpFraction");
    }
    private boolean showPurse;
    private void progress(GuiGraphics g){
        int stage=d.getInt("stage"),rank=Dao.realm(stage),seconds=Dao.ritualSeconds(stage);
        boolean ritual=seconds>0;
        boolean active=ritual&&d.getBoolean("active");
        boolean stopped=message.startsWith("突破中断");
        boolean outcome=!active&&until>System.currentTimeMillis()&&
                (stopped||message.startsWith("晋升至")||message.startsWith("突破成功"));
        if(active)showPurse=false;
        Brush.art(g,"crane",295,89,369,306);
        ink(g,ritual?Dao.RITUAL[rank]:"修  行",355,77,250,FAWN,1,TITLE,19);
        for(int j=0;j<2;j++){
            boolean martial=j==1;
            int x=45+641*j;
            heading(g,martial?"武道修为":"练气修为",x,88,228,true);
            String current=d.getString(martial?"martialName":"stageName");
            String next=d.getString(martial?"martialNext":"nextName");
            double xp=progressValue(martial),need=val(martial?"martialNeed":"xpNeed");
            boolean full=next.isBlank(),ready=!full&&d.getBoolean(martial?"martialReady":"ready");
            ink(g,current+(full?" · 圆满":"   →   "+next),x,130,230,INK,0,TITLE,20);
            int foundation=d.getInt("daoBase"),gate=d.getInt(martial?"martialDaoNeed":"daoNeed");
            text(g,"修为",x,171,70,INK);
            right(g,full?"已圆满":num(xp)+" / "+num(need),x+60,171,168,JADE);
            bar(g,x,188,228,full?1:(martial?martialFill:magicFill).sample(xp,need),full?1:need,martial?0xffb68744:0xff307565);
            text(g,"大道之基",x,216,78,INK);
            right(g,foundation+(full?"":" / "+gate),x+81,216,147,foundation>=gate?JADE:SEAL);
            hint(x,204,228,23,foundationHelp());
            text(g,full?"道途已成":xp<need?"尚缺 "+num(need-xp)+" 点修为":
                foundation<gate?"道基还差 "+(gate-foundation):ready?"已满足突破条件":active?"正在凝聚修为":!martial&&ritual?"请核对材料和突破条件":"须脱战、结束换气或施法",x,245,228,ready?JADE:FAWN);
            if(martial){
                boolean training=d.getBoolean("training");
                button(g,training?"收功":"锻体",x,269,57,26,training,!active&&(training||!full&&xp<need)?()->send(501):null);
                button(g,"换气",x+64,269,57,26,false,!active&&d.getInt("martial")>0&&val("qiRegen")==0&&val("breath")<=0&&val("qi")<val("qiMax")?()->send(504):null);
                button(g,full?"已圆满":"武道突破",x+129,269,99,26,ready,ready&&!active?()->send(503):null);
                text(g,"真气 "+num(val("qi"))+" / "+num(val("qiMax"))+"   ·   武道效率 "+num(val("martialEfficiency"))+"×",x,319,228,FAWN);
            }else{
                heading(g,active?"已备材料":"突破材料",x,283,228,false);
                if(ritual){
                    int[] req=Relics.NEED[rank];
                    int step=Math.min(36,118/(req.length/2)),icon=Math.min(20,step-2);
                    for(int k=0;k<req.length;k+=2){
                        int id=req[k],n=req[k+1],owned=id<bag.length?bag[id]:0,y=312+k/2*step;
                        item(g,Relics.ALL.get(id).toStack(),x+(20-icon)/2,y-icon/2,icon);
                        text(g,Relics.NAMES[id],x+32,y,103,INK);
                        right(g,active?"× "+n:owned+" / "+n,x+135,y,92,active||owned>=n?JADE:SEAL);
                    }
                }else text(g,full?"已圆满":"无需材料",x,315,220,MUTED);
                boolean meditate=d.getBoolean("meditate");
                button(g,showPurse?"收起灵钱":"借物修行",x,424,100,26,false,active?null:()->showPurse=!showPurse);
                button(g,meditate?"结束静修":"自然静修",x+112,424,112,26,meditate,
                        !active&&(meditate||stage>=6&&gap()>0)?()->send(1):null);
                hint(x+112,424,112,26,Realms.display(6,false)+"起可自然静修");
                if(!showPurse)text(g,"手持修行材料右键补充灵力",x,479,229,MUTED);
            }
        }
        int ticks=d.getInt("elapsed"),duration=20*seconds,strike=active?Dao.nextStrike(rank,ticks):0;
        boolean ready=d.getBoolean("ready");
        if(active){
            double pct=ritualFill.sample(ticks,duration)/duration;
            for(int k=0;k<120*pct;k++){
                double a=k*Math.PI/60;
                int x=480+(int)(130*Math.sin(a)),y=237-(int)(130*Math.cos(a));
                g.fill(x-1,y-1,x+2,y+2,JADE);
            }
        }
        String caption=outcome?message:active?"还需静立 "+Math.max(0,(duration-ticks+19)/20)+" 秒":
            d.getString("nextName").isBlank()?"道途已成":ready?"可突破至"+d.getString("nextName"):"突破条件未满足";
        ink(g,caption,329,400,302,outcome?(stopped?SEAL:JADE):active||ready?INK:FAWN,1,TITLE,19);
        center(g,outcome?(stopped?"保留九成修为，已返还突破材料":"境界已更新"):strike>0?"雷劫将至 · "+((strike+19)/20)+" 秒":ritual?"中断保留九成修为，冷却五分钟":"修为已满且脱战后可晋升",320,428,320,FAWN);
        int x=686;
        heading(g,active?"仪式进行中":"练气突破条件",x,361,228,true);
        right(g,ritual?"静立 "+seconds+" 秒":"无需仪式",809,361,105,FAWN);
        if(active){
            text(g,"已扣除 "+Dao.COST[rank]+" 灵气",x,395,228,JADE);
            text(g,"请保持静立，移动将中断仪式",x,420,228,FAWN);
            button(g,"中断仪式",423,464,114,28,true,()->send(3));
            return;
        }
        var p=Minecraft.getInstance().player;
        int cool=d.getInt("cool");
        boolean[] ok={p.getHealth()>=p.getMaxHealth(),val("mana")>=val("manaMax")*.8,p.onGround()&&!p.isPassenger(),d.getInt("combat")<=0,cool<=0,val("breath")<=0&&!d.contains("chant")};
        String[] checks={"气血已满","灵气八成","落地离骑","已脱战",cool>0?"冷却 "+((cool+19)/20)+" 秒":"无冷却","未换气或施法"};
        for(int k=0;k<6;k++){
            if(!ritual&&k!=3&&k!=5)continue;
            int yy=395+k/2*21,xx=x+k%2*115;
            text(g,(ok[k]?"✓ ":"× ")+checks[k],xx,yy,114,ok[k]?JADE:SEAL);
        }
        hint(x,376,228,73,d.getString("materials"));
        if(showPurse)purse(g);
        else if(outcome)button(g,"返回属性",423,464,114,28,true,()->focus(0));
        else button(g,ready?"开始突破":"条件未满足",423,464,114,28,true,ready?()->send(502):null);
    }
    // The server returns any unused whole units in smaller denominations.
    private double gap(){
        return d.getString("nextName").isBlank()?0:Math.max(0,val("xpNeed")-progressValue(false));
    }
    private boolean refillOnly(){
        return gap()==0;
    }
    private double manaRoom(){
        // Pending borrowed mana already occupies space. Avoid charging a unit for rounding noise.
        return Math.max(0,Realms.round(val("manaMax")-val("mana")-val("source")));
    }
    private int unitsNeeded(){
        if(d.getBoolean("active"))return 0;
        return refillOnly()?Realms.refillUnits(val("manaMax"),val("mana"),val("source"))
                :Realms.units(gap(),val("efficiency"));
    }
    private int limit(){
        int needed=unitsNeeded();
        int byGap=needed==0?0:1+(needed-1)/FACE[coin];
        return Math.max(0,Math.min(9999,Math.min(coins[coin],byGap)));
    }
    private void clampCount(){
        count=Math.clamp(count,1,Math.max(1,limit()));
    }
    private void selectCoin(int type){
        if(type!=coin)count=1;
        coin=type;
        clampCount();
    }
    private void adjust(int direction){
        count+=direction*(Screen.hasShiftDown()?10:1);
        clampCount();
    }
    private void exchange(int type){
        selectCoin(type);
        boolean combine=Screen.hasShiftDown();
        if(combine&&type==3||!combine&&type==0){
            notifyPlayer(combine?"已是最高面值":"已是最低面值");
            return;
        }
        int amount=combine?FACE[type+1]/FACE[type]:1;
        if(coins[type]<amount){
            notifyPlayer("需要 "+COINS[type]+" × "+amount);
            return;
        }
        send(combine?505+type:508+type-1);
    }
    private void purse(GuiGraphics g){
        g.fill(10,454,950,533,0xf2f3f7ed);
        heading(g,"借物修行",26,476,95,false);
        for(int j=0;j<4;j++){
            int type=j,x=132+j*201;
            boolean on=over(x,460,195,32);
            if(coin==j||on)g.fill(x,460,x+195,492,coin==j?0x2e589072:0x249b8344);
            if(coin==j)g.fill(x,490,x+195,492,JADE);
            ItemStack stack=j<3?Relics.ALL.get(5+j).toStack():
                    new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("xianmen:gold_essence_coin")));
            item(g,stack,x+6,462,28);
            text(g,COINS[j],x+39,476,76,INK);
            right(g,"× "+coins[j],x+115,476,73,coin==j?JADE:FAWN);
            hot(x,460,195,32,()->selectCoin(type));
            hits.add(new Hit(x,460,195,32,1,()->exchange(type)));
            if(on)tip="左键选用 · 每枚 "+FACE[j]+" 灵气"+
                    (j==0?"":"\n右键拆为 "+COINS[j-1]+" × "+FACE[j]/FACE[j-1])+
                    (j==3?"":"\nShift + 右键以 "+FACE[j+1]/FACE[j]+" 枚合成一枚"+COINS[j+1]);
        }
        int max=limit(),pay=max>0?Math.min(count,max):0;
        int offered=pay*FACE[coin],used=Math.min(offered,unitsNeeded());
        boolean refill=refillOnly(),active=d.getBoolean("active");
        double gain=refill?0:Math.min(gap(),Realms.round(used*val("efficiency")));
        double restored=Math.min(used,manaRoom());
        text(g,"投入"+COINS[coin],26,513,100,INK);
        button(g,"−",132,499,32,28,false,pay>1?()->adjust(-1):null);
        center(g,Integer.toString(pay),165,513,61,INK);
        button(g,"+",227,499,32,28,false,pay<max?()->adjust(1):null);
        hint(132,499,127,28,"Shift 每次增减十枚 · 按背包和"+(refill?"灵气":"修为")+"缺口限制至 "+max+" 枚");
        center(g,refill?"预计补灵 "+num(restored):"引入灵气 "+used,270,513,157,JADE);
        center(g,"预计修为 +"+num(gain),431,513,176,SEAL);
        String detail;
        if(active)detail="突破中";
        else if(refill&&manaRoom()==0){
            if(val("manaMax")<=0)detail="尚无灵气池";
            else if(val("mana")>=val("manaMax"))detail="灵气已满";
            else detail="已蓄足 · 回灵中";
        }else if(coins[coin]==0)detail="行囊不足";
        else if(!refill&&val("efficiency")<=0)detail="暂不可修炼";
        else if(offered>used)detail="找零折合 "+(offered-used)+" 雪花钱";
        else detail=refill?"按 "+used+" 灵气结算":"每枚 "+FACE[coin]+" 灵气";
        center(g,detail,613,513,173,FAWN);
        if(over(270,499,516,28)||over(798,497,133,32)){
            if(refill){
                tip="仅补灵 · 修为 +0\n已蓄灵气 "+num(val("source"))+" · 尚可补 "+num(manaRoom());
                if(d.getInt("stage")>0&&d.getInt("stage")<6)tip+="\n借物引灵后按秒回复，已蓄部分无需再付费";
                if(used>restored)tip+="\n不足一单位按一单位结算，回复至上限";
            }else tip="修为缺口 "+num(gap())+" · 效率 "+num(val("efficiency"))+"×";
            tip+="\n折合 "+offered+" 灵气，实际使用 "+used;
            if(offered>used){
                int[] refund=Realms.change(offered-used);
                tip+="\n预计找零";
                for(int j=3;j>=0;j--)if(refund[j]>0)tip+="  "+COINS[j]+" ×"+refund[j];
                tip+="\n请为找零预留背包空间";
            }
        }
        int selected=coin;
        button(g,refill?"仅补灵":"开始静修",798,497,133,32,true,pay>0?()->{
            // The same packet buys either XP or mana. Never submit a stale quote across modes.
            if(selected==coin&&refill==refillOnly()&&pay<=limit()&&used==Math.min(offered,unitsNeeded()))
                send(100000+selected*10000+pay);
            else notifyPlayer("行囊、灵气或修为已变化，请重新确认");
        }:null);
    }
    private void ancillary(GuiGraphics g){
        Brush.art(g,"temple",0,0,960,540);
        // Keep the sect book's utility screens separate from the J profile.
        if(until<=System.currentTimeMillis())for(int j=0;j<TOOLS.length;j++){
            int index=j;
            button(g,TOOLS[j],716+j*61,10,56,29,tool==j,()->tool=index);
        }
        heading(g,TOOLS[tool]+(tool==0?"精通":tool==1?"修习":"布置"),25,74,255,false);
        switch(tool){
            case 0 -> mastery(g);
            case 1 -> crafts(g);
            case 2 -> formation(g);
        }
    }
    private void mastery(GuiGraphics g){
        String[] labels={"炼丹","炼器","务农","制符","布阵","拳掌","剑法","斧法","弓术"};
        String[] ids={"pillXp","forgeXp","plantXp","charmXp","arrayXp","fist","swordXp","axe","archery"};
        for(int i=0;i<ids.length;i++){
            int x=28+i%2*130,y=102+i/2*24;
            text(g,labels[i],x,y,56,INK);
            right(g,""+d.getInt(ids[i]),x+58,y,58,JADE);
        }
        heading(g,"五维属性",25,232,255,false);
        int[] base=Arrays.copyOf(d.getIntArray("base"),5);
        int[] stats=Dao.effective(base,d.getInt("gear")|d.getInt("held"));
        g.pose().pushPose();
        g.pose().translate(-178,205,0);
        g.pose().scale(1.2f,1.2f,1);
        String axis=Folio.radar(g,font(),stats,base,(int)((mx+178)/1.2),(int)((my-205)/1.2),1.05f);
        g.pose().popPose();
        if(!axis.isEmpty())tip=axis;
    }
    private void crafts(GuiGraphics g){
        var options=cn.xianmen.core.Craft.values();
        for(int j=0;j<options.length;j++){
            var a=options[j];
            int pick=j,y=91+j*33;
            if(j==craft||over(23,y,261,31))g.fill(23,y,284,y+31,0x22548a71);
            item(g,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(a.icon))),27,y+4,22);
            text(g,a.name,57,y+14,62,INK);
            right(g,(a.skilled(d)?"熟手  ":"学徒  ")+a.xp(d),127,y+14,147,JADE);
            bar(g,57,y+25,217,a.xp(d),50,JADE);
            hot(23,y,261,31,()->craft=pick);
        }
        var info=cn.xianmen.sect.Guide.DATA[craft];
        for(int line=0;line<info.length;line++)
            center(g,info[line],25,270+line*19,257,line==0?SEAL:INK);
        hint(24,258,258,150,"首制 +15 · 后续每批 +5 · 50 点成为熟手");
    }
    private void formation(GuiGraphics g){
        var a=d.getCompound("formation");
        int index=a.isEmpty()?-1:a.getInt("type");
        center(g,(index<0?"未布阵":Formation.LABEL[index]+"阵")+" · 余灵 "+d.getInt("charge")+" 秒",24,104,258,JADE);
        center(g,"在引流盘东南西北两格各立一个阵脚",24,130,258,INK);
        center(g,"对准阵眼开卷 · 单人同时维持一阵",24,153,258,INK);
        for(int j=0;j<8;j++){
            int id=j,x=24+133*(j%2),y=179+37*(j/2);
            button(g,Formation.LABEL[j]+"阵",x,y,124,30,index==j,()->send(380+id));
            hint(x,y,124,30,Formation.INFO[j]);
        }
        center(g,"离开阵眼 24 格暂停耗灵",24,340,258,FAWN);
        button(g,"注灵 · 雪花钱 ×1",24,361,165,31,false,()->send(388));
        button(g,"收阵",197,361,84,31,false,()->send(389));
    }
}
