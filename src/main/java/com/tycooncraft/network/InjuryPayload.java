package com.tycooncraft.network;

import com.tycooncraft.TycoonCraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** v0.43.48 서버 → 클라이언트: 누가 다리를 다쳐 절뚝이는지 (남의 상태 효과는 원래 안 보이므로) */
public record InjuryPayload(int entity, boolean limping) implements CustomPacketPayload {
    public static final Type<InjuryPayload> TYPE = new Type<>(TycoonCraft.id("injury"));
    public static final StreamCodec<FriendlyByteBuf, InjuryPayload> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.entity);
        b.writeBoolean(p.limping);
    }, b -> new InjuryPayload(b.readVarInt(), b.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
