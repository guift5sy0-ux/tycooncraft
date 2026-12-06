package com.tycooncraft.ship;

import com.tycooncraft.TycoonCraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** 배 조종 입력(W/S, A/D)과 조종기 사용(우클릭/웅크리고 우클릭) */
public final class ShipPayloads {
    public record Input(float forward, float turn, float vertical) implements CustomPacketPayload {
        public static final Type<Input> TYPE = new Type<>(TycoonCraft.id("ship_input"));
        public static final StreamCodec<ByteBuf, Input> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Input::forward, ByteBufCodecs.FLOAT, Input::turn, ByteBufCodecs.FLOAT, Input::vertical, Input::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Use(int ship, boolean sneak) implements CustomPacketPayload {
        public static final Type<Use> TYPE = new Type<>(TycoonCraft.id("ship_use"));
        public static final StreamCodec<ByteBuf, Use> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Use::ship, ByteBufCodecs.BOOL, Use::sneak, Use::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** 클라이언트 → 서버: 실린 상자 열기 */
    public record Open(int ship, long cell) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(TycoonCraft.id("ship_open"));
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Open::ship, ByteBufCodecs.VAR_LONG, Open::cell, Open::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** 클라이언트 → 서버: 곡괭이로 다 캔 셀 */
    public record Mine(int ship, long cell) implements CustomPacketPayload {
        public static final Type<Mine> TYPE = new Type<>(TycoonCraft.id("ship_mine"));
        public static final StreamCodec<ByteBuf, Mine> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Mine::ship, ByteBufCodecs.VAR_LONG, Mine::cell, Mine::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** 서버 → 클라이언트: 폭발 등으로 부서진 셀 */
    public record Damage(int ship, java.util.List<Long> cells) implements CustomPacketPayload {
        public static final Type<Damage> TYPE = new Type<>(TycoonCraft.id("ship_damage"));
        public static final StreamCodec<ByteBuf, Damage> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Damage::ship, ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), Damage::cells, Damage::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** 서버 → 클라이언트: 바뀐 셀 상태 (문 열림, 화로 불 켜짐 등) v0.43.32 */
    public record States(int ship, java.util.List<Long> cells, java.util.List<Integer> ids) implements CustomPacketPayload {
        public static final Type<States> TYPE = new Type<>(TycoonCraft.id("ship_states"));
        public static final StreamCodec<ByteBuf, States> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, States::ship, ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), States::cells,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), States::ids, States::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(PayloadRegistrar r) {
        r.playToClient(States.TYPE, States.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().level().getEntity(p.ship()) instanceof ShipEntity s) s.setStatesClient(p.cells(), p.ids());
        }));
        r.playToClient(Damage.TYPE, Damage.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().level().getEntity(p.ship()) instanceof ShipEntity s) s.removeCellsClient(p.cells());
        }));
        r.playToServer(Input.TYPE, Input.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().getVehicle() instanceof ShipEntity s) s.input(ctx.player(), p.forward(), p.turn(), p.vertical());
        }));
        r.playToServer(Use.TYPE, Use.CODEC, (p, ctx) -> ctx.enqueueWork(() -> use(p, ctx)));
        r.playToServer(Open.TYPE, Open.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && sp.level().getEntity(p.ship()) instanceof ShipEntity s && !s.openContainer(sp, p.cell())) s.useCell(sp, p.cell());
        }));
        r.playToServer(Mine.TYPE, Mine.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp && sp.level().getEntity(p.ship()) instanceof ShipEntity s) s.mineCell(sp, p.cell());
        }));
    }

    private static void use(Use p, IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer sp && sp.level().getEntity(p.ship()) instanceof ShipEntity s) s.useHelm(sp, p.sneak());
    }

    private ShipPayloads() {}
}
