package cn.xianmen.sect;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

final class Draft {
    int kind,turn;
    void lift(int dy){
        if(base!=null&&plan().grand()&&Math.abs(base.getY()+dy-center.getY())<=(plan().large?48:32)){
            base=base.above(dy);pinned=true;checkedAt=-1;
        }
    }
    float u,v;
    BlockPos base;
    boolean pinned,placed;
    final java.util.List<BlockPos> conflicts=new java.util.ArrayList<>();
    private final java.util.Set<BlockPos> flagged=new java.util.HashSet<>();
    private void scan(net.minecraft.world.level.Level level){
        conflicts.clear();
        for(var piece:plan().parts){
            var offset=piece.delta().rotate(Blueprint.ROT[turn]);
            var pos=base.offset(offset);var old=level.getBlockState(pos);
            if(old.isAir()||old==piece.state().rotate(Blueprint.ROT[turn]))continue;
            // Do not tint the entire footprint for a normal soil foundation.
            if(offset.getY()==0&&(old.is(net.minecraft.tags.BlockTags.DIRT)||old.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                ||old.is(net.minecraft.tags.BlockTags.SAND)||old.is(net.minecraft.world.level.block.Blocks.GRAVEL)))continue;
            conflicts.add(offset);
            var column=piece.delta().atY(0);
            flagged.add(column.atY(plan().skyline.get(column.asLong())));
        }
    }
    String reason="请指向地面";
    private long checkedAt=-1;
    private final BlockPos center;
    Draft(BlockPos center){this.center=center;}
    Blueprint plan(){return Blueprint.ALL[kind];}
    void choose(int n){placed=false;kind=n;checkedAt=-1;if(!pinned){base=null;u=v=0;turn=0;}}
    void rotate(){turn=(turn+1)%4;checkedAt=-1;}
    void nudge(int dx,int dz){
        if(base!=null&&plan().inRange(center,base.offset(dx,0,dz),turn)){
            pinned=true;base=base.offset(dx,0,dz);checkedAt=-1;
        }
    }
    // Pre-merged, full resolution exterior quads: normal + four unsigned xyz triples.
    // Only emit the faces oriented towards the current view, in local space.
    private static final int[] JADE={0x9c216570,0x9c49a397,0x99437975,0xa79cf3de,0x9c287a86,0x9c55c8bb};
    private static final int[] RUST={0x9c943b2c,0x9cd94d36,0x99892e26,0xa7ffac82,0x9ca63d2f,0x9cf57352};
    void surface(com.mojang.blaze3d.vertex.PoseStack stack,MultiBufferSource.BufferSource src,Vec3 eye,boolean ok){
        var plan=plan();byte[] mesh=plan.surface;
        var type=RenderType.debugQuads();var vertices=src.getBuffer(type);
        var m=stack.last().pose();
        double dx=eye.x-base.getX()-.5,dz=eye.z-base.getZ()-.5;
        for(int j=0;j<turn;j++){double temp=dx;dx=dz;dz=-temp;}
        double x=dx+plan.w+.5,y=eye.y-base.getY(),z=dz+plan.d+.5;
        for(int index=0;index<mesh.length;index+=13){
            int face=mesh[index],axis=face/2;
            double diff=(axis==0?x:axis==1?y:z)-(mesh[index+1+axis]&255);
            if((face%2==0)==(diff>=0))continue;
            int color=(ok?JADE:RUST)[face];
            for(int j=index+1;j<index+13;j+=3)
                vertices.addVertex(m,(mesh[j]&255)-plan.w,mesh[j+1]&255,(mesh[j+2]&255)-plan.d).setColor(color);
        }
        // Project the obstructed footprint onto the roof so it is visible through the ghost mesh.
        for(var q:flagged){
            float px=q.getX(),py=q.getY()+.028f,pz=q.getZ();
            int red=0xdff13329;
            vertices.addVertex(m,px,py,pz).setColor(red);
            vertices.addVertex(m,px,py,pz+1).setColor(red);
            vertices.addVertex(m,px+1,py,pz+1).setColor(red);
            vertices.addVertex(m,px+1,py,pz).setColor(red);
        }
        src.endBatch(type);
    }
    void draw(RenderLevelStageEvent e){
        if(placed)return;
        var mc=Minecraft.getInstance();var cam=e.getCamera();var origin=cam.getPosition();
        if(!pinned){
            var m=e.getProjectionMatrix();
            var ray=new Vector3f(u/m.m00(),v/m.m11(),-1).normalize().rotate(cam.rotation());
            var hit=mc.level.clip(new ClipContext(origin,origin.add(ray.x*310,ray.y*310,ray.z*310),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
            if(hit.getType()!=HitResult.Type.BLOCK){base=null;reason="请指向地面";checkedAt=-1;return;}
            var next=hit.getBlockPos();
            if(mc.level.getBlockState(next).canBeReplaced())next=next.below();
            if(!next.equals(base)){base=next;checkedAt=-1;}
        }
        if(base==null)return;
        long now=mc.level.getGameTime();
        if(checkedAt<0||now-checkedAt>=5){
            reason=plan().check(mc.level,center,base,turn,null);checkedAt=now;
            flagged.clear();conflicts.clear();if(reason.isEmpty())scan(mc.level);
        }
        int extent=cn.xianmen.core.Register.GRAND_RADIUS+3;
        if(Math.abs(base.getX()-center.getX())>extent||Math.abs(base.getZ()-center.getZ())>extent)return;
        var stack=e.getPoseStack();stack.pushPose();
        stack.translate(base.getX()-origin.x,base.getY()-origin.y,base.getZ()-origin.z);
        var src=mc.renderBuffers().bufferSource();var lines=src.getBuffer(RenderType.lines());
        var rot=Blueprint.ROT[turn];boolean ok=reason.isEmpty();
        var bounds=plan().bounds(turn);
        LevelRenderer.renderLineBox(stack,lines,bounds.minX,1.025,bounds.minZ,bounds.maxX,1.09,bounds.maxZ,ok?.1f:1,ok?1:.15f,.25f,1);
        for(var pos:conflicts)
            LevelRenderer.renderLineBox(stack,lines,new AABB(pos).inflate(.018),1f,.025f,.025f,1f);
        if(plan().grand()){
            stack.translate(.5,0,.5);
            stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90*turn));
            stack.translate(-.5,0,-.5);
            src.endBatch(RenderType.lines());
            surface(stack,src,origin,ok);
            stack.popPose();return;
        }
        for(var part:plan().parts){
            var q=part.delta().rotate(rot);
            LevelRenderer.renderLineBox(stack,lines,new AABB(q).deflate(.015),ok?.22f:1,ok?1:.28f,ok?.92f:.16f,.95f);
        }
        var door=new BlockPos(0,0,plan().d).rotate(rot);
        LevelRenderer.renderLineBox(stack,lines,new AABB(door).expandTowards(0,1,0),1,.8f,.14f,1);
        src.endBatch(RenderType.lines());stack.popPose();
    }
}
