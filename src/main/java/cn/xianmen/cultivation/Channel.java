package cn.xianmen.cultivation;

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
    // Action.stage carries a book ID for CAST and a request token for WHEEL.
    static final int WHEEL=403, CAST=404, GLAIVE=405;
    // 300..399 already belongs to Scripture. The second int echoes the displayed draw revision.
    static final int CHOOSE=600, REROLL=605, INHERIT=610;
    static Consumer<CompoundTag> receive = ignored->{};
    record Action(int code,int stage) implements CustomPacketPayload {
        static final Type<Action> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_cultivation","action"));
        public Type<Action> type(){return ID;}
    }
    record View(CompoundTag data) implements CustomPacketPayload {
        static final Type<View> ID=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen_cultivation","view"));
        public Type<View> type(){return ID;}
    }
    static void init(RegisterPayloadHandlersEvent e){
        StreamCodec<FriendlyByteBuf,Action> action=StreamCodec.of((b,a)->{b.writeInt(a.code);b.writeInt(a.stage);},b->new Action(b.readInt(),b.readInt()));
        StreamCodec<FriendlyByteBuf,View> view=StreamCodec.of((b,v)->b.writeNbt(v.data),b->new View(b.readNbt()));
        DuelWire.register(e.registrar("1"));
        e.registrar("1").playToServer(Action.ID,action,(a,ctx)->Cultivation.action((ServerPlayer)ctx.player(),a.code,a.stage))
            .playToClient(View.ID,view,(v,ctx)->receive.accept(v.data));
    }
    static void send(ServerPlayer p,CompoundTag tag){PacketDistributor.sendToPlayer(p,new View(tag));}
    static void request(int code,int stage){PacketDistributor.sendToServer(new Action(code,stage));}
}
