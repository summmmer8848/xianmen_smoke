package cn.xianmen.core;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The server owns completion flags. Selection and page are local to this open scroll. */
final class QuestScroll extends Screen {
    private static final ResourceLocation PAPER=ResourceLocation.parse("xianmen:textures/gui/scroll.png");
    private static final int INK=0xff233b37,JADE=0xff195d53,GOLD=0xffb48b4c,RED=0xffa44932;
    private static final String[] CHAPTERS={"初掌山门","门人初聚","问道长生"};
    private static final String[] HINTS={
        "右键手中的掌门印，给山门题名。落款后会有人前来拜访。",
        "沿石路走过荷池，右转到西南灵田，找到中间的泥土。用青玉灵锄开出第一块灵田。",
        "手持青露种，右键刚开垦的田面。种子用完可向林青禾换取。",
        "缺水时用水桶滋润灵田。等青露草开出白花，空手右键即可采收。",
        "带上青露草，右键大殿中的仓箱。第一次入库后就可以修缮弟子舍了。",
        "过荷池后沿石路左转去东侧弟子舍，用云杉木板补好屋顶，安放一张床，留出床头空间。",
        "找到春禾，右键与她对话，选择「门下」并邀请她留在宗门。",
        "在春禾的门下页派发一批照料工单。为她留好田种、仓位和通往大殿的道路。",
        "春禾转正后，选择连续照料两批。记得在大殿仓箱备好口粮。",
        "备齐两张床和口粮，按 K 打开宗门簿，在经营页招募陆砚。",
        "安排陆砚交货。两人转正、合计交货五批后，在仓内备齐十二枚雪花钱并确认升级。",
        "回到大殿，右键测灵碑。按 J 打开道途，将鼠标悬停在灵根一栏查看加成。",
        "按 J 打开道途，在「借物修行」中选好灵钱，点「开始静修」。修为满 10 后，到「突破」页查看条件。",
        "在炼丹核心选择丹方，按方备药。没有异火也能开炉，异火可缩短炼制时间。",
        "在炼器核心选定图谱并投入矿材。法宝须手持，饰品佩戴后生效。"};
    private final Supplier<String> goal;
    private int selected,chapter;
    private float x0,y0,s;
    QuestScroll(Supplier<String> goal){
        super(Component.literal("宗门任务"));this.goal=goal;
        select(Math.min(14,current()));
    }
    @Override protected void init(){
        s=Math.min(width/501f,height/282f);
        x0=(width-480*s)/2;y0=(height-282*s)/2;
    }
    private static boolean done(int j){return (Hud.flags&(1<<j))!=0;}
    private static int current(){int j=0;while(j<15&&done(j))j++;return j;}
    private void select(int id){selected=Math.clamp(id,0,14);chapter=selected/5;}
    private void ink(GuiGraphics g,String t,int x,int y,int c,int anchor){
        Brush.ink(g,font,t,x,y,c,Math.clamp(.94f/s,.63f,.84f),anchor);
    }
    private int pick(int x,int y){
        if(x>=40&&x<440&&y>=55&&y<76)return 20+Math.min(2,(x-40)/134);
        if(x>=39&&x<200&&y>=88&&y<218)return chapter*5+(y-88)/26;
        if(x>=402&&x<446&&y>=19&&y<46)return 30;
        if(x>=327&&x<=434&&y>=214&&y<=238)return 31;
        return -1;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button!=0)return false;
        int hit=pick((int)((x-x0)/s),(int)((y-y0)/s));
        if(hit==30)onClose();else if(hit==31)select(current());
        else if(hit>=20)select((hit-20)*5);else if(hit>=0)select(hit);
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        select(selected-(int)Math.signum(dy));return true;
    }
    @Override public boolean keyPressed(int k,int scan,int mod){
        if(InkClient.QUEST.matches(k,scan)||k==256){onClose();return true;}
        if(k>=262&&k<=265){select(selected+switch(k){case 262->5;case 263->-5;case 264->1;default->-1;});return true;}
        return super.keyPressed(k,scan,mod);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int x,int y,float dt){
        int hover=pick((int)((x-x0)/s),(int)((y-y0)/s));
        g.fill(0,0,width,height,0xfffaf8ed);Brush.lake(g,width,height);
        g.pose().pushPose();g.pose().translate(x0,y0,0);g.pose().scale(s,s,1);
        Brush.art(g,"seal",35,25,16,16);
        Brush.ink(g,font,Brush.title("宗 门 任 务"),55,29,INK,1,0);
        int complete=Integer.bitCount(Hud.flags&32767);
        ink(g,"已成  "+complete+"  /  15",388,29,JADE,2);
        g.fill(169,32,310,35,0xffd9caac);g.fill(169,32,169+141*complete/15,35,JADE);
        ink(g,"×",424,29,hover==30?RED:INK,1);
        for(int j=0;j<3;j++){
            int a=40+j*134;
            g.fill(a,55,a+132,76,j==chapter?0x23a34434:hover==20+j?0x3032776a:0x40fafbf6);
            Brush.ink(g,font,Brush.subtitle("卷"+"一二三".charAt(j)+"    "+CHAPTERS[j]),a+66,61,j==chapter?RED:INK,.85f,1);
        }
        g.fill(37,83,444,210,0x5cfffdf4);
        for(int j=0;j<5;j++){
            int id=chapter*5+j,b=88+j*26;
            g.fill(40,b,200,b+21,id==selected?0x4a98b9a3:id==hover?0xffede2c7:0x34fffdf4);
            if(id==selected)g.fill(40,b,43,b+21,JADE);
            ink(g,Hud.steps[id],51,b+6,id==selected?JADE:INK,0);
            ink(g,done(id)?"已成":id==current()?"当前":"未尽",190,b+6,done(id)?JADE:id==current()?RED:0xff766c59,2);
        }
        g.fill(207,90,208,205,GOLD);
        Brush.ink(g,font,Brush.subtitle(Hud.steps[selected]),223,94,INK,1,0);
        ink(g,done(selected)?"已 完 成":selected==current()?"进 行 中":"未 完 成",430,94,done(selected)?JADE:RED,2);
        g.fill(223,110,431,111,GOLD);
        int yLine=122;
        for(var row:font.split(Component.literal(HINTS[selected]),204)){
            g.drawString(font,row,223,yLine,INK,false);yLine+=14;
        }
        if(selected==current()&&!goal.get().isBlank()&&selected<11)
            ink(g,font.plainSubstrByWidth(goal.get(),205),223,187,JADE,0);
        g.fill(327,214,434,238,hover==31?0xffba4933:RED);
        ink(g,current()==15?"诸事已毕":"定位当前任务",381,222,0xffffedbb,1);
        ink(g,"滚轮翻阅     /     H 收卷",234,246,INK,1);
        g.pose().popPose();
    }
}
