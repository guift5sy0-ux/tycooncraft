package com.tycooncraft.missile;

import com.tycooncraft.TycoonCraft;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 발사대 화면 → 서버: 이 좌표로 발사 */
public record LaunchPayload(BlockPos pos, int x, int z) implements CustomPacketPayload {
    public static final Type<LaunchPayload> TYPE = new Type<>(TycoonCraft.id("missile_launch"));
    public static final StreamCodec<FriendlyByteBuf, LaunchPayload> CODEC = CustomPacketPayload.codec(LaunchPayload::write, LaunchPayload::new);

    private LaunchPayload(FriendlyByteBuf b) {
        this(b.readBlockPos(), b.readInt(), b.readInt());
    }

    private void write(FriendlyByteBuf b) {
        b.writeBlockPos(pos);
        b.writeInt(x);
        b.writeInt(z);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LaunchPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!sp.level().isLoaded(p.pos()) || sp.distanceToSqr(p.pos().getCenter()) > 64) return;
            if (!(sp.level().getBlockEntity(p.pos()) instanceof MissileLauncherBlockEntity be)) return;
            var r = be.launch(sp, p.x(), p.z());
            if (r == MissileLauncherBlockEntity.Result.OK) sp.closeContainer();
            else sp.displayClientMessage(Component.translatable("msg.tycooncraft.missile.fail." + r.name().toLowerCase(),
                    MissileLauncherBlockEntity.MAX_RANGE, MissileLauncherBlockEntity.REDSTONE_COST).withStyle(ChatFormatting.RED), true);
        });
    }
}
