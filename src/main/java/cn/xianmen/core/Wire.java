package cn.xianmen.core;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.function.Consumer;

record Wire(String text) implements CustomPacketPayload {
    static final Type<Wire> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen","edict"));
    static final StreamCodec<FriendlyByteBuf,Wire> CODEC=StreamCodec.of(
        (buf,msg)->buf.writeUtf(msg.text,128),buf->new Wire(buf.readUtf(128)));
    static Consumer<String> receive = ignored -> {};
    public Type<Wire> type(){return TYPE;}
    static void init(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToServer(CraneInput.TYPE,CraneInput.CODEC,(msg,ctx)->{
            if(ctx.player() instanceof ServerPlayer p && p.getVehicle() instanceof Linghe bird)
                bird.control(p,msg.keys());
        });
        e.registrar("2").playToClient(AtlasChart.TYPE, AtlasChart.CODEC,
            (msg, ctx) -> AtlasChart.receive.accept(msg.surface()));
        e.registrar("1").playToServer(AtlasFerry.TYPE, AtlasFerry.CODEC, (msg, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) msg.handle(player);
        });
        e.registrar("1").playBidirectional(TYPE,CODEC,(msg,ctx)->{
            if(ctx.flow().isClientbound()) receive.accept(msg.text);
            else if(ctx.player() instanceof ServerPlayer player) Xianmen.name(player,msg.text);
        });
    }
    static void send(ServerPlayer p,String text){ PacketDistributor.sendToPlayer(p,new Wire(text)); }
}
