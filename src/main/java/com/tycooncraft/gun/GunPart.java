package com.tycooncraft.gun;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** 총기 파츠: 예전 총 인챈트를 대신한다. 부위(슬롯)마다 하나만 달 수 있다 */
public enum GunPart {
    HEAVY_BARREL("heavy_barrel", Slot.BARREL, true),
    RED_DOT("red_dot", Slot.OPTIC, true),
    SCOPE("scope", Slot.OPTIC, true),
    VERTICAL_GRIP("vertical_grip", Slot.UNDER, true),
    EXTENDED_MAG("extended_mag", Slot.MAG, true),
    MAG_COUPLER("mag_coupler", Slot.MAG, true),
    RAPID_TRIGGER("rapid_trigger", Slot.TRIGGER, true),
    AP_ROUNDS("ap_rounds", Slot.AMMO, false),
    INCENDIARY_ROUNDS("incendiary_rounds", Slot.AMMO, false),
    BRASS_CATCHER("brass_catcher", Slot.SIDE, true),
    // v0.43.19: 새 파츠 (총 인챈트 삭제를 대신)
    COMPENSATOR("compensator", Slot.MUZZLE, true),
    HOLO_SIGHT("holo_sight", Slot.OPTIC, true),
    LASER_SIGHT("laser_sight", Slot.RAIL, true),
    ANGLED_GRIP("angled_grip", Slot.UNDER, true),
    DRUM_MAG("drum_mag", Slot.MAG, true),
    HOLLOW_POINT("hollow_point", Slot.AMMO, false);

    /** MUZZLE 은 소음기와 같은 자리 (같이 못 닮), RAIL 은 옆 레일 */
    public enum Slot { BARREL, OPTIC, UNDER, MAG, TRIGGER, AMMO, SIDE, MUZZLE, RAIL }

    public final String id;
    public final Slot slot;
    /** 총에 모양이 보이는 부품 */
    public final boolean visual;

    GunPart(String id, Slot slot, boolean visual) {
        this.id = id;
        this.slot = slot;
        this.visual = visual;
    }

    public static GunPart byId(String id) {
        for (GunPart p : values()) if (p.id.equals(id)) return p;
        return null;
    }

    /** 총마다 달 수 있는 파츠 (모델·현실성 기준) */
    public static final Map<String, Set<GunPart>> SUPPORT = Map.ofEntries(
            Map.entry("lmg", EnumSet.of(AP_ROUNDS, INCENDIARY_ROUNDS, HOLLOW_POINT)),
            Map.entry("minigun", EnumSet.of(AP_ROUNDS, INCENDIARY_ROUNDS, HOLLOW_POINT)),
            Map.entry("dmr", EnumSet.of(AP_ROUNDS, INCENDIARY_ROUNDS, HOLLOW_POINT)),
            Map.entry("pistol", EnumSet.of(RED_DOT, EXTENDED_MAG, RAPID_TRIGGER, AP_ROUNDS, INCENDIARY_ROUNDS, COMPENSATOR, LASER_SIGHT, HOLLOW_POINT)),
            Map.entry("smg", EnumSet.of(HEAVY_BARREL, RED_DOT, VERTICAL_GRIP, EXTENDED_MAG, MAG_COUPLER, RAPID_TRIGGER, AP_ROUNDS, INCENDIARY_ROUNDS, BRASS_CATCHER,
                    COMPENSATOR, HOLO_SIGHT, LASER_SIGHT, ANGLED_GRIP, DRUM_MAG, HOLLOW_POINT)),
            Map.entry("rifle", EnumSet.allOf(GunPart.class)),
            Map.entry("shotgun", EnumSet.of(HEAVY_BARREL, RED_DOT, VERTICAL_GRIP, EXTENDED_MAG, RAPID_TRIGGER, AP_ROUNDS, INCENDIARY_ROUNDS,
                    COMPENSATOR, HOLO_SIGHT, LASER_SIGHT, ANGLED_GRIP, HOLLOW_POINT)),
            Map.entry("sniper", EnumSet.of(HEAVY_BARREL, VERTICAL_GRIP, EXTENDED_MAG, RAPID_TRIGGER, AP_ROUNDS, INCENDIARY_ROUNDS, BRASS_CATCHER, ANGLED_GRIP, HOLLOW_POINT)),
            Map.entry("vss", EnumSet.of(EXTENDED_MAG, MAG_COUPLER, RAPID_TRIGGER, AP_ROUNDS, INCENDIARY_ROUNDS, BRASS_CATCHER, HOLLOW_POINT)),
            Map.entry("judge", EnumSet.of(RAPID_TRIGGER, AP_ROUNDS, INCENDIARY_ROUNDS, HOLLOW_POINT)),
            Map.entry("dual_pistols", EnumSet.of(RAPID_TRIGGER, AP_ROUNDS, INCENDIARY_ROUNDS, HOLLOW_POINT)));
}
