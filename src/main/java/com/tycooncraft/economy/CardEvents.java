package com.tycooncraft.economy;

import com.tycooncraft.TycoonCraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** v0.43.67 죽을 때 은행 카드는 1% 확률로만 떨어지고, 나머지는 부활할 때 그대로 돌려받는다 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class CardEvents {
    public static final float DROP_CHANCE = 0.01f;
    public static final Map<UUID, List<ItemStack>> KEPT = new HashMap<>();
    public static int KEPT_COUNT, DROPPED_COUNT;

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        List<ItemStack> keep = new ArrayList<>();
        int before = DROPPED_COUNT;
        e.getDrops().removeIf((ItemEntity ie) -> {
            if (!(ie.getItem().getItem() instanceof BankCardItem)) return false;
            if (sp.getRandom().nextFloat() < DROP_CHANCE) {
                DROPPED_COUNT++;
                return false;
            }
            keep.add(ie.getItem().copy());
            KEPT_COUNT++;
            return true;
        });
        if (DROPPED_COUNT > before)   // 여러 장 떨어져도 안내는 한 번
            sp.sendSystemMessage(Component.translatable("message.tycooncraft.card.dropped").withStyle(ChatFormatting.RED));
        if (!keep.isEmpty()) KEPT.computeIfAbsent(sp.getUUID(), k -> new ArrayList<>()).addAll(keep);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone e) {
        if (!e.isWasDeath() || !(e.getEntity() instanceof ServerPlayer sp)) return;
        List<ItemStack> keep = KEPT.remove(sp.getUUID());
        if (keep != null) for (ItemStack s : keep) Coins.giveStack(sp, s);
    }

    private CardEvents() {}
}
