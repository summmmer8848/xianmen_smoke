package cn.xianmen.cultivation;

import cn.xianmen.core.Brush;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static cn.xianmen.cultivation.DuelBout.*;

/** UI authored in a 960 x 540 safe frame. Mouse hit testing uses the same transform. */
final class DuelHud {
    static final int EXIT=4,STEADY=5,RETRY=6,PARRY=7;
    private static final int WHITE=0xfffff6de,GOLD=0xffffd180,JADE=0xff7af2d4,
        RED=0xffff9a72,GRAY=0xffb2c6c0,DARK=0xf0102629;
    private static final int[] ICON={12,32,34,35};
    private static final String[] INFO={"威力 19 · 回灵 1","威力 33 · 耗灵 1","三雷 16 × 3 · 耗灵 2","护体两击 · 回灵 2"};
    private static final String[] AID={"青岚凝印，催诀再加 9 点威力","天火落阵，催诀再加 14 点威力",
        "三重天雷，催诀强化最后一击 17 点","本轮每击最多损失 5 点气血，仍可闪避或招架"};
    private GuiGraphics g;
    private Font f;
    private int w,h,x;
    private float scale(int width,int height){return Math.min(width/960f,height/540f);}
    int hit(int width,int height,double mx,double my,Phase phase){
        float s=scale(width,height);
        double px=(mx-width*.5)/s,dy=(height-my)/s;
        if(dy<33&&mx/s<145)return STEADY;
        if(dy<33&&(width-mx)/s<134)return EXIT;
        if(phase==Phase.CHOOSE&&dy>=36&&dy<=107){
            int i=(int)Math.floor((px+420)/210);
            if(i>=0&&i<4&&Math.abs(px-(-315+i*210))<102)return i;
        }
        if(phase==Phase.RESULT&&dy>=44&&dy<=88&&Math.abs(px)<100)return RETRY;
        if(phase==Phase.VOLLEY&&dy>=38&&dy<=87&&px>0&&px<175)return PARRY;
        return -1;
    }
    private void text(String msg,int cx,int cy,int color,float size,int max){
        label(Brush.subtitle(msg),cx,cy,color,size*1.13f,max);
    }
    private void title(String msg,int cx,int cy,int color,float size,int max){
        label(Brush.title(msg),cx,cy,color,size,max);
    }
    private void label(Component line,int cx,int cy,int color,float size,int max){
        int width=f.width(line);
        float r=Math.min(size,max/(float)Math.max(1,width));
        g.pose().pushPose();
        g.pose().translate(cx,cy-4.3f*r,1);
        g.pose().scale(r,r,1);
        g.pose().translate(.38f,.51f,0);
        g.drawString(f,line,-width/2,0,0xbc091019,false);
        g.pose().translate(-.38f,-.51f,.03f);
        g.drawString(f,line,-width/2,0,color,false);
        g.pose().popPose();
    }
    private void diamond(int cx,int cy,int r,int c){
        g.pose().pushPose();g.pose().translate(cx,cy,0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(45));g.fill(-r,-r,r,r,c);
        g.pose().popPose();
    }
    private void strip(int cx,int cy,int half,int color){
        g.fill(cx-half,cy,cx-12,cy+1,color);g.fill(cx+12,cy,cx+half,cy+1,color);
        diamond(cx,cy,3,color);
    }
    private void health(boolean foe,int value,int max,int mana,BossKind boss){
        int n=foe?w-32:32,dir=foe?-1:1,c=foe?RED:JADE;
        int left=foe?n-294:n;
        title(foe?boss.name:"掌门",n+dir*48,29,WHITE,2.0f,foe?128:96);
        text(value+" / "+max,n+dir*239,30,WHITE,1.66f,107);
        g.fill(left,47,left+294,56,0xc1162928);
        int len=Math.round(294f*value/max);
        int end=n+dir*len;
        if(len>0){
            g.fill(Math.min(n,end),48,Math.max(n,end),54,c);
            g.fill(Math.min(n,end),48,Math.max(n,end),50,0x99fffbe4);
            diamond(end,51,3,WHITE);
        }
        g.fill(left,58,left+294,59,0x88efd49a);
        for(int j=1;j<4;j++)g.fill(left+j*294/4,48,left+j*294/4+1,54,0x870d2324);
        if(!foe){
            text("灵力",n+18,75,WHITE,1.42f,42);
            for(int j=0;j<CAP;j++){
                int u=n+54+j*22;
                diamond(u,75,6,0xcfc8d7b1);diamond(u,75,5,0xff162b30);
                if(j<mana)diamond(u,75,4,JADE);
            }
        }else text(boss.boss()?"妖煞法相":"演武法相",n-35,75,GOLD,1.45f,88);
    }
    void draw(DuelScreen d,GuiGraphics graphics,Font font,int width,int height,int mx,int my,float t,int focus,int used,int alert){
        g=graphics;f=font;
        float s=scale(width,height);w=Math.round(width/s);h=Math.round(height/s);x=w/2;
        var v=d.view();
        int hover=hit(width,height,mx,my,v.phase());
        g.pose().pushPose();g.pose().scale(s,s,1);
        g.fillGradient(0,0,w,79,0xf20a171d,0x99051416);
        g.fillGradient(0,79,w,117,0x99051416,0x00051416);
        g.fillGradient(0,h-154,w,h,0x00031619,0xef06171b);
        health(false,v.life(),LIFE,v.mana(),v.boss());health(true,v.rival(),v.boss().rival,0,v.boss());
        boolean enemy=v.phase()==Phase.VOLLEY;
        String foe=v.boss().boss()?v.boss().name:"甲士";
        String line=switch(v.phase()){
            case ENTER -> "演武台";
            case CHOOSE -> "掌门 · 选术";
            case CAST -> v.art().name;
            case VOLLEY -> v.boss()==BossKind.JIAO_LONG?"雾隐玉龙 · 雾潮吐息":v.boss()==BossKind.SHAN_JUN?"雪岭墨痕 · 裂岳扑杀":v.round()%2==0?foe+" · 迟焰双星":foe+" · 烬羽双星";
            case RETURN -> "双架 · 镜返";
            case RESULT -> "演武台";
        };
        title(line,x,32,enemy?0xffffc8a1:WHITE,2.23f,238);
        strip(x,53,110,0xaee7c687);
        text("第 "+v.round()+" 回合    "+(enemy?foe+"  >  掌门":"掌门  >  "+foe),x,72,GOLD,1.4f,235);
        text(DuelScreen.stable()?"Tab  稳镜":"Tab  运镜",72,h-16,hover==STEADY?GOLD:GRAY,1.36f,121);
        text("Esc  退出切磋",w-68,h-16,hover==EXIT?GOLD:GRAY,1.36f,114);
        if(v.phase()==Phase.CHOOSE)choices(v,hover,focus,alert);
        else if(v.phase()==Phase.RESULT)result(v,hover);
        else if(v.phase()==Phase.ENTER)title("术法切磋  ·  气血与灵力独立",x,h-67,WHITE,1.95f,475);
        else cues(v,t,used);
        if(v.boss().boss()&&v.phase()!=Phase.RESULT)bossForecast(v);
        g.pose().popPose();
        g=null;f=null;
    }
    private void bossForecast(View v){
        String line;
        if(v.phase()==Phase.ENTER)line="河畔建立镜头 · 雾气、河面与远山已就位";
        else if(v.phase()==Phase.CHOOSE)line=v.boss()==BossKind.JIAO_LONG?"水势蓄于河心 · 下一回合双段雾潮": "北斗压阵 · 下一回合裂岳扑杀";
        else if(v.phase()==Phase.CAST)line=v.boss()==BossKind.JIAO_LONG?"河流回应 · 术法收势后进入雾潮回合":"山风压低 · 术法收势后进入扑杀回合";
        else if(v.phase()==Phase.RETURN)line="双架成功 · 镜返沿河面回冲";
        else {
            int h0=v.impact(0),h1=v.impact(1);
            int next=v.age()<h0?h0:h1;
            line=(v.boss()==BossKind.JIAO_LONG?"水纹亮起":"山影压近")+" · 下一击 H-"+Math.max(0,next-v.age())+" · 招架 H-3 / 闪避 H-6";
        }
        g.fill(x-228,h-184,x+228,h-161,0x8a0b2226);
        text(line,x,h-173,0xffb9dfd4,1.25f,440);
    }
    private void choices(View v,int hot,int focus,int alert){
        int selected=hot>=0&&hot<4?hot:focus;
        for(int i=0;i<4;i++){
            Art art=Art.values()[i];
            boolean enabled=v.mana()>=art.cost,on=i==selected;
            int cx=x+(i*210-315),cy=h-69-(on?5:0);
            int tone=on?GOLD:enabled?JADE:0xff83948c;
            g.fill(cx-101,cy-31,cx+101,cy+31,on?0xf21a4744:0xe912282b);
            g.fill(cx-101,cy+29,cx+101,cy+31,tone);
            if(on){
                g.renderOutline(cx-101,cy-31,202,62,0xaceecb80);
                diamond(cx,cy-31,4,GOLD);
            }
            diamond(cx-77,cy,11,on?GOLD:0xff2d504c);
            text(""+(i+1),cx-77,cy,on?0xff112527:WHITE,1.57f,16);
            RenderSystem.enableBlend();
            SpellWheel.icon(g,ICON[i],cx-60,cy-19,38);
            RenderSystem.disableBlend();
            title(art.name,cx+37,cy-10,enabled?WHITE:GRAY,1.82f,110);
            text(INFO[i],cx+37,cy+12,enabled?tone:GRAY,1.26f,112);
        }
        boolean low=v.mana()<Art.values()[selected].cost;
        g.fill(x-227,h-145,x+227,h-116,0xad091e21);
        text(alert>0||low?"灵力不足 · 选青岚印或金阙护阵回灵":AID[selected],x,h-131,
                alert>0||low?RED:WHITE,1.54f,436);
        text("数字 1-4 或点击出招    A / D 切换    回车确认",x,h-16,GRAY,1.34f,556);
    }
    private void prompt(String s,int cx,int cy,int half,boolean ready,int color){
        g.fill(cx-half,cy-18,cx+half,cy+18,ready?color:DARK);
        g.renderOutline(cx-half,cy-18,half*2,36,ready?WHITE:0xaabbc6ae);
        text(s,cx,cy,ready?0xff0b2529:WHITE,1.73f,half*2-8);
    }
    private void ring(float left,boolean defense,String key,int cy){
        int accent=left<=(defense?3:5)?GOLD:defense&&left<=6?JADE:WHITE;
        float radius=24+Math.max(0,left)*2.2f;
        // Keep one fixed target and an inward-moving broken ring.
        for(int i=0;i<72;i++){
            double a=i*Math.PI/36,co=Math.cos(a),si=Math.sin(a);
            int u=x+Math.round((float)co*24),v=cy+Math.round((float)si*24);
            g.fill(u-1,v-1,u+1,v+1,0xefffeabc);
            int r=i%6==0?2:1;
            u=x+Math.round((float)co*radius);v=cy+Math.round((float)si*radius);
            g.fill(u-r,v-r,u+r,v+r,accent);
        }
        diamond(x,cy,15,DARK);
        title(key,x,cy,accent,2.0f,29);
    }
    private void cues(View v,float t,int used){
        boolean defense=v.phase()==Phase.VOLLEY;
        int beat=defense&&t>=v.impact(1)-LEAD?1:0;
        int hit=defense?v.impact(beat):v.phase()==Phase.RETURN?RETURN_HIT:v.art().contact;
        float left=hit-t;
        boolean enabled=defense||v.phase()==Phase.CAST&&v.art()!=Art.WARD;
        boolean showing=enabled&&left<=LEAD&&left>0;
        Result r=defense?v.defense(beat):v.boost();
        String cue;
        int color=WHITE;
        if(v.phase()==Phase.RETURN){cue=left>0?"引气归元 · 自动反击":"镜返  −"+RETURN_POWER;color=GOLD;}
        else if(!enabled){cue="护阵已成 · 本轮两击减伤";color=JADE;}
        else if(r==Result.EARLY&&left>0){cue="出手过早";color=RED;}
        else if(showing){
            if(used!=beat)ring(left,defense,defense?(beat==0?"壹":"贰"):"F",h-153);
            cue=used==beat?(r==Result.NONE?"判定中":"已出手"):defense?(left<=3?"招架时机":left<=6?"可闪避":"看准来势"):(left<=5?"现在催诀":"蓄势");
            if(left<=(defense?3:5))color=GOLD;
        }else if(left<=0){
            if(defense){
                cue=switch(r){
                    case PARRY -> beat==1&&v.first()==Result.PARRY?"双架成功 · 反击":"招架成功 · 回灵";
                    case DODGE -> "闪避";
                    default -> left> -CONFIRM?"交锋":(r==Result.EARLY?"过早 · ":"")+
                            (v.art()==Art.WARD?"护阵  −5":"受击  −"+(beat==0?16:20));
                };
                color=r==Result.PARRY?GOLD:r==Result.DODGE?JADE:RED;
                if(beat==0&&left< -9){cue="第二击将至 · 看准蓄力";color=WHITE;}
            }else if(left> -CONFIRM&&used==beat&&r==Result.NONE){
                cue="判定中";
            }else{
                boolean boosted=r==Result.BOOST;
                cue=(boosted?"催诀成功":r==Result.EARLY?"过早 · 普通命中":"命中")+"  −"+(v.art().power+(boosted?v.art().bonus:0));
                color=boosted?GOLD:WHITE;
            }
        }else if(defense)cue="敌方二连击 · 连续招架可反击";
        else cue=v.art()==Art.STORM?"三重落雷 · 末雷可催诀":"收圈时催诀";
        int cy=h-(showing&&used!=beat?96:115);
        g.fill(x-154,cy-15,x+154,cy+15,showing&&used!=beat?0x880c2025:0xb50c2025);
        title(cue,x,cy,color,1.87f,297);
        if(defense){
            prompt("空格  闪避",x-83,h-59,74,showing&&left<=6&&used!=beat,JADE);
            prompt("K  招架",x+83,h-59,74,showing&&left<=3&&used!=beat,GOLD);
            text("左键闪避   右键招架   每击按一次",x,h-16,GRAY,1.36f,426);
        }else if(enabled&&left>0&&used!=beat){
            prompt("F  催诀",x,h-59,76,showing&&left<=5&&used!=beat,GOLD);
            text("F 或左键 · 金圈亮起时按一次",x,h-16,GRAY,1.36f,450);
        }
    }
    private void result(View v,int hover){
        boolean victory=v.rival()==0;
        g.fill(x-226,h-203,x+226,h-34,0xe30d2427);
        strip(x,h-200,221,0xffc4aa74);
        title(victory?"试法得胜":"惜败一招",x,h-165,victory?GOLD:WHITE,2.75f,245);
        text("催诀 "+v.boosts()+"    闪避 "+v.dodges()+"    招架 "+v.parries()+"    镜返 "+v.counters(),x,h-126,WHITE,1.63f,410);
        text("切磋结束 · 不消耗真实气血与灵力",x,h-103,GRAY,1.35f,360);
        prompt("回车   再战",x,h-65,92,hover==RETRY,GOLD);
    }
}


