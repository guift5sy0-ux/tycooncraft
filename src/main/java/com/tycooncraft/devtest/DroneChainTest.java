package com.tycooncraft.devtest;

import com.tycooncraft.TycoonCraft;
import com.tycooncraft.registry.ModEntities;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.vehicle.DroneEntity;
import com.tycooncraft.vehicle.VehicleEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.43.88 자폭 드론 연속 사용으로 서버가 꺼지던 버그: 서로 가까운 드론·부서진 차가 끝없이 서로를 터뜨리지 않는지.
 * 전용 서버만 띄워 빨리 확인: TC_DRONECHAIN=1 ./gradlew runServer (끝나면 스스로 꺼짐)
 */
@EventBusSubscriber(modid = TycoonCraft.MODID)
public final class DroneChainTest {
    static final int X = 400, Z = 400;
    static final List<DroneEntity> ds = new ArrayList<>();
    static final List<VehicleEntity> cars = new ArrayList<>();
    static DroneEntity orphan;
    static int start, last, peak, soloT;
    static long worstMs, prevNs;

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        if (System.getenv("TC_DRONECHAIN") == null) return;
        soloT++;
        tick(e.getServer().overworld(), soloT - 40, null);
        if (soloT == 420) {
            System.out.println("[AUTOTEST] v4388 solo finished");
            e.getServer().halt(false);
        }
    }

    static DroneEntity drone(ServerLevel l, double x, double y, double z) {
        DroneEntity d = ModEntities.DRONE.get().create(l);
        d.moveTo(x, y, z, 0, 0);
        d.setTier(2);
        l.addFreshEntity(d);
        return d;
    }

    static String run(Runnable r) {
        try {
            r.run();
            return "ok";
        } catch (Throwable t) {
            return "CRASH " + t.getClass().getSimpleName();
        }
    }

    /** u = 0 부터. real = 자동 시험 클라이언트의 플레이어 (전용 서버 시험이면 null) */
    static void tick(ServerLevel l, int u, ServerPlayer real) {
        if (u < 0 || u > 330) return;
        long now = System.nanoTime();
        if (u > 60 && u < 200) worstMs = Math.max(worstMs, (now - prevNs) / 1_000_000);
        prevNs = now;
        peak = Math.max(peak, DroneEntity.DETONATIONS - last);
        last = DroneEntity.DETONATIONS;
        if (u == 0) for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) l.setChunkForced((X >> 4) + cx, (Z >> 4) + cz, true);
        int y = u < 30 ? 0 : l.getHeight(Heightmap.Types.MOTION_BLOCKING, X + 14, Z + 14) + 1;
        switch (u) {
            case 40 -> {   // 나란히 선 드론 2대 중 하나를 맞힘
                start = DroneEntity.DETONATIONS;
                ds.add(drone(l, X, y, Z));
                ds.add(drone(l, X + 1.5, y, Z));
                System.out.println("[AUTOTEST] v4388 pair " + run(() -> ds.get(0).hurt(l.damageSources().generic(), 1f)));
            }
            case 60 -> {
                System.out.println("[AUTOTEST] v4388 pair detonations=" + (DroneEntity.DETONATIONS - start) + "/2 removed=" + ds.stream().filter(Entity::isRemoved).count());
                ds.clear();
                start = DroneEntity.DETONATIONS;
                peak = 0;
                for (int i = 0; i < 60; i++) ds.add(drone(l, X + (i % 8) * 0.8, y + (i / 32) * 0.8, Z + (i / 8 % 4) * 0.8));
                System.out.println("[AUTOTEST] v4388 swarm " + run(() -> ds.get(0).detonate()));
            }
            case 200 -> {
                System.out.println("[AUTOTEST] v4388 swarm detonations=" + (DroneEntity.DETONATIONS - start) + "/60 removed=" + ds.stream().filter(Entity::isRemoved).count()
                        + " peakPerTick=" + peak + " worstTickMs=" + worstMs);
                for (int i = 0; i < 2; i++) {   // 거의 부서진 차 2대가 붙어 있을 때
                    var c = ModEntities.CAR.get().create(l);
                    c.moveTo(X + 10 + i * 3, y, Z + 10, 0, 0);
                    l.addFreshEntity(c);
                    c.setDamage(c.effMaxHealth() - 0.5f);
                    cars.add(c);
                }
                System.out.println("[AUTOTEST] v4388 cars " + run(() -> cars.get(0).hurt(l.damageSources().generic(), 5f)));
            }
            case 206 -> {
                System.out.println("[AUTOTEST] v4388 cars removed=" + cars.stream().filter(Entity::isRemoved).count() + "/2");
                var fp = FakePlayerFactory.getMinecraft(l);
                fp.setPos(X, y + 20, Z);
                fp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DRONE.get(), 8));
                for (int i = 0; i < 5; i++) fp.getMainHandItem().use(l, fp, InteractionHand.MAIN_HAND);
                System.out.println("[AUTOTEST] v4388 spam launched=" + l.getEntities(ModEntities.DRONE.get(), new AABB(fp.blockPosition()).inflate(8), d -> !d.isRemoved()).size() + " left=" + fp.getMainHandItem().getCount());
            }
            case 210 -> {
                // 자동 시험에선 플레이어가 멀리 옮겨 다녀 드론 청크가 멈추므로, 전용 서버 시험에서만: 항상 켜진 청크 + 가짜 조종자를 접속자로
                if (real != null) return;
                var fp = FakePlayerFactory.getMinecraft(l);
                l.players().add(fp);
                orphan = drone(l, X, y + 10, Z);
                orphan.setOwner(fp);
                orphan.setPiloted(true);
            }
            case 290 -> { if (orphan != null) System.out.println("[AUTOTEST] v4388 orphan 80t piloted=" + orphan.isPiloted() + " ticks=" + orphan.tickCount); }
            case 325 -> {
                if (orphan != null) System.out.println("[AUTOTEST] v4388 orphan piloted=" + orphan.isPiloted() + " removed=" + orphan.isRemoved() + " ticks=" + orphan.tickCount);
                l.players().remove(FakePlayerFactory.getMinecraft(l));
                if (orphan != null && !orphan.isRemoved()) orphan.discard();
                for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) l.setChunkForced((X >> 4) + cx, (Z >> 4) + cz, false);
            }
            default -> {
            }
        }
    }

    private DroneChainTest() {}
}
