package com.tycooncraft.machine;

import com.tycooncraft.ship.ShipEntity;
import com.tycooncraft.vehicle.DroneEntity;
import com.tycooncraft.vehicle.VehicleEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 전자기 펄스: 반경 안의 모든 탈것(차·헬기·전투기·탱크·기관차·배)과 포탑·CIWS 를 먹통으로, 드론은 추락 */
public final class EmpPulse {
    public static int hits, turretHits;

    public static int pulse(ServerLevel sl, Vec3 c, double radius, int ticks) {
        int hit = 0;
        for (Entity e : sl.getEntities((Entity) null, new AABB(c, c).inflate(radius), e -> e.position().distanceTo(c) <= radius + e.getBbWidth() / 2)) {
            if (e instanceof VehicleEntity v) v.emp(ticks);
            else if (e instanceof DroneEntity d) d.emp();
            else if (e instanceof ShipEntity s) s.emp(ticks);
            else continue;
            hit++;
            for (Entity p : e.getPassengers())
                if (p instanceof ServerPlayer sp)
                    {} /* v0.18.9: 전투 안내 문구 제거 */
            sl.sendParticles(com.tycooncraft.registry.ModParticles.SPARK.get(), e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 40,
                    e.getBbWidth() / 2, e.getBbHeight() / 2, e.getBbWidth() / 2, 0.3);
        }
        // v0.38.1 포탑·CIWS 도 먹통
        int cr = (int) Math.ceil(radius / 16) + 1;
        int cx = (int) Math.floor(c.x) >> 4, cz = (int) Math.floor(c.z) >> 4;
        for (int dx = -cr; dx <= cr; dx++)
            for (int dz = -cr; dz <= cr; dz++) {
                if (!sl.hasChunk(cx + dx, cz + dz)) continue;
                for (var be : sl.getChunk(cx + dx, cz + dz).getBlockEntities().values()) {
                    Vec3 bc = Vec3.atCenterOf(be.getBlockPos());
                    if (bc.distanceTo(c) > radius) continue;
                    if (be instanceof com.tycooncraft.turret.TurretBlockEntity t) t.emp(sl, ticks);
                    else if (be instanceof com.tycooncraft.turret.CiwsBlockEntity t) t.emp(sl, ticks);
                    else continue;
                    hit++;
                    turretHits++;
                    sl.sendParticles(com.tycooncraft.registry.ModParticles.SPARK.get(), bc.x, bc.y + 0.3, bc.z, 30, 0.4, 0.4, 0.4, 0.3);
                }
            }
        hits += hit;
        return hit;
    }

    private EmpPulse() {}
}
