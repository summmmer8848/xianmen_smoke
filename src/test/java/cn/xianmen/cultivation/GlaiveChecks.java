package cn.xianmen.cultivation;

public final class GlaiveChecks {
    public static void run(){
        var q=new GlaiveSequence();
        assert q.press(0,11);
        assert !q.press(1,12)&&!q.press(2,13)&&!q.press(3,14);
        int hits=0;
        for(int i=0;i<=66;i++){
            if(q.impact(i)){
                hits++;
                assert q.stage==hits && q.target==hits+10;
                assert !q.impact(i);
            }
            q.advance(i);
        }
        assert hits==4&&q.stage==4;
        assert q.press(66,15)&&q.stage==1;
        assert q.press(81,16)&&q.stage==2;
        assert q.press(110,17)&&q.stage==1;
        var one=new GlaiveSequence();
        assert one.press(1,-1);
        for(int i=1;i<120;i++)assert !one.advance(i)&&one.stage==1;
        assert one.expired(26);
        int[] sizes={2400,3600,6000};
        for(int i=0;i<3;i++)assert GlaiveRig.MESHES[i].length==sizes[i];
        for(int n=1;n<=4;n++){
            var clip=GlaiveSequence.clip(n);
            if(n<4)assert clip.frame(clip.length())==GlaiveSequence.clip(n+1).frame(0);
            assert Math.abs(clip.frame(clip.hit())-(clip.ground()<0?clip.flash():clip.ground()))<.01;
        }
        for(int i=0;i<=840;i++)for(boolean slim:new boolean[]{true,false}){
            float f=i/4f;
            var right=GlaiveRig.sample(f,1,slim);
            var left=GlaiveRig.sample(f,-1,slim);
            for(var rig:new GlaiveRig.Pose[]{right,left}){
                for(var joint:new GlaiveRig.Joint[]{rig.head(),rig.body(),rig.main().mount(-1),rig.other().mount(1),rig.frontLeg().mount(0),rig.otherLeg().mount(0)}){
                    var e=joint.angles();
                    var model=new org.joml.Quaternionf().rotationZYX(e.z,e.y,e.x);
                    var dy=model.transform(new org.joml.Vector3f(0,12,0));
                    var dx=model.transform(new org.joml.Vector3f(8,0,0));
                    assert joint.point(0,12,0).distanceTo(joint.pivot().add(dy.x,dy.y,dy.z))<.02 : f;
                    assert joint.point(8,0,0).distanceTo(joint.pivot().add(dx.x,dx.y,dx.z))<.02 : f;
                }
            }
            if(f==105||f==115||f==169||f==170){
                var support=right.other().end().subtract(right.blade().grip());
                double gap=support.cross(right.blade().axis()).length();
                assert gap<1.6&&support.dot(right.blade().axis())<0 : f+" gap "+gap;
            }
            for(var limb:new GlaiveRig.Limb[]{right.main(),right.other(),right.frontLeg(),right.otherLeg()}){
                assert Math.abs(limb.hinge().distanceTo(limb.origin())-limb.half())<.001;
                assert Math.abs(limb.hinge().distanceTo(limb.end())-limb.half())<.001;
                assert Math.abs(limb.angle())<2;
            }
            double ground=Math.max(right.frontLeg().sole(),right.otherLeg().sole());
            assert ground<=24.017&&ground>16;
            if(f==0||f==169||f==60)assert Math.abs(ground-24.016)<.002;
            if(f==34)assert Math.abs(right.frontLeg().angle())>1.6;
            if(f==160)assert ground<19&&Math.abs(right.main().angle())>1.3;
            var fp=right.blade().firstPerson(1,GlaiveRig.supportWeight(f));
            assert fp.tip().z<-.65&&fp.grip().y<=-.14;
            for(int hand:new int[]{-1,1}){
                var view=GlaiveRig.cameraArm(hand==1?right.main():right.other(),
                        hand==1?fp.grip():fp.edge(fp.gripY()-10,0),hand);
                var arm=view.limb();
                var shoulder=arm.hinge().add(GlaiveRig.transform(arm.rotation(false),0,-view.upperLength(),0))
                        .scale(GlaiveRig.HAND_SCALE);
                assert shoulder.y<-.63&&Math.abs(shoulder.z+.24)<.001 : f+" "+shoulder;
                assert arm.end().scale(GlaiveRig.HAND_SCALE).distanceTo(
                        hand==1?fp.grip():fp.edge(fp.gripY()-10,0))<.001;
            }
            var tip=right.blade().tip();
            assert Math.abs(tip.x+left.blade().tip().x)<.0001;
            assert Math.abs(tip.z-left.blade().tip().z)<.0001;
            assert right.main().mount(slim?-.5:-1).point(slim?-.5:-1,9,0).distanceTo(right.blade().grip())<1e-5;
            for(var b:new GlaiveRig.Blade[]{right.blade(),left.blade(),right.blade().firstPerson(1,GlaiveRig.supportWeight(f)),left.blade().firstPerson(-1,GlaiveRig.supportWeight(f))}){
                var v=b.rotation().transform(new org.joml.Vector3f(-4,(float)(31.475-b.gripY()),0));
                assert b.tip().distanceTo(b.grip().add(v.x*b.scale(),v.y*b.scale(),v.z*b.scale()))<.001;
            }
        }
        System.out.println("Glaive: four contacts, queue/reset, 211 frames, both arms, both skins, both views OK");
    }
}
