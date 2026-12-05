package com.tycooncraft.mob.carrier;

import com.tycooncraft.TycoonCraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * v0.43.11: 서버 전체에서 플레이어가 잡은 정찰 디스트로이어 수.
 * 누군가 합쳐서 12마리를 잡으면 그때부터 플라잉 디스트로이어가 나타난다 (모두에게 알림).
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public class DestroyerProgress extends SavedData {
    public static final int UNLOCK = 12;
    /** v0.43.25: 디스트로이어(골렘) 자연 스폰은 정찰 디스트로이어를 서버 합계 5마리 잡은 뒤부터 */
    public static final int GOLEM_UNLOCK = 5;
    public int scoutKills;

    public static DestroyerProgress get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(DestroyerProgress::new, DestroyerProgress::load), "tycooncraft_destroyer_progress");
    }

    public static boolean unlocked(MinecraftServer s) {
        return get(s).scoutKills >= UNLOCK;
    }

    public static boolean golemUnlocked(MinecraftServer s) {
        return s != null && get(s).scoutKills >= GOLEM_UNLOCK;
    }

    static DestroyerProgress load(CompoundTag t, HolderLookup.Provider p) {
        DestroyerProgress d = new DestroyerProgress();
        d.scoutKills = t.getInt("ScoutKills");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        t.putInt("ScoutKills", scoutKills);
        return t;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ScoutDestroyer) || e.getEntity().level().isClientSide) return;
        Player killer = e.getSource().getEntity() instanceof Player pl ? pl : null;
        if (killer == null && e.getEntity().getKillCredit() instanceof Player pl) killer = pl;
        if (killer == null || killer.getServer() == null) return;
        DestroyerProgress d = get(killer.getServer());
        d.scoutKills++;
        d.setDirty();
        if (d.scoutKills == UNLOCK)
            killer.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.tycooncraft.carrier.unlocked").withStyle(net.minecraft.ChatFormatting.DARK_RED), false);
    }
}
