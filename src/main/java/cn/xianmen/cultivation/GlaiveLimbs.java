package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Split the player's actual cuboids along a common elbow/knee plane, retaining the skin UVs. */
public final class GlaiveLimbs {
    private record Binding(GlaiveRig.Pose rig,boolean right){}
    private static final Map<HumanoidModel<?>,Binding> POSES=new WeakHashMap<>();
    private static final Map<ModelPart,List<Face>> SHAPES=new WeakHashMap<>();
    static void bind(PlayerModel<?> model,GlaiveRig.Pose pose,boolean right){
        POSES.put(model,new Binding(pose,right));
    }
    static void clear(){POSES.clear();}
    public static void release(PlayerModel<?> model){POSES.remove(model);}
    public static void copyArmor(HumanoidModel<?> source,HumanoidModel<?> dest){
        if(!(dest instanceof HumanoidArmorModel<?>))return;
        Binding b=POSES.get(source);
        if(b==null)POSES.remove(dest);else POSES.put(dest,b);
    }
    public static boolean active(HumanoidModel<?> model){return POSES.containsKey(model);}
    public static void draw(HumanoidModel<?> model,Iterable<ModelPart> parts,PoseStack stack,
                            VertexConsumer out,int light,int overlay,int tint){
        Binding b=POSES.get(model);
        var p=model instanceof PlayerModel<?> player?player:null;
        for(var part:parts){
            GlaiveRig.Limb limb=null;
            if(part==model.rightArm||p!=null&&part==p.rightSleeve)limb=b.right?b.rig.main():b.rig.other();
            if(part==model.leftArm||p!=null&&part==p.leftSleeve)limb=b.right?b.rig.other():b.rig.main();
            if(part==model.rightLeg||p!=null&&part==p.rightPants)limb=b.right?b.rig.frontLeg():b.rig.otherLeg();
            if(part==model.leftLeg||p!=null&&part==p.leftPants)limb=b.right?b.rig.otherLeg():b.rig.frontLeg();
            if(limb==null||!part.visible||part.skipDraw||!render(part,limb,stack,out,light,overlay,tint,0)){
                part.render(stack,out,light,overlay,tint);
            }
        }
    }

    private record Vertex(double x,double y,double z,float u,float v){
        Vertex at(Vertex to,double cut){
            double a=(cut-y)/(to.y-y);
            return new Vertex(x,cut,z,(float)(u+a*(to.u-u)),(float)(v+a*(to.v-v)));
        }
    }
    private record Face(Vertex[] vertices,Vec3 normal,boolean lower){}
    private static final class Capture implements VertexConsumer {
        final List<Face> faces=new ArrayList<>(10);
        final double cut,cx;
        Vertex[] vertices=new Vertex[4];
        int count;
        double x,y,z;
        float u,v;
        Capture(ModelPart.Cube cube){
            cx=(cube.minX+cube.maxX)*.5;
            cut=cube.minY<0?4.5:6;
        }
        public VertexConsumer addVertex(float x,float y,float z){
            this.x=x*16-cx;this.y=y*16;this.z=z*16;return this;
        }
        public VertexConsumer setColor(int r,int g,int b,int a){return this;}
        public VertexConsumer setUv(float u,float v){this.u=u;this.v=v;return this;}
        public VertexConsumer setUv1(int u,int v){return this;}
        public VertexConsumer setUv2(int u,int v){return this;}
        public VertexConsumer setNormal(float x,float y,float z){
            vertices[count++]=new Vertex(this.x,this.y,this.z,u,v);
            if(count==4){
                Vec3 normal=new Vec3(x,y,z);
                if(Math.abs(y)>.5)faces.add(new Face(vertices,normal,this.y>cut));
                else{
                    Vertex[] top=vertices.clone(),bottom=vertices.clone();
                    for(int i=0;i<4;i++){
                        Vertex a=vertices[i],c=vertices[(i+1)%4];
                        if(a.y==c.y)c=vertices[(i+3)%4];
                        if(a.y>cut)top[i]=a.at(c,cut);else bottom[i]=a.at(c,cut);
                    }
                    faces.add(new Face(top,normal,false));faces.add(new Face(bottom,normal,true));
                }
                vertices=new Vertex[4];count=0;
            }
            return this;
        }
    }
    private static List<Face> capture(ModelPart part){
        List<ModelPart.Cube> cubes=new ArrayList<>();
        part.visit(new PoseStack(),(pose,path,i,cube)->cubes.add(cube));
        // Leave custom multi-part models to their renderer.
        if(cubes.size()!=1)return List.of();
        var cube=cubes.getFirst();
        if(cube.maxY-cube.minY!=12||cube.maxZ-cube.minZ!=4)return List.of();
        Capture capture=new Capture(cube);
        cube.compile(new PoseStack().last(),capture,0,0,-1);
        return capture.faces.size()==10?capture.faces:List.of();
    }
    private static boolean render(ModelPart part,GlaiveRig.Limb limb,PoseStack stack,VertexConsumer out,
                                  int light,int overlay,int tint,double upperLength){
        var mesh=SHAPES.computeIfAbsent(part,GlaiveLimbs::capture);
        if(mesh.isEmpty())return false;
        var upper=limb.rotation(false);var lower=limb.rotation(true);
        var middle=limb.hinge();var pose=stack.last();
        double miter=1/Math.cos(limb.angle()*.5);
        for(var face:mesh){
            Quaternionf q=face.lower?lower:upper;
            var n=q.transform(face.normal.toVector3f());
            for(var v:face.vertices){
                double h=v.y-limb.half();
                if(upperLength>0&&v.y<0)h=v.y+2-upperLength;
                Vec3 delta=h==0?GlaiveRig.transform(limb.mid(),v.x,0,v.z*miter)
                        :GlaiveRig.transform(q,v.x,h,v.z);
                out.addVertex(pose.pose(),(float)(middle.x+delta.x)/16,(float)(middle.y+delta.y)/16,
                                (float)(middle.z+delta.z)/16)
                        .setColor(tint).setUv(v.u,v.v).setOverlay(overlay).setLight(light).setNormal(pose,n.x,n.y,n.z);
            }
        }
        return true;
    }

    static void hands(AbstractClientPlayer player,GlaiveRig.Pose pose,GlaiveRig.Blade blade,int side,double support,
                      PoseStack stack,MultiBufferSource out,int light){
        Minecraft mc=Minecraft.getInstance();
        if(player.isInvisible()||mc.options.hideGui||
                !(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer))return;
        var model=renderer.getModel();
        var buffer=out.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
        hand(model,player,pose.main(),blade.grip(),side,1,stack,buffer,light);
        if(support>0&&player.getOffhandItem().isEmpty()){
            Vec3 back=blade.edge(blade.gripY()-10,0);
            hand(model,player,pose.other(),back,-side,support,stack,buffer,light);
        }
    }
    private static void hand(PlayerModel<?> model,AbstractClientPlayer p,GlaiveRig.Limb source,Vec3 g,
                             int side,double weight,PoseStack stack,VertexConsumer out,int light){
        boolean right=side>0;
        Vec3 grip=g.add(side*.38*(1-weight),-.76*(1-weight),0);
        var arm=GlaiveRig.cameraArm(source,grip,side);
        var limb=arm.limb();
        double scale=GlaiveRig.HAND_SCALE;
        stack.pushPose();
        stack.scale((float)scale*16,(float)scale*16,(float)scale*16);
        render(right?model.rightArm:model.leftArm,limb,stack,out,light,OverlayTexture.NO_OVERLAY,-1,arm.upperLength());
        if(p.isModelPartShown(right?PlayerModelPart.RIGHT_SLEEVE:PlayerModelPart.LEFT_SLEEVE))
            render(right?model.rightSleeve:model.leftSleeve,limb,stack,out,light,OverlayTexture.NO_OVERLAY,-1,arm.upperLength());
        stack.popPose();
    }
}
