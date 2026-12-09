package com.tycooncraft.registry;

import com.mojang.serialization.Codec;
import com.tycooncraft.TycoonCraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 아이템에 붙는 데이터 (총의 탄창 잔탄 수, 소음기) */
public final class ModComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, TycoonCraft.MODID);

    /** v0.43.66 지갑 안의 현금 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> WALLET_MONEY =
            COMPONENTS.register("wallet_money", () -> DataComponentType.<Long>builder()
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG)
                    .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> AMMO =
            COMPONENTS.register("ammo", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** v0.43.50 총 도색 (desert, woodland, arctic, crimson, gold, carbon) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> GUN_SKIN =
            COMPONENTS.register("gun_skin", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                    .build());

    /** 총기 파츠 (슬롯 → 파츠 id) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.nbt.CompoundTag>> GUN_PARTS =
            COMPONENTS.register("gun_parts", () -> DataComponentType.<net.minecraft.nbt.CompoundTag>builder()
                    .persistent(net.minecraft.nbt.CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG)
                    .build());

    /** 소음기 장착 여부 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SILENCED =
            COMPONENTS.register("silenced", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    /** 소음기 등급 (0 없음, 1 소음기, 2 상위 소음기) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SILENCER_TIER =
            COMPONENTS.register("silencer_tier", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** 사격 모드 (VSS: 0 단발·조준, 1 연사) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> FIRE_MODE =
            COMPONENTS.register("fire_mode", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** v0.42 미사일 불발탄 여부 (제작할 때 정해짐) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> MISSILE_DUD =
            COMPONENTS.register("missile_dud", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    private ModComponents() {}
}
