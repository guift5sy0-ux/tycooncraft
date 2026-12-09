package com.tycooncraft.vehicle.bench;

import com.tycooncraft.TycoonCraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** 차량 제작기: 제작법을 눌러 재료 채우기 */
public record VehicleWorkbenchPayload(int recipe, boolean max) implements CustomPacketPayload {
    public static final Type<VehicleWorkbenchPayload> TYPE = new Type<>(TycoonCraft.id("vehicle_workbench_fill"));
    public static final StreamCodec<ByteBuf, VehicleWorkbenchPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VehicleWorkbenchPayload::recipe, ByteBufCodecs.BOOL, VehicleWorkbenchPayload::max, VehicleWorkbenchPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(PayloadRegistrar r) {
        r.playToServer(TYPE, CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof VehicleWorkbenchMenu m) m.fill(ctx.player(), p.recipe(), p.max());
        }));
    }
}
