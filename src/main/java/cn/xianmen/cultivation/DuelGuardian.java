package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static cn.xianmen.cultivation.DuelBout.*;
import static cn.xianmen.cultivation.DuelPose.*;
import static java.lang.Math.*;

/** Articulated lacquer-and-gold guardian. Only its server-owned projection exists in the trial. */
final class DuelGuardian {
    private static final int IRON=0x292134,ARMOR=0x483448,RED=0xa52b2a,BRIGHT=0xda4930,
        GOLD=0xe7963c,LIGHT=0xffcf67,WHITE=0xfff4b3,INK=0x191625;
    private final PoseStack pose;
    private final VertexConsumer out;
    private final int alpha;
    private final float time;
    private final float[] wind=new float[2],push=new float[2];
    private float recoil;
    private DuelGuardian(PoseStack pose,VertexConsumer out,View v,float t,float time){
        this.pose=pose;this.out=out;this.time=time;this.bossHolder=v.boss();
        float fade=v.phase()==Phase.ENTER?ease(t/10):v.phase()==Phase.RESULT&&v.rival()==0?1-ease(t/12):1;
        alpha=(int)(255*fade);
        if(v.phase()==Phase.VOLLEY)for(int i=0;i<2;i++){
            float dt=t-(v.impact(i)-12);
            wind[i]=ease((dt+15)/10)*(1-ease((dt+4)/5));
            push[i]=arc(dt-1,6,10);
        }
        if(v.phase()==Phase.CAST&&v.art()!=Art.WARD){
            recoil=arc(t-v.art().contact-2,2,10);
            if(v.art()==Art.STORM)recoil+=arc(t-24,2,10)+arc(t-40,2,10);
        }
        if(v.phase()==Phase.RETURN)recoil=arc(t-RETURN_HIT-2,2,13);
    }
    static void draw(RenderLevelStageEvent e,DuelCamera c,View v,float t,float time){
        if(v.phase()==Phase.RESULT&&v.rival()==0&&t>=12)return;
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var stack=e.getPoseStack();
        stack.pushPose();
        try{
            Vec3 p=c.b.subtract(e.getCamera().getPosition());
            stack.translate(p.x,p.y,p.z);
            stack.mulPose(Axis.YP.rotationDegrees(-c.yaw));
            // The white Boss forms deliberately read as large set pieces in the
            // low-angle shots. This is a render scale only and does not change
            // the duel's collision or attack numbers.
            if(v.boss()==BossKind.JIAO_LONG)stack.scale(1.52f,1.52f,1.52f);
            else if(v.boss()==BossKind.SHAN_JUN)stack.scale(1.30f,1.30f,1.30f);
            new DuelGuardian(stack,buffers.getBuffer(type),v,t,time).model();
            buffers.endBatch(type);
        }finally{stack.popPose();}
    }
    private void vertex(float x,float y,float z,int col,float k){
        out.addVertex(pose.last().pose(),x,y,z).setColor((int)(((col>>16)&255)*k),
            (int)(((col>>8)&255)*k),(int)((col&255)*k),alpha);
    }
    private void box(double x,double y,double z,double w,double h,double d,int rgb){
        float l=(float)(x-w*.5),r=(float)(x+w*.5),b=(float)(y-h*.5),a=(float)(y+h*.5),
              f=(float)(z-d*.5),p=(float)(z+d*.5);
        // The five values keep the bevels readable at dusk without a custom lightmap.
        vertex(l,b,f,rgb,.96f);vertex(l,a,f,rgb,.96f);vertex(r,a,f,rgb,.96f);vertex(r,b,f,rgb,.96f);
        vertex(l,a,f,rgb,1);vertex(l,a,p,rgb,1);vertex(r,a,p,rgb,1);vertex(r,a,f,rgb,1);
        vertex(l,b,p,rgb,.62f);vertex(r,b,p,rgb,.62f);vertex(r,a,p,rgb,.62f);vertex(l,a,p,rgb,.62f);
        vertex(l,b,p,rgb,.80f);vertex(l,a,p,rgb,.80f);vertex(l,a,f,rgb,.80f);vertex(l,b,f,rgb,.80f);
        vertex(r,b,p,rgb,.70f);vertex(r,b,f,rgb,.70f);vertex(r,a,f,rgb,.70f);vertex(r,a,p,rgb,.70f);
        vertex(l,b,p,rgb,.48f);vertex(l,b,f,rgb,.48f);vertex(r,b,f,rgb,.48f);vertex(r,b,p,rgb,.48f);
    }
    private void pivot(double x,double y,double z,double pitch,double roll){
        pose.pushPose();
        pose.translate(x,y,z);
        if(pitch!=0)pose.mulPose(Axis.XP.rotationDegrees((float)pitch));
        if(roll!=0)pose.mulPose(Axis.ZP.rotationDegrees((float)roll));
    }
    private void end(){pose.popPose();}
    private void bossModel(){
        if(bossHolder==BossKind.JIAO_LONG){
            // Seven mist ridges are kept as separate articulated sections so
            // the Blockbench source and the live fallback share the same read.
            for(int i=0;i<7;i++){
                double a=i*.49,rad=.34+.08*sin(time*.04+i);
                pivot(sin(a)*rad,.45+i*.13,cos(a)*rad,0,(float)(sin(time*.06+i)*16));
                box(0,0,0,.58-.045*i,.48-.025*i,.58-.045*i,i<3?0xe2ecef:0xc4d5df);
                box(0,.24,0,.45-.03*i,.08,.48-.03*i,0xa8b8e1);
                box(0,.08,-.30,.26-.02*i,.06,.08,0x374681);end();
            }
            pivot(0,1.08,-.08,0,0);box(0,0,0,.86,.62,.78,0xe2ecef);box(0,.18,-.34,.62,.18,.12,0x374681);
            for(int side:new int[]{-1,1}){box(side*.3,.48,-.15,.12,.45,.12,0xf8fbff);box(side*.17,.55,-.08,.08,.34,.08,0xa8b8e1);}
            box(0,-.18,-.46,.34,.12,.08,0xffffff);box(0,.30,-.45,.22,.08,.05,0x374681);end();
            // Jade horns and long whisker anchors remain visible in the white
            // silhouette during the reveal and the recovery shot.
            for(int side:new int[]{-1,1}){
                pivot(side*.28,1.38,-.08,side*22,0);box(0,.28,0,.11,.58,.11,0xffffff);end();
                pivot(side*.42,1.18,-.42,0,side*18);box(0,-.12,0,.035,.92,.035,0xa8b8e1);end();
            }
        }else{
            pivot(0,1.08,.02,0,0);box(0,0,0,.92,.78,.55,0xeeeeE8);box(0,.18,-.31,.72,.33,.16,0x2b3671);
            for(int side:new int[]{-1,1}){box(side*.31,.46,-.31,.18,.38,.14,0xb5bCCD);box(side*.22,.61,-.3,.1,.24,.08,0x2b3671);}
            box(0,.45,-.4,.64,.26,.12,0xffffff);box(0,.48,-.47,.42,.12,.05,0x2b3671);end();
            for(int side:new int[]{-1,1}){pivot(side*.53,.43,0,0,side*18);box(0,-.2,0,.31,.72,.35,0xeeeeE8);box(0,-.52,-.04,.39,.12,.39,0xb5bCCD);box(0,-.34,-.20,.27,.08,.08,0x2b3671);end();}
            for(int i=0;i<4;i++){double a=-.9+i*.6;box(.4+sin(a)*.27,.62,cos(a)*.27,.16,.16,.16,0x2b3671);}
            pivot(.55,.18,.14,0,0);box(0,-.1,0,.16,.72,.16,0xeeeeE8);box(0,-.45,0,.21,.13,.21,0xb5bCCD);end();
        }
    }
    private void model(){
        BossKind currentBoss=vBossFromView();
        if(currentBoss.boss()){bossModel();return;}
        double breath=sin(time*.096),rise=.022*breath+.09*(wind[0]+wind[1]);
        double shift=.18*recoil-.10*(push[0]+push[1]);
        for(int i:new int[]{-1,1}){
            double x=i*.237,z=i*.117;
            box(x,.119,z-.06,.304,.237,.433,INK);
            box(x,.171,z-.133,.321,.101,.319,ARMOR);
            box(x,.287,z,.294,.079,.312,GOLD);
            box(x,.54,z,.266,.54,.272,IRON);
            box(x,.63,z-.05,.314,.241,.315,RED);
            box(x,.71,z-.066,.33,.049,.333,GOLD);
            box(x,.899+rise*.45,z,.32,.367+rise,.315,ARMOR);
        }
        pivot(0,1.0+rise,shift,8*recoil-4*(push[0]+push[1]),0);
        // Splayed side plates and three independently swinging tails.
        for(int i=-1;i<=1;i++){
            pivot(.24*i,.59,.28, -13-4*sin(time*.093+i)-13*recoil,10*i);
            box(0,-.65,0,.343,1.34,.068,RED);
            box(.13,-.65,.008,.028,1.34,.081,GOLD);
            box(0,-1.25,0,.352,.052,.082,GOLD);end();
        }
        for(int i:new int[]{-1,1}){
            pivot(i*.28,.14,0,0,19*i);
            for(int j=0;j<3;j++){
                box(0,-.18*j,0,.25,.188,.545+j*.04,j==0?RED:ARMOR);
                box(0,-.18*j-.071,0,.265,.036,.557+j*.04,GOLD);
            }
            end();
        }
        box(0,.37,0,.702,.91,.458,IRON);
        box(0,.649,0,.783,.348,.53,RED);
        box(0,.068,0,.86,.155,.56,INK);
        box(0,.068,0,.875,.054,.571,GOLD);
        box(0,-.225,-.278,.282,.588,.072,RED);
        box(0,-.47,-.28,.31,.052,.083,LIGHT);
        for(int i:new int[]{-1,1}){
            pivot(i*.193,.513,-.292,0,-i*28);
            for(int j=0;j<3;j++){
                box(0,-j*.118,0,.36,.124,.072,j==0?BRIGHT:RED);
                box(0,-j*.118-.047,-.01,.37,.035,.08,GOLD);
            }
            end();
        }
        pivot(0,.461,-.357,0,45);
        box(0,0,0,.245,.245,.11,GOLD);box(0,0,-.062,.167,.167,.06,INK);
        box(0,0,-.104,.106,.106,.066,WHITE);end();
        box(0,.821,0,.636,.19,.58,BRIGHT);
        for(int i=0;i<2;i++)arm(i);
        pivot(0,1.166,-.038,2+breath*1.7+recoil*12,0);
        helmet();
        end();end();
    }
    private BossKind vBossFromView(){return bossHolder;}
    private BossKind bossHolder=BossKind.NONE;
    private void arm(int i){
        int side=i==0?-1:1;
        double raise=wind[i],cast=push[i];
        double shake=sin(time*.093+i)*2;
        pivot(.51*side,.711,0,12+38*raise+74*cast+shake,(12+55*raise-6*cast)*side);
        box(0,-.28,0,.29,.54,.305,IRON);
        box(0,-.405,.01,.31,.076,.338,GOLD);
        pivot(0,-.464,0,27+50*raise-19*cast,0);
        box(0,-.198,0,.338,.388,.364,RED);
        for(int j=0;j<2;j++)box(0,-.065-.26*j,0,.354,.059,.377,j==0?GOLD:LIGHT);
        box(0,-.506,0,.236,.25,.253,IRON);
        box(0,-.573,-.044,.247,.053,.206,LIGHT);
        end();end();
        pivot(side*.558,.749,0,0,side*(13+raise*13));
        for(int j=0;j<3;j++){
            box(0,-.117*j,0,.472-.041*j,.13,.562-j*.037,j==0?ARMOR:RED);
            box(0,-.117*j+.039,0,.487-.041*j,.05,.578-j*.037,j==0?LIGHT:GOLD);
        }
        end();
    }
    private void helmet(){
        box(0,0,0,.568,.58,.565,INK);
        box(0,.239,0,.70,.185,.662,ARMOR);
        box(0,.184,-.03,.754,.061,.732,GOLD);
        box(0,.351,.018,.422,.115,.443,RED);
        box(0,.426,.039,.174,.083,.224,LIGHT);
        box(0,-.151,-.274,.434,.207,.13,ARMOR);
        for(int i=-1;i<=1;i++)box(i*.089,-.161,-.347,.024,.14,.022,GOLD);
        for(int i:new int[]{-1,1}){
            pivot(i*.153,.04,-.297,0,i*13);
            box(0,0,0,.207,.058,.034,WHITE);
            box(0,.076,0,.286,.064,.068,GOLD);end();
            box(.293*i,-.058,.056,.098,.434,.562,RED);
            box(.299*i,-.207,.032,.108,.043,.59,LIGHT);
            pivot(.264*i,.212,-.208,-10,-48*i);
            box(0,.145,0,.117,.367,.136,GOLD);
            pivot(0,.308,0,24,33*i);
            box(0,.124,0,.083,.283,.106,LIGHT);
            box(0,.31,0,.05,.106,.065,WHITE);
            end();end();
        }
        pivot(0,.19,-.395,0,45);
        box(0,0,0,.159,.159,.05,LIGHT);box(0,0,-.031,.083,.083,.052,BRIGHT);
        end();
    }
}


