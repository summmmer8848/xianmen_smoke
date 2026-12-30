package cn.xianmen.sect;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.function.Consumer;

final class Channel {
    static Consumer<CompoundTag> receive = ignored->{};
    record Action(int code,int token,Blueprint.Site site) implements CustomPacketPayload {
        static final Type<Action> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_sect","action"));
        public Type<Action> type(){return ID;}
    }
    record Decree(int token,int member,String title,int mode,int site,int duration,String cost,int need,String reward,int pay) implements CustomPacketPayload {
        static final Type<Decree> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_sect","decree"));
        public Type<Decree> type(){return ID;}
    }
    static void decree(Decree d){PacketDistributor.sendToServer(d);}
    record Camera(int token,float yaw,float pitch,float radius) implements CustomPacketPayload {
        static final Type<Camera> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_sect","camera"));
        public Type<Camera> type(){return ID;}
    }
    record View(CompoundTag data) implements CustomPacketPayload {
        static final Type<View> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_sect","view"));
        public Type<View> type(){return ID;}
    }
    static void init(RegisterPayloadHandlersEvent e){
        StreamCodec<FriendlyByteBuf,Action> action=StreamCodec.of((b,a)->{
            b.writeInt(a.code);b.writeInt(a.token);
            if(a.code==35||a.code==37){b.writeByte(a.site.kind());b.writeByte(a.site.turn());b.writeBlockPos(a.site.base());}
        },b->{
            int code=b.readInt(),token=b.readInt();
            return new Action(code,token,code==35||code==37?new Blueprint.Site(b.readByte(),b.readByte(),b.readBlockPos()):null);
        });
        StreamCodec<FriendlyByteBuf,View> view=StreamCodec.of((b,v)->b.writeNbt(v.data),b->new View(b.readNbt()));
        StreamCodec<FriendlyByteBuf,Camera> camera=StreamCodec.of((b,c)->{
            b.writeInt(c.token);b.writeFloat(c.yaw);b.writeFloat(c.pitch);b.writeFloat(c.radius);
        },b->new Camera(b.readInt(),b.readFloat(),b.readFloat(),b.readFloat()));
        StreamCodec<FriendlyByteBuf,Decree> order=StreamCodec.of((b,c)->{
            b.writeInt(c.token);b.writeByte(c.member);b.writeUtf(c.title,32);b.writeByte(c.mode);
            b.writeInt(c.site);b.writeInt(c.duration);b.writeUtf(c.cost,128);b.writeInt(c.need);
            b.writeUtf(c.reward,128);b.writeInt(c.pay);
        },b->new Decree(b.readInt(),b.readByte(),b.readUtf(32),b.readByte(),b.readInt(),b.readInt(),b.readUtf(128),b.readInt(),b.readUtf(128),b.readInt()));
        e.registrar("4").playToServer(Decree.ID,order,(d,ctx)->Sect.action((ServerPlayer)ctx.player(),36,d.token,null,d))
            .playToServer(Camera.ID,camera,(c,ctx)->Sect.saveCamera((ServerPlayer)ctx.player(),c))
            .playToServer(Action.ID,action,(a,ctx)->Sect.action((ServerPlayer)ctx.player(),a.code,a.token,a.site))
            .playToClient(View.ID,view,(v,ctx)->receive.accept(v.data));
    }
    static void send(ServerPlayer p,CompoundTag tag){PacketDistributor.sendToPlayer(p,new View(tag));}
    static void request(int code,int token){PacketDistributor.sendToServer(new Action(code,token,null));}
    static void build(int token,Blueprint.Site site){PacketDistributor.sendToServer(new Action(35,token,site));}
    static void upgrade(int token,int building){PacketDistributor.sendToServer(new Action(37,token,new Blueprint.Site(building,0,BlockPos.ZERO)));}
}
