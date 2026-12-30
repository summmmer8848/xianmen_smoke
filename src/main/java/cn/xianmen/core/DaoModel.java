package cn.xianmen.core;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Client adapter for the authorized Xunxian bone/UV and keyframe formats. */
public final class DaoModel {
    // Vertex indices and UV winding from Xunxian's vessel renderer, in xyz bit order.
    private static final int[][] FACES={{2,6,4,0},{7,3,1,5},{6,7,5,4},{3,2,0,1},{3,7,6,2},{0,4,5,1}};
    private static final int[][] NORMAL={{0,0,-1},{0,0,1},{1,0,0},{-1,0,0},{0,1,0},{0,-1,0}};
    private static final Map<String,DaoModel> CACHE=new LinkedHashMap<>(16,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,DaoModel> e){return size()>24;}
    };
    private final ResourceLocation texture;
    private final List<Bone> roots=new ArrayList<>();
    private final Map<String,Clip> clips=new HashMap<>();
    private final float[][] values;
    private final float[][] previous;
    private final float scale;
    private record Bone(float[] pivot,float[] angles,float[] vertices,List<Bone> children,int index){}
    private record Track(int bone,int channel,float[][] keys){}
    private record Clip(float seconds,boolean repeat,Track[] tracks){}

    public static DaoModel get(String id){return CACHE.computeIfAbsent(id,DaoModel::new);}
    private static float[] vector(JsonElement entry){
        var a=entry.getAsJsonArray();
        float[] result=new float[a.size()];
        for(int i=0;i<result.length;i++)result[i]=a.get(i).getAsFloat();
        return result;
    }
    private static void rotate(PoseStack pose,float x,float y,float z){
        if(z!=0)pose.mulPose(Axis.ZP.rotationDegrees(z));
        if(y!=0)pose.mulPose(Axis.YP.rotationDegrees(y));
        if(x!=0)pose.mulPose(Axis.XP.rotationDegrees(x));
    }
    private DaoModel(String id){
        texture=ResourceLocation.fromNamespaceAndPath("xianmen","textures/dao/"+id+".png");
        JsonObject json;
        try(var in=DaoModel.class.getResourceAsStream("/assets/xianmen/dao/"+id+".json");
                var r=new InputStreamReader(Objects.requireNonNull(in,id),StandardCharsets.UTF_8)){
            json=JsonParser.parseReader(r).getAsJsonObject();
        }catch(IOException e){throw new UncheckedIOException(e);}
        float[] size=vector(json.get("image"));
        var bones=new ArrayList<Bone>();
        float high=1,wide=1;
        for(var node:json.getAsJsonArray("bones")){
            var data=node.getAsJsonArray();
            var cubes=data.get(4).getAsJsonArray();
            var baked=new float[cubes.size()*6*4*8];
            int n=0;
            for(var entry:cubes){
                var box=entry.getAsJsonArray();
                float[] min=vector(box.get(0)),max=vector(box.get(1)),pivot=vector(box.get(2)),rot=vector(box.get(3));
                var pose=new PoseStack();
                pose.translate(pivot[0],pivot[1],pivot[2]);
                rotate(pose,rot[0],rot[1],rot[2]);
                pose.translate(-pivot[0],-pivot[1],-pivot[2]);
                var faces=box.get(4).getAsJsonArray();
                for(int f=0;f<6;f++){
                    if(faces.get(f).isJsonNull())continue;
                    var uv=vector(faces.get(f));
                    if(uv.length==0)continue;
                    int[] dir=NORMAL[f];
                    var normal=pose.last().normal().transform(new Vector3f(dir[0],dir[1],dir[2]));
                    for(int corner=0;corner<4;corner++){
                        int b=FACES[f][corner],q=Math.floorMod((f<4?corner^1:3-corner)-(int)uv[4]/90,4);
                        var p=pose.last().pose().transformPosition(new Vector3f((b&4)==0?min[0]:max[0],
                                (b&2)==0?min[1]:max[1],(b&1)==0?min[2]:max[2]));
                        high=Math.max(high,p.y);wide=Math.max(wide,2*Math.abs(p.x));
                        baked[n++]=p.x;baked[n++]=p.y;baked[n++]=p.z;
                        baked[n++]=uv[q==0||q==3?0:2]/size[0];baked[n++]=uv[q<2?1:3]/size[1];
                        baked[n++]=normal.x;baked[n++]=normal.y;baked[n++]=normal.z;
                    }
                }
            }
            int parent=data.get(1).getAsInt();
            float[] geometry=data.size()>5?vector(data.get(5)):Arrays.copyOf(baked,n);
            var bone=new Bone(vector(data.get(2)),vector(data.get(3)),geometry,new ArrayList<>(),bones.size());
            (parent<0?roots:bones.get(parent).children).add(bone);
            bones.add(bone);
        }
        scale=1f/(json.has("height")?json.get("height").getAsFloat():Math.max(high,wide*.62f));
        values=new float[bones.size()][9];
        previous=new float[bones.size()][9];
        for(var entry:json.getAsJsonObject("clips").entrySet()){
            var a=entry.getValue().getAsJsonArray();
            var tracks=new ArrayList<Track>();
            for(var t:a.get(2).getAsJsonArray()){
                var track=t.getAsJsonArray();
                var frames=track.get(2).getAsJsonArray();
                float[][] keys=new float[frames.size()][];
                for(int i=0;i<frames.size();i++)keys[i]=vector(frames.get(i));
                tracks.add(new Track(track.get(0).getAsInt(),track.get(1).getAsInt(),keys));
            }
            clips.put(entry.getKey(),new Clip(a.get(0).getAsFloat(),a.get(1).getAsBoolean(),tracks.toArray(Track[]::new)));
        }
    }
    private void animate(String action,float time,float[][] values){
        for(float[] frame:values){Arrays.fill(frame,0,6,0);Arrays.fill(frame,6,9,1);}
        var clip=clips.getOrDefault(action,clips.get("idle"));
        if(clip==null)return;
        if(clip.repeat&&clip.seconds>0)time%=clip.seconds;
        for(var t:clip.tracks){
            var keys=t.keys;
            int j=0;
            while(j+1<keys.length&&keys[j+1][0]<time)j++;
            float[] a=keys[j],b=keys[Math.min(j+1,keys.length-1)];
            float f=a[0]==b[0]?0:Math.clamp((time-a[0])/(b[0]-a[0]),0,1);
            if(a.length>4&&a[4]==1)f=f*f*(3-2*f);
            for(int k=1;k<=3;k++)values[t.bone][t.channel*3+k-1]=a.length>4&&a[4]==2
                ?Mth.catmullrom(f,keys[Math.max(0,j-1)][k],a[k],b[k],keys[Math.min(keys.length-1,j+2)][k])
                :a[k]+f*(b[k]-a[k]);
        }
    }
    public void draw(PoseStack pose,MultiBufferSource buffers,int light,String clip,float seconds,float height){
        draw(pose,buffers,light,clip,seconds,height,null,0,1);
    }
    void draw(PoseStack pose,MultiBufferSource buffers,int light,String clip,float seconds,float height,
              String from,float fromSeconds,float blend){
        animate(clip,seconds,values);
        if(blend<1 && from!=null){
            animate(from,fromSeconds,previous);
            for(int i=0;i<values.length;i++)for(int k=0;k<9;k++)
                values[i][k]=Mth.lerp(blend,previous[i][k],values[i][k]);
        }
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        pose.pushPose();
        float s=height*scale;
        pose.scale(s,s,s);
        for(var root:roots)draw(pose,out,light,root);
        pose.popPose();
    }
    private void draw(PoseStack pose,com.mojang.blaze3d.vertex.VertexConsumer out,int light,Bone b){
        float[] p=b.pivot,r=b.angles,v=values[b.index],a=b.vertices;
        if(v[6]==0&&v[7]==0&&v[8]==0)return;
        pose.pushPose();
        pose.translate(p[0]+v[3],p[1]+v[4],p[2]+v[5]);
        rotate(pose,r[0]+v[0],r[1]+v[1],r[2]+v[2]);
        if(v[6]!=1||v[7]!=1||v[8]!=1)pose.scale(Math.max(.001f,v[6]),Math.max(.001f,v[7]),Math.max(.001f,v[8]));
        pose.translate(-p[0],-p[1],-p[2]);
        var matrix=pose.last();
        for(int i=0;i<a.length;i+=8)out.addVertex(matrix.pose(),a[i],a[i+1],a[i+2]).setColor(-1)
                .setUv(a[i+3],a[i+4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(matrix,a[i+5],a[i+6],a[i+7]);
        for(var child:b.children)draw(pose,out,light,child);
        pose.popPose();
    }
}
