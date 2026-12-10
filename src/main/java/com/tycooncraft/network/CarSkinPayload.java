package com.tycooncraft.network;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.vehicle.CarEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** v0.43.71 타고 있을 때 H: 해금된 다음 스킨으로 */
public record CarSkinPayload() implements CustomPacketPayload {
    public static final CarSkinPayload INSTANCE = new CarSkinPayload();
    public static final Type<CarSkinPayload> TYPE = new Type<>(TycoonCraft.id("car_skin"));
    public static final StreamCodec<ByteBuf, CarSkinPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CarSkinPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player().getVehicle() instanceof CarEntity car && car.getControllingPassenger() == ctx.player())
                car.cycleSkin(ctx.player());
        });
    }
}
