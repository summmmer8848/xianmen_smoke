package cn.xianmen.cultivation;

import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import static cn.xianmen.cultivation.DuelBout.*;

/** One client owns the projection. No client-supplied damage, positions or target IDs. */
final class DuelWire {
    enum Op { OPEN, LEAVE, RETRY, AZURE, SUN, STORM, WARD, BOOST, DODGE, PARRY }
    record Command(long match,int serial,Op op,int beat,int stamp) implements CustomPacketPayload {
        static final Type<Command> TYPE=new Type<>(ResourceLocation.parse("xianmen_cultivation:duel_input"));
        public Type<Command> type(){return TYPE;}
        void send(){PacketDistributor.sendToServer(this);}
    }
    record Report(long match,Vec3 origin,Vec3 target,View view) implements CustomPacketPayload {
        static final Type<Report> TYPE=new Type<>(ResourceLocation.parse("xianmen_cultivation:duel_view"));
        public Type<Report> type(){return TYPE;}
        static Report close(long match){return new Report(match,null,null,null);}
        void send(ServerPlayer p){PacketDistributor.sendToPlayer(p,this);}
    }
    // Client initializer supplies this only on a physical client.
    static Consumer<Report> client=r->{};

    static void register(PayloadRegistrar r){
        StreamCodec<FriendlyByteBuf,Command> commands=StreamCodec.of((b,c)->{
            b.writeLong(c.match); b.writeVarInt(c.serial); b.writeEnum(c.op);
            b.writeByte(c.beat); b.writeVarInt(c.stamp);
        },b->new Command(b.readLong(),b.readVarInt(),b.readEnum(Op.class),b.readByte(),b.readVarInt()));
        StreamCodec<FriendlyByteBuf,Report> reports=StreamCodec.of(DuelWire::write,DuelWire::read);
        r.playToServer(Command.TYPE,commands,(input,ctx)->DuelServer.receive((ServerPlayer)ctx.player(),input))
         .playToClient(Report.TYPE,reports,(report,ctx)->client.accept(report));
    }
    private static void write(FriendlyByteBuf b,Report m){
        b.writeLong(m.match);
        View v=m.view;
        b.writeBoolean(v!=null);
        if(v==null)return;
        b.writeVec3(m.origin); b.writeVec3(m.target);
        b.writeVarInt(v.serial()); b.writeEnum(v.phase()); b.writeVarInt(v.age()); b.writeVarInt(v.round());
        b.writeEnum(v.art()); b.writeVarInt(v.life()); b.writeVarInt(v.rival()); b.writeVarInt(v.mana());
        b.writeEnum(v.boost()); b.writeEnum(v.first()); b.writeEnum(v.second());
        b.writeVarInt(v.counters()); b.writeVarInt(v.dodges()); b.writeVarInt(v.parries()); b.writeVarInt(v.boosts()); b.writeEnum(v.boss());
    }
    private static Report read(FriendlyByteBuf b){
        long match=b.readLong();
        if(!b.readBoolean())return Report.close(match);
        return new Report(match,b.readVec3(),b.readVec3(),new View(
            b.readVarInt(),b.readEnum(Phase.class),b.readVarInt(),b.readVarInt(),b.readEnum(Art.class),
            b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readEnum(Result.class),b.readEnum(Result.class),
            b.readEnum(Result.class),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readEnum(BossKind.class)));
    }
}


