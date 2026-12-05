package com.tycooncraft.devtest;

import com.tycooncraft.gun.GunEvents;
import com.tycooncraft.gun.GunEnchants;
import com.tycooncraft.gun.GunItem;
import com.tycooncraft.gun.GunPart;
import com.tycooncraft.gun.GunParts;
import com.tycooncraft.registry.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.List;

/** v0.17: 총기 파츠 — 수치, 제작대 장착/떼기, 인챈트 → 파츠 자동 변환 */
public final class GunPartTest {
    static void tick(ServerLevel level, int t) {
        if (t != 2300) return;
        GunItem rifle = (GunItem) ModItems.RIFLE.get();
        ItemStack g = new ItemStack(rifle);
        String before = String.format("mag=%d dmg=%.1f reload=%d delay=%d scoped=%s", rifle.magazine(g), rifle.damage(g), rifle.reloadTicks(g), rifle.fireDelay(g), rifle.isScoped(g));
        for (GunPart p : List.of(GunPart.HEAVY_BARREL, GunPart.SCOPE, GunPart.EXTENDED_MAG, GunPart.RAPID_TRIGGER, GunPart.VERTICAL_GRIP)) GunParts.install(g, p);
        String after = String.format("mag=%d dmg=%.1f reload=%d delay=%d scoped=%s spread=%.2f recoil=%.2f", rifle.magazine(g), rifle.damage(g), rifle.reloadTicks(g), rifle.fireDelay(g),
                rifle.isScoped(g), GunParts.spreadMult(g), GunParts.recoilMult(g));
        GunPart swapped = GunParts.install(g, GunPart.MAG_COUPLER);    // 같은 탄창 부위 → 확장 탄창이 빠져야 함
        System.out.println("[AUTOTEST] v17 parts before{" + before + "} after{" + after + "} swappedOut=" + swapped + " installed=" + GunParts.installed(g));

        // 제작대
        var rm = level.getRecipeManager();
        ItemStack pistol = new ItemStack(ModItems.PISTOL.get());
        ItemStack dot = new ItemStack(ModItems.GUN_PART_ITEMS.get(GunPart.RED_DOT).get());
        CraftingInput in = CraftingInput.of(2, 1, List.of(pistol, dot));
        var r = rm.getRecipeFor(RecipeType.CRAFTING, in, level);
        ItemStack out = r.map(h -> h.value().assemble(in, level.registryAccess())).orElse(ItemStack.EMPTY);
        boolean attached = GunParts.has(out, GunPart.RED_DOT);
        CraftingInput in2 = CraftingInput.of(1, 1, List.of(out));
        var r2 = rm.getRecipeFor(RecipeType.CRAFTING, in2, level);
        ItemStack out2 = r2.map(h -> h.value().assemble(in2, level.registryAccess())).orElse(ItemStack.EMPTY);
        NonNullList<ItemStack> rem = r2.map(h -> h.value().getRemainingItems(in2)).orElse(NonNullList.create());
        boolean detached = !out2.isEmpty() && !GunParts.has(out2, GunPart.RED_DOT) && !rem.isEmpty() && rem.get(0).is(ModItems.GUN_PART_ITEMS.get(GunPart.RED_DOT).get());
        // 맞지 않는 파츠(권총 + 조준경) 거부
        CraftingInput bad = CraftingInput.of(2, 1, List.of(new ItemStack(ModItems.PISTOL.get()), new ItemStack(ModItems.GUN_PART_ITEMS.get(GunPart.SCOPE).get())));
        boolean refused = rm.getRecipeFor(RecipeType.CRAFTING, bad, level).isEmpty();
        System.out.println("[AUTOTEST] v17 crafting attached=" + attached + " detached=" + detached + " pistolScopeRefused=" + refused);

        // 인챈트 → 파츠
        var reg = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemStack old = new ItemStack(rifle);
        old.enchant(reg.getHolderOrThrow(GunEnchants.FIREPOWER), 3);
        old.enchant(reg.getHolderOrThrow(GunEnchants.EXTENDED_MAG), 2);
        old.enchant(reg.getHolderOrThrow(GunEnchants.QUICK_RELOAD), 1);
        var fp = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        fp.getInventory().clearContent();
        GunEvents.migrate(fp, old);
        int extra = 0;
        for (int i = 0; i < fp.getInventory().getContainerSize(); i++) if (fp.getInventory().getItem(i).getItem() instanceof com.tycooncraft.gun.GunPartItem) extra++;
        System.out.println("[AUTOTEST] v17 migrate installed=" + GunParts.installed(old) + " enchantsLeft=" + old.getEnchantments().size() + " extraPartsInBag=" + extra);

        // v0.43.19: 총 인챈트 삭제 + 새 파츠
        ItemStack van = new ItemStack(rifle);
        van.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 3);
        GunEvents.migrate(fp, van);
        var unb = reg.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING);
        var table = net.minecraft.world.item.enchantment.EnchantmentHelper.selectEnchantment(level.random, new ItemStack(rifle), 30,
                reg.getTag(net.minecraft.tags.EnchantmentTags.IN_ENCHANTING_TABLE).map(h -> h.stream()).orElseThrow());
        System.out.println("[AUTOTEST] v4319 noEnchant vanillaLeft=" + van.getEnchantments().size() + " enchantable=" + new ItemStack(rifle).isEnchantable()
                + " value=" + rifle.getEnchantmentValue() + " supportsUnbreaking=" + new ItemStack(rifle).supportsEnchantment(unb) + " tableRoll=" + table.size()
                + " firepowerLevelWithEnchant=" + GunEnchants.level(old, GunEnchants.FIREPOWER));
        GunItem smg = (GunItem) ModItems.SMG.get();
        ItemStack s0 = new ItemStack(smg), s1 = new ItemStack(smg);
        GunParts.install(s1, GunPart.DRUM_MAG);
        GunParts.install(s1, GunPart.ANGLED_GRIP);
        GunParts.install(s1, GunPart.COMPENSATOR);
        GunParts.install(s1, GunPart.HOLO_SIGHT);
        GunParts.install(s1, GunPart.LASER_SIGHT);
        System.out.println(String.format("[AUTOTEST] v4319 newParts smg mag %d→%d reload %d→%d spread=%.3f recoil=%.3f hip=%.2f installed=%s",
                smg.magazine(s0), smg.magazine(s1), smg.reloadTicks(s0), smg.reloadTicks(s1), GunParts.spreadMult(s1), GunParts.recoilMult(s1), GunParts.hipMult(s1), GunParts.installed(s1)));
        // 소음기 ↔ 보정기 (같은 총구): 소음기 레시피 거부
        ItemStack comp = new ItemStack(rifle);
        GunParts.install(comp, GunPart.COMPENSATOR);
        CraftingInput silIn = CraftingInput.of(2, 1, List.of(comp, new ItemStack(ModItems.SILENCER.get())));
        boolean silRefused = rm.getRecipeFor(RecipeType.CRAFTING, silIn, level).isEmpty();
        ItemStack sil = new ItemStack(rifle);
        sil.set(com.tycooncraft.registry.ModComponents.SILENCER_TIER.get(), 1);
        CraftingInput compIn = CraftingInput.of(2, 1, List.of(sil, new ItemStack(ModItems.GUN_PART_ITEMS.get(GunPart.COMPENSATOR).get())));
        boolean compRefused = rm.getRecipeFor(RecipeType.CRAFTING, compIn, level).isEmpty();
        // 할로포인트: 맨몸 좀비 vs 갑옷 좀비
        float[] hp = new float[2];
        for (int k = 0; k < 2; k++) {
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            z.moveTo(fp.getX() + 3, fp.getY(), fp.getZ() + 40 + k * 4, 0, 0);
            if (k == 1) {
                z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(6);   // 철 흉갑만큼 (장비 반영은 다음 틱이라 직접)
            }
            level.addFreshEntity(z);
            float h0 = z.getHealth();
            com.tycooncraft.gun.Ballistics.nextHollow = true;
            com.tycooncraft.gun.Ballistics.shoot(level, null, z.position().add(0, 1, -3), new net.minecraft.world.phys.Vec3(0, 0, 1), 10, 5f, 0, 1.5f, false, false,
                    level.damageSources().generic(), e -> e == z);
            hp[k] = h0 - z.getHealth();
            z.discard();
        }
        System.out.println(String.format("[AUTOTEST] v4319 muzzle silencerRefusedWithComp=%s compRefusedWithSilencer=%s hollow bare=%.2f armored=%.2f (총알 5)",
                silRefused, compRefused, hp[0], hp[1]));
    }

    private GunPartTest() {}
}
