package cn.xianmen.residents;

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
    record Action(int code,int token) implements CustomPacketPayload {
        static final Type<Action> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_residents","action"));
        public Type<Action> type(){return ID;}
    }
    record View(CompoundTag data) implements CustomPacketPayload {
        static final Type<View> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_residents","view"));
        public Type<View> type(){return ID;}
    }
    static void init(RegisterPayloadHandlersEvent e){
        StreamCodec<FriendlyByteBuf,Action> action=StreamCodec.of((b,a)->{b.writeInt(a.code);b.writeInt(a.token);},b->new Action(b.readInt(),b.readInt()));
        StreamCodec<FriendlyByteBuf,View> view=StreamCodec.of((b,v)->b.writeNbt(v.data),b->new View(b.readNbt()));
        e.registrar("1").playToServer(Action.ID,action,(a,ctx)->Residents.action((ServerPlayer)ctx.player(),a.code,a.token))
            .playToClient(View.ID,view,(v,ctx)->receive.accept(v.data));
    }
    static void send(ServerPlayer p,CompoundTag tag){PacketDistributor.sendToPlayer(p,new View(tag));}
    static void request(int code,int token){PacketDistributor.sendToServer(new Action(code,token));}
}
