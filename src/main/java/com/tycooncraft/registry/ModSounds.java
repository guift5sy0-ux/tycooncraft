package com.tycooncraft.registry;

import com.tycooncraft.TycoonCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 총·탈것 효과음 (assets/tycooncraft/sounds.json, 직접 합성한 ogg) */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, TycoonCraft.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> PISTOL_FIRE = sound("gun.pistol.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHECKPOINT_ALARM = sound("block.checkpoint.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHECKPOINT_CLEAR = sound("block.checkpoint.clear");
    public static final DeferredHolder<SoundEvent, SoundEvent> BULLET_WHIZ = sound("gun.bullet.whiz");
    public static final DeferredHolder<SoundEvent, SoundEvent> BULLET_IMPACT_STONE = sound("gun.bullet.impact_stone");
    public static final DeferredHolder<SoundEvent, SoundEvent> BULLET_IMPACT_DIRT = sound("gun.bullet.impact_dirt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BULLET_IMPACT_METAL = sound("gun.bullet.impact_metal");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMP_CHARGE = sound("machine.emp.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> EMP_BLAST = sound("machine.emp.blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> PISTOL_RELOAD = sound("gun.pistol.reload");
    public static final DeferredHolder<SoundEvent, SoundEvent> SMG_FIRE = sound("gun.smg.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> SMG_RELOAD = sound("gun.smg.reload");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFLE_FIRE = sound("gun.rifle.fire");
    // v0.43 새 총
    public static final DeferredHolder<SoundEvent, SoundEvent> LMG_FIRE = sound("gun.lmg.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINIGUN_FIRE = sound("gun.minigun.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINIGUN_SPINUP = sound("gun.minigun.spinup");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINIGUN_SPINDOWN = sound("gun.minigun.spindown");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINIGUN_LOOP = sound("gun.minigun.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> DMR_FIRE = sound("gun.dmr.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAME_LOOP = sound("gun.flame.loop");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAME_IGNITE = sound("gun.flame.ignite");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAME_END = sound("gun.flame.end");
    // v0.43.48 의료품
    public static final DeferredHolder<SoundEvent, SoundEvent> MED_BANDAGE = sound("med.bandage");
    public static final DeferredHolder<SoundEvent, SoundEvent> MED_KIT = sound("med.medkit");
    public static final DeferredHolder<SoundEvent, SoundEvent> MED_PILLS = sound("med.pills");
    public static final DeferredHolder<SoundEvent, SoundEvent> MED_SPLINT = sound("med.splint");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPRAY = sound("gear.spray");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPRAY_DONE = sound("gear.spray_done");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAINSAW_START = sound("chainsaw.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAINSAW_RUN = sound("chainsaw.run");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAINSAW_STOP = sound("chainsaw.stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHAINSAW_CUT = sound("chainsaw.cut");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFLE_RELOAD = sound("gun.rifle.reload");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOTGUN_FIRE = sound("gun.shotgun.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOTGUN_RELOAD = sound("gun.shotgun.reload");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNIPER_FIRE = sound("gun.sniper.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNIPER_RELOAD = sound("gun.sniper.reload");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRY_FIRE = sound("gun.dry_fire");

    // v0.32: 총 동작 소리 (애니메이션에 맞춰 클라이언트가 재생) · 탄피 · 원거리 총성
    public static final DeferredHolder<SoundEvent, SoundEvent> RT20_FIRE = sound("gun.rt20.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> PISTOL_FAR = sound("gun.pistol.far");
    public static final DeferredHolder<SoundEvent, SoundEvent> SMG_FAR = sound("gun.smg.far");
    public static final DeferredHolder<SoundEvent, SoundEvent> RIFLE_FAR = sound("gun.rifle.far");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOTGUN_FAR = sound("gun.shotgun.far");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNIPER_FAR = sound("gun.sniper.far");
    public static final DeferredHolder<SoundEvent, SoundEvent> RT20_FAR = sound("gun.rt20.far");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAG_OUT = sound("gun.mag_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAG_IN = sound("gun.mag_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAG_DROP = sound("gun.mag_drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDE_RELEASE = sound("gun.slide_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDE_BACK = sound("gun.slide_back");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARGE_BACK = sound("gun.charge_back");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHARGE_RELEASE = sound("gun.charge_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> HK_SLAP = sound("gun.hk_slap");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOLT_UP = sound("gun.bolt_up");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOLT_BACK = sound("gun.bolt_back");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOLT_FWD = sound("gun.bolt_fwd");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOLT_DOWN = sound("gun.bolt_down");
    public static final DeferredHolder<SoundEvent, SoundEvent> PUMP_BACK = sound("gun.pump_back");
    public static final DeferredHolder<SoundEvent, SoundEvent> PUMP_FWD = sound("gun.pump_fwd");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHELL_INSERT = sound("gun.shell_insert");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROUND_INSERT = sound("gun.round_insert");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_LOAD = sound("gun.rocket_load");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_LOCK = sound("gun.rocket_lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUN_EQUIP = sound("gun.equip");
    public static final DeferredHolder<SoundEvent, SoundEvent> GUN_GRAB = sound("gun.grab");
    public static final DeferredHolder<SoundEvent, SoundEvent> CASING_BRASS = sound("gun.casing.brass");
    public static final DeferredHolder<SoundEvent, SoundEvent> CASING_BIG = sound("gun.casing.big");
    public static final DeferredHolder<SoundEvent, SoundEvent> CASING_SHOTGUN = sound("gun.casing.shotgun");

    // 탈것
    public static final DeferredHolder<SoundEvent, SoundEvent> CAR_ENGINE = sound("vehicle.car.engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> CAR_HORN = sound("vehicle.car.horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> ENGINE_START = sound("vehicle.engine_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELL_BIKE_ENGINE = sound("vehicle.hell_bike.engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELL_BIKE_START = sound("vehicle.hell_bike.start");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELL_BIKE_REV = sound("vehicle.hell_bike.rev");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELI_ROTOR = sound("vehicle.heli.rotor");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRAIN_ENGINE = sound("vehicle.train.engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRAIN_HORN = sound("vehicle.train.horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> SILENCED_FIRE = sound("gun.silenced.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE_BUZZ = sound("vehicle.drone.buzz");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE_ARM = sound("vehicle.drone.arm");
    public static final DeferredHolder<SoundEvent, SoundEvent> RPG_FIRE = sound("gun.rpg.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINIGUN_SPIN = sound("mob.destroyer.minigun_spin");
    public static final DeferredHolder<SoundEvent, SoundEvent> SERVO = sound("mob.destroyer.servo");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUDGE_FIRE = sound("gun.judge.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRENADE_EXPLODE = sound("gun.grenade.explode");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRENADE_PIN = sound("gun.grenade.pin");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLASHBANG = sound("gun.grenade.flash");
    public static final DeferredHolder<SoundEvent, SoundEvent> TINNITUS = sound("gun.grenade.tinnitus");
    public static final DeferredHolder<SoundEvent, SoundEvent> SMOKE_HISS = sound("gun.grenade.smoke");
    public static final DeferredHolder<SoundEvent, SoundEvent> MINER_DRILL = sound("vehicle.miner.drill");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIDER_WEB = sound("mob.queen_spider.web");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIDER_VENOM = sound("mob.queen_spider.venom");
    public static final DeferredHolder<SoundEvent, SoundEvent> TANK_FIRE = sound("vehicle.tank.fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> JET_ENGINE = sound("vehicle.jet.engine");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(TycoonCraft.id(name)));
    }

    private ModSounds() {}
}
