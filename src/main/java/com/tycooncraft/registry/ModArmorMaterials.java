package com.tycooncraft.registry;

import com.tycooncraft.TycoonCraft;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/** 전술 방탄 장비 3등급 + 낙하산 (낙하산은 방어력 없음, 다리 칸에 메는 배낭) */
public final class ModArmorMaterials {
    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, TycoonCraft.MODID);

    // v0.31.1 방어력(세트 합): 1단계 15 · 2단계 18 · 3단계 20 · 저거넛 24 (+보호 인챈트 레벨당 방어력 1 → 보호 IV 풀세트면 40) (총알 피해 감소는 별도로 그대로)
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TACTICAL_LIGHT = tactical("tactical_light", 3, 8, 6, 3, 1.5f, 0f)   /* v0.43.44·45 상향 */;
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TACTICAL_MEDIUM = tactical("tactical_medium", 4, 9, 7, 3, 2f, 0.03f);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> TACTICAL_HEAVY = tactical("tactical_heavy", 4, 10, 8, 4, 3f, 0.06f);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PARACHUTE = MATERIALS.register("parachute", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                for (ArmorItem.Type t : ArmorItem.Type.values()) m.put(t, 0);
            }), 1, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY,
            List.of(new ArmorMaterial.Layer(TycoonCraft.id("parachute"))), 0f, 0f));

    /** 중장갑(저거넛) 세트: 4부위 모두 방어력 */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> JUGGERNAUT = MATERIALS.register("juggernaut", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.HELMET, 6);   // v0.43.44: 4/9/7/4 → 5/10/8/4, v0.43.45: 6/11/9/5, 방어 강도 3.5 → 4 → 4.5
                m.put(ArmorItem.Type.CHESTPLATE, 11);
                m.put(ArmorItem.Type.LEGGINGS, 9);
                m.put(ArmorItem.Type.BOOTS, 5);
                m.put(ArmorItem.Type.BODY, 0);
            }), 12, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(ModItems.STEEL_PLATE.get()),
            List.of(new ArmorMaterial.Layer(TycoonCraft.id("juggernaut"))), 4.5f, 0.12f));

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> tactical(String name, int helmet, int chest, int legs, int boots, float toughness, float kb) {
        return MATERIALS.register(name, () -> new ArmorMaterial(
                Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                    m.put(ArmorItem.Type.HELMET, helmet);
                    m.put(ArmorItem.Type.CHESTPLATE, chest);
                    m.put(ArmorItem.Type.LEGGINGS, legs);
                    m.put(ArmorItem.Type.BOOTS, boots);
                    m.put(ArmorItem.Type.BODY, 0);
                }), 10, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(ModItems.STEEL_PLATE.get()),
                List.of(new ArmorMaterial.Layer(TycoonCraft.id(name))), toughness, kb));
    }

    private ModArmorMaterials() {}
}
