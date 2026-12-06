package com.tycooncraft.network;

import com.tycooncraft.TycoonCraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** v0.43.41 서버 → 클라이언트: 화염방사기 한 틱 분사 (불길·소리는 클라이언트가 실제 총구에서) */
public record FlamePayload(int shooter, Vec3 from, Vec3 dir, double reach) implements CustomPacketPayload {
    public static final Type<FlamePayload> TYPE = new Type<>(TycoonCraft.id("flame"));
    public static final StreamCodec<FriendlyByteBuf, FlamePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.shooter);
        buf.writeFloat((float) p.from.x); buf.writeFloat((float) p.from.y); buf.writeFloat((float) p.from.z);
        buf.writeFloat((float) p.dir.x); buf.writeFloat((float) p.dir.y); buf.writeFloat((float) p.dir.z);
        buf.writeFloat((float) p.reach);
    }, buf -> new FlamePayload(buf.readVarInt(), new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()),
            new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
