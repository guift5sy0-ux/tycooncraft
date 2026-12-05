package com.tycooncraft.gun;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModComponents;
import com.tycooncraft.registry.ModItems;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * v0.38 총 조작 (클라 → 서버).
 * FIRE: 좌클릭 발사 1회 (arg = 조준 중 1) / RELOAD: R / MODE: B 사격 모드
 * ATTACH_PART / DETACH_PART / ATTACH_SILENCER / DETACH_SILENCER: Z 파츠 화면
 */
public record GunActionPayload(int action, int arg) implements CustomPacketPayload {
    public static final int FIRE = 0, RELOAD = 1, MODE = 2, SPIN = 3, ATTACH_PART = 10, DETACH_PART = 11, ATTACH_SILENCER = 12, DETACH_SILENCER = 13;
    public static final Type<GunActionPayload> TYPE = new Type<>(TycoonCraft.id("gun_action"));
    public static final StreamCodec<ByteBuf, GunActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GunActionPayload::action, ByteBufCodecs.VAR_INT, GunActionPayload::arg, GunActionPayload::new);
    public static int attaches, detaches, modeChanges;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(PayloadRegistrar r) {
        r.playToServer(TYPE, CODEC, GunActionPayload::handle);
    }

    private static void handle(GunActionPayload msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            apply(p, msg.action, msg.arg);
        });
    }

    public static void apply(ServerPlayer p, int action, int arg) {
        ItemStack gun = p.getMainHandItem();
        if (!(gun.getItem() instanceof GunItem g)) return;
        switch (action) {
            case FIRE -> g.serverTrigger(p, arg == 1);
            case RELOAD -> g.startReload(p.level(), p, gun);
            case MODE -> {
                int before = g.mode(gun);
                int m = g.cycleMode(gun);
                if (m != before) modeChanges++;
                p.displayClientMessage(Component.translatable(GunItem.modeKey(m)).withStyle(ChatFormatting.YELLOW), true);
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.5f, m == before ? 1.0f : 1.7f);
            }
            case SPIN -> {   // v0.43 미니건 회전 시작·멈춤 소리 (본인은 이미 들었으므로 다른 사람에게만)
                if (g instanceof MinigunItem)
                    p.level().playSound(p, p.getX(), p.getEyeY() - 0.3, p.getZ(), (arg == 1 ? com.tycooncraft.registry.ModSounds.MINIGUN_SPINUP : com.tycooncraft.registry.ModSounds.MINIGUN_SPINDOWN).get(),
                            SoundSource.PLAYERS, 1.2f, 1f);
            }
            case ATTACH_PART -> attachPart(p, gun, arg);
            case DETACH_PART -> detachPart(p, gun, arg);
            case ATTACH_SILENCER -> attachSilencer(p, gun, arg);
            case DETACH_SILENCER -> detachSilencer(p, gun);
            default -> {}
        }
    }

    private static void click(ServerPlayer p, boolean on) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), on ? SoundEvents.ARMOR_EQUIP_IRON.value() : SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.7f, on ? 1.4f : 1.2f);
    }

    /** 가방 slot 의 파츠를 달기 (같은 부위에 있던 건 가방으로) */
    private static void attachPart(ServerPlayer p, ItemStack gun, int slot) {
        var inv = p.getInventory();
        if (slot < 0 || slot >= inv.getContainerSize()) return;
        ItemStack it = inv.getItem(slot);
        if (!(it.getItem() instanceof GunPartItem pi)) return;
        GunPart part = pi.part;
        if (!GunParts.supported(gun).contains(part) || GunParts.has(gun, part)) return;
        it.shrink(1);
        if (part.slot == GunPart.Slot.MUZZLE && GunItem.silencerTier(gun) > 0 && !gun.is(ModItems.VSS.get())) {   // 총구는 하나: 소음기를 빼고 보정기
            int st = GunItem.silencerTier(gun);
            gun.remove(ModComponents.SILENCED.get());
            gun.set(ModComponents.SILENCER_TIER.get(), 0);
            give(p, new ItemStack(st == 2 ? ModItems.SILENCER_ADVANCED.get() : ModItems.SILENCER.get()));
        }
        GunPart old = GunParts.install(gun, part);
        if (old != null) give(p, new ItemStack(GunParts.item(old)));
        trimAmmo(p, gun);
        attaches++;
        click(p, true);
    }

    private static void detachPart(ServerPlayer p, ItemStack gun, int slotOrdinal) {
        if (slotOrdinal < 0 || slotOrdinal >= GunPart.Slot.values().length) return;
        GunPart removed = GunParts.remove(gun, GunPart.Slot.values()[slotOrdinal]);
        if (removed == null) return;
        give(p, new ItemStack(GunParts.item(removed)));
        trimAmmo(p, gun);
        detaches++;
        click(p, false);
    }

    private static void attachSilencer(ServerPlayer p, ItemStack gun, int slot) {
        var inv = p.getInventory();
        if (slot < 0 || slot >= inv.getContainerSize() || !GunItem.canTakeSilencer(gun)) return;
        ItemStack it = inv.getItem(slot);
        int tier = it.is(ModItems.SILENCER_ADVANCED.get()) ? 2 : it.is(ModItems.SILENCER.get()) ? 1 : 0;
        if (tier == 0 || GunItem.silencerTier(gun) == tier) return;
        it.shrink(1);
        GunPart comp = GunParts.remove(gun, GunPart.Slot.MUZZLE);   // 총구는 하나: 보정기를 빼고 소음기
        if (comp != null) give(p, new ItemStack(GunParts.item(comp)));
        int old = GunItem.silencerTier(gun);
        gun.remove(ModComponents.SILENCED.get());
        gun.set(ModComponents.SILENCER_TIER.get(), tier);
        if (old > 0) give(p, new ItemStack(old == 2 ? ModItems.SILENCER_ADVANCED.get() : ModItems.SILENCER.get()));
        attaches++;
        click(p, true);
    }

    private static void detachSilencer(ServerPlayer p, ItemStack gun) {
        int old = GunItem.silencerTier(gun);
        if (old == 0 || gun.is(ModItems.VSS.get())) return;
        gun.remove(ModComponents.SILENCED.get());
        gun.set(ModComponents.SILENCER_TIER.get(), 0);
        give(p, new ItemStack(old == 2 ? ModItems.SILENCER_ADVANCED.get() : ModItems.SILENCER.get()));
        detaches++;
        click(p, false);
    }

    /** 확장 탄창을 떼서 탄창이 작아지면 넘치는 탄은 가방으로 돌려줌 */
    private static void trimAmmo(ServerPlayer p, ItemStack gun) {
        GunItem g = (GunItem) gun.getItem();
        int over = GunItem.ammo(gun) - g.magazine(gun);
        if (over <= 0) return;
        GunItem.setAmmo(gun, g.magazine(gun));
        give(p, new ItemStack(g.stats().ammo().get(), over));
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }
}
