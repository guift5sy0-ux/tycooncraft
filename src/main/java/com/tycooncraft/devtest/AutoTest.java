package com.tycooncraft.devtest;

import com.tycooncraft.gun.GunEnchants;
import com.tycooncraft.gun.GunItem;
import com.tycooncraft.registry.ModComponents;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModBlocks;
import com.tycooncraft.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import com.tycooncraft.vehicle.CarEntity;
import com.tycooncraft.vehicle.HelicopterEntity;
import com.tycooncraft.vehicle.LocomotiveEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 개발용 자동 시험 (-Dtycooncraft.autotest=true 일 때만 등록됨, 일반 플레이에는 영향 없음).
 * 서버 쪽: 탈것을 꺼내 놓고 정해진 시간에 시점 이동·탑승을 바꾼다. 클라이언트 쪽 {@code AutoTestClient}가 스크린샷을 찍는다.
 */
public final class AutoTest {
    public static final boolean ENABLED = Boolean.getBoolean("tycooncraft.autotest");

    private static ServerPlayer player;
    private static int t = -1;
    private static int gy;
    static com.tycooncraft.miner.AutoMinerEntity miner;
    static net.minecraft.world.entity.item.ItemEntity beltItem;
    static double beltMaxY;

    // v0.43.38 검문대: 총 든 좀비 → 경보·레드스톤 / 셜커 상자 속 총 → 통과 / 꾸러미 속 탄약 → 경보 / 3초 뒤 꺼짐
    static void checkpointTest(ServerLevel level, int t) {
        BlockPos p = new BlockPos(-22, gy, 34);
        var cb = (com.tycooncraft.block.CheckpointBlock) com.tycooncraft.registry.ModBlocks.CHECKPOINT.get();
        if (t == 120) {
            for (int dx = -2; dx <= 2; dx++) for (int dy = 0; dy <= 3; dy++) for (int dz = -3; dz <= 3; dz++)
                level.setBlockAndUpdate(p.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            com.tycooncraft.block.CheckpointBlock.placeAll(level, p, net.minecraft.core.Direction.SOUTH);
            int parts = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 2; dy++) if (level.getBlockState(p.offset(dx, dy, 0)).is(cb)) parts++;
            // v0.43.86 사람 크기 (0.6 × 1.8) 가 통로를 막힘 없이 걸어서 지나가는지 (move = 실제 충돌 계산)
            var w = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            w.moveTo(p.getX() + 0.5, p.getY(), p.getZ() - 2.0, 0, 0);
            w.setNoAi(true);
            level.addFreshEntity(w);
            double z0 = w.getZ();
            for (int i = 0; i < 20; i++) w.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0, 0, 0.25));
            boolean free = level.noCollision(null, new net.minecraft.world.phys.AABB(p.getX() + 0.2, p.getY() + 0.01, p.getZ() + 0.2, p.getX() + 0.8, p.getY() + 1.81, p.getZ() + 0.8));
            boolean postBlocks = !level.noCollision(null, new net.minecraft.world.phys.AABB(p.getX() + 1.2, p.getY() + 0.5, p.getZ() + 0.2, p.getX() + 1.8, p.getY() + 1.5, p.getZ() + 0.8));
            System.out.printf("[AUTOTEST] v4386 checkpoint parts=%d walked=%.2f/5.00 passFree=%s postBlocks=%s clears=%d%n", parts, w.getZ() - z0, free, postBlocks, com.tycooncraft.block.CheckpointBlock.clears);
            w.discard();
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            z.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
            z.setNoAi(true);
            z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.PISTOL.get()));
            level.addFreshEntity(z);
            level.getBlockState(p).entityInside(level, p, z);
            var st = level.getBlockState(p);
            System.out.println("[AUTOTEST] v4338 checkpoint gunZombie alarm=" + st.getValue(com.tycooncraft.block.CheckpointBlock.ALARM) + " upperAlarm=" + level.getBlockState(p.above()).getValue(com.tycooncraft.block.CheckpointBlock.ALARM)
                    + " redstone=" + level.getBestNeighborSignal(p.east()) + " report=" + com.tycooncraft.block.CheckpointBlock.lastReport);
            z.discard();
        }
        if (t == 125) {   // 셜커 상자 안에 총·탄약 → 못 봄
            var fp = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            fp.getInventory().clearContent();
            var box = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHULKER_BOX);
            box.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(
                    new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RIFLE.get()), new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.HEAVY_AMMO.get(), 64))));
            fp.getInventory().add(box);
            fp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 5));
            fp.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            int a0 = com.tycooncraft.block.CheckpointBlock.alarms, c0 = com.tycooncraft.block.CheckpointBlock.clears;
            cb.defaultBlockState().entityInside(level, p, fp);   // 경보 중이 아닌 상태로 판정
            System.out.println("[AUTOTEST] v4338 checkpoint shulkerHidden alarmed=" + (com.tycooncraft.block.CheckpointBlock.alarms > a0) + " cleared=" + (com.tycooncraft.block.CheckpointBlock.clears > c0));
        }
        if (t == 130) {   // 꾸러미 안 탄약은 걸림 (40틱 지나야 같은 사람 다시 검사 → 다른 가짜 플레이어 이름으로)
            var fp = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "tc_courier"));
            fp.getInventory().clearContent();
            var bundle = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BUNDLE);
            bundle.set(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS, new net.minecraft.world.item.component.BundleContents(java.util.List.of(
                    new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.LIGHT_AMMO.get(), 16))));
            fp.getInventory().add(bundle);
            fp.getInventory().add(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.FRAG_GRENADE.get(), 2));
            fp.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            int a0 = com.tycooncraft.block.CheckpointBlock.alarms;
            level.getBlockState(p).entityInside(level, p, fp);
            System.out.println("[AUTOTEST] v4338 checkpoint bundleAmmo alarmed=" + (com.tycooncraft.block.CheckpointBlock.alarms > a0) + " report=" + com.tycooncraft.block.CheckpointBlock.lastReport);
        }
        if (t == 200) System.out.println("[AUTOTEST] v4338 checkpoint alarmOffLater=" + !level.getBlockState(p).getValue(com.tycooncraft.block.CheckpointBlock.ALARM)
                + " redstoneOff=" + (level.getBestNeighborSignal(p.east()) == 0));
    }
    static boolean beltTopSeen;
    private static CarEntity car;
    private static HelicopterEntity heli;
    private static LocomotiveEntity loco;
    private static boolean droneGiven;

    private static net.minecraft.world.entity.LivingEntity fragHusk, flashHusk, villager;
    private static com.tycooncraft.entity.GrenadeEntity smoke;
    private static com.tycooncraft.mob.MutantSpider queen;


    static com.tycooncraft.mob.DestroyerGolem golem;
    static net.minecraft.world.entity.LivingEntity golemDummy, beastDummy;

    public static net.minecraft.world.entity.LivingEntity dummyAt(ServerLevel level, double x, double z) {
        return dummy(level, x, z);
    }

    private static net.minecraft.world.entity.LivingEntity dummy(ServerLevel level, double x, double z) {
        var h = net.minecraft.world.entity.EntityType.HUSK.create(level);
        h.moveTo(x, gy, z, 0, 0);
        h.setNoAi(true);
        h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        h.setHealth(1000);
        h.setPersistenceRequired();
        level.addFreshEntity(h);
        return h;
    }

    static net.minecraft.world.entity.boss.wither.WitherBoss wither;
    static net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon;

    private static void v14Setup(ServerLevel level) {
        wither = net.minecraft.world.entity.EntityType.WITHER.create(level);
        wither.moveTo(-15, gy + 4, 8, 0, 0);
        wither.makeInvulnerable();
        level.addFreshEntity(wither);
        for (double[] p : new double[][]{{-15, 18}, {-6, 8}, {-22, 2}}) dummyVillager(level, p[0], p[1]);
        dragon = net.minecraft.world.entity.EntityType.ENDER_DRAGON.create(level);
        dragon.moveTo(0, gy + 24, -20, 0, 0);
        level.addFreshEntity(dragon);
        for (double[] p : new double[][]{{0, -26}, {8, -18}}) dummyVillager(level, p[0], p[1]);
    }

    /** 드래곤이 플레이어 공격(근접·총)에 실제로 피해를 받는지 확인 */
    private static void dragonHitTest(ServerLevel level, int t) {
        var fp = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        fp.moveTo(dragon.getX(), dragon.getY() + 12, dragon.getZ() + 0.5, 0, 90);
        float h0 = dragon.getHealth();
        boolean r1 = dragon.head.hurt(level.damageSources().playerAttack(fp), 20f);
        float h1 = dragon.getHealth();
        boolean r2 = dragon.hurt(level.damageSources().playerAttack(fp), 20f);
        float h2 = dragon.getHealth();
        // 연사: 같은 틱에 총알 3발 — 모두 들어가야 함
        for (int i = 0; i < 3; i++)
            com.tycooncraft.gun.Ballistics.shoot(level, fp, fp.getEyePosition(), dragon.position().add(0, 1, 0).subtract(fp.getEyePosition()).normalize(),
                    40, 12f, 0, 1f, false, false, level.damageSources().playerAttack(fp), e -> true);
        float h3 = dragon.getHealth();
        if (t == 1610) {   // 보스가 주는 피해 하향 확인: 드래곤이 10 피해를 주면 6 이 들어가야 함
            var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            v.moveTo(dragon.getX() + 30, dragon.getY(), dragon.getZ(), 0, 0);
            v.setNoAi(true);
            level.addFreshEntity(v);
            float v0 = v.getHealth();
            v.hurt(level.damageSources().mobAttack(dragon), 10f);
            System.out.println("[AUTOTEST] bossdmg dragon 10 -> " + (v0 - v.getHealth()));
            v.discard();
        }
        System.out.println("[AUTOTEST] dragonhit t=" + t + " phase=" + dragon.getPhaseManager().getCurrentPhase().getPhase()
                + String.format(" hp %.1f -head(%s)-> %.1f -body(%s)-> %.1f -gun-> %.1f", h0, r1, h1, r2, h2, h3)
                + " inv=" + dragon.isInvulnerable() + " invT=" + dragon.invulnerableTime + " max=" + dragon.getMaxHealth());
    }

    public static void dummyVillagerAt(ServerLevel level, double x, double z) {
        dummyVillager(level, x, z);
    }

    private static void dummyVillager(ServerLevel level, double x, double z) {
        var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
        v.moveTo(x, gy, z, 0, 0);
        v.setNoAi(true);
        v.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        v.setHealth(1000);
        v.addTag("tc_dummy");
        v.setPersistenceRequired();
        level.addFreshEntity(v);
    }

    private static void v13Setup(ServerLevel level) {
        golem = ModEntities.DESTROYER_GOLEM.get().create(level);
        golem.moveTo(34, gy, 40, 180, 0);
        level.addFreshEntity(golem);
        golemDummy = dummy(level, 34, 53);
        beastDummy = dummy(level, 42, 5);
    }

    private static void v12Setup(ServerLevel level) {
        // 굴착기: 동쪽으로 돌벽 3×3×18 (중간에 광석들, 끝에 흑요석)
        for (int x = -24; x <= -6; x++) for (int z = 20; z <= 24; z++) for (int y = 0; y < 4; y++)
            level.setBlockAndUpdate(new BlockPos(x, gy + y, z), (x > -14 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-20, gy + 1, 22), Blocks.DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-18, gy + 2, 21), Blocks.IRON_ORE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(-5, gy + 1, 22), Blocks.OBSIDIAN.defaultBlockState());
        // v0.43.30 되살린 자동 굴착기 + 컨베이어
        miner = com.tycooncraft.registry.ModEntities.AUTO_MINER.get().create(level);
        miner.moveTo(-26.5, gy, 22.5, -90, 0);
        miner.setFuel(8000);
        miner.setRunning(true);
        level.addFreshEntity(miner);
        // 평평(-26~-22) → 오르막(-21) → 위층 평평(-20~-18, 한 칸 위) → 내리막(-17) → 평평(-16~-14)
        var east = com.tycooncraft.registry.ModBlocks.CONVEYOR.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.EAST);
        var slope = com.tycooncraft.registry.ModBlocks.SLOPE_CONVEYOR.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.EAST);
        for (int x = -26; x <= -14; x++) {
            boolean up = x >= -20 && x <= -18;
            var st = x == -21 ? slope : x == -17 ? slope.setValue(com.tycooncraft.block.SlopeConveyorBlock.DOWN, true) : east;
            level.setBlockAndUpdate(new BlockPos(x, gy + (up ? 1 : 0), 30), st);
        }
        beltItem = new net.minecraft.world.entity.item.ItemEntity(level, -25.5, gy + 0.6, 30.5, new net.minecraft.world.item.ItemStack(Blocks.COBBLESTONE));
        beltItem.setPickUpDelay(32767);
        level.addFreshEntity(beltItem);
        // 수류탄: 파편(허스크 옆), 섬광(허스크를 향해), 연막
        fragHusk = net.minecraft.world.entity.EntityType.HUSK.create(level);
        fragHusk.moveTo(-10, gy, -30, 0, 0);
        level.addFreshEntity(fragHusk);
        flashHusk = net.minecraft.world.entity.EntityType.HUSK.create(level);
        flashHusk.moveTo(-18, gy, -30, 0, 0);   // 남쪽(+Z)을 봄
        level.addFreshEntity(flashHusk);
        var frag = new com.tycooncraft.entity.GrenadeEntity(ModEntities.GRENADE.get(), level);
        frag.setItem(new ItemStack(ModItems.FRAG_GRENADE.get()));
        frag.setPos(-10.5, gy + 1, -29);
        level.addFreshEntity(frag);
        var fl = new com.tycooncraft.entity.GrenadeEntity(ModEntities.GRENADE.get(), level);
        fl.setItem(new ItemStack(ModItems.FLASH_GRENADE.get()));
        fl.setPos(-18, gy + 1, -26);
        level.addFreshEntity(fl);
        smoke = new com.tycooncraft.entity.GrenadeEntity(ModEntities.GRENADE.get(), level);
        smoke.setItem(new ItemStack(ModItems.SMOKE_GRENADE.get()));
        smoke.setPos(-4, gy + 1, -30);
        smoke.setDeltaMovement(0.15, 0.2, 0);
        level.addFreshEntity(smoke);
        // 여왕거미 vs 주민
        queen = ModEntities.MUTANT_SPIDER.get().create(level);
        queen.moveTo(-20, gy, 44, 0, 0);
        level.addFreshEntity(queen);
        villager = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
        villager.moveTo(-20, gy, 56, 180, 0);
        level.addFreshEntity(villager);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            player = sp;
            t = 0;
        }
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (player == null || t < 0) return;
        if (System.getenv("TC_VEHVIEW") != null || System.getenv("TC_NEWGUNS") != null || System.getenv("TC_TPVIEW") != null || System.getenv("TC_ADSVIEW") != null || System.getenv("TC_UCVIEW") != null || System.getenv("TC_HQVIEW") != null || System.getenv("TC_MECHVIEW") != null || System.getenv("TC_ARENA") != null) return;   // 차·헬기 외관 / 새 총 테스트: 서버 대본 끔
        if (System.getenv("TC_BIKEONLY") != null && t > 200) return;   // 빠른 바이크·조작 테스트 중엔 서버 대본을 멈춤
        t++;
        ServerLevel level = player.serverLevel();
        if (beltItem != null && beltItem.isAlive()) {
            beltMaxY = Math.max(beltMaxY, beltItem.getY() - gy);
            if (beltItem.getX() > -20 && beltItem.getX() < -18) beltTopSeen = true;
        }
        if (t == 120 || t == 125 || t == 130 || t == 200) checkpointTest(level, t);
        if (miner != null && (t == 100 || t == 700)) {
            if (beltItem != null) System.out.println("[AUTOTEST] v4331 slope maxY=" + String.format("%.2f", beltMaxY) + " topSeen=" + beltTopSeen + " moved=" + com.tycooncraft.block.SlopeConveyors.MOVED);
            int items = 0;
            for (int i = 0; i < miner.storage.getContainerSize(); i++) items += miner.storage.getItem(i).getCount();
            System.out.println("[AUTOTEST] v4330 belt t=" + t + " x=" + String.format("%.2f y=%.2f", beltItem.getX(), beltItem.getY() - gy) + " alive=" + beltItem.isAlive() + " tc=" + beltItem.tickCount + " (start -25.5, end -17)");
            System.out.println("[AUTOTEST] v4330 miner t=" + t + String.format(" x=%.1f fuel=%d running=%s mined=%d items=%d", miner.getX(), miner.getFuel(), miner.isRunning(), miner.minedBlocks, items));
        }
        if (beltItem != null && t == 60) {

            var bs = new BlockPos(-22, gy, 30);
            var st = level.getBlockState(bs);
            st.useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(bs), net.minecraft.core.Direction.UP, bs, false));
            System.out.println("[AUTOTEST] v4330 beltSpeed set=" + com.tycooncraft.block.ConveyorBlock.lastSpeedSet + " far=" + level.getBlockState(new BlockPos(-26, gy, 30)).getValue(com.tycooncraft.block.ConveyorBlock.SPEED_LEVEL));
        }
        try {
            switch (t) {
                case 30 -> setup(level);
                case 60 -> look(level, new Vec3(9, gy + 5.5, -13), new Vec3(-3, gy + 1, 2));       // 전체
                case 140 -> look(level, new Vec3(4.2, gy + 1.9, 4.6), new Vec3(0, gy + 0.8, 0));   // 자동차 앞
                case 220 -> look(level, new Vec3(-7.5, gy + 3.2, -4.0), new Vec3(-14, gy + 1.6, -12)); // 헬기
                case 300 -> look(level, new Vec3(1.0, gy + 2.6, 5.0), new Vec3(6.5, gy + 1.0, 10.5)); // 기관차
                case 380 -> player.startRiding(car, true);
                case 620 -> {
                    player.stopRiding();
                    player.startRiding(heli, true);
                }
                case 900 -> {
                    player.stopRiding();
                    player.teleportTo(level, loco.getX(), loco.getY() + 1, loco.getZ() - 2, 0, 0);
                }
                case 905 -> player.startRiding(loco, true);
                case 1060 -> {
                    player.stopRiding();
                    look(level, new Vec3(-20, gy + 1.62, -24), new Vec3(-20, gy + 2.5, -60));
                    ItemStack gun = new ItemStack(ModItems.PISTOL.get());
                    gun.set(ModComponents.SILENCED.get(), true);
                    gun.set(ModComponents.AMMO.get(), 12);
                    var reg = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
                    gun.enchant(reg.getHolderOrThrow(GunEnchants.FIREPOWER), 3);
                    gun.enchant(reg.getHolderOrThrow(GunEnchants.PIERCING), 2);
                    player.getInventory().selected = 0;
                    player.getInventory().setItem(0, gun);
                    System.out.println("[AUTOTEST] silenced gun dmg=" + ((GunItem) gun.getItem()).damage(gun) + " mag=" + ((GunItem) gun.getItem()).magazine(gun));
                }
                default -> {
                }
            }
        } catch (Exception e) {
            System.out.println("[AUTOTEST] server step " + t + " failed: " + e);
            e.printStackTrace();
        }
        // 소음기 총을 한 발 쏘면(탄 12 → 11) 드론을 손에 쥐여줌
        if (t > 1060 && !droneGiven) {
            ItemStack held = player.getMainHandItem();
            if ((held.getItem() instanceof GunItem && GunItem.ammo(held) < 12) || t > 1700) {
                player.getInventory().setItem(0, new ItemStack(ModItems.DRONE.get()));
                droneGiven = true;
                System.out.println("[AUTOTEST] drone given at t=" + t);
            }
        }
        if (t >= 1100 && t % 40 == 0) {
            var v = player.getVehicle();
            System.out.println("[AUTOTEST] t=" + t + " ride=" + (v == null ? "none" : v.getType().toShortString())
                    + String.format(" pos=%.1f,%.1f,%.1f", player.getX(), player.getY(), player.getZ())
                    + " mobs=" + level.getEntities(ModEntities.GANGSTER.get(), e -> true).size() + "/" + level.getEntities(ModEntities.MERCENARY.get(), e -> true).size()
                    + "/" + level.getEntities(ModEntities.OUTLAW.get(), e -> true).size() + " boss=" + level.getEntities(ModEntities.CARTEL_BOSS.get(), e -> true).size()
                    + " rockets=" + level.getEntities(ModEntities.ROCKET.get(), e -> true).size()
                    + " chute=" + com.tycooncraft.gear.Parachute.open(player));
        }
        if (t >= 1100 && t % 10 == 0 && false) {
            long drones = level.getEntities(ModEntities.DRONE.get(), e -> true).size();
            System.out.println("[AUTOTEST] t=" + t + " drones=" + drones);
        }
        // v0.12: 자동 굴착기 · 수류탄 · 여왕거미
        if (t == 32) v12Setup(level);
        if (t == 36) v13Setup(level);
        if (t == 1500) v14Setup(level);
        V15Test.tick(level, t, gy);
        V16Test.tick(level, t, gy);
        AirshipTest.tick(level, t, gy);
        AirshipTest.tick2(level, t, gy);
        AirshipTest.tick3(level, t, gy);
        AirshipTest.tick4(level, t, gy);
        AirshipTest.tick5(level, t, gy);
        CiwsTest.tick(level, t, gy);
        DroneDiveTest.tick(level, t, gy);
        DroneChainTest.tick(level, t - 1960, player);   // v0.43.88
        SetterTest.tick(level, t, gy);
        GunPartTest.tick(level, t);
        VillagerCoinTest.tick(level, t, gy);
        if (t == 1700) {
            if (wither != null && wither.isAlive()) wither.setHealth(wither.getMaxHealth() * 0.45f);
            if (dragon != null && dragon.isAlive()) dragon.setHealth(dragon.getMaxHealth() * 0.45f);
        }
        if (dragon != null && (t == 1610 || t == 1720 || t == 1800 || t == 1900 || t == 2100 || t == 2300)) dragonHitTest(level, t);
        if (t == 2000 && dragon != null && dragon.isAlive()) {   // 착지 기술 확인: 강제로 앉히고 대상 배치
            dragon.moveTo(0, gy + 1, -20, 0, 0);
            dragon.getPhaseManager().setPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.SITTING_SCANNING);
        }
        if (t == 1600 || t == 2400) System.out.println("[AUTOTEST] vanilla t=" + t + " wither=" + (wither == null ? "none" : (int) wither.getHealth() + "/" + (int) wither.getMaxHealth())
                + " dragon=" + (dragon == null ? "none" : (int) dragon.getHealth() + "/" + (int) dragon.getMaxHealth())
                + " stats=" + java.util.Arrays.toString(com.tycooncraft.mob.VanillaBossBuffs.STATS)
                + " dstats=" + java.util.Arrays.toString(com.tycooncraft.mob.VanillaBossBuffs.DSTATS));
        if (t > 40 && t % 20 == 0) {
            if (golem != null && golem.isAlive() && golemDummy.isAlive()) golem.setTarget(golemDummy);
        }
        if (t == 600 || t == 1400) {
            System.out.println("[AUTOTEST] bosses t=" + t + " golem shots=" + com.tycooncraft.mob.DestroyerGolem.shots + " rockets=" + com.tycooncraft.mob.DestroyerGolem.rockets
                    + " slams=" + com.tycooncraft.mob.DestroyerGolem.slams + " dummyHp=" + golemDummy.getHealth());
        }
        if (t >= 40 && t <= 600 && t % 20 == 0 && queen != null && villager != null && villager.isAlive()) queen.setTarget(villager);
        if (t == 100) System.out.println("[AUTOTEST] grenades t=100 det=" + com.tycooncraft.entity.GrenadeEntity.detonations
                + " fragHusk=" + (fragHusk.isAlive() ? fragHusk.getHealth() : -1f) + " flashHusk=" + flashHusk.hasEffect(com.tycooncraft.registry.ModEffects.FLASHED)
                + " smoke=" + (smoke.isAlive() ? smoke.smokeTicks() : -1));
        if (t == 520) System.out.println("[AUTOTEST] grenades t=520 smokeGone=" + smoke.isRemoved());
        if (t == 600) System.out.println("[AUTOTEST] queen web=" + com.tycooncraft.mob.MutantSpider.webShots + " venom=" + com.tycooncraft.mob.MutantSpider.venomShots
                + " webs=" + com.tycooncraft.entity.SpiderShot.WEBS.size());
        // 침수 테스트: 물웅덩이에 자동차 → 3초 뒤 고장
        if (t == 30) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y < 2; y++)
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(20 + x, gy + y, 26 + z), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            var car = ModEntities.CAR.get().create(level);
            car.moveTo(20, gy, 26, 0, 0);
            level.addFreshEntity(car);
        }
        if (t == 50 || t == 110) System.out.println("[AUTOTEST] flood t=" + t + " cars_in_pool="
                + level.getEntities(ModEntities.CAR.get(), new net.minecraft.world.phys.AABB(15, gy - 3, 21, 25, gy + 5, 31), e -> true).size());
        if (t >= 40 && t <= 400 && t % 20 == 0) {
            System.out.println("[AUTOTEST] turret t=" + t + " gunners=" + (level.getEntities(ModEntities.GANGSTER.get(), e -> true).size()
                    + level.getEntities(ModEntities.MERCENARY.get(), e -> true).size() + level.getEntities(ModEntities.OUTLAW.get(), e -> true).size()));
        }
        if (t % 40 == 0 && t >= 380 && t < 1100) {
            Entity v = player.getVehicle();
            System.out.println("[AUTOTEST] t=" + t + " vehicle=" + (v == null ? "none" : v.getType().toShortString())
                    + (v == null ? "" : String.format(" pos=%.2f,%.2f,%.2f", v.getX(), v.getY(), v.getZ()))
                    + (car != null ? " carFuel=" + car.getFuel() : "") + (heli != null ? " heliFuel=" + heli.getFuel() : "")
                    + (loco != null ? " locoFuel=" + loco.getFuel() : ""));
        }
    }

    private static void setup(ServerLevel level) {
        player.setGameMode(GameType.CREATIVE);
        level.setDayTime(6000);
        level.setWeatherParameters(12000, 0, false, false);
        gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
        // 도로와 레일
        for (int x = -40; x <= 40; x++) {
            for (int z = -4; z <= 4; z++) level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRAY_CONCRETE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, gy - 1, 0), Blocks.YELLOW_CONCRETE.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, gy - 1, 10), Blocks.GRAVEL.defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, gy, 10), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        }
        car = ModEntities.CAR.get().create(level);
        car.moveTo(0, gy, -0.5, -60, 0);
        car.setFuel(car.maxFuel());
        level.addFreshEntity(car);
        heli = ModEntities.HELICOPTER.get().create(level);
        heli.moveTo(-14, gy, -12, 30, 0);
        heli.setFuel(heli.maxFuel());
        level.addFreshEntity(heli);
        loco = ModEntities.LOCOMOTIVE.get().create(level);
        loco.moveTo(6.5, gy + 0.0625, 10.5, 0, 0);
        loco.setFuel(loco.maxFuel());
        level.addFreshEntity(loco);
        // 신규: 전차·전투기·포탑·몹·장비
        var tank = ModEntities.TANK.get().create(level);
        tank.moveTo(10, gy, -20, 0, 0);
        tank.setFuel(tank.maxFuel());
        level.addFreshEntity(tank);
        var jet = ModEntities.FIGHTER_JET.get().create(level);
        jet.moveTo(-30, gy, 30, 180, 0);
        jet.setFuel(jet.maxFuel());
        level.addFreshEntity(jet);
        BlockPos tp = new BlockPos(40, gy, -36);
        level.setBlockAndUpdate(tp, ModBlocks.TURRET.get().defaultBlockState());
        if (level.getBlockEntity(tp) instanceof com.tycooncraft.turret.TurretBlockEntity te) {
            te.ammo().setItem(0, new ItemStack(ModItems.HEAVY_AMMO.get(), 64));
        }
        int k = 0;
        for (var type : java.util.List.of(ModEntities.GANGSTER.get(), ModEntities.MERCENARY.get(), ModEntities.OUTLAW.get())) {
            var g = type.create(level);
            g.moveTo(44 + k * 3, gy, -44, 90, 0);
            g.finalizeSpawn(level, level.getCurrentDifficultyAt(g.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null);
            level.addFreshEntity(g);
            k++;
        }
        var boss = ModEntities.CARTEL_BOSS.get().create(level);
        boss.moveTo(26, gy, -58, 0, 0);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null);
        level.addFreshEntity(boss);
        var spider = ModEntities.MUTANT_SPIDER.get().create(level);
        spider.moveTo(14, gy, -60, 0, 0);
        level.addFreshEntity(spider);
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(ModItems.PARACHUTE.get()));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.VEST_3.get()));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(ModItems.HELMET_2.get()));
        ItemStack vss = new ItemStack(ModItems.VSS.get());
        vss.set(ModComponents.AMMO.get(), 10);
        player.getInventory().setItem(1, vss);
        ItemStack dual = new ItemStack(ModItems.DUAL_PISTOLS.get());
        dual.set(ModComponents.AMMO.get(), 24);
        player.getInventory().setItem(2, dual);
        ItemStack rpg = new ItemStack(ModItems.RPG.get());
        rpg.set(ModComponents.AMMO.get(), 1);
        player.getInventory().setItem(3, rpg);
        System.out.println("[AUTOTEST] setup done ground=" + gy);
    }

    private static void look(ServerLevel level, Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        player.teleportTo(level, eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    private AutoTest() {}
}
