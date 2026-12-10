package com.tycooncraft.network;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.vehicle.VehicleEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** v0.43.77 운전석에서 X: 시동 걸기 / 끄기 */
public record IgnitionPayload() implements CustomPacketPayload {
    public static final IgnitionPayload INSTANCE = new IgnitionPayload();
    public static final Type<IgnitionPayload> TYPE = new Type<>(TycoonCraft.id("ignition"));
    public static final StreamCodec<ByteBuf, IgnitionPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(IgnitionPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player().getVehicle() instanceof VehicleEntity v) v.toggleIgnition(ctx.player());
        });
    }
}
