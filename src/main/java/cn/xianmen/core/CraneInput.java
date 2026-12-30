package cn.xianmen.core;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

record CraneInput(int keys) implements CustomPacketPayload {
    static final Type<CraneInput> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen","crane_input"));
    static final StreamCodec<FriendlyByteBuf,CraneInput> CODEC=StreamCodec.of(
        (out,msg)->out.writeByte(msg.keys),in->new CraneInput(in.readUnsignedByte()));
    public Type<CraneInput> type(){return TYPE;}
}
