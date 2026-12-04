package com.tycooncraft.blackmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * v0.43.15 언더시티 지도: 미로 설계도를 그대로 그린 잠긴 지도 (4칸 = 1픽셀, 가운데가 암시장).
 * 길은 밝게, 벽은 검게, 암시장 골목은 금색, 갱단 기지는 빨강, 폐허 광장은 갈색, 낙하 지점(출구 맨홀)은 하늘색.
 * 플레이어 위치 표시는 일반 지도처럼 따라다님. 모든 플레이어가 같은 지도 번호를 씀.
 */
public final class UndercityMap {
    /** 미로 설계가 바뀌면 올림 → 지도를 새로 그림 */
    public static final int MAP_VERSION = 1;
    public static int given;

    static byte c(MapColor col, MapColor.Brightness b) {
        return col.getPackedId(b);
    }

    public static MapId mapId(ServerLevel bm) {
        BlackMarketHub.Data d = BlackMarketHub.Data.get(bm);
        if (d.mapVer == MAP_VERSION && d.mapId >= 0 && bm.getMapData(new MapId(d.mapId)) != null) return new MapId(d.mapId);
        MapId id = bm.getFreeMapId();
        bm.setMapData(id, draw(bm.dimension()));
        d.mapId = id.id();
        d.mapVer = MAP_VERSION;
        d.setDirty();
        return id;
    }

    static MapItemSavedData draw(ResourceKey<Level> dim) {
        MapItemSavedData m;
        try {   // 가운데(0,0) 맞춤 지도는 createFresh로 못 만들어서 생성자를 직접 씀
            var ctor = MapItemSavedData.class.getDeclaredConstructor(int.class, int.class, byte.class, boolean.class, boolean.class, boolean.class, ResourceKey.class);
            ctor.setAccessible(true);
            m = ctor.newInstance(0, 0, (byte) 2, true, false, true, dim);
        } catch (ReflectiveOperationException e) {
            m = MapItemSavedData.createFresh(0, 0, (byte) 2, true, false, dim).locked();
        }
        Undercity.Plan p = Undercity.plan();
        byte rock = c(MapColor.COLOR_BLACK, MapColor.Brightness.LOW), out = c(MapColor.COLOR_BLACK, MapColor.Brightness.LOWEST),
                street = c(MapColor.STONE, MapColor.Brightness.HIGH), hub = c(MapColor.GOLD, MapColor.Brightness.HIGH),
                gang = c(MapColor.COLOR_RED, MapColor.Brightness.NORMAL), gangVar = c(MapColor.CRIMSON_NYLIUM, MapColor.Brightness.HIGH),
                ruin = c(MapColor.DIRT, MapColor.Brightness.NORMAL), drop = c(MapColor.DIAMOND, MapColor.Brightness.HIGH);
        for (int px = 0; px < 128; px++)
            for (int pz = 0; pz < 128; pz++) {
                int x0 = -256 + px * 4, z0 = -256 + pz * 4;
                if (x0 + 3 <= -Undercity.HALF || x0 >= Undercity.HALF || z0 + 3 <= -Undercity.HALF || z0 >= Undercity.HALF) {
                    m.setColor(px, pz, out);
                    continue;
                }
                int open = 0;
                for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++) if (Undercity.open(p, x0 + dx, z0 + dz)) open++;
                byte col = rock;
                if (open >= 6) {
                    int cx = x0 + 2, cz = z0 + 2;
                    col = street;
                    if (Undercity.plaza(cx, cz)) col = hub;
                    else for (int[] rm : p.rooms)
                        if (cx >= rm[0] && cx <= rm[2] && cz >= rm[1] && cz <= rm[3]) col = rm[4] == 0 ? ruin : rm[4] == 2 ? gangVar : gang;
                }
                m.setColor(px, pz, col);
            }
        for (int[] dn : p.dropNodes) {   // 낙하 지점 = 출구 맨홀
            int px = (Undercity.nv(dn[0]) + 256) / 4, pz = (Undercity.nv(dn[1]) + 256) / 4;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++)
                if (px + a >= 0 && px + a < 128 && pz + b >= 0 && pz + b < 128) m.setColor(px + a, pz + b, drop);
        }
        m.setDirty();
        return m;
    }

    public static boolean has(ServerPlayer sp, MapId id) {
        for (ItemStack s : sp.getInventory().items) if (s.is(Items.FILLED_MAP) && id.equals(s.get(DataComponents.MAP_ID))) return true;
        return id.equals(sp.getOffhandItem().get(DataComponents.MAP_ID));
    }

    /** 입장할 때 지도가 없으면 하나 줌 */
    public static void give(ServerPlayer sp, ServerLevel bm) {
        MapId id = mapId(bm);
        if (has(sp, id)) return;
        ItemStack s = new ItemStack(Items.FILLED_MAP);
        s.set(DataComponents.MAP_ID, id);
        s.set(DataComponents.ITEM_NAME, Component.translatable("item.tycooncraft.undercity_map"));
        s.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(java.util.List.of(
                Component.translatable("tooltip.tycooncraft.undercity_map").withStyle(ChatFormatting.GRAY),
                Component.translatable("tooltip.tycooncraft.undercity_map2").withStyle(ChatFormatting.GRAY))));
        if (!sp.getInventory().add(s)) sp.drop(s, false);
        given++;
    }

    private UndercityMap() {}
}
