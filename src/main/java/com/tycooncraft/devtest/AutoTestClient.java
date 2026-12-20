package com.tycooncraft.devtest;

import com.tycooncraft.TycoonCraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** 개발용 자동 시험 – 클라이언트: 키 입력 흉내, 카메라 전환, 스크린샷, 끝나면 종료 */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class AutoTestClient {
    private static int t = -1, waitTicks;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!AutoTest.ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        if (mc.player == null || mc.level == null) {
            // 월드 열 때 뜨는 확인 창(실험적 설정·백업 등)은 '계속'을 누름
            if (mc.screen != null && ++waitTicks % 40 == 0) {
                System.out.println("[AUTOTEST] waiting on screen " + mc.screen.getClass().getName() + " title=" + mc.screen.getTitle().getString());
                for (var w : mc.screen.children()) {
                    if (w instanceof net.minecraft.client.gui.components.Button b) System.out.println("[AUTOTEST]   button: " + b.getMessage().getString());
                }
                for (var w : mc.screen.children()) {
                    if (w instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                            && (tc.getKey().equals("selectWorld.backupJoinSkipButton") || tc.getKey().equals("gui.proceed") || tc.getKey().equals("gui.yes"))) {
                        b.onPress();
                        break;
                    }
                }
            }
            return;
        }
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        t++;
        try {
            step(mc);
        } catch (Exception e) {
            System.out.println("[AUTOTEST] client step " + t + " failed: " + e);
            e.printStackTrace();
        }
    }

    private static void key(KeyMapping k, boolean down) {
        KeyMapping.set(k.getKey(), down);
    }

    /** 화로·용광로 화면이 실제로 열려 있고 칸이 비었을 때만 레시피북 놓기 (늦게 열리면 인벤토리로 가서 바닐라 오류) */
    private static void placeCooking(Minecraft mc, String id) {
        if (mc.player == null || !(mc.player.containerMenu instanceof net.minecraft.world.inventory.AbstractFurnaceMenu fm) || !fm.getSlot(0).getItem().isEmpty()) return;
        mc.level.getRecipeManager().byKey(com.tycooncraft.TycoonCraft.id(id)).ifPresent(h -> mc.gameMode.handlePlaceRecipe(fm.containerId, h, true));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), msg -> {});
        Entity v = mc.player.getVehicle();
        System.out.println("[AUTOTEST] screenshot " + name + " vehicle=" + (v == null ? "none" : v.getType().toShortString()));
    }

    private static int phase, phaseT;

    private static void logDrive(Minecraft mc, String tag) {
        if (mc.player.getVehicle() instanceof com.tycooncraft.vehicle.CarEntity car) {
            var d = com.tycooncraft.client.vehicle.CarCockpit.drive(car);
            System.out.printf("[AUTOTEST] v4376 drive %s kmh=%.1f gear=%d rpm=%.0f wheel=%.1f lat=%.2f lon=%.2f roll=%.2f pitch=%.2f shader=%s frames=%d hands=%d armGap=%.3f camJitter raw=%.1f/%.2f new=%.1f/%.2f%n", tag, d.kmh, d.gear, d.rpm, d.wheelDeg,
                    d.latG, d.lonG, com.tycooncraft.client.vehicle.CarCameraFx.lastRoll, com.tycooncraft.client.vehicle.CarCameraFx.lastPitch,
                    com.tycooncraft.client.vehicle.CarShaders.active(), com.tycooncraft.client.vehicle.CarShaders.frames, com.tycooncraft.client.vehicle.CarCockpit.handFrames, com.tycooncraft.client.vehicle.CarCockpit.minArmGap,
                    com.tycooncraft.client.vehicle.CarCameraFx.rawTV, com.tycooncraft.client.vehicle.CarCameraFx.rawMax, com.tycooncraft.client.vehicle.CarCameraFx.newTV, com.tycooncraft.client.vehicle.CarCameraFx.newMax);
        }
    }

    private static void next(int p) {
        phase = p;
        phaseT = 0;
        System.out.println("[AUTOTEST] phase " + p + " at t=" + t);
    }

    /** 서버 시계와 어긋나도 되도록, 손에 든 물건·조종 상태를 보고 진행 */
    private static void phases(Minecraft mc) {
        var o = mc.options;
        phaseT++;
        var held = mc.player.getMainHandItem();
        if (System.getenv("TC_ANIMONLY") != null && phase < 11) next(12);
        switch (phase) {
            case 0 -> { if (held.getItem() instanceof com.tycooncraft.gun.GunItem) next(1); }
            case 1 -> {
                if (phaseT == 15) shot(mc, "13_silenced_pistol");
                if (phaseT == 20) key(o.keyAttack, true);   // v0.38: 좌클릭 발사
                if (phaseT == 21) key(o.keyAttack, false);
                if (phaseT == 22) shot(mc, "14_silenced_fire");
                if (held.getItem() instanceof com.tycooncraft.vehicle.DroneItem) next(2);
            }
            case 2 -> {
                if (phaseT == 15) KeyMapping.click(o.keyUse.getKey());
                if (com.tycooncraft.client.vehicle.DroneClient.piloting()
                        && mc.getCameraEntity() instanceof com.tycooncraft.vehicle.DroneEntity) next(3);
                if (phaseT > 200) next(9);
            }
            case 3 -> {
                if (phaseT == 2) {
                    mc.player.setXRot(-6);
                    key(o.keyUp, true);
                    key(o.keyJump, true);
                }
                if (phaseT == 22) key(o.keyJump, false);
                if (phaseT == 30) {
                    shot(mc, "15_drone_cam");
                    System.out.println("[AUTOTEST] camera=" + mc.getCameraEntity().getType().toShortString()
                            + String.format(" pos=%.1f,%.1f,%.1f", mc.getCameraEntity().getX(), mc.getCameraEntity().getY(), mc.getCameraEntity().getZ()));
                }
                if (phaseT == 34) mc.player.setXRot(40);
                if (phaseT == 46) shot(mc, "16_drone_dive");
                if (phaseT == 50) KeyMapping.click(o.keyAttack.getKey());
                if (phaseT == 52) key(o.keyUp, false);
                if (phaseT == 64) {
                    o.setCameraType(CameraType.THIRD_PERSON_BACK);
                    System.out.println("[AUTOTEST] camera after=" + mc.getCameraEntity().getType().toShortString());
                }
                if (phaseT == 72) {
                    shot(mc, "17_after_boom");
                    next(9);
                }
            }
            case 9 -> {
                if (phaseT == 10) next(10);
            }
            case 10 -> later(mc);
            case 12 -> {
                if (GunAnimTestClient.tick(mc, phaseT) || phaseT > (System.getenv("TC_ARENA") != null ? 400000 : 2400)) next(11);
            }
            case 11 -> {
                if (phaseT == 10) {
                    System.out.println("[AUTOTEST] finished");
                    mc.stop();
                }
            }
            default -> {
            }
        }
    }

    private static net.minecraft.world.entity.Entity display;

    /** 대상이 화면 가운데 오도록 거리 dist, 높이 up 만큼 떨어진 곳으로 이동 */
    private static void view(net.minecraft.server.level.ServerPlayer sp, net.minecraft.world.entity.LivingEntity e, double dist, double up, double g) {
        sp.removeAllEffects();
        if (e == null || !e.isAlive()) {
            System.out.println("[AUTOTEST] view target missing");
            return;
        }
        double ang = Math.toRadians(40);
        double x = e.getX() + Math.cos(ang) * dist, z = e.getZ() + Math.sin(ang) * dist;
        double y = Math.max(g, e.getY() - 2) + up;
        double dx = e.getX() - x, dz = e.getZ() - z, dy = (e.getY() + e.getBbHeight() * 0.5) - (y + 1.62);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
        sp.teleportTo(sp.serverLevel(), x, y, z, yaw, pitch);
    }

    /** 통합 서버 스레드에서 플레이어를 직접 다룸 (클라이언트 setPos는 먼 거리에서 무시될 수 있음) */
    private static void serverDo(Minecraft mc, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> f) {
        var srv = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (srv != null) srv.execute(() -> {
            var sp = srv.getPlayerList().getPlayer(id);
            if (sp != null) {
                sp.stopRiding();
                f.accept(sp);
            }
        });
    }

    static void shotPub(Minecraft mc, String name) {
        shot(mc, name);
    }

    static void serverKeepPub(Minecraft mc, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> f) {
        serverKeep(mc, f);
    }

    /** serverDo 와 같지만 탑승 상태를 유지 */
    private static void serverKeep(Minecraft mc, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> f) {
        var srv = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (srv != null) srv.execute(() -> {
            var sp = srv.getPlayerList().getPlayer(id);
            if (sp != null) f.accept(sp);
        });
    }

    /** 클라이언트에서 총 한 발의 시각 효과만 재현 (서버가 보내는 TracerPayload 와 같은 경로) */
    static int fxSide = -1;
    // v0.43.51 언덕 코스 (출발점, +Z 방향)
    static net.minecraft.core.BlockPos hill;
    static int hillVeh = -1;
    static net.minecraft.core.BlockPos furnPos;

    static void hillCourse(net.minecraft.server.level.ServerPlayer sp) {
        var sl = sp.serverLevel();
        var B = net.minecraft.world.level.block.Blocks.class;
        if (hill == null) hill = sp.blockPosition().offset(0, 0, 0);
        int gy = hill.getY() - 1;
        var stone = net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState();
        var slab = net.minecraft.world.level.block.Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
        for (int x = -4; x <= 4; x++) for (int z = -3; z <= 48; z++) {
            for (int y = gy - 2; y <= gy + 8; y++) {
                var p = new net.minecraft.core.BlockPos(hill.getX() + x, y, hill.getZ() + z);
                int h = z >= 6 && z <= 11 ? 1 : z >= 12 && z <= 26 ? 2 : z >= 27 && z <= 32 ? 1 : 0;
                if (z >= 36 && z <= 40 && x <= -1) h = 1;   // 오른쪽 바퀴만 올라가는 턱 (월드 -X = 차 오른쪽)
                int top = gy + h;
                var st = y <= top ? (y <= gy ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState() : stone) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                if (y == top + 1 && z >= 18 && z <= 20) st = slab;   // 반블록 턱
                if (y < gy) st = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
                sl.setBlock(p, st, 2);
            }
        }
        sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(hill).inflate(70)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    static void hillSpawn(net.minecraft.server.level.ServerPlayer sp, net.minecraft.world.entity.EntityType<? extends com.tycooncraft.vehicle.VehicleEntity> type) {
        var v = type.create(sp.serverLevel());
        v.moveTo(hill.getX() + 0.5, hill.getY(), hill.getZ() + 0.5, 0f, 0f);
        v.setYRot(0f);
        sp.serverLevel().addFreshEntity(v);
        v.setFuel(v.maxFuel());
        sp.startRiding(v, true);
        hillVeh = v.getId();
        com.tycooncraft.vehicle.VehicleEntity.snaps = 0;
        com.tycooncraft.vehicle.VehicleEntity.stepSlows = 0;
    }

    static void hillLog(Minecraft mc, String tag) {
        if (!(mc.level.getEntity(hillVeh) instanceof com.tycooncraft.vehicle.VehicleEntity v) || v.susp() == null) return;
        var su = v.susp();
        System.out.printf("[AUTOTEST] v4351 %s z=%.2f y=%.2f body=%.2f pitch=%.1f roll=%.1f spd=%.3f w0=%.2f cam=%.1f/%.1f%n", tag, v.getZ() - hill.getZ(), v.getY() - hill.getY(),
                su.bodyY - v.getY(), su.pitch, su.roll, v.forwardSpeed, su.wheel[0], com.tycooncraft.client.vehicle.VehicleKeys.lastTiltPitch, com.tycooncraft.client.vehicle.VehicleKeys.lastTiltRoll);
    }
    static net.minecraft.world.level.GameType medPrevMode;
    static net.minecraft.world.Difficulty medPrevDiff;

    static void medLog(Minecraft mc, String tag) {
        serverKeep(mc, sp -> System.out.println("[AUTOTEST] v4348 " + tag + " hp=" + sp.getHealth()
                + " bleed=" + (sp.getEffect(com.tycooncraft.registry.ModEffects.BLEEDING) == null ? -1 : sp.getEffect(com.tycooncraft.registry.ModEffects.BLEEDING).getAmplifier())
                + " wound=" + (sp.getEffect(com.tycooncraft.registry.ModEffects.GUNSHOT_WOUND) == null ? -1 : sp.getEffect(com.tycooncraft.registry.ModEffects.GUNSHOT_WOUND).getAmplifier())
                + " leg=" + sp.hasEffect(com.tycooncraft.registry.ModEffects.LEG_INJURY) + " legLeft=" + sp.getPersistentData().getInt("tycooncraft_leg_left") + " pk=" + sp.hasEffect(com.tycooncraft.registry.ModEffects.PAINKILLER)
                + " using=" + sp.isUsingItem() + " held=" + sp.getMainHandItem() + " used=" + com.tycooncraft.gear.MedicalItem.used
                + " interrupted=" + com.tycooncraft.gear.MedicalItem.interrupted + " bleeds=" + com.tycooncraft.gear.Injuries.bleeds + " legs=" + com.tycooncraft.gear.Injuries.legs
                + " fp=" + com.tycooncraft.client.MedicalClient.fpFrames + " tp=" + com.tycooncraft.client.MedicalClient.tpFrames
                + " pkCd=" + sp.getCooldowns().isOnCooldown(com.tycooncraft.registry.ModItems.PAINKILLER.get()) + " lastInt=" + com.tycooncraft.gear.Injuries.lastInterrupt));
    }

    static net.minecraft.world.entity.decoration.ArmorStand sideCam;
    static int vehTruck = -1, vehCar = -1;

    /** 탈것 기준 (옆 dx, 위 dy, 앞뒤 dz) 자리에서 탈것을 바라보는 카메라 */
    static void camAt(Minecraft mc, int id, double dx, double dy, double dz) {
        var v = mc.level.getEntity(id);
        if (v == null) return;
        if (sideCam == null) sideCam = new net.minecraft.world.entity.decoration.ArmorStand(net.minecraft.world.entity.EntityType.ARMOR_STAND, mc.level);
        double yaw = Math.toRadians(v.getYRot());
        var fwd = new net.minecraft.world.phys.Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        var rt = new net.minecraft.world.phys.Vec3(-fwd.z, 0, fwd.x);
        var at = v.position().add(rt.scale(dx)).add(fwd.scale(dz)).add(0, dy, 0);
        var to = v.position().add(0, 1.0, 0).subtract(at);
        float cy = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), cp = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        sideCam.moveTo(at.x, at.y - sideCam.getEyeHeight(), at.z, cy, cp);
        sideCam.setYHeadRot(cy);
        sideCam.xo = sideCam.getX(); sideCam.yo = sideCam.getY(); sideCam.zo = sideCam.getZ(); sideCam.yRotO = cy; sideCam.xRotO = cp;
        mc.setCameraEntity(sideCam);
        mc.options.hideGui = true;
    }

    /** 3인칭 확인용: 옆 3칸에서 플레이어를 바라보는 카메라 (HUD·손 숨김) */
    static void sideCam(Minecraft mc, boolean on, float angle) {
        if (!on) {
            mc.setCameraEntity(mc.player);
            mc.options.hideGui = false;
            return;
        }
        if (sideCam == null) sideCam = new net.minecraft.world.entity.decoration.ArmorStand(net.minecraft.world.entity.EntityType.ARMOR_STAND, mc.level);
        var p = mc.player;
        double yaw = Math.toRadians(p.getYRot() + angle);
        var at = p.position().add(-Math.sin(yaw) * 3.0, 1.1, Math.cos(yaw) * 3.0);
        sideCam.moveTo(at.x, at.y - sideCam.getEyeHeight(), at.z, (float) (p.getYRot() + angle + 180), 8f);
        sideCam.setYHeadRot(sideCam.getYRot());
        sideCam.xo = sideCam.getX(); sideCam.yo = sideCam.getY(); sideCam.zo = sideCam.getZ();
        sideCam.yRotO = sideCam.getYRot(); sideCam.xRotO = sideCam.getXRot();
        mc.setCameraEntity(sideCam);
        mc.options.hideGui = true;
    }

    static void medSetup(net.minecraft.server.level.ServerPlayer sp, net.minecraft.world.item.Item item) {
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(item, 3));
        sp.setHealth(10f);
        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.tycooncraft.registry.ModEffects.BLEEDING, 400, 1, false, false, true));
        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.tycooncraft.registry.ModEffects.GUNSHOT_WOUND, 2400, 1, false, false, true));
        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.tycooncraft.registry.ModEffects.LEG_INJURY, 600, 0, false, false, true));
    }

    /** v0.43.40 쌍권총: 서버처럼 왼쪽/오른쪽 총구 쪽에서 한 발 */
    private static void dualFire(Minecraft mc, boolean left) {
        var p = mc.player;
        net.minecraft.world.phys.Vec3 look = p.getViewVector(1f);
        net.minecraft.world.phys.Vec3 right = look.cross(new net.minecraft.world.phys.Vec3(0, 1, 0)).normalize();
        net.minecraft.world.phys.Vec3 from = p.getEyePosition().add(look.scale(0.85)).add(right.scale(left ? -0.3 : 0.3)).add(0, -0.17, 0);
        com.tycooncraft.client.BulletFx.spawn(new com.tycooncraft.network.TracerPayload(from, from.add(look.scale(20)), (byte) 0, (byte) 0, p.getId(), 16f, true));
        System.out.println("[AUTOTEST] v4340 dualFire left=" + left + " lastSide=" + com.tycooncraft.client.BulletFx.lastDualLeft
                + " tpLeft=" + com.tycooncraft.client.BulletFx.lastLeftOf(p.getId()) + " mzL=" + (com.tycooncraft.client.GunTpPose.muzzle(p.getId(), true) != null)
                + " mzR=" + (com.tycooncraft.client.GunTpPose.muzzle(p.getId(), false) != null) + " rigParts=" + com.tycooncraft.client.GunTpPose.rigParts);
    }

    private static void fxFire(Minecraft mc, float speed) {
        var p = mc.player;
        net.minecraft.world.phys.Vec3 look = p.getViewVector(1f);
        net.minecraft.world.phys.Vec3 right = look.cross(new net.minecraft.world.phys.Vec3(0, 1, 0)).normalize();
        net.minecraft.world.phys.Vec3 muzzle = p.getEyePosition().add(look.scale(0.85)).add(right.scale(0.24)).add(0, -0.17, 0);
        var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), p.getEyePosition().add(look.scale(40)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        com.tycooncraft.client.BulletFx.spawn(new com.tycooncraft.network.TracerPayload(muzzle, hit.getLocation(), (byte) 0,
                (byte) (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? 1 : 0), p.getId(), speed, true));
    }

    private static void lookAt(Minecraft mc, double x, double y, double z) {
        var p = mc.player;
        double dx = x - p.getX(), dy = y - p.getEyeY(), dz = z - p.getZ();
        p.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
        p.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
    }

    static net.minecraft.world.phys.Vec3 jetP0 = net.minecraft.world.phys.Vec3.ZERO, jetRight = net.minecraft.world.phys.Vec3.ZERO, jetFwd = net.minecraft.world.phys.Vec3.ZERO;
    static double jetMaxSide;

    private static void ride(Minecraft mc) {
        var v = mc.player.getVehicle();
        System.out.println("[AUTOTEST] client t=" + t + " ride=" + (v == null ? "none" : v.getType().toShortString())
                + String.format(" pos=%.1f,%.1f,%.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()));
    }

    /** 신규 콘텐츠: 몹·포탑, 낙하산, 전차, 전투기, 쌍권총, VSS, RPG */
    private static void later(Minecraft mc) {
        var o = mc.options;
        if (System.getenv("TC_PROTOONLY") != null && phaseT < 3352) phaseT = 3352;
        if (System.getenv("TC_FXONLY") != null && phaseT < 3828) phaseT = 3828;   // 로컬 디버그: 이펙트 구간만
        if (System.getenv("TC_ELECONLY") != null && phaseT < 4350) phaseT = 4350;
        if (System.getenv("TC_MEDONLY") != null && phaseT < 4206) phaseT = 4206;
        if (System.getenv("TC_SAWONLY") != null && phaseT < 4206) phaseT = 4206;
        if (System.getenv("TC_TRUCKONLY") != null && phaseT < 4706) phaseT = 4706;
        if (System.getenv("TC_SKINONLY") != null && phaseT < 4858) phaseT = 4858;
        if (System.getenv("TC_HILLONLY") != null && phaseT < 7718) phaseT = 7718;
        if (System.getenv("TC_FURNONLY") != null && phaseT < 8164) phaseT = 8164;
        if (System.getenv("TC_VWBONLY") != null && phaseT < 8236) phaseT = 8236;
        if (System.getenv("TC_XONLY") != null && phaseT < 8294) phaseT = 8294;
        if (System.getenv("TC_MONEYONLY") != null && phaseT < 8312) phaseT = 8312;
        if (System.getenv("TC_CARONLY") != null && phaseT < 8344) phaseT = 8344;
        if ((System.getenv("TC_SKINSHOW") != null || System.getenv("TC_FPONLY") != null) && phaseT < 8344) phaseT = 8344;
        if (System.getenv("TC_FPONLY") != null && phaseT > 8350 && phaseT < 8752) phaseT = 8752;
        if (System.getenv("TC_SKINSHOW") != null && phaseT > 8350 && phaseT < 8752) phaseT = 8752;
        if (System.getenv("TC_PRICEDUMP") != null && phaseT < 9000) {   // 가격표 뽑기만 하고 끝
            if (phaseT == 0) { phaseT = 1; return; }
            try { System.out.println("[AUTOTEST] pricedump " + com.tycooncraft.blackmarket.PriceDump.dump(java.nio.file.Path.of("price_dump.tsv").toAbsolutePath()).toAbsolutePath()); }
            catch (Exception ex) { ex.printStackTrace(); }
            System.out.println("[AUTOTEST] finished");
            phaseT = 9000;
            return;
        }
        if (System.getenv("TC_BANKONLY") != null) { if (phaseT < 2668) phaseT = 2668; else if (phaseT > 2730 && phaseT < 2959) phaseT = 2959; }
        if (System.getenv("TC_SAWONLY") != null && phaseT > 4212 && phaseT < 4556) phaseT = 4556;
        if (System.getenv("TC_POWONLY") != null && phaseT < 4078) phaseT = 4078;
        if (phaseT >= 8358 && phaseT < 8436 + 300 && hill != null && (phaseT - 8350) % 100 >= 8 && (phaseT - 8350) % 100 < 86) {   // v0.43.68 승용차 주행: 옆에서 보며 기록
            int run = (phaseT - 8350) / 100, r = (phaseT - 8350) % 100;
            if (r % 4 == 0) hillLog(mc, "c" + run);
            camAt(mc, hillVeh, 7.5, 1.4, 0);
            if (r == 30 || r == 60) shot(mc, "car" + run + "_hill" + r);
        }
        if (phaseT >= 7728 && phaseT < 8163 && hill != null) {   // v0.43.51 언덕 주행 중: 기록·장면 (판마다 110틱)
            int run = (phaseT - 7723) / 110, r = (phaseT - 7723) % 110;
            if (r >= 5 && r < 104) {
                if (r % 2 == 0) hillLog(mc, "r" + run);
                if (run != 1) {
                    camAt(mc, hillVeh, run == 3 ? 9 : 7, run == 3 ? 1.6 : 1.0, 0);
                    if (r % 6 == 3 && r > 8) shot(mc, "hill" + run + "_" + r);
                } else if (r % 6 == 3 && r > 8) shot(mc, "hill1_fp_" + r);
            }
        }
        if (System.getenv("TC_AUTOONLY") != null && phaseT < 4656) phaseT = 4656;
        if (System.getenv("TC_BOOKONLY") != null && phaseT < 4996) phaseT = 4996;
        if (System.getenv("TC_ARMONLY") != null && phaseT < 5052) phaseT = 5052;
        if (System.getenv("TC_VILLONLY") != null && phaseT < 5150) phaseT = 5150;
        if (System.getenv("TC_BMONLY") != null && phaseT < 5802) phaseT = 5802;
        if (System.getenv("TC_VARONLY") != null && phaseT < 6134) phaseT = 6134;
        if (System.getenv("TC_V28ONLY") != null && phaseT < 6956) phaseT = 6956;
        if (System.getenv("TC_FARONLY") != null && phaseT < 7230) phaseT = 7230;
        if (System.getenv("TC_UCONLY") != null && phaseT < 7430) phaseT = 7430;
        if (System.getenv("TC_ARMORONLY") != null && phaseT < 2976) phaseT = 2976;   // 로컬 디버그: 이펙트 구간만
        int s = phaseT;
        double g = -60;
        if (s > 3226 && s < 3300 && s % 2 == 0) serverDo(mc, V185Test::keepAirborne);
        if (s >= 3374 && s <= 3394 && s % 2 == 0) serverKeep(mc, V185Test::protoFire);   // 바닐라 착지 방지 (오버월드엔 수정이 없어 자꾸 내려앉음)
        if (s >= 8877 && s <= 8911 && (s - 8877) % 2 == 0) shot(mc, String.format("ign_seq_%02d", (s - 8877) / 2));   // v0.43.78 시동 동작 연속 사진
        switch (s) {
            case 1 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setPos(32, g + 3, -32);
            }
            case 5 -> lookAt(mc, 45, g + 1, -45);
            case 40 -> shot(mc, "18_gunners_turret");
            case 50 -> {
                mc.player.setPos(20, g + 2, -44);
                lookAt(mc, 21, g + 2, -60);
            }
            case 90 -> shot(mc, "19_boss_spider");
            case 100 -> {
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.player.setPos(0, g + 45, 0);
                mc.player.setDeltaMovement(0, 0, 0);
                mc.player.getAbilities().flying = false;
                mc.player.setXRot(20);
            }
            case 150 -> shot(mc, "20_parachute");
            case 175 -> {
                mc.player.setPos(10, g, -14.6);
                o.setCameraType(CameraType.FIRST_PERSON);
            }
            case 178 -> lookAt(mc, 10, g + 1.2, -20);
            case 182 -> KeyMapping.click(o.keyUse.getKey());
            case 195 -> {
                ride(mc);
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                key(o.keyUp, true);
                mc.player.setYRot(mc.player.getYRot() + 30);
            }
            case 240 -> shot(mc, "21_tank");
            case 245 -> KeyMapping.click(o.keyAttack.getKey());
            case 249 -> shot(mc, "22_tank_fire");
            case 265 -> key(o.keyUp, false);
            case 270 -> key(o.keyShift, true);
            case 274 -> key(o.keyShift, false);
            case 285 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setPos(-26.5, g, 32);
            }
            case 288 -> lookAt(mc, -30, g + 1.0, 30);
            case 292 -> KeyMapping.click(o.keyUse.getKey());
            case 305 -> {
                ride(mc);
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.player.setYRot(180);
                mc.player.setXRot(0);
                key(o.keyUp, true);
            }
            case 400 -> mc.player.setXRot(-12);
            case 440 -> {
                shot(mc, "23_jet_takeoff");
                ride(mc);
            }
            case 470 -> mc.player.setXRot(-4);
            case 478 -> {   // v0.38.3 배럴 롤: 옆으로 실제로 비켜나는지, 도는 중 다시 못 쓰는지
                var v = mc.player.getVehicle();
                if (v != null) {
                    jetP0 = v.position();
                    jetRight = net.minecraft.world.phys.Vec3.directionFromRotation(0, v.getYRot() + 90);
                    jetFwd = net.minecraft.world.phys.Vec3.directionFromRotation(0, v.getYRot());
                    jetMaxSide = 0;
                }
            }
            case 480 -> KeyMapping.click(o.keySwapOffhand.getKey());
            case 484 -> KeyMapping.click(o.keySwapOffhand.getKey());   // 도는 중 → 막혀야
            case 487 -> shot(mc, "24_jet_roll");
            case 506 -> System.out.printf("[AUTOTEST] v383 jetRoll started=%d blocked=%d maxSide=%.2f endSide=%.2f camRoll=%.0f maxSpeedKmh=%.0f speedNow=%.2f%n",
                    com.tycooncraft.vehicle.JetEntity.rollsStarted, com.tycooncraft.vehicle.JetEntity.rollsBlocked, com.tycooncraft.vehicle.JetEntity.maxRollSide,
                    mc.player.getVehicle() == null ? -1 : mc.player.getVehicle().position().subtract(jetP0).dot(jetRight),
                    com.tycooncraft.client.vehicle.VehicleKeys.lastCamRoll, com.tycooncraft.vehicle.JetEntity.MAX_SPEED * 72, mc.player.getVehicle() == null ? -1 : mc.player.getVehicle().getDeltaMovement().length());
            case 510 -> {
                shot(mc, "24b_jet_flying");
                ride(mc);
            }
            case 515 -> KeyMapping.click(o.keyUse.getKey());
            case 519 -> shot(mc, "25_jet_missile");
            // 1인칭 조종석 시점: 수평 / 기수 올림 / 기수 내림
            case 520 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setXRot(0);
            }
            case 523 -> {
                shot(mc, "25b_jet_fp_level");
                var v = mc.player.getVehicle();
                if (v != null) System.out.printf("[AUTOTEST] jet fp eyeRel=%.2f,%.2f,%.2f xRot=%.1f%n", mc.player.getEyePosition().x - v.getX(),
                        mc.player.getEyePosition().y - v.getY(), mc.player.getEyePosition().z - v.getZ(), v.getXRot());
            }
            case 524 -> {
                mc.player.setXRot(-25);
                KeyMapping.click(o.keySwapOffhand.getKey());   // 1인칭 배럴 롤: 시점도 돎
            }
            case 529 -> {
                shot(mc, "25e_jet_fp_roll");
                System.out.printf("[AUTOTEST] v383 fpRoll camRoll=%.0f%n", com.tycooncraft.client.vehicle.VehicleKeys.lastCamRoll);
            }
            case 534 -> {
                shot(mc, "25c_jet_fp_up");
                var v = mc.player.getVehicle();
                if (v != null) System.out.printf("[AUTOTEST] jet fp up eyeY=%.2f xRot=%.1f%n", mc.player.getEyePosition().y - v.getY(), v.getXRot());
            }
            case 535 -> mc.player.setXRot(20);
            case 545 -> {
                shot(mc, "25d_jet_fp_down");
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 548 -> key(o.keyUp, false);
            case 549 -> key(o.keyShift, true);
            case 552 -> {
                key(o.keyShift, false);
                ride(mc);
            }
            case 555 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.player.getInventory().selected = 2;
                mc.player.setXRot(5);
            }
            case 580 -> shot(mc, "26_dual_pistols");
            case 585 -> key(o.keyAttack, true);
            case 590 -> shot(mc, "26b_dual_fire_a");
            case 591 -> shot(mc, "26c_dual_fire_b");
            case 600 -> key(o.keyAttack, false);
            case 610 -> mc.player.getInventory().selected = 1;
            case 622 -> key(o.keyUse, true);
            case 644 -> shot(mc, "27_vss_scope");
            case 646 -> key(o.keyUse, false);
            case 655 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.FIRE_MODE.getKey());   // v0.38: B 사격 모드
            case 665 -> key(o.keyAttack, true);
            case 672 -> {
                shot(mc, "27b_vss_auto");
                System.out.println("[AUTOTEST] vss mode=" + com.tycooncraft.gun.GunItem.fireMode(mc.player.getMainHandItem()));
            }
            case 680 -> key(o.keyAttack, false);
            case 690 -> mc.player.getInventory().selected = 3;
            case 705 -> shot(mc, "28_rpg");
            case 708 -> key(o.keyAttack, true);
            case 710 -> key(o.keyAttack, false);
            case 713 -> shot(mc, "29_rpg_fire");
            // ── v0.12: 자동 굴착기, 연막탄, 섬광탄 (통합 서버에서 직접 순간이동·지급) ──
            case 740 -> serverDo(mc, sp -> {   // v0.43.30 되살린 굴착기·컨베이어 보기
                var m = AutoTest.miner;
                if (m != null) System.out.println("[AUTOTEST] v4330 miner seen x=" + String.format("%.1f", m.getX()));
                // 컨베이어 줄(z=30, x -34~-26)과 굴착기가 판 터널 입구(x=-24, z=22)를 남쪽 위에서 내려다봄
                sp.teleportTo(sp.serverLevel(), -21.5, g + 5.5, 37.5, 160f, 38f);
            });
            case 775 -> shot(mc, "30_miner");
            case 776 -> serverDo(mc, sp -> { com.tycooncraft.block.CheckpointBlock.placeAll(sp.serverLevel(), new net.minecraft.core.BlockPos(-22, (int) g, 34), net.minecraft.core.Direction.SOUTH);
                sp.teleportTo(sp.serverLevel(), -20.0, g + 1.6, 39.5, 155f, 10f); });   // v0.43.86 검문대 (3×3) 비스듬히 정면
            case 779 -> shot(mc, "30b_checkpoint");
            case 780 -> serverDo(mc, sp -> {
                sp.getInventory().setItem(4, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.SMOKE_GRENADE.get(), 4));
                sp.getInventory().setItem(5, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.FLASH_GRENADE.get(), 4));
                sp.getInventory().selected = 4;
                sp.teleportTo(sp.serverLevel(), 0.5, g, 40.5, 0f, -10f);
            });
            case 790 -> mc.player.getInventory().selected = 4;
            case 805 -> shot(mc, "30b_grenade_held");
            case 808 -> KeyMapping.click(o.keyUse.getKey());
            case 880 -> {
                mc.player.setXRot(5);
                shot(mc, "31_smoke");
            }
            case 884 -> serverDo(mc, sp -> {
                sp.getInventory().selected = 5;
                sp.teleportTo(sp.serverLevel(), 0.5, g, 70.5, 0f, 20f);
            });
            case 892 -> mc.player.getInventory().selected = 5;
            case 900 -> KeyMapping.click(o.keyUse.getKey());
            case 953 -> shot(mc, "32_flash");
            case 958 -> System.out.println("[AUTOTEST] client flashed=" + mc.player.hasEffect(com.tycooncraft.registry.ModEffects.FLASHED));
            // ── v0.13: 보스 3종 관찰 ──
            case 1022 -> serverDo(mc, sp -> view(sp, AutoTest.golem, 9, 4, g));
            case 1060 -> shot(mc, "34_golem");
            // ── 총 쥐는 자세: 1인칭 팔 + 3인칭 ──
            case 1146 -> serverDo(mc, sp -> {
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                sp.teleportTo(sp.serverLevel(), 0.5, g, -60.5, 180f, 0f);
                sp.getInventory().setItem(7, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RIFLE.get()));
                sp.getInventory().setItem(8, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.PISTOL.get()));
            });
            case 1160 -> {
                mc.player.getInventory().selected = 7;
                o.setCameraType(CameraType.FIRST_PERSON);
            }
            case 1180 -> shot(mc, "37_fp_rifle");
            case 1182 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 1192 -> shot(mc, "37b_tp_rifle");
            case 1194 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.player.getInventory().selected = 8;
            }
            case 1214 -> shot(mc, "38_fp_pistol");
            case 1216 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 1226 -> shot(mc, "38b_tp_pistol");
            case 1228 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.player.getInventory().selected = 1;
            }
            case 1245 -> shot(mc, "39_fp_vss");
            case 1247 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 1257 -> shot(mc, "39b_tp_vss");
            case 1259 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 1264 -> key(o.keyAttack, true);
            case 1268 -> shot(mc, "39c_fp_vss_fire");
            case 1274 -> key(o.keyAttack, false);
            case 1282 -> serverDo(mc, sp -> view(sp, AutoTest.wither, 12, 3, g));
            case 1315 -> shot(mc, "40_wither");
            case 1318 -> serverDo(mc, sp -> view(sp, AutoTest.dragon, 30, 6, g));
            case 1350 -> shot(mc, "41_dragon");
            case 1356 -> serverDo(mc, sp -> view(sp, AutoTest.wither, 6, 0.5, g));
            case 1385 -> shot(mc, "40b_wither_close");
            case 1388 -> serverDo(mc, sp -> view(sp, AutoTest.dragon, 18, 3, g));
            case 1420 -> shot(mc, "41b_dragon_close");
            // ── 외형 확인용 정지 개체 촬영 ──
            case 1428 -> serverDo(mc, sp -> {
                var sl = sp.serverLevel();
                var w = net.minecraft.world.entity.EntityType.WITHER.create(sl);
                w.moveTo(0.5, g + 2.5, 92.5, 0, 0);
                w.setYHeadRot(0);
                w.setNoAi(true);
                sl.addFreshEntity(w);
                display = w;
                sp.removeAllEffects();
                sp.teleportTo(sl, 0.5, g + 3.2, 100.5, 180f, 4f);
            });
            case 1452 -> shot(mc, "42_wither_portrait");
            case 1454 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), 6.5, g + 4.5, 98.5, 140f, 12f));
            case 1472 -> shot(mc, "42b_wither_angle");
            case 1474 -> serverDo(mc, sp -> {
                var sl = sp.serverLevel();
                if (display != null) display.discard();
                var d = net.minecraft.world.entity.EntityType.ENDER_DRAGON.create(sl);
                d.moveTo(0.5, g + 7, 70.5, 0, 0);
                d.setNoAi(true);
                sl.addFreshEntity(d);
                display = d;
                sp.teleportTo(sl, 14.5, g + 10, 88.5, 142f, 14f);
            });
            case 1500 -> shot(mc, "43_dragon_portrait");
            case 1502 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), -12.5, g + 12, 62.5, -125f, 18f));
            case 1522 -> shot(mc, "43b_dragon_side");
            // ── v0.14.2 드래곤 신규 패턴 촬영 ──
            case 1526 -> serverDo(mc, sp -> {
                var sl = sp.serverLevel();
                if (display != null) display.discard();
                sp.getAbilities().invulnerable = true;
                var d = net.minecraft.world.entity.EntityType.ENDER_DRAGON.create(sl);
                d.moveTo(0.5, g + 18, 64.5, 0, 0);
                sl.addFreshEntity(d);
                display = d;
                AutoTest.dummyVillagerAt(sl, 0.5, 44.5);
                sp.teleportTo(sl, 26.5, g + 9, 48.5, 110f, 8f);
            });
            case 1532 -> serverDo(mc, sp -> com.tycooncraft.mob.VanillaBossBuffs.forceMove((net.minecraft.world.entity.boss.enderdragon.EnderDragon) display, 1));
            case 1550 -> shot(mc, "44_dragon_rush_charge");
            case 1562 -> shot(mc, "44b_dragon_rush");
            case 1590 -> serverDo(mc, sp -> com.tycooncraft.mob.VanillaBossBuffs.forceMove((net.minecraft.world.entity.boss.enderdragon.EnderDragon) display, 2));
            case 1618 -> shot(mc, "45_dragon_dive_rise");
            case 1631 -> shot(mc, "45b_dragon_dive_impact");
            case 1650 -> serverDo(mc, sp -> com.tycooncraft.mob.VanillaBossBuffs.forceMove((net.minecraft.world.entity.boss.enderdragon.EnderDragon) display, 3));
            case 1680 -> shot(mc, "46_dragon_sweep");
            case 1712 -> serverDo(mc, sp -> ((net.minecraft.world.entity.LivingEntity) display).setHealth(((net.minecraft.world.entity.LivingEntity) display).getMaxHealth() * 0.45f));
            case 1750 -> shot(mc, "47_dragon_awaken_charge");
            case 1773 -> shot(mc, "47b_dragon_awaken_blast");
            case 1790 -> shot(mc, "47c_dragon_red_lightning");
            case 1800 -> serverDo(mc, sp -> com.tycooncraft.mob.VanillaBossBuffs.forceMove((net.minecraft.world.entity.boss.enderdragon.EnderDragon) display, 1));
            case 1836 -> shot(mc, "48_dragon_p2_rush");
            case 1860 -> {
                serverDo(mc, sp -> System.out.println("[AUTOTEST] dragon moves dstats=" + java.util.Arrays.toString(com.tycooncraft.mob.VanillaBossBuffs.DSTATS)
                        + " rests=" + com.tycooncraft.mob.VanillaBossBuffs.REST_COUNT + " landings=" + com.tycooncraft.mob.VanillaBossBuffs.LAND_COUNT));
                if (display != null) serverDo(mc, sp -> display.discard());
            }
            // ── v0.15: 공장(높인 컨베이어·투입구) 촬영 ──
            case 1866 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), 101.5, g + 3.2, 144.5, 200f, 30f));
            case 1890 -> shot(mc, "50_factory");
            case 1892 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), 107.5, g + 1.6, 141.2, 155f, 25f));
            case 1910 -> shot(mc, "50b_factory_close");
            // ── 배: 갑판 위에 서서 출항 ──
            case 1912 -> serverDo(mc, sp -> {
                var sl = sp.serverLevel();
                // 수조 안 새 배 (서버 테스트가 끝난 뒤 다시 지어서 조립)
                for (int x = 100; x <= 124; x++) for (int z = 100; z <= 124; z++) for (int y = -1; y <= 3; y++) {
                    var p = new net.minecraft.core.BlockPos(x, (int) g + y, z);
                    if (y == -1) sl.setBlock(p, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
                    else if (!sl.getBlockState(p).isAir() && !(sl.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) sl.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
                V15Test.buildShipAt(sl, 0);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                sp.teleportTo(sl, 111.5, g + 0.2, 109.5, 0f, 10f);
            });
            case 1925 -> serverDo(mc, sp -> V15Test.assembleClientShip(sp.serverLevel()));
            case 1935 -> V15Test.logClient(mc, "start");
            case 1940 -> serverDo(mc, sp -> V15Test.clientShipInput(1, 0));
            case 1975 -> shot(mc, "51_ship_deck");
            case 1990 -> V15Test.logClient(mc, "sailing");
            case 1995 -> serverDo(mc, sp -> V15Test.clientShipInput(0.7f, 1));
            case 2030 -> {
                V15Test.logClient(mc, "turning");
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 2045 -> shot(mc, "52_ship_turn_tp");
            case 2047 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 2050 -> serverDo(mc, sp -> V15Test.clientShipInput(0, 0));
            case 2054 -> serverDo(mc, sp -> {
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
                var cs = V15Test.clientShip;
                if (cs != null) sp.teleportTo(sp.serverLevel(), cs.getX() + 9, g + 6, cs.getZ() - 7, 50f, 25f);
            });
            case 2075 -> shot(mc, "53_ship_outside");
            case 2110 -> serverDo(mc, sp -> V15Test.dockClientShip(sp));
            case 2125 -> shot(mc, "54_ship_docked");
            // ── v0.15.2: 눈에 보이는 총알 + 로켓 방향 ──
            case 2130 -> serverDo(mc, sp -> {
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
                sp.teleportTo(sp.serverLevel(), 60.5, g + 3, 60.5, 90f, 0f);   // 서쪽(-X)을 봄
                sp.getInventory().selected = 2;
            });
            case 2140 -> serverDo(mc, sp -> {
                var sl = sp.serverLevel();
                // 옆에서 보이는 사격선: 동쪽으로 날아가는 로켓/포탄 + 총알 연사
                for (int i = 0; i < 3; i++) {
                    var r = com.tycooncraft.entity.RocketEntity.create(com.tycooncraft.registry.ModEntities.ROCKET.get(), sl, null,
                            new net.minecraft.world.phys.Vec3(48 + i * 2, g + 2.5 + i * 0.8, 52), new net.minecraft.world.phys.Vec3(0.9, 0.05 * i, 0), i, 0.5f);
                    sl.addFreshEntity(r);
                }
                var from = new net.minecraft.world.phys.Vec3(46, g + 1.6, 66);
                for (int i = 0; i < 6; i++)
                    com.tycooncraft.gun.Ballistics.shoot(sl, null, from.add(0, i * 0.15, 0), new net.minecraft.world.phys.Vec3(1, 0.01 * i, 0), 60, 0, 0, 1f, false, true,
                            sl.damageSources().generic(), e -> false);
            });
            case 2141 -> shot(mc, "55_bullets_rockets");
            case 2143 -> V15Test.logClientFx();
            // ── v0.16: 갱단 무장 트럭 ──
            case 2150 -> serverDo(mc, sp -> {
                var sl = sp.serverLevel();
                V16Test.clientTruck = com.tycooncraft.registry.ModEntities.GANG_TRUCK.get().spawn(sl, new net.minecraft.core.BlockPos(-20, (int) g, 22), net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED);
                V16Test.clientTarget = AutoTest.dummyAt(sl, -20.5, 50.5);
                sp.teleportTo(sl, -38.5, g + 5, 36.5, -108f, 16f);
            });
            case 2165 -> shot(mc, "56_gang_truck");
            case 2166, 2180, 2200, 2220 -> serverDo(mc, sp -> {
                if (V16Test.clientTruck != null && V16Test.clientTruck.isAlive()) V16Test.clientTruck.setTarget(V16Test.clientTarget);
            });
            case 2205 -> shot(mc, "57_gang_truck_chase");
            case 2170, 2230 -> serverDo(mc, sp -> {
                if (V16Test.clientTruck != null) { V16Test.crew0.clear(); V16Test.diag("client", sp.serverLevel(), V16Test.clientTruck); }
            });
            case 2235 -> shot(mc, "58_gang_truck_firing");
            case 2240 -> serverDo(mc, sp -> {
                if (V16Test.clientTruck != null) V16Test.clientTruck.discard();
            });
            case 2245 -> serverDo(mc, sp -> com.tycooncraft.world.StructureBuilder.hideout(sp.serverLevel(), new net.minecraft.core.BlockPos(-70, (int) g, -10)));
            case 2250 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), -27.5, g + 17, 33.5, 135f, 28f));
            case 2290 -> shot(mc, "59_gang_hideout");
            case 2292 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), -54.5, g + 6, 33.5, 180f, 14f));
            case 2325 -> shot(mc, "59b_gang_hideout_gate");
            // ── v0.16: 산업 (신규 기계·광석 + 아이템 액자) ──
            case 2350 -> shot(mc, "60_industry_items");
            case 2352 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), -19.5, g + 1.6, -36.5, 180f, 10f));
            case 2370 -> shot(mc, "61_industry_machines");
            // ── v0.16: 부유체 운송기 (땅 위에서 떠오름) ──
            case 2375 -> serverDo(mc, sp -> {
                AirshipTest.clientBuild(sp.serverLevel(), (int) g);
                sp.teleportTo(sp.serverLevel(), 31.5, g + 4, -52.5, 150f, 8f);
            });
            case 2378, 2390, 2400, 2410, 2420, 2430 -> serverDo(mc, sp -> AirshipTest.clientInput(0, 1));
            case 2380 -> shot(mc, "62_airship_ground");
            case 2440 -> serverDo(mc, sp -> AirshipTest.clientInput(0, 0));
            case 2441 -> serverDo(mc, sp -> sp.teleportTo(sp.serverLevel(), 33.5, g + 3, -50.5, 148f, -12f));
            case 2445 -> shot(mc, "63_airship_flying");
            case 2450 -> serverDo(mc, sp -> {
                if (AirshipTest.clientShip != null) System.out.printf("[AUTOTEST] v16 clientair y=%.2f fuel=%d%n", AirshipTest.clientShip.getY() - g, AirshipTest.clientShip.fuel());
            });
            // ── v0.16: 방공 요격 포대 ──
            case 2455 -> serverDo(mc, sp -> {
                CiwsTest.clientSetup(sp.serverLevel(), (int) g);
                sp.teleportTo(sp.serverLevel(), 7.5, g + 2.5, -80.5, 124f, -8f);
            });
            case 2462, 2470, 2478, 2486 -> serverDo(mc, sp -> CiwsTest.clientRocket(sp.serverLevel(), (int) g));
            case 2468 -> shot(mc, "64_ciws_tracking");
            case 2476 -> shot(mc, "65_ciws_intercept");
            case 2500 -> serverDo(mc, sp -> System.out.println("[AUTOTEST] v16 clientciws kills=" + com.tycooncraft.turret.Interceptor.KILLS + " shots=" + com.tycooncraft.turret.Interceptor.SHOTS));
            // ── v0.16.7: 조종석 1인칭 — 타륜을 잡은 손, 왼쪽으로 감기 ──
            case 2505 -> serverDo(mc, sp -> AirshipTest.clientSeat(sp, (int) g));
            case 2515 -> {
                mc.player.setYRot(0f);
                mc.player.setXRot(18f);
                mc.options.keyLeft.setDown(true);
            }
            case 2540 -> shot(mc, "66_helm_first_person_left");
            case 2542 -> {
                mc.options.keyLeft.setDown(false);
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            }
            case 2560 -> shot(mc, "67_helm_seat_third_person");
            case 2562 -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                serverDo(mc, sp -> sp.stopRiding());
            }
            case 2569 -> serverDo(mc, sp -> System.out.printf("[AUTOTEST] v16 dismount onDeck=%s y=%.2f shipY=%.2f%n",
                    AirshipTest.seatShip != null && AirshipTest.seatShip.standingOn(sp, 0.3), sp.getY(), AirshipTest.seatShip == null ? 0 : AirshipTest.seatShip.getY()));
            // ── v0.16.9: 왼손 총 금지 ──
            case 2571 -> serverDo(mc, sp -> sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RPG.get())));
            case 2580 -> serverDo(mc, sp -> System.out.println("[AUTOTEST] v16 offhand rpgStillInOffhand=" + sp.getOffhandItem().is(com.tycooncraft.registry.ModItems.RPG.get())
                    + " rpgInBag=" + sp.getInventory().contains(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RPG.get())) + " blocked=" + com.tycooncraft.gun.GunEvents.OFFHAND_BLOCKED));
            // ── v0.17: 총기 파츠 모습 + 바지·전투화 ──
            case 2585 -> serverDo(mc, sp -> {
                var sl = sp.serverLevel();
                int y = (int) g, z = -52;
                Object[][] guns = {{com.tycooncraft.registry.ModItems.RIFLE.get(), new com.tycooncraft.gun.GunPart[]{com.tycooncraft.gun.GunPart.SCOPE, com.tycooncraft.gun.GunPart.VERTICAL_GRIP, com.tycooncraft.gun.GunPart.EXTENDED_MAG, com.tycooncraft.gun.GunPart.HEAVY_BARREL, com.tycooncraft.gun.GunPart.BRASS_CATCHER}},
                        {com.tycooncraft.registry.ModItems.SMG.get(), new com.tycooncraft.gun.GunPart[]{com.tycooncraft.gun.GunPart.RED_DOT, com.tycooncraft.gun.GunPart.VERTICAL_GRIP, com.tycooncraft.gun.GunPart.MAG_COUPLER}},
                        {com.tycooncraft.registry.ModItems.PISTOL.get(), new com.tycooncraft.gun.GunPart[]{com.tycooncraft.gun.GunPart.RED_DOT, com.tycooncraft.gun.GunPart.EXTENDED_MAG, com.tycooncraft.gun.GunPart.RAPID_TRIGGER}},
                        {com.tycooncraft.registry.ModItems.SHOTGUN.get(), new com.tycooncraft.gun.GunPart[]{com.tycooncraft.gun.GunPart.RED_DOT, com.tycooncraft.gun.GunPart.EXTENDED_MAG, com.tycooncraft.gun.GunPart.HEAVY_BARREL}},
                        {com.tycooncraft.registry.ModItems.SMG.get(), new com.tycooncraft.gun.GunPart[]{com.tycooncraft.gun.GunPart.COMPENSATOR, com.tycooncraft.gun.GunPart.HOLO_SIGHT, com.tycooncraft.gun.GunPart.LASER_SIGHT, com.tycooncraft.gun.GunPart.ANGLED_GRIP, com.tycooncraft.gun.GunPart.DRUM_MAG}},
                        {com.tycooncraft.registry.ModItems.RIFLE.get(), new com.tycooncraft.gun.GunPart[]{com.tycooncraft.gun.GunPart.COMPENSATOR, com.tycooncraft.gun.GunPart.HOLO_SIGHT, com.tycooncraft.gun.GunPart.LASER_SIGHT, com.tycooncraft.gun.GunPart.ANGLED_GRIP, com.tycooncraft.gun.GunPart.DRUM_MAG}}};   // v0.43.19 새 파츠
                for (int i = 0; i < guns.length; i++) {
                    var wall = new net.minecraft.core.BlockPos(-24 + (i % 3) * 2, y + 2 - (i / 3) * 2, z);
                    sl.setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    var st = new net.minecraft.world.item.ItemStack((net.minecraft.world.item.Item) guns[i][0]);
                    for (var p : (com.tycooncraft.gun.GunPart[]) guns[i][1]) com.tycooncraft.gun.GunParts.install(st, p);
                    var frame = new net.minecraft.world.entity.decoration.ItemFrame(sl, wall.south(), net.minecraft.core.Direction.SOUTH);
                    frame.setItem(st, false);
                    sl.addFreshEntity(frame);
                }
                sp.teleportTo(sl, -21.5, g + 2.2, z + 4.6, 180f, 22f);   // v0.43.19: 아랫줄(새 파츠)도 보이게
            });
            case 2605 -> shot(mc, "68_gun_parts_wall");
            case 2607 -> serverDo(mc, sp -> {
                var st = new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RIFLE.get());
                for (var p : new com.tycooncraft.gun.GunPart[]{com.tycooncraft.gun.GunPart.SCOPE, com.tycooncraft.gun.GunPart.VERTICAL_GRIP, com.tycooncraft.gun.GunPart.EXTENDED_MAG, com.tycooncraft.gun.GunPart.HEAVY_BARREL})
                    com.tycooncraft.gun.GunParts.install(st, p);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, st);
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.HELMET_3.get()));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.VEST_3.get()));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.PANTS_3.get()));
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.BOOTS_3.get()));
                sp.teleportTo(sp.serverLevel(), -21.5, g + 1, -45.5, 0f, 10f);
            });
            case 2620 -> shot(mc, "69_parts_first_person");
            case 2622 -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            case 2640 -> shot(mc, "70_armor_set3_third_person");
            case 2642 -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                serverDo(mc, sp -> {
                    sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.PANTS_1.get()));
                    sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.BOOTS_2.get()));
                    sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.VEST_1.get()));
                    sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.HELMET_1.get()));
                });
            }
            case 2645 -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            case 2665 -> shot(mc, "71_armor_set1_third_person");
            case 2667 -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                serverDo(mc, sp -> {
                    for (var slot : net.minecraft.world.entity.EquipmentSlot.values())
                        if (slot.isArmor()) sp.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
                    sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                });
            }
            // ── v0.18: 은행 (저축·송금·경매) ──
            case 2670 -> serverDo(mc, BankTest::run);
            case 2674 -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            case 2682 -> mc.getToasts().clear();
            case 2684 -> shot(mc, "72_inventory_bank_button");
            case 2686 -> com.tycooncraft.client.BankClient.open();
            case 2690 -> { if (mc.screen instanceof com.tycooncraft.client.BankScreen b) b.demo(0, 0); }
            case 2698 -> shot(mc, "73_bank_account");
            case 2700 -> { if (mc.screen instanceof com.tycooncraft.client.BankScreen b) b.demo(1, 0); }
            case 2706 -> shot(mc, "74_bank_transfer");
            case 2708 -> { if (mc.screen instanceof com.tycooncraft.client.BankScreen b) b.demo(2, 0); }
            case 2716 -> shot(mc, "75_bank_auction");
            case 2718 -> { if (mc.screen instanceof com.tycooncraft.client.BankScreen b) b.demo(2, 1); }
            case 2726 -> shot(mc, "76_bank_auction_sell");
            case 2728 -> {
                System.out.println("[AUTOTEST] v18 screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName())
                        + " synced=" + (com.tycooncraft.client.BankClient.last != null) + " auctions=" + (com.tycooncraft.client.BankClient.last == null ? -1 : com.tycooncraft.client.BankClient.last.auctions().size()));
                mc.setScreen(null);
            }
            // ── v0.18: 폐공장 지하실 + 골렘, 갱단 드롭, 스코프 전환 ──
            case 2732 -> serverDo(mc, V18Test::build);
            case 2748 -> mc.getToasts().clear();
            case 2750 -> shot(mc, "77_ruin_basement_golem");
            case 2752 -> serverDo(mc, V18Test::kill);
            case 2760 -> serverDo(mc, V18Test::check);
            // ── v0.18: 총기 제작대 ──
            case 2764 -> serverDo(mc, GunWorkbenchTest::run);
            case 2770 -> mc.getToasts().clear();
            case 2766 -> {
                int rifle = 0;
                for (int i = 0; i < com.tycooncraft.gun.GunCrafting.all().size(); i++)
                    if (com.tycooncraft.gun.GunCrafting.all().get(i).result().is(com.tycooncraft.registry.ModItems.RIFLE.get())) rifle = i;
                com.tycooncraft.client.GunWorkbenchScreen.select(0, rifle);
            }
            case 2774 -> shot(mc, "78_gun_workbench");
            case 2775 -> com.tycooncraft.client.GunWorkbenchScreen.select(3, -1);
            case 2777 -> shot(mc, "78b_gun_workbench_parts");
            case 2778 -> { if (mc.player != null) mc.player.closeContainer(); }
            case 2779 -> serverDo(mc, GunWorkbenchTest::showcase);
            case 2790 -> mc.getToasts().clear();
            case 2794 -> shot(mc, "80_gun_workbench_block");
            case 2795 -> serverDo(mc, GunWorkbenchTest::showItems);
            case 2799 -> shot(mc, "81_new_item_textures");
            case 2801 -> { if (mc.player != null) mc.player.closeContainer(); }
            // ── v0.18.3: 트럭 운전수, 쌍권총, 경찰 방패 ──
            case 2803 -> serverDo(mc, V183Test::setup);
            case 2880 -> serverDo(mc, V183Test::check);
            case 2888 -> mc.getToasts().clear();
            case 2892 -> shot(mc, "79_police_shield");
            case 2894 -> serverDo(mc, V183Test::cleanup);
            // ── v0.18.5: 동맹·포탑·디스트로이어·물가·진압용 방패 ──
            case 2900 -> serverDo(mc, V185Test::setup);
            case 2912 -> { mc.getToasts().clear(); if (mc.player != null) mc.player.getInventory().selected = 0; }
            case 2928 -> shot(mc, "82_riot_shield_fp");
            case 2930 -> net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), true);
            case 2942 -> shot(mc, "83_riot_shield_block_fp");
            case 2944 -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            case 2950 -> shot(mc, "84_riot_shield_block_3p");
            case 2952 -> {
                net.minecraft.client.KeyMapping.set(mc.options.keyUse.getKey(), false);
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            }
            case 2958 -> shot(mc, "85_riot_shield_3p_back");
            case 2959 -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            case 2960 -> serverDo(mc, V185Test::check);
            case 2962 -> com.tycooncraft.client.BankClient.open();
            case 2966 -> { if (mc.screen instanceof com.tycooncraft.client.BankScreen b) b.demo(3, 0); }
            case 2972 -> shot(mc, "86_bank_alliance");
            case 2974 -> mc.setScreen(null);
            // ── v0.18.7: 공장 키트 ──
            case 2978 -> serverDo(mc, V185Test::kit);
            case 2990 -> mc.getToasts().clear();
            case 2982 -> serverDo(mc, sp -> {   // v0.31: 방어력 40 HUD (저거너트 + 보호 IV 풀세트)
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.getAbilities().flying = true; sp.getAbilities().mayfly = true; sp.onUpdateAbilities();
                var prot = sp.serverLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION);
                net.minecraft.world.item.Item[] set = {com.tycooncraft.registry.ModItems.HELMET_4.get(), com.tycooncraft.registry.ModItems.VEST_4.get(), com.tycooncraft.registry.ModItems.JUGGERNAUT_LEGGINGS.get(), com.tycooncraft.registry.ModItems.COMBAT_BOOTS.get()};
                net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
                for (int k = 0; k < 4; k++) { var st = new net.minecraft.world.item.ItemStack(set[k]); st.enchant(prot, k == 3 ? 2 : 4); sp.setItemSlot(slots[k], st); }
                sp.getInventory().selected = 0;
                sp.getInventory().setItem(0, sp.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).copy());
            });
            case 2986 -> { shot(mc, "v31_armor_hud"); serverDo(mc, sp -> System.out.println("[AUTOTEST] v310 hud serverArmor=" + sp.getArmorValue() + " clientArmor=" + mc.player.getArmorValue() + " mode=" + sp.gameMode.getGameModeForPlayer())); }
            case 2987 -> serverDo(mc, sp -> {
                for (var sl : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET})
                    sp.setItemSlot(sl, net.minecraft.world.item.ItemStack.EMPTY);
                sp.getInventory().setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            });
            case 3216 -> serverDo(mc, V185Test::bash);
            case 3220 -> serverDo(mc, V185Test::bashCheck);
            case 3226 -> serverDo(mc, V185Test::dragonRest);
            case 3300 -> serverDo(mc, V185Test::dragonRestCheck);
            // ── v0.18.9: CCTV ──
            case 3306 -> serverDo(mc, V185Test::cctv);
            case 3316 -> { mc.getToasts().clear(); shot(mc, "89_cctv_screen_block");
                System.out.println("[AUTOTEST] v189 clientScreen=" + mc.level.getBlockState(V185Test.cctvScreen) + " at " + V185Test.cctvScreen + " player=" + mc.player.blockPosition() + " yaw=" + mc.player.getYRot()); }
            case 3318 -> com.tycooncraft.client.cctv.CctvView.open(V185Test.cctvScreen, V185Test.cctvLinks);
            case 3320 -> { mc.player.setYRot(mc.player.getYRot() + 45f); mc.player.setXRot(mc.player.getXRot() + 15f); }
            case 3326 -> {
                shot(mc, "90_cctv_cam1");
                var cam = mc.getCameraEntity();
                var be = mc.level.getBlockEntity(V185Test.cctvLinks.get(0)) instanceof com.tycooncraft.cctv.CctvBlockEntity b ? b : null;
                System.out.println(String.format("[AUTOTEST] v381 cctvSync frames=%d viewYaw=%.1f headYaw=%.1f viewPitch=%.1f headPitch=%.1f", com.tycooncraft.client.cctv.CctvView.frameSyncs,
                        cam.getYRot(), be == null ? -999 : be.shownYaw, cam.getXRot(), be == null ? -999 : be.shownPitch));
            }
            case 3328 -> com.tycooncraft.client.cctv.CctvView.select(1);
            case 3336 -> shot(mc, "91_cctv_cam2");
            case 3338 -> com.tycooncraft.client.cctv.CctvView.select(2);
            case 3342 -> shot(mc, "92_cctv_no_signal");
            case 3344 -> {
                System.out.println("[AUTOTEST] v189 view active=" + com.tycooncraft.client.cctv.CctvView.active() + " index=" + com.tycooncraft.client.cctv.CctvView.index()
                        + " signal=" + com.tycooncraft.client.cctv.CctvView.signal());
                com.tycooncraft.client.cctv.CctvView.close();
            }
            case 3345 -> serverDo(mc, V185Test::cctvHeadCheck);
            case 3351 -> shot(mc, "92b_cctv_head");
            case 3352 -> serverDo(mc, V185Test::vehicleArmor);
            // ── v0.19.0: 프로토 디스트로이어 ──
            case 3354 -> serverDo(mc, V185Test::protoSetup);
            case 3362 -> o.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 3366 -> mc.player.setYRot(mc.player.getYRot() + 70f);   // v0.38.1 시선을 확 돌림 → 상체·팔이 바로 따라와야
            case 3368 -> System.out.println(String.format("[AUTOTEST] v381 protoTwist twist=%.1f riderRel=%.1f", com.tycooncraft.client.mech.ProtoClient.Model.lastTwist,
                    net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - ((net.minecraft.world.entity.LivingEntity) mc.player.getVehicle()).yBodyRot)));
            case 3369 -> shot(mc, "93a_proto_twist");
            case 3372 -> { mc.getToasts().clear(); shot(mc, "93_proto_ride"); }
            case 3386 -> shot(mc, "94_proto_fire");
            case 3396 -> serverKeep(mc, V185Test::protoRockets);
            case 3404 -> shot(mc, "95_proto_rockets");
            case 3410 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 3418 -> shot(mc, "95b_proto_firstperson");
            case 3412, 3414, 3416 -> serverKeep(mc, V185Test::protoFire);
            case 3419 -> key(o.keyUp, true);
            case 3426 -> {
                shot(mc, "95c_cockpit_walk");
                System.out.println("[AUTOTEST] v283 cockpit frames=" + com.tycooncraft.client.mech.CockpitHud.frames);
            }
            case 3428 -> { key(o.keyUp, false); o.setCameraType(CameraType.THIRD_PERSON_BACK); }
            case 3430 -> { serverKeep(mc, V185Test::protoSlam); key(o.keyJump, true); }
            case 3433 -> key(o.keyJump, false);
            case 3446 -> shot(mc, "96_proto_slam");
            case 3447 -> key(o.keyUp, true);
            case 3455 -> shot(mc, "96b_proto_walk");
            case 3458 -> key(o.keyUp, false);
            case 3456 -> serverKeep(mc, V185Test::protoCheck);
            case 3460 -> { o.setCameraType(CameraType.FIRST_PERSON); serverDo(mc, V185Test::protoShowcase); }
            case 3474 -> shot(mc, "97_proto_front");
            case 3476 -> serverDo(mc, V185Test::protoShowcase2);
            case 3486 -> shot(mc, "98_proto_back");
            case 3490 -> serverDo(mc, V185Test::locoSetup);
            case 3500, 3502, 3504, 3506, 3508, 3510, 3512, 3514, 3516, 3518, 3520, 3522, 3524 -> serverKeep(mc, V185Test::locoPush);
            case 3526 -> serverKeep(mc, V185Test::locoCheck);
            // ── v0.19.4: 포탑 체력 · 몹이 포탑 먼저 노림 ──
            case 3530 -> serverDo(mc, V185Test::turretSetup);
            case 3560 -> shot(mc, "99_turret_hunt");
            case 3640 -> serverDo(mc, V185Test::turretMid);
            case 3650 -> shot(mc, "99b_turret_damaged");
            case 3760 -> serverDo(mc, V185Test::turretCheck);
            case 3763 -> serverDo(mc, V185Test::rt20Check);
            case 3766 -> serverKeep(mc, V185Test::rt20Kick);
            case 3792 -> serverKeep(mc, V185Test::rt20KickMeasure);
            case 3794 -> key(o.keyShift, true);
            case 3798 -> serverKeep(mc, V185Test::rt20Kick);
            case 3822 -> serverKeep(mc, V185Test::rt20KickMeasure);
            case 3824 -> key(o.keyShift, false);
            // ── v0.20.0: 총기 이펙트 (총구 섬광·연기·탄피·탄착 먼지) ──
            case 3828 -> { o.setCameraType(CameraType.FIRST_PERSON); serverDo(mc, V185Test::fxSetup); }
            case 3840 -> fxFire(mc, 22f);
            case 3842 -> shot(mc, "fx1_fp_flash");          // 파티클은 다음 틱에 추가되고 그 다음 프레임에 보임
            case 3844 -> fxFire(mc, 22f);
            case 3850 -> { shot(mc, "fx2_fp_smoke_impact"); System.out.println("[AUTOTEST] v200 fx " + com.tycooncraft.client.BulletFx.debug()); }
            case 3852 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 3858 -> fxFire(mc, 30f);
            case 3860 -> shot(mc, "fx3_tp_flash");
            case 3859 -> shot(mc, "fx3a_tp_flash_now");
            case 3861 -> serverDo(mc, sp -> {   // v0.43.39 옆에서 본 3인칭 사격: 갱단원이 총구 끝에서 섬광·탄피
                var gg = com.tycooncraft.registry.ModEntities.MERCENARY.get().create(sp.serverLevel());
                gg.moveTo(sp.getX() + 3.2, sp.getY(), sp.getZ() + 2.5, 0f, 0f);   // 벽 쪽(남쪽)을 봄 → 나는 옆(서쪽)에서 봄
                gg.setYBodyRot(0f); gg.setYHeadRot(0f);
                gg.setNoAi(true);
                gg.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RIFLE.get()));
                sp.serverLevel().addFreshEntity(gg);
                fxSide = gg.getId();
                sp.teleportTo(sp.serverLevel(), gg.getX() - 3.2, sp.getY(), gg.getZ() + 0.6, -90f, 6f);   // 갱단원 오른쪽 옆에서
            });
            case 3862 -> { o.setCameraType(CameraType.FIRST_PERSON); mc.player.setYRot(-90f); mc.player.setXRot(6f); mc.player.getInventory().selected = 8; }
            case 3864 -> {
                var gg = mc.level.getEntity(fxSide);
                if (gg != null) {
                    com.tycooncraft.client.GunAnim.shot(fxSide);   // 조준 자세로
                    var from = gg.getEyePosition().add(0, -0.2, 0.8);
                    com.tycooncraft.client.BulletFx.spawn(new com.tycooncraft.network.TracerPayload(from, from.add(0, 0, 3), (byte) 0, (byte) 1, fxSide, 22f, true));
                    shot(mc, "fx3d_tp_side_flash");
                }
            }
            case 3865 -> { shot(mc, "fx3c_tp_side"); System.out.println("[AUTOTEST] v4339 side tpShots=" + com.tycooncraft.client.BulletFx.tpShots + " m=" + com.tycooncraft.client.GunTpPose.muzzle(fxSide)); }
            case 3866 -> { shot(mc, "fx4_tp_smoke"); System.out.println("[AUTOTEST] v4339 tpShots=" + com.tycooncraft.client.BulletFx.tpShots + " muzzlesRecorded=" + com.tycooncraft.client.GunTpPose.muzzlesRecorded
                    + " muzzle=" + com.tycooncraft.client.GunTpPose.muzzle(mc.player.getId()) + " eye=" + mc.player.getEyePosition()); }
            case 3867 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, V185Test::night); }
            case 3869 -> fxFire(mc, 22f);
            case 3871 -> shot(mc, "fx3b_fp_flash_night");
            case 3872 -> { o.setCameraType(CameraType.THIRD_PERSON_BACK); serverKeep(mc, V185Test::day); serverDo(mc, V185Test::jetLandSetup); }
            case 3876 -> { mc.player.setYRot(180f); mc.player.setXRot(12f); if (mc.player.getVehicle() instanceof com.tycooncraft.vehicle.JetEntity j) j.throttle = 0.4f; }
            case 3900 -> shot(mc, "fx5_jet_approach");
            case 3930 -> { mc.player.setXRot(2f); if (mc.player.getVehicle() instanceof com.tycooncraft.vehicle.JetEntity j) j.throttle = 0f; }
            case 3960 -> { shot(mc, "fx6_jet_landed"); serverKeep(mc, V185Test::jetLandCheck); }
            case 3961 -> mc.player.setYRot(150f);   // 지상에서 시선을 돌려도 기체가 바로 따라 돌지 않음
            case 3990 -> serverKeep(mc, V185Test::jetLandCheck);
            // ── v0.20.1: 들고 다니는 자세 / 쏘는 자세 (RT-20 포함) ──
            case 3994 -> { o.setCameraType(CameraType.FIRST_PERSON); serverDo(mc, V185Test::rt20Hold); }
            case 4010 -> shot(mc, "fx7_rt20_fp_carry");
            case 4012 -> fxFire(mc, 30f);
            case 4016 -> shot(mc, "fx8_rt20_fp_aim");
            case 4018 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 4070 -> shot(mc, "fx9_rt20_tp_carry");
            case 4072 -> fxFire(mc, 30f);
            case 4076 -> shot(mc, "fx10_rt20_tp_aim");
            // ── v0.21.0 산업혁명 1단계: 증기 동력 ──
            // ── v0.22.0 산업혁명 2단계: 전기 ──
            // ── v0.23.0 산업혁명 3단계: 자동화 ──
            case 4100 -> { o.setCameraType(CameraType.FIRST_PERSON); serverDo(mc, sp -> { sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.DUAL_PISTOLS.get()));
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY); sp.setXRot(2f); }); }
            case 4110 -> dualFire(mc, true);
            case 4111 -> shot(mc, "dual1_fp_left");
            case 4116 -> dualFire(mc, false);
            case 4117 -> shot(mc, "dual2_fp_right");
            case 4122 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 4130 -> { com.tycooncraft.client.GunAnim.shot(mc.player.getId()); }
            case 4134 -> dualFire(mc, true);
            case 4135 -> shot(mc, "dual3_tp_left");
            case 4140 -> dualFire(mc, false);
            case 4141 -> shot(mc, "dual4_tp_right");
            case 4150 -> o.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 4160 -> shot(mc, "dual5_tp_back");
            case 4162 -> { o.setCameraType(CameraType.THIRD_PERSON_FRONT); serverDo(mc, sp -> sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.PISTOL.get()))); }
            case 4166 -> com.tycooncraft.client.GunAnim.shot(mc.player.getId());
            case 4167 -> shot(mc, "dual6_tp_pistol_slide");
            case 4168 -> serverDo(mc, sp -> sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.SHOTGUN.get())));
            case 4172 -> com.tycooncraft.client.GunAnim.shot(mc.player.getId());
            case 4176 -> shot(mc, "dual7_tp_shotgun_pump");
            case 4180 -> { o.setCameraType(CameraType.FIRST_PERSON); serverDo(mc, sp -> {   // 옆에서 본 쌍권총 갱단원
                var gg = com.tycooncraft.registry.ModEntities.MERCENARY.get().create(sp.serverLevel());
                gg.moveTo(sp.getX() + 3.2, sp.getY(), sp.getZ() + 2.5, 0f, 0f);
                gg.setYBodyRot(0f); gg.setYHeadRot(0f); gg.setNoAi(true);
                gg.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.DUAL_PISTOLS.get()));
                sp.serverLevel().addFreshEntity(gg);
                fxSide = gg.getId();
                sp.teleportTo(sp.serverLevel(), gg.getX() - 2.4, sp.getY(), gg.getZ() + 0.6, -90f, 6f);
            }); }
            case 4182 -> { mc.player.setYRot(-90f); mc.player.setXRot(6f); mc.player.getInventory().selected = 0; }
            case 4184 -> { com.tycooncraft.client.GunAnim.shot(fxSide); }
            case 4186 -> shot(mc, "dual8_side_dual");
            case 4188 -> serverDo(mc, sp -> { var gg = sp.serverLevel().getEntity(fxSide); if (gg instanceof net.minecraft.world.entity.LivingEntity le) le.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.PISTOL.get())); });
            case 4191 -> shot(mc, "dual9_side_pistol_rest");
            case 4192 -> com.tycooncraft.client.GunAnim.shot(fxSide);
            case 4193 -> shot(mc, "dual9b_side_pistol_slide");
            case 4194 -> serverDo(mc, sp -> { var gg = sp.serverLevel().getEntity(fxSide); if (gg instanceof net.minecraft.world.entity.LivingEntity le) le.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.SHOTGUN.get())); });
            case 4197 -> com.tycooncraft.client.GunAnim.shot(fxSide);
            case 4201 -> shot(mc, "dual10_side_shotgun_pump");
            case 4204 -> serverDo(mc, sp -> { var gg = sp.serverLevel().getEntity(fxSide); if (gg != null) gg.discard(); });
            // ── v0.43.48 의료품·부상·전기톱: 손동작 1·3인칭, 효과, 끊김, 관통탄 관통상, 다리 부상 절뚝거림 ──
            case 4208 -> { o.setCameraType(CameraType.FIRST_PERSON); mc.player.getInventory().selected = 0; serverDo(mc, sp -> {
                medPrevMode = sp.gameMode.getGameModeForPlayer();
                medPrevDiff = sp.server.getWorldData().getDifficulty();
                sp.server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);   // 몹이 끼어들지 않게
                sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(80), m -> !(m instanceof net.minecraft.world.entity.npc.Villager)).forEach(net.minecraft.world.entity.Entity::discard);
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.getAbilities().flying = false; sp.getAbilities().mayfly = true; sp.onUpdateAbilities();
                sp.getInventory().selected = 0;
                medSetup(sp, com.tycooncraft.registry.ModItems.BANDAGE.get());
                sp.setXRot(10f);
            }); }
            case 4212 -> { medLog(mc, "before"); key(o.keyUse, true); }
            case 4220 -> shot(mc, "med1_fp_bandage_a");
            case 4232 -> shot(mc, "med1_fp_bandage_b");
            case 4234 -> sideCam(mc, true, 40);
            case 4240 -> { shot(mc, "med2_tp_bandage"); sideCam(mc, false, 0); }
            case 4254 -> { key(o.keyUse, false); medLog(mc, "bandageDone"); }
            case 4258 -> { o.setCameraType(CameraType.FIRST_PERSON); serverDo(mc, sp -> medSetup(sp, com.tycooncraft.registry.ModItems.MEDKIT.get())); }
            case 4261 -> key(o.keyUse, true);
            case 4276 -> shot(mc, "med3_fp_medkit_open");
            case 4291 -> shot(mc, "med3b_fp_medkit_press");
            case 4293 -> sideCam(mc, true, 60);
            case 4300 -> { shot(mc, "med4_tp_medkit"); sideCam(mc, false, 0); }
            case 4301 -> serverKeep(mc, sp -> { sp.invulnerableTime = 0; sp.hurt(sp.damageSources().cactus(), 1f); });   // 맞으면 끊김
            case 4303 -> { key(o.keyUse, false); medLog(mc, "medkitHit"); }
            case 4304 -> serverKeep(mc, sp -> ((com.tycooncraft.gear.MedicalItem) com.tycooncraft.registry.ModItems.MEDKIT.get()).apply(sp));
            case 4305 -> { medLog(mc, "medkitApplied"); o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, sp -> medSetup(sp, com.tycooncraft.registry.ModItems.PAINKILLER.get())); }
            case 4308 -> key(o.keyUse, true);
            case 4313 -> shot(mc, "med5_fp_pills_twist");
            case 4318 -> shot(mc, "med5b_fp_pills_tip");
            case 4319 -> sideCam(mc, true, 70);
            case 4323 -> { shot(mc, "med6_tp_pills"); sideCam(mc, false, 0); }
            case 4336 -> { key(o.keyUse, false); medLog(mc, "pillsDone"); o.setCameraType(CameraType.FIRST_PERSON); }
            // 부목: 진통제로 덮어 둔 다리 부상도 고침
            case 4338 -> serverKeep(mc, sp -> { sp.setInvulnerable(true);   // 테스트 세계의 몹이 때려 끊기지 않게
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.SPLINT.get(), 2)); });
            case 4340 -> key(o.keyUse, true);
            case 4356 -> shot(mc, "med7_fp_splint");
            case 4370 -> shot(mc, "med7b_fp_splint_strap");
            case 4372 -> sideCam(mc, true, 75);
            case 4380 -> { shot(mc, "med8_tp_splint"); sideCam(mc, false, 0); }
            case 4414 -> { key(o.keyUse, false); medLog(mc, "splintDone"); serverKeep(mc, sp -> sp.setInvulnerable(false)); }
            // 절뚝거림: 다리 부상 걸고 걷기 (3인칭 옆에서·1인칭)
            case 4416 -> serverKeep(mc, sp -> { sp.removeAllEffects(); sp.setHealth(sp.getMaxHealth()); sp.getPersistentData().remove("tycooncraft_leg_left");
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.tycooncraft.registry.ModEffects.LEG_INJURY, 600, 0, false, false, true));
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY); });
            case 4418 -> { sideCam(mc, true, 90); key(o.keyUp, true); }
            case 4426, 4427, 4428, 4429, 4430, 4431, 4432, 4433 -> sideCam(mc, true, 90);   // 걷는 동안 따라감
            case 4425 -> shot(mc, "med9_tp_limp_a");
            case 4434 -> { shot(mc, "med9_tp_limp_b"); sideCam(mc, false, 0); }
            case 4436 -> {}
            case 4442 -> shot(mc, "med10_fp_limp");
            case 4446 -> { key(o.keyUp, false); medLog(mc, "limp"); }
            // 관통탄: 일반 탄 20발엔 관통상 없음, 관통탄 20발엔 있음 / 다리 높이라 다리 부상
            case 4448 -> serverKeep(mc, sp -> {
                sp.removeAllEffects();
                for (int k = 0; k < 2; k++) {
                    for (int i = 0; i < 20; i++) {
                        sp.invulnerableTime = 0;
                        sp.setHealth(sp.getMaxHealth());
                        com.tycooncraft.gun.Ballistics.nextPiercing = k == 1;
                        var c = sp.position().add(0, k == 0 ? 1.2 : 0.3, 0);
                        com.tycooncraft.gun.Ballistics.shoot(sp.serverLevel(), null, c.add(3, 0, 0), new net.minecraft.world.phys.Vec3(-1, 0, 0), 6, 4f, 0, 1.5f, false, false, sp.damageSources().cactus(), e -> e == sp);
                    }
                    System.out.println("[AUTOTEST] v4348 bullets piercing=" + (k == 1) + " wound=" + sp.hasEffect(com.tycooncraft.registry.ModEffects.GUNSHOT_WOUND)
                            + " wounds=" + com.tycooncraft.gear.Injuries.wounds + " legs=" + com.tycooncraft.gear.Injuries.legs);
                }
            });
            // 그냥 들고 있을 때 (1인칭·3인칭 옆): 바꿔 든 뒤 꺼내는 동작이 끝나고 찍음
            case 4496, 4511, 4526, 4541 -> serverKeep(mc, sp -> { sp.removeAllEffects(); sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
                    new net.minecraft.world.item.Item[]{com.tycooncraft.registry.ModItems.BANDAGE.get(), com.tycooncraft.registry.ModItems.MEDKIT.get(), com.tycooncraft.registry.ModItems.PAINKILLER.get(),
                            com.tycooncraft.registry.ModItems.SPLINT.get()}[(phaseT - 4496) / 15])); });
            case 4507, 4522, 4537, 4552 -> shot(mc, "hold" + (phaseT - 4507) / 15 + "_fp");
            case 4508, 4523, 4538, 4553 -> sideCam(mc, true, 65);
            case 4510, 4525, 4540, 4555 -> { shot(mc, "hold" + (phaseT - 4510) / 15 + "_tp"); sideCam(mc, false, 0); }
            // ── 전기톱: 꺼내며 시동(줄 당김) → 공회전 → 회전 올림 → 좀비에 파고듦 → 휘두르기 → 달리기, 1·3인칭 ──
            case 4560 -> serverKeep(mc, sp -> { sp.removeAllEffects(); sp.setHealth(sp.getMaxHealth()); sp.setXRot(8f);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.CHAINSAW.get())); });
            case 4563 -> shot(mc, "saw1_fp_pull1");
            case 4565 -> shot(mc, "saw1_fp_pull1b");
            case 4572 -> shot(mc, "saw1_fp_pull2");
            case 4590 -> shot(mc, "saw2_fp_idle");
            case 4592 -> key(o.keyUse, true);
            case 4598 -> shot(mc, "saw3_fp_rev");
            case 4600 -> serverKeep(mc, sp -> {
                var z = net.minecraft.world.entity.EntityType.PIG.create(sp.serverLevel());   // 평화로움이라 좀비 대신 돼지
                var at = sp.position().add(sp.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5));
                z.moveTo(at.x, sp.getY(), at.z, sp.getYRot() + 90, 0); z.setNoAi(true);
                z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40); z.setHealth(40);
                sp.serverLevel().addFreshEntity(z); fxSide = z.getId(); });
            case 4606 -> shot(mc, "saw4_fp_cut");
            case 4614 -> { key(o.keyUse, false); serverKeep(mc, sp -> { var z = sp.serverLevel().getEntity(fxSide);
                System.out.println("[AUTOTEST] v4348 saw zombieHp=" + (z instanceof net.minecraft.world.entity.LivingEntity le ? le.getHealth() : -1) + " grind=" + com.tycooncraft.gear.ChainsawItem.grindHits
                        + " loops=" + com.tycooncraft.client.ChainsawClient.loopsStarted + " pose=" + com.tycooncraft.client.ChainsawClient.poseFrames + " view=" + com.tycooncraft.client.gun.ChainsawView.frames
                        + " smoke=" + com.tycooncraft.client.ChainsawClient.smokePuffs);
                if (z != null) z.discard(); }); }
            case 4620 -> { mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND); System.out.println("[AUTOTEST] v4348 swingStart swinging=" + mc.player.swinging + " t=" + mc.player.swingTime + " dur=" + mc.player.getUseItemRemainingTicks() + " using=" + mc.player.isUsingItem()); }
            case 4621 -> { shot(mc, "saw5_fp_swing_a"); System.out.println("[AUTOTEST] v4348 swing1 swinging=" + mc.player.swinging + " t=" + mc.player.swingTime + " anim=" + mc.player.getAttackAnim(0)); }
            case 4622 -> { shot(mc, "saw5_fp_swing_b"); System.out.println("[AUTOTEST] v4348 swing=" + com.tycooncraft.client.gun.ChainsawView.lastSwing + " attackAnim=" + mc.player.getAttackAnim(0)); }
            case 4623 -> shot(mc, "saw5_fp_swing_c");
            case 4624 -> shot(mc, "saw5_fp_swing_d");
            case 4630 -> serverKeep(mc, sp -> sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY));
            case 4634 -> { sideCam(mc, true, 70); serverKeep(mc, sp -> sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.CHAINSAW.get()))); }
            case 4637 -> shot(mc, "saw6_tp_pull1");
            case 4646 -> shot(mc, "saw6_tp_pull2");
            case 4660 -> shot(mc, "saw7_tp_idle");
            case 4661 -> key(o.keyUse, true);
            case 4667 -> shot(mc, "saw8_tp_rev");
            case 4669 -> key(o.keyUse, false);
            case 4672 -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            case 4674 -> shot(mc, "saw9_tp_swing");
            case 4676 -> { sideCam(mc, true, 160); }
            case 4678 -> { shot(mc, "saw10_tp_front"); sideCam(mc, false, 0); }
            case 4680 -> { key(o.keyUp, true); key(o.keySprint, true); }
            case 4688 -> shot(mc, "saw11_fp_sprint");
            case 4690 -> { key(o.keyUp, false); key(o.keySprint, false); }
            case 4692 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, sp -> {   // 다른 플레이어처럼: 나에게 출혈
                com.tycooncraft.gear.Injuries.bleed(sp, 200); com.tycooncraft.gear.Injuries.bleed(sp, 200);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY); }); }
            case 4698 -> { medLog(mc, "sawStopped"); shot(mc, "saw12_bleeding_hud"); }
            case 4700 -> serverKeep(mc, sp -> System.out.println("[AUTOTEST] v4348 sawLoopsStopped=" + com.tycooncraft.client.ChainsawClient.loopsStopped + " limpFrames=" + com.tycooncraft.client.InjuryPose.limpFrames
                    + " splintFrames=" + com.tycooncraft.client.InjuryPose.splintFrames + " offArm=" + com.tycooncraft.client.MedicalClient.offArmFrames + " cam=" + com.tycooncraft.client.InjuryClientEvents.camFrames));
            case 4702 -> { medLog(mc, "end"); serverKeep(mc, sp -> { sp.removeAllEffects(); sp.setHealth(sp.getMaxHealth()); if (medPrevMode != null) sp.setGameMode(medPrevMode);
                if (medPrevDiff != null) sp.server.setDifficulty(medPrevDiff, true); sp.getInventory().selected = 0; }); }
            // ── v0.43.49 화물차·차량 보호구 ──
            case 4710 -> serverKeep(mc, sp -> {
                sp.setInvulnerable(true);
                var l = sp.serverLevel();
                var fwd = sp.getLookAngle().multiply(1, 0, 1).normalize();
                var t = com.tycooncraft.registry.ModEntities.TRUCK.get().create(l);
                var at = sp.position().add(fwd.scale(7));
                t.moveTo(at.x, sp.getY(), at.z, sp.getYRot() + 90, 0);
                l.addFreshEntity(t); vehTruck = t.getId();
                var c = com.tycooncraft.registry.ModEntities.CAR.get().create(l);
                var at2 = sp.position().add(fwd.scale(7)).add(new net.minecraft.world.phys.Vec3(-fwd.z, 0, fwd.x).scale(-6));
                c.moveTo(at2.x, sp.getY(), at2.z, sp.getYRot() + 90, 0);
                l.addFreshEntity(c); vehCar = c.getId();
                for (int i = 0; i < 108; i++) t.cargo.setItem(i, new net.minecraft.world.item.ItemStack(i % 3 == 0 ? net.minecraft.world.item.Items.OAK_LOG : i % 3 == 1 ? net.minecraft.world.item.Items.IRON_INGOT : com.tycooncraft.registry.ModItems.LIGHT_AMMO.get(), 1 + i % 64));
                // 저장 → 불러오기
                var tag = new net.minecraft.nbt.CompoundTag(); t.saveWithoutId(tag);
                var t2 = com.tycooncraft.registry.ModEntities.TRUCK.get().create(l); t2.load(tag);
                int same = 0; for (int i = 0; i < 108; i++) if (net.minecraft.world.item.ItemStack.matches(t.cargo.getItem(i), t2.cargo.getItem(i))) same++;
                // 보호구: 손에 들고 우클릭
                float hpBefore = t.effMaxHealth();
                for (var kit : new net.minecraft.world.item.Item[]{com.tycooncraft.registry.ModItems.KIT_SPIKES.get(), com.tycooncraft.registry.ModItems.KIT_PLATES.get(), com.tycooncraft.registry.ModItems.KIT_BULLBAR.get()}) {
                    sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(kit));
                    t.interact(sp, net.minecraft.world.InteractionHand.MAIN_HAND);
                    sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(kit));
                    c.interact(sp, net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.KIT_SPIKES.get()));
                t.interact(sp, net.minecraft.world.InteractionHand.MAIN_HAND);   // 이미 있음
                boolean kept = !sp.getMainHandItem().isEmpty();
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                float d0 = t.getDamage();
                t.hurt(l.damageSources().cactus(), 10f);
                System.out.println("[AUTOTEST] v4349 truck saveLoad=" + same + "/108 kitsT=" + t.kits() + " kitsC=" + c.kits() + " installed=" + com.tycooncraft.vehicle.VehicleEntity.kitsInstalled
                        + " dupKept=" + kept + " hp=" + hpBefore + "->" + t.effMaxHealth() + " plateDmg=" + (t.getDamage() - d0) + " frac=" + t.healthFraction());
                t2.discard();
            });
            case 4714 -> serverKeep(mc, sp -> { var t = sp.serverLevel().getEntity(vehTruck);   // 웅크리고 빈손 우클릭 → 짐칸
                sp.setShiftKeyDown(true);
                if (t != null) t.interact(sp, net.minecraft.world.InteractionHand.MAIN_HAND);
                sp.setShiftKeyDown(false); });
            case 4720 -> { shot(mc, "truck1_cargo_gui"); System.out.println("[AUTOTEST] v4349 cargoScreen=" + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()) + " opened=" + com.tycooncraft.vehicle.TruckEntity.opened
                    + " slots=" + (mc.player.containerMenu == null ? -1 : mc.player.containerMenu.slots.size())); }
            case 4722 -> mc.player.closeContainer();
            case 4724 -> camAt(mc, vehTruck, 4.2, 2.2, 5.5);
            case 4727 -> shot(mc, "truck2_front_kits");
            case 4728 -> camAt(mc, vehTruck, -6.5, 2.0, -3.0);
            case 4731 -> shot(mc, "truck3_rear");
            case 4732 -> camAt(mc, vehCar, 3.5, 1.8, -4.5);
            case 4735 -> shot(mc, "car1_front_kits");
            case 4736 -> camAt(mc, vehCar, -0.5, 2.0, 5.0);
            case 4739 -> { shot(mc, "car2_side_kits"); sideCam(mc, false, 0); }
            // 들이받기: 스파이크+불바 세단으로 돼지를 들이받음
            case 4742 -> serverKeep(mc, sp -> { var c = sp.serverLevel().getEntity(vehCar);
                if (c instanceof com.tycooncraft.vehicle.CarEntity car) { car.setFuel(car.maxFuel()); sp.startRiding(car, true); }
                var fwd = ((com.tycooncraft.vehicle.CarEntity) c).forward();
                var pig = net.minecraft.world.entity.EntityType.PIG.create(sp.serverLevel());
                var at = c.position().add(fwd.scale(7));
                pig.moveTo(at.x, c.getY(), at.z, 0, 0); pig.setNoAi(true);
                pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100); pig.setHealth(100);
                sp.serverLevel().addFreshEntity(pig); fxSide = pig.getId(); });
            case 4745 -> { key(o.keyUp, true); System.out.println("[AUTOTEST] v4349 drive clientVehicle=" + mc.player.getVehicle()); }
            case 4750, 4755, 4760, 4765, 4770, 4780, 4790 -> { var v = mc.player.getVehicle(); System.out.println("[AUTOTEST] v4349 drivePos t=" + phaseT + " " + (v == null ? "none" : v.position() + " dm=" + v.getDeltaMovement() + " fuel=" + ((com.tycooncraft.vehicle.VehicleEntity) v).getFuel())); }
            case 4800 -> { key(o.keyUp, false); serverKeep(mc, sp -> { var pig = sp.serverLevel().getEntity(fxSide);
                System.out.println("[AUTOTEST] v4349 ram rams=" + com.tycooncraft.vehicle.CarEntity.rams + " spikeHits=" + com.tycooncraft.vehicle.CarEntity.spikeHits
                        + " pigHp=" + (pig instanceof net.minecraft.world.entity.LivingEntity le ? le.getHealth() : -1) + " riding=" + sp.getVehicle()
                        + " carPos=" + (sp.serverLevel().getEntity(vehCar) == null ? "x" : sp.serverLevel().getEntity(vehCar).position()) + " pigPos=" + (pig == null ? "x" : pig.position()));
                sp.stopRiding(); if (pig != null) pig.discard(); }); }
            // 화물차 파괴: 짐이 쏟아짐
            case 4741 -> serverKeep(mc, sp -> { var t = sp.serverLevel().getEntity(vehTruck);
                if (t != null) { var box = t.getBoundingBox().inflate(6);
                    int before = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).size();
                    t.hurt(sp.serverLevel().damageSources().explosion(null, null), 9999f);
                    int after = sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).size();
                    System.out.println("[AUTOTEST] v4349 truckDestroyed removed=" + t.isRemoved() + " spilled=" + (after - before));
                    sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).forEach(net.minecraft.world.entity.Entity::discard); } });
            case 4803 -> serverKeep(mc, sp -> { var c = sp.serverLevel().getEntity(vehCar); if (c != null) c.discard(); });
            // v0.43.50 화물차 운전: 1인칭·3인칭(뒤·앞), 체력 200, 들이받기 ×1.3 고정(보호구로 안 오름)
            case 4806 -> serverKeep(mc, sp -> {
                var t = com.tycooncraft.registry.ModEntities.TRUCK.get().create(sp.serverLevel());
                t.moveTo(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), 0);
                sp.serverLevel().addFreshEntity(t); vehTruck = t.getId();
                t.setFuel(t.maxFuel()); t.setKits(com.tycooncraft.vehicle.VehicleEntity.KIT_SPIKES | com.tycooncraft.vehicle.VehicleEntity.KIT_BULLBAR);
                sp.startRiding(t, true);
                var pig = net.minecraft.world.entity.EntityType.PIG.create(sp.serverLevel());
                var at = t.position().add(t.forward().scale(9));
                pig.moveTo(at.x, t.getY(), at.z, 0, 0); pig.setNoAi(true);
                pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); pig.setHealth(200);
                sp.serverLevel().addFreshEntity(pig); fxSide = pig.getId();
                System.out.println("[AUTOTEST] v4350 truck hp=" + t.maxHealth() + " eff=" + t.effMaxHealth()); });
            case 4808 -> { o.setCameraType(CameraType.FIRST_PERSON); key(o.keyUp, true); }
            case 4820 -> { shot(mc, "truck4_fp_drive");
                if (mc.player.getVehicle() instanceof com.tycooncraft.vehicle.CarEntity t) {
                    var d = mc.player.getEyePosition().subtract(t.position()); var fw = t.forward(); var rt = new net.minecraft.world.phys.Vec3(-fw.z, 0, fw.x);
                    System.out.println("[AUTOTEST] v4350 eyeLocal fwd=" + d.dot(fw) + " right=" + d.dot(rt) + " up=" + d.y + " ridePos=" + (mc.player.getY() - t.getY()));
                } }
            case 4821 -> o.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 4826 -> shot(mc, "truck5_tp_back");
            case 4827 -> { o.setCameraType(CameraType.THIRD_PERSON_FRONT); mc.player.setXRot(-8); }
            case 4832 -> { shot(mc, "truck6_tp_front"); System.out.println("[AUTOTEST] v4350 frontCamDist=" + mc.gameRenderer.getMainCamera().getPosition().distanceTo(mc.player.getEyePosition(1f))); }
            case 4833 -> { o.setCameraType(CameraType.FIRST_PERSON); mc.player.setYRot(mc.player.getYRot() + 70); }
            case 4836 -> shot(mc, "truck7_fp_side");
            case 4856 -> { key(o.keyUp, false); serverKeep(mc, sp -> { var pig = sp.serverLevel().getEntity(fxSide); var t = sp.serverLevel().getEntity(vehTruck);
                System.out.println("[AUTOTEST] v4350 truckRam rams=" + com.tycooncraft.vehicle.CarEntity.rams + " pigHp=" + (pig instanceof net.minecraft.world.entity.LivingEntity le ? le.getHealth() : -1)
                        + " moved=" + (t == null ? -1 : t.position().distanceTo(sp.position())) + " riding=" + (sp.getVehicle() != null));
                sp.stopRiding(); if (pig != null) pig.discard(); if (t != null) t.discard(); sp.setInvulnerable(false); }); }
            // v0.43.50 총 도색: 스프레이(주손) + 소총(보조손) 우클릭 1.5초 → 황금, 이어 도색별 1인칭·3인칭·핫바
            case 4860 -> serverKeep(mc, sp -> { sp.setInvulnerable(true);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.SPRAY_GOLD.get(), 2));
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RIFLE.get())); });
            case 4864 -> { o.setCameraType(CameraType.FIRST_PERSON); key(o.keyUse, true); }
            case 4880 -> shot(mc, "skin0_spraying");
            case 4900 -> { key(o.keyUse, false); serverKeep(mc, sp -> System.out.println("[AUTOTEST] v4350 spray skin=" + com.tycooncraft.gear.SprayCanItem.skinOf(sp.getOffhandItem())
                    + " painted=" + com.tycooncraft.gear.SprayCanItem.painted + " cans=" + sp.getMainHandItem().getCount())); }
            case 4902 -> serverKeep(mc, sp -> {   // 핫바: 총마다 다른 도색
                var reg = com.tycooncraft.registry.ModItems.class;
                net.minecraft.world.item.Item[] guns = {com.tycooncraft.registry.ModItems.RIFLE.get(), com.tycooncraft.registry.ModItems.PISTOL.get(), com.tycooncraft.registry.ModItems.SMG.get(),
                        com.tycooncraft.registry.ModItems.SHOTGUN.get(), com.tycooncraft.registry.ModItems.SNIPER.get(), com.tycooncraft.registry.ModItems.DMR.get(),
                        com.tycooncraft.registry.ModItems.LMG.get(), com.tycooncraft.registry.ModItems.RT20.get(), com.tycooncraft.registry.ModItems.VSS.get()};
                for (int i = 0; i < 9; i++) { var st = new net.minecraft.world.item.ItemStack(guns[i]); if (i > 0) st.set(com.tycooncraft.registry.ModComponents.GUN_SKIN.get(), com.tycooncraft.gear.SprayCanItem.SKINS[(i - 1) % 6]); sp.getInventory().setItem(i, st); }
                sp.getInventory().selected = 0; sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sp.getOffhandItem().copy());
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.ItemStack.EMPTY); });
            case 4908 -> shot(mc, "skin1_fp_gold_hotbar");
            case 4909, 4921, 4933, 4945, 4957, 4969 -> { String sk = com.tycooncraft.gear.SprayCanItem.SKINS[(phaseT - 4909) / 12];
                serverKeep(mc, sp -> { var st = new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.RIFLE.get()); st.set(com.tycooncraft.registry.ModComponents.GUN_SKIN.get(), sk);
                    sp.getInventory().setItem(0, st); }); }
            case 4916, 4928, 4940, 4952, 4964, 4976 -> shot(mc, "skin2_fp_" + com.tycooncraft.gear.SprayCanItem.SKINS[(phaseT - 4916) / 12]);
            case 4917, 4929, 4941, 4953, 4965, 4977 -> sideCam(mc, true, 70);
            case 4918, 4930, 4942, 4954, 4966, 4978 -> sideCam(mc, true, 70);
            case 4919, 4931, 4943, 4955, 4967, 4979 -> shot(mc, "skin3_tp_" + com.tycooncraft.gear.SprayCanItem.SKINS[(phaseT - 4919) / 12]);
            case 4920, 4932, 4944, 4956, 4968, 4980 -> sideCam(mc, false, 0);
            case 4982 -> { System.out.println("[AUTOTEST] v4350 skinQuads=" + com.tycooncraft.client.GunSkinModels.remapped);
                serverKeep(mc, sp -> { sp.getInventory().clearContent(); sp.setInvulnerable(false); }); }
            case 4996 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(0); }
            case 4999 -> shot(mc, "gb0");
            case 5002 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(1); }
            case 5005 -> shot(mc, "gb1");
            case 5008 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(2); }
            case 5011 -> shot(mc, "gb2");
            case 5014 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(6); }
            case 5017 -> shot(mc, "gb3");
            case 5020 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(7); }
            case 5023 -> shot(mc, "gb4");
            case 5026 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(11); }
            case 5029 -> shot(mc, "gb5");
            case 5032 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(16); }
            case 5035 -> shot(mc, "gb6");
            case 5038 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(18); }
            case 5041 -> shot(mc, "gb7");
            case 5044 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(28); }
            case 5047 -> shot(mc, "gb8");
            case 5048 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(29); }
            case 5050 -> shot(mc, "gb9");
            case 5052 -> mc.setScreen(null);
            // ── v0.24.0 로봇 팔 관절 모션 / 분류기 가림판 (클라이언트에서 동작 단계를 고정해 찍음) ──
            // ── v0.24.0 산업 마을 ──
            case 5150 -> { o.setCameraType(CameraType.FIRST_PERSON); serverDo(mc, V185Test::villageGo); }
            case 5230 -> serverKeep(mc, V185Test::villageBuild);
            case 5350 -> serverKeep(mc, V185Test::villageCheck);
            case 5356 -> shot(mc, "vl1_aerial");
            case 5360 -> serverKeep(mc, sp -> V185Test.villageView(sp, 31.5, 3.5, 12.5, 0f, 12f));
            case 5380 -> shot(mc, "vl2_plaza");
            case 5384 -> serverKeep(mc, sp -> V185Test.villageView(sp, 16.5, 3.2, 21.5, -60f, 14f));
            case 5404 -> shot(mc, "vl3_stalls");
            case 5408 -> serverKeep(mc, sp -> V185Test.villageView(sp, 38.5, 8.0, 27.5, -140f, 22f));
            case 5428 -> shot(mc, "vl4_industry");
            case 5432 -> serverKeep(mc, sp -> V185Test.villageView(sp, 47.5, 2.4, 8.5, -110f, 18f));
            case 5452 -> shot(mc, "vl5_factory_inside");
            case 5456 -> serverKeep(mc, sp -> V185Test.villageView(sp, 31.5, 18.5, -14.5, 0f, 30f));
            case 5476 -> shot(mc, "vl6_gate");
            // ── v0.25.0 마을 경비병 ──
            case 5486 -> serverKeep(mc, V185Test::guardZombie);
            case 5520 -> shot(mc, "gd1_zombie");
            case 5640 -> serverKeep(mc, V185Test::guardZombieCheck);
            case 5650 -> serverKeep(mc, sp -> V185Test.guardGunfire(sp, 1));
            case 5660 -> serverKeep(mc, sp -> V185Test.guardGunfire(sp, 2));
            case 5700 -> shot(mc, "gd2_wanted");
            case 5760 -> serverKeep(mc, V185Test::guardWantedCheck);
            case 5800 -> serverKeep(mc, V185Test::guardAfterClear);
            // ── v0.26.0 블랙마켓 ──
            case 5806 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, V185Test::bmEnter); }
            case 5880 -> serverKeep(mc, V185Test::bmCheck);
            case 5900 -> shot(mc, "bm1_arrival");
            case 5904 -> serverKeep(mc, sp -> sp.teleportTo(sp.serverLevel(), -9.5, 64.2, 4.5, 160f, 8f));
            case 5924 -> shot(mc, "bm2_alley");
            case 5928 -> serverKeep(mc, V185Test::bmVault);
            case 5940 -> shot(mc, "bm3_vault");
            case 5944 -> serverKeep(mc, V185Test::bmBounty);
            case 5956 -> shot(mc, "bm4_bounty");
            case 5960 -> { mc.setScreen(null); serverKeep(mc, V185Test::bmFight); }
            case 5976 -> shot(mc, "bm5_fight");
            case 6040 -> serverKeep(mc, V185Test::bmKill);
            case 6052 -> shot(mc, "bm6_tracked");
            case 6060 -> serverKeep(mc, V185Test::bmNextDay);
            case 6090 -> serverKeep(mc, V185Test::bmSquad);
            case 6120 -> shot(mc, "bm7_squad");
            case 6130 -> serverKeep(mc, V185Test::bmClaim);
            // ── v0.27.0 디스트로이어 변종 ──
            case 6136 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, V185Test::scoutSpawn); }
            case 6140, 6150, 6160, 6170, 6180, 6190, 6200 -> serverKeep(mc, V185Test::scoutTrack);
            case 6158 -> shot(mc, "vr1_scouts");
            case 6230 -> serverKeep(mc, V185Test::scoutCheck);
            case 6400 -> serverKeep(mc, V185Test::carrierMid);
            case 6404 -> serverKeep(mc, sp -> sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, V185Test.carrier.position().add(0, 1.5, 0)));
            case 6408 -> shot(mc, "vr2_carrier");
            case 6412 -> serverKeep(mc, sp -> sp.teleportTo(sp.serverLevel(), V185Test.carrier.getX() + 7, V185Test.carrier.getY() + 2.5, V185Test.carrier.getZ() + 7, 135f, 5f));
            case 6414 -> serverKeep(mc, sp -> sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, V185Test.carrier.position().add(0, 1.5, 0)));
            case 6418 -> shot(mc, "vr3_carrier_close");
            case 6420 -> serverKeep(mc, sp -> V185Test.carrierShootCore(sp, 0));
            case 6440 -> serverKeep(mc, sp -> sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, V185Test.carrier.position().add(0, 1.5, 0)));
            case 6444 -> shot(mc, "vr4_core_down");
            case 6450 -> serverKeep(mc, sp -> V185Test.carrierShootCore(sp, 1));
            case 6470 -> serverKeep(mc, sp -> sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, V185Test.carrier.position()));
            case 6476 -> shot(mc, "vr5_crashing");
            case 6700 -> shot(mc, "vr6_crater");
            case 6704 -> serverKeep(mc, V185Test::carrierCrashCheck);
            case 6708 -> serverKeep(mc, V185Test::coreShipSetup);
            case 6712, 6716, 6720, 6724, 6728, 6732, 6736, 6740, 6744, 6748, 6752, 6756, 6760, 6764, 6768, 6772, 6776, 6780 -> serverKeep(mc, V185Test::coreShipFly);
            case 6742 -> shot(mc, "vr7_core_airship");
            case 6784 -> serverKeep(mc, V185Test::coreShipCheck);
            case 6790 -> serverKeep(mc, V185Test::swarmLaunch);
            case 6830 -> shot(mc, "vr8_drone_swarm");
            case 6880 -> serverKeep(mc, V185Test::swarmCheck);
            case 6886 -> serverKeep(mc, V185Test::swarmGone);
            case 6889 -> serverKeep(mc, V185Test::swarmGone2);
            case 6890 -> serverKeep(mc, V185Test::pscoutSetup);
            case 6896, 6904, 6912, 6920 -> serverKeep(mc, V185Test::pscoutSlash);
            case 6906 -> shot(mc, "vr9_pscout_slash");
            case 6926 -> serverKeep(mc, V185Test::pscoutPounce);
            case 6927 -> serverKeep(mc, V185Test::pscoutPounceAct);
            case 6931 -> shot(mc, "vr10_pscout_pounce");
            case 6940 -> serverKeep(mc, V185Test::pscoutWalk);
            case 6942, 6944, 6946 -> serverKeep(mc, V185Test::pscoutWalkKeep);
            case 6945 -> shot(mc, "vr11_pscout_remote");
            case 6948 -> serverKeep(mc, V185Test::pscoutWalkCheck);
            case 6950 -> serverKeep(mc, V185Test::pscoutCheck);
            case 6954 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 6960 -> serverKeep(mc, V185Test::v28Targets);
            case 7000 -> serverKeep(mc, V185Test::v28TargetsCheck);
            case 7004 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, V185Test::v28Showcase); }
            case 7014 -> shot(mc, "v28_1_models");
            case 7016 -> serverKeep(mc, V185Test::v28ShowCarrier);
            case 7030 -> shot(mc, "v28_2_flying");
            case 7034 -> serverKeep(mc, V185Test::v28Enter);
            case 7070 -> serverKeep(mc, V185Test::v28MissionScreen);
            case 7078 -> shot(mc, "v28_3_missions");
            case 7080 -> serverKeep(mc, V185Test::v28Supply);
            case 7088 -> shot(mc, "v28_4_mission_done");
            case 7090 -> { mc.setScreen(null); serverKeep(mc, V185Test::v28Casino); }
            case 7104 -> shot(mc, "v28_5_casino_hall");
            case 7106 -> serverKeep(mc, V185Test::v28SlotsOpen);
            case 7112 -> serverKeep(mc, V185Test::v28SlotsPlay);
            case 7120 -> shot(mc, "v28_6_slots_spin");
            case 7152 -> shot(mc, "v28_7_slots_result");
            case 7154 -> { mc.setScreen(null); serverKeep(mc, V185Test::v28RouletteOpen); }
            case 7160 -> serverKeep(mc, V185Test::v28RoulettePlay);
            case 7200 -> shot(mc, "v28_8_roulette");
            case 7202 -> { mc.setScreen(null); serverKeep(mc, V185Test::v28ModsOpen); }
            case 7210 -> shot(mc, "v28_9_mods");
            case 7212 -> serverKeep(mc, V185Test::v28ModsInstall);
            case 7220 -> shot(mc, "v28_10_mods_done");
            case 7222 -> { mc.setScreen(null); serverKeep(mc, V185Test::v28Discount); }
            case 7230 -> { mc.setScreen(null); serverKeep(mc, V185Test::v28Delivery); }
            case 7236 -> serverKeep(mc, V185Test::v28Retrieval);
            case 7270 -> serverKeep(mc, sp -> sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(V185Test.retr.target)));
            case 7274 -> shot(mc, "v28_11_crate");
            case 7276 -> serverKeep(mc, V185Test::v28RetrievalCheck);
            case 7280 -> serverKeep(mc, V185Test::farSetup);
            case 7286 -> serverKeep(mc, V185Test::farMove);
            case 7290, 7294, 7298, 7302, 7306, 7310, 7314, 7318, 7322, 7326, 7330, 7334, 7338, 7342, 7346, 7350 -> serverKeep(mc, V185Test::farWalk);
            case 7352 -> {
                var cam = mc.getCameraEntity();
                boolean chunk = cam != null && mc.level.hasChunk(cam.getBlockX() >> 4, cam.getBlockZ() >> 4);
                System.out.println("[AUTOTEST] v282 client camIsMech=" + (cam instanceof com.tycooncraft.mech.ProtoScout) + " camChunkLoaded=" + chunk
                        + " remote=" + com.tycooncraft.client.mech.ScoutRemoteClient.active() + " camDist=" + (cam == null ? -1 : (int) cam.distanceTo(mc.player)));
            }
            case 7354 -> shot(mc, "v28_12_far_remote");
            case 7356 -> serverKeep(mc, V185Test::farCheck);
            case 7360 -> serverKeep(mc, V185Test::farHitBody);
            case 7370 -> serverKeep(mc, V185Test::farRelink);
            case 7400 -> serverKeep(mc, V185Test::farLost);
            case 7404 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, V185Test::cockpitSetup); }
            case 7416 -> shot(mc, "v28_13_cockpit");
            case 7418, 7420, 7422, 7424, 7426 -> serverKeep(mc, V185Test::protoFire);
            case 7425 -> shot(mc, "v28_14_cockpit_fire");
            case 7430 -> {
                System.out.println("[AUTOTEST] v283 cockpit frames=" + com.tycooncraft.client.mech.CockpitHud.frames);
                serverKeep(mc, V185Test::cockpitDone);
            }
            case 7434 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, V185Test::ucEnter); }
            case 7522 -> serverKeep(mc, V185Test::ucPopulate);
            case 7526 -> serverKeep(mc, V185Test::ucIntruder);
            case 7532 -> serverKeep(mc, V185Test::ucIntruderCheck);
            case 7536 -> serverKeep(mc, V185Test::ucKeyDrops);
            case 7542 -> serverKeep(mc, V185Test::ucChest);
            case 7550 -> { mc.setScreen(null); serverKeep(mc, V185Test::ucHideoutView); }
            case 7602 -> serverKeep(mc, V185Test::ucLineup);
            case 7640 -> shot(mc, "v29_3_variants");
            case 7642 -> serverKeep(mc, V185Test::msSetup);
            case 7650 -> serverKeep(mc, V185Test::msAim);
            case 7662 -> {
                shot(mc, "v29_4_sniper_aim");
                System.out.println("[AUTOTEST] v291 beamsDrawn=" + com.tycooncraft.client.mob.GunnerRenderer.beamsDrawn);
            }
            case 7680 -> serverKeep(mc, V185Test::msCheck);
            case 7682 -> serverKeep(mc, sp -> sp.teleportTo(sp.serverLevel(), -36.5, 64, 0.5, 90f, -6f));
            case 7710 -> shot(mc, "v29_1_street");
            case 7712 -> serverKeep(mc, V185Test::ucLeave);
            case 7722 -> { }
            // v0.43.51 언덕: 세단 옆(7723) · 세단 1인칭(7833) · 화물차 옆(7943) · 전차 옆(8053)
            case 7720 -> serverKeep(mc, sp -> { sp.setInvulnerable(true); sp.serverLevel().setDayTime(6000); hill = null; hillCourse(sp); });
            case 7723, 7833, 7943, 8053 -> { int run = (phaseT - 7723) / 110; serverKeep(mc, sp -> { if (sp.getVehicle() != null) { var old = sp.getVehicle(); sp.stopRiding(); old.discard(); }
                sp.teleportTo(hill.getX() + 0.5, hill.getY(), hill.getZ() + 0.5);
                hillSpawn(sp, run == 2 ? com.tycooncraft.registry.ModEntities.TRUCK.get() : run == 3 ? com.tycooncraft.registry.ModEntities.TANK.get() : com.tycooncraft.registry.ModEntities.CAR.get()); }); }
            case 7727, 7837, 7947, 8057 -> { o.setCameraType(CameraType.FIRST_PERSON); mc.player.setYRot(0); mc.player.setXRot(phaseT == 7837 ? 8 : 0); key(o.keyUp, true); }
            case 7827, 7937, 8047, 8157 -> { key(o.keyUp, false); sideCam(mc, false, 0); System.out.println("[AUTOTEST] v4351 run" + (phaseT - 7827) / 110 + " snaps=" + com.tycooncraft.vehicle.VehicleEntity.snaps + " stepSlows=" + com.tycooncraft.vehicle.VehicleEntity.stepSlows); }
            case 8160 -> serverKeep(mc, sp -> { if (sp.getVehicle() != null) { var old = sp.getVehicle(); sp.stopRiding(); old.discard(); } sp.setInvulnerable(false); });
            // v0.43.52 화로 옆 [넣기]: 용광로(강철) 넣기 → 연료까지 채워 굽기 시작, 화로에선 "용광로에서" 안내
            case 8168 -> serverKeep(mc, sp -> {
                var pos = sp.blockPosition().relative(sp.getDirection(), 2);
                sp.serverLevel().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.BLAST_FURNACE.defaultBlockState());
                sp.serverLevel().setBlockAndUpdate(pos.above(), net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState());
                furnPos = pos;
                sp.getInventory().clearContent();
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 40));
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL, 16));
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 16));
                if (sp.serverLevel().getBlockEntity(pos) instanceof net.minecraft.world.MenuProvider mp) sp.openMenu(mp); });
            case 8172 -> { mc.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.BLAST_FURNACE, true);
                if (mc.screen != null) mc.screen.init(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()); }
            case 8176 -> { shot(mc, "furn1_blast_book");
                var h = mc.level.getRecipeManager().byKey(com.tycooncraft.TycoonCraft.id("steel_ingot_blasting")).orElse(null);
                System.out.println("[AUTOTEST] v4353 filtering blast=" + mc.player.getRecipeBook().isFiltering(net.minecraft.world.inventory.RecipeBookType.BLAST_FURNACE));
                System.out.println("[AUTOTEST] v4352 book known=" + (h != null && mc.player.getRecipeBook().contains(h)) + " modCooking=" + mc.level.getRecipeManager().getRecipes().stream()
                        .filter(r -> r.id().getNamespace().equals(com.tycooncraft.TycoonCraft.MODID) && r.value() instanceof net.minecraft.world.item.crafting.AbstractCookingRecipe).count()
                        + " vanillaRawIron=" + mc.level.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.withDefaultNamespace("iron_ingot_from_smelting_raw_iron")).map(r -> mc.player.getRecipeBook().contains(r)).orElse(false)
                        + " rubberKelp=" + mc.level.getRecipeManager().byKey(com.tycooncraft.TycoonCraft.id("rubber_kelp_from_smelting")).map(r -> mc.player.getRecipeBook().contains(r)).orElse(false));
                placeCooking(mc, "steel_ingot_blasting"); }
            case 8180, 8184 -> placeCooking(mc, "steel_ingot_blasting");   // 화면이 늦게 열리면 다시
            case 8190 -> { shot(mc, "furn2_blast_placed"); serverKeep(mc, sp -> {
                if (sp.serverLevel().getBlockEntity(furnPos) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity be)
                    System.out.println("[AUTOTEST] v4352 placed input=" + be.getItem(0) + " fuel=" + be.getItem(1)); }); }
            case 8202 -> serverKeep(mc, sp -> { sp.closeContainer(); if (sp.serverLevel().getBlockEntity(furnPos.above()) instanceof net.minecraft.world.MenuProvider mp) sp.openMenu(mp); });
            case 8207 -> { mc.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.FURNACE, true);
                if (mc.screen != null) mc.screen.init(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()); }
            case 8204 -> serverKeep(mc, sp -> { sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 20));
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RAW_IRON, 8));
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DRIED_KELP_BLOCK, 4));
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.VEST_1.get()));
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BEEF, 3)); });
            case 8210 -> { shot(mc, "furn3_furnace_book");
                var h = mc.level.getRecipeManager().byKey(com.tycooncraft.TycoonCraft.id("steel_ingot_smelting")).orElse(null);
                System.out.println("[AUTOTEST] v4352 furnaceBook known=" + (h != null && mc.player.getRecipeBook().contains(h)));
                placeCooking(mc, "steel_ingot_smelting"); }
            case 8211, 8212 -> placeCooking(mc, "steel_ingot_smelting");
            case 8214 -> { shot(mc, "furn4_furnace_placed"); serverKeep(mc, sp -> {
                if (sp.serverLevel().getBlockEntity(furnPos.above()) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity be)
                    System.out.println("[AUTOTEST] v4352 furnacePlaced input=" + be.getItem(0)); }); }
            case 8215 -> serverKeep(mc, sp -> { sp.closeContainer(); sp.serverLevel().removeBlock(furnPos, false); sp.serverLevel().removeBlock(furnPos.above(), false); sp.getInventory().clearContent(); });
            // v0.43.55 은행 버튼: 서바이벌 인벤토리 레시피북 버튼 옆 (레시피북 열어도 따라감)
            case 8218 -> serverKeep(mc, sp -> sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL));
            case 8222 -> { mc.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING, false); mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); }
            case 8228 -> { mc.getToasts().clear(); shot(mc, "bank_btn_survival"); }
            case 8229 -> { mc.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING, true); mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)); }
            case 8234 -> shot(mc, "bank_btn_survival_book");
            case 8235 -> { mc.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING, false); mc.setScreen(null);
                serverKeep(mc, sp -> sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE)); }
            // ── v0.43.63 차량 제작기 ──
            case 8240 -> serverKeep(mc, VehicleWorkbenchTest::run);
            case 8244 -> com.tycooncraft.client.vehicle.VehicleWorkbenchScreen.select(0, 3);
            case 8250 -> { mc.getToasts().clear(); shot(mc, "vwb0_tank_recipe"); }
            case 8251 -> com.tycooncraft.client.vehicle.VehicleWorkbenchScreen.select(1, 5);
            case 8253 -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.tycooncraft.vehicle.bench.VehicleWorkbenchPayload(5, false));
            case 8258 -> shot(mc, "vwb1_parts_filled");
            case 8259 -> com.tycooncraft.client.vehicle.VehicleWorkbenchScreen.select(2, -1);
            case 8262 -> shot(mc, "vwb2_kits");
            case 8263 -> { if (mc.player != null) mc.player.closeContainer(); }
            case 8264 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, VehicleWorkbenchTest::showcase); }
            case 8276 -> { mc.getToasts().clear(); shot(mc, "vwb3_block"); }
            case 8283 -> { mc.setScreen(null); serverKeep(mc, VehicleWorkbenchTest::cleanup); }
            case 8284 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(14); }
            case 8286 -> shot(mc, "vwb_guide0");
            case 8287 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(15); }
            case 8289 -> shot(mc, "vwb_guide1");
            case 8290 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(16); }
            case 8292 -> shot(mc, "vwb_guide2");
            case 8293 -> { var bs = new net.minecraft.client.gui.screens.inventory.BookViewScreen(net.minecraft.client.gui.screens.inventory.BookViewScreen.BookAccess.fromItem(com.tycooncraft.event.StarterKit.guideBook())); mc.setScreen(bs); bs.setPage(17); }
            case 8295 -> shot(mc, "vwb_guide3");
            case 8296 -> mc.setScreen(null);
            // ── v0.43.65 바닐라 복사·엑스레이 막기, 모드 구멍, 시세 고정 ──
            case 8298 -> serverKeep(mc, AntiExploitTest::run);
            case 8302 -> { o.setCameraType(CameraType.FIRST_PERSON); serverKeep(mc, AntiExploitTest::eyeInStone); }
            case 8304 -> { System.out.println("[AUTOTEST] v4365 eyeInStone blocked=" + com.tycooncraft.client.WallVisionGuard.blocked(mc)
                    + " cam=" + net.minecraft.core.BlockPos.containing(mc.gameRenderer.getMainCamera().getPosition()) + " camType=" + o.getCameraType() + " camEnt=" + (mc.getCameraEntity() == mc.player)
                    + " signed=" + mc.player.getInventory().getItem(1).getItem()); shot(mc, "x_eye_in_stone"); }
            case 8309 -> serverKeep(mc, AntiExploitTest::eyeClear);
            case 8314 -> System.out.println("[AUTOTEST] v4365 eyeClear blocked=" + com.tycooncraft.client.WallVisionGuard.blocked(mc) + " frames=" + com.tycooncraft.client.WallVisionGuard.frames
                    + " guardWorked=" + (com.tycooncraft.client.WallVisionGuard.frames > 0) + " signed=" + mc.player.getInventory().getItem(1).getItem());
            // ── v0.43.66 재화 개편 ──
            case 8316 -> serverKeep(mc, MoneyTest::run);
            case 8323 -> serverKeep(mc, MoneyTest::shopShow);
            case 8328 -> com.tycooncraft.client.BankClient.open();
            case 8336 -> shot(mc, "money_bank");
            case 8337 -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            case 8340 -> { mc.setScreen(null); serverKeep(mc, MoneyTest::pickupCheck); }
            // ── v0.43.68 승용차 4종: 판마다 100틱 (8350 + 100r): 타기 → 앞으로 80틱 → 트렁크 → 부수기 ──
            case 8346 -> serverKeep(mc, sp -> { sp.setInvulnerable(true); sp.serverLevel().setDayTime(6000); hill = null; hillCourse(sp); });
            case 8350, 8450, 8550, 8650 -> { int run = (phaseT - 8350) / 100; serverKeep(mc, sp -> { CarTest.clearRide(sp);
                sp.teleportTo(hill.getX() + 0.5, hill.getY(), hill.getZ() + 0.5); hillSpawn(sp, CarTest.types().get(run)); }); }
            case 8352, 8452, 8552, 8652, 8353, 8453, 8553, 8653 -> camAt(mc, hillVeh, -4.6, 1.8, 4.6);
            case 8354, 8454, 8554, 8654 -> shot(mc, "car" + (phaseT - 8350) / 100 + "_front");
            case 8355, 8455, 8555, 8655 -> camAt(mc, hillVeh, 4.6, 1.6, -4.4);
            case 8356, 8456, 8556, 8656 -> shot(mc, "car" + (phaseT - 8350) / 100 + "_rear");
            case 8357, 8457, 8557, 8657 -> { sideCam(mc, false, 0); o.setCameraType(CameraType.FIRST_PERSON); mc.player.setYRot(0); mc.player.setXRot(0); key(o.keyUp, true); }
            case 8436, 8536, 8636, 8736 -> { key(o.keyUp, false); sideCam(mc, false, 0); hillLog(mc, "end" + (phaseT - 8350) / 100);
                System.out.println("[AUTOTEST] v4368 run" + (phaseT - 8350) / 100 + " snaps=" + com.tycooncraft.vehicle.VehicleEntity.snaps + " stepSlows=" + com.tycooncraft.vehicle.VehicleEntity.stepSlows); }
            case 8440, 8540, 8640, 8740 -> serverKeep(mc, CarTest::storage);
            case 8444, 8544, 8644, 8744 -> { if (mc.screen != null) shot(mc, "car" + (phaseT - 8350) / 100 + "_trunk"); }
            case 8446, 8546, 8646, 8746 -> { mc.setScreen(null); serverKeep(mc, CarTest::storageBreak); }
            case 8752 -> serverKeep(mc, CarTest::lineup);
            case 8760 -> { o.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = true; }
            case 8768 -> { shot(mc, "car_lineup"); mc.options.hideGui = false; }
            case 8770 -> serverKeep(mc, CarTest::lineupClear);
            case 8772 -> { if (System.getenv("TC_FPONLY") != null) phaseT = 8860; else if (System.getenv("TC_SKINSHOW") != null) phaseT = 8778; }
            // ── v0.43.71 세단 모양 스킨: 전시장 (스킨마다 14틱: 앞 · 뒤 · 옆 · 낮은 앞) → 기능 확인 ──
            case 8780, 8800, 8820, 8840 -> serverKeep(mc, sp -> CarSkinTest.spawn(sp, (phaseT - 8780) / 20));
            case 8784, 8785, 8786, 8804, 8805, 8806, 8824, 8825, 8826, 8844, 8845, 8846 -> { mc.options.hideGui = true; camAt(mc, hillVeh, 4.4, 1.7, 5.4); }
            case 8787, 8807, 8827, 8847 -> shot(mc, "skin" + (phaseT - 8780) / 20 + "_a_front");
            case 8788, 8789, 8808, 8809, 8828, 8829, 8848, 8849 -> camAt(mc, hillVeh, -4.4, 2.0, -5.6);
            case 8790, 8810, 8830, 8850 -> shot(mc, "skin" + (phaseT - 8780) / 20 + "_b_rear");
            case 8791, 8792, 8811, 8812, 8831, 8832, 8851, 8852 -> camAt(mc, hillVeh, 6.2, 0.9, 0.3);
            case 8793, 8813, 8833, 8853 -> shot(mc, "skin" + (phaseT - 8780) / 20 + "_c_side");
            case 8794, 8795, 8814, 8815, 8834, 8835, 8854, 8855 -> camAt(mc, hillVeh, -2.0, 0.6, 5.2);
            case 8796, 8816, 8836, 8856 -> shot(mc, "skin" + (phaseT - 8780) / 20 + "_d_low");
            case 8797, 8798, 8817, 8818, 8837, 8838, 8857, 8858 -> camAt(mc, hillVeh, 3.4, 3.6, -4.4);
            case 8799, 8819, 8839, 8859 -> { shot(mc, "skin" + (phaseT - 8780) / 20 + "_e_top"); sideCam(mc, false, 0); mc.options.hideGui = false; }
            case 8861 -> { manualIgnition = true; com.tycooncraft.vehicle.VehicleEntity.autoIgnition = false; } 
            case 8862 -> serverKeep(mc, sp -> { CarSkinTest.spawn(sp, 2); var c = sp.serverLevel().getEntity(hillVeh); if (c != null) { sp.startRiding(c, true); if (c instanceof com.tycooncraft.vehicle.VehicleEntity ve) ve.setFuel(ve.maxFuel()); } });
            case 8865 -> { o.setCameraType(CameraType.FIRST_PERSON); mc.player.setYRot(0); mc.player.setXRot(6); }
            case 8868 -> { shot(mc, "skin_fp_gt"); var v = mc.player.getVehicle(); if (v != null) System.out.printf("[AUTOTEST] v4371 eye=%.3f (units %.2f)%n", mc.player.getEyeY() - v.getY(), (mc.player.getEyeY() - v.getY()) * 8); }
            case 8869 -> { mc.player.setYRot(-70); }
            // v0.43.76 달리면서 1인칭: 손 · 운전대 · 바늘 · 화면 · 머리 쏠림
            case 8871 -> { shot(mc, "skin_fp_gt_side"); for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).isEmpty()) { mc.player.getInventory().selected = i; break; } }
            case 8866 -> { var v = mc.player.getVehicle(); System.out.println("[AUTOTEST] v4377 ign before=" + (v instanceof com.tycooncraft.vehicle.VehicleEntity ve ? ve.ignition() : -1)); }
            case 8872 -> { mc.player.setYRot(mc.player.getVehicle() != null ? mc.player.getVehicle().getYRot() + 0f : 0f); mc.player.setXRot(14); o.hideGui = true; }
            case 8874 -> { shot(mc, "fp_engine_off"); o.keyUp.setDown(true); }
            case 8876 -> { o.keyUp.setDown(false); var v = mc.player.getVehicle();
                System.out.printf("[AUTOTEST] v4377 offMoved=%.3f%n", v == null ? -1 : v.getDeltaMovement().horizontalDistance());
                if (v instanceof com.tycooncraft.vehicle.VehicleEntity ve) com.tycooncraft.client.vehicle.VehicleKeys.ignitionPressed(ve); }
            case 8882 -> shot(mc, "fp_press_button");
            case 8894 -> shot(mc, "fp_cranking");
            case 8912 -> { var v = mc.player.getVehicle(); System.out.println("[AUTOTEST] v4377 ign after=" + (v instanceof com.tycooncraft.vehicle.VehicleEntity ve ? ve.ignition() + " running=" + ve.engineRunning() : "none"));
                shot(mc, "fp_engine_on"); o.keyLeft.setDown(true); }
            case 8920 -> { shot(mc, "fp_steer_left_still"); o.keyLeft.setDown(false); }
            case 8921 -> serverKeep(mc, sp -> {   // v0.43.84 언덕 (3칸마다 1칸 오르는 계단 지형) 을 차 앞에 쌓음
                var v = sp.getVehicle(); if (v == null) return;
                var lv = sp.serverLevel();
                double yaw = Math.toRadians(v.getYRot());
                double fx = -Math.sin(yaw), fz = Math.cos(yaw);
                int baseY = (int) Math.floor(v.getY()) - 1;
                for (int d = 6; d <= 40; d++) for (int w = -4; w <= 4; w++) {
                    int h = Math.min(8, (d - 6) / 3 + 1);
                    int x = (int) Math.floor(v.getX() + fx * d - fz * w), z = (int) Math.floor(v.getZ() + fz * d + fx * w);
                    for (int y = 1; y <= 10; y++) lv.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, baseY + y, z), y <= h ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                }
            });
            case 8922 -> { o.keyUp.setDown(true); com.tycooncraft.client.vehicle.CarCameraFx.rawTV = com.tycooncraft.client.vehicle.CarCameraFx.newTV = com.tycooncraft.client.vehicle.CarCameraFx.rawMax = com.tycooncraft.client.vehicle.CarCameraFx.newMax = 0; }
            case 8938 -> shot(mc, "fp_hill");
            case 8930, 8945 -> { shot(mc, "fp_accel_" + phaseT); logDrive(mc, phaseT == 8945 ? "hill" : "accel"); }
            case 8950 -> o.keyRight.setDown(true);
            case 8962 -> { shot(mc, "fp_turn_right"); logDrive(mc, "turn");
                System.out.printf("[AUTOTEST] v4385 camcfg loaded=%s value=%d roll=%.2f pitch=%.2f%n", com.tycooncraft.client.ClientConfig.SPEC.isLoaded(), com.tycooncraft.client.ClientConfig.CAR_CAMERA_MOTION.get(), com.tycooncraft.client.vehicle.CarCameraFx.lastRoll, com.tycooncraft.client.vehicle.CarCameraFx.lastPitch);
                com.tycooncraft.client.ClientConfig.CAR_CAMERA_MOTION.set(0); }
            case 8964 -> { System.out.printf("[AUTOTEST] v4385 camcfg off roll=%.3f pitch=%.3f%n", com.tycooncraft.client.vehicle.CarCameraFx.lastRoll, com.tycooncraft.client.vehicle.CarCameraFx.lastPitch);
                com.tycooncraft.client.ClientConfig.CAR_CAMERA_MOTION.set(100); }
            case 8966 -> { o.keyRight.setDown(false); o.keyUp.setDown(false); o.keyDown.setDown(true); }
            case 8972 -> { shot(mc, "fp_brake"); logDrive(mc, "brake"); }
            case 8976 -> { o.keyDown.setDown(false); mc.player.setXRot(4); }
            case 8980 -> { o.hideGui = false; shot(mc, "fp_hud"); }
            case 8982 -> serverKeep(mc, sp -> { if (sp.getVehicle() != null) { var v = sp.getVehicle(); sp.stopRiding(); v.discard(); } });
            // v0.43.77 나머지 스킨 운전석 (시동 걸고 앞 보기)
            case 8993, 9013, 9033 -> { int k = new int[]{0, 1, 3}[(phaseT - 8993) / 20];
                serverKeep(mc, sp -> { CarSkinTest.spawn(sp, k); var c = sp.serverLevel().getEntity(hillVeh); if (c != null) { sp.startRiding(c, true); if (c instanceof com.tycooncraft.vehicle.VehicleEntity ve) ve.setFuel(ve.maxFuel()); } }); }
            case 8997, 9017, 9037 -> { o.setCameraType(CameraType.FIRST_PERSON); o.hideGui = true; var v = mc.player.getVehicle(); mc.player.setYRot(v != null ? v.getYRot() : 0); mc.player.setXRot(12);
                if (v instanceof com.tycooncraft.vehicle.VehicleEntity ve) com.tycooncraft.client.vehicle.VehicleKeys.ignitionPressed(ve); }
            case 9001, 9021, 9041 -> shot(mc, "fp_skin" + new int[]{0, 1, 3}[(phaseT - 9001) / 20] + "_press");
            case 9009, 9029, 9049 -> shot(mc, "fp_skin" + new int[]{0, 1, 3}[(phaseT - 9009) / 20] + "_crank");
            case 9010, 9030, 9050 -> { var v = mc.player.getVehicle(); if (v != null) System.out.printf("[AUTOTEST] v4377 skin eye=%.2f units%n", (mc.player.getEyeY() - v.getY()) * 8); }
            case 9011, 9031, 9051 -> serverKeep(mc, sp -> { if (sp.getVehicle() != null) { var v = sp.getVehicle(); sp.stopRiding(); v.discard(); } });
            case 9054 -> { o.hideGui = false; manualIgnition = false;
                net.neoforged.fml.ModList.get().getModContainerById(TycoonCraft.MODID).ifPresent(c -> mc.setScreen(new net.neoforged.neoforge.client.gui.ConfigurationScreen(c, null))); }
            case 9055 -> { shot(mc, "config_screen"); if (mc.screen != null) { var w = mc.screen.children().stream().filter(x -> x instanceof net.minecraft.client.gui.components.Button).findFirst(); w.ifPresent(b -> ((net.minecraft.client.gui.components.Button) b).onPress()); } }
            case 9058 -> { shot(mc, "config_client"); mc.setScreen(null); }
            case 9059 -> serverKeep(mc, CarSkinTest::logic);
            default -> {
                if (phaseT >= 9064 && phaseT < 9194) baseCars(mc, phaseT - 9064);
                else if (phaseT == 9198) next(12);
            }
        }
    }

    /** v0.43.86 기본 승용차 5종 (곡면 메쉬 · 새 실내): 차마다 26틱 — 앞 · 뒤 · 창 너머 실내 · 1인칭 운전석 · 옆 보기 */
    static void baseCars(Minecraft mc, int t) {
        int k = t / 26, u = t % 26;
        var o = mc.options;
        var types = java.util.List.of(com.tycooncraft.registry.ModEntities.CAR_MINI.get(), com.tycooncraft.registry.ModEntities.CAR.get(), com.tycooncraft.registry.ModEntities.CAR_LUX.get(),
                com.tycooncraft.registry.ModEntities.SUV.get(), com.tycooncraft.registry.ModEntities.PICKUP.get());
        switch (u) {
            case 0 -> serverKeep(mc, sp -> {
                var sl = sp.serverLevel();
                if (sp.getVehicle() != null) sp.stopRiding();
                sl.getEntitiesOfClass(com.tycooncraft.vehicle.CarEntity.class, sp.getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
                var c = types.get(k).create(sl);
                c.moveTo(hill.getX() + 0.5, hill.getY(), hill.getZ() - 12.5, 0f, 0f);
                c.setYRot(0f);
                sl.addFreshEntity(c);
                c.setFuel(c.maxFuel());
                hillVeh = c.getId();
                if (k == 0) com.tycooncraft.block.CheckpointBlock.placeAll(sl, new net.minecraft.core.BlockPos(hill.getX() - 4, hill.getY(), hill.getZ() - 16), net.minecraft.core.Direction.EAST);   // v0.43.86 검문대 (앞 사진 뒤쪽)
                sp.teleportTo(sl, hill.getX() + 0.5, hill.getY() + 1, hill.getZ() - 2.5, 180f, 10f);
            });
            case 3, 4 -> camAt(mc, hillVeh, 4.4, 1.7, 5.4);
            case 5 -> shot(mc, "base" + k + "_front");
            case 6, 7 -> camAt(mc, hillVeh, -4.4, 2.0, -5.6);
            case 8 -> shot(mc, "base" + k + "_rear");
            case 9, 10 -> camAt(mc, hillVeh, 2.9, 1.25, 0.2);
            case 11 -> shot(mc, "base" + k + "_window");
            case 12 -> { sideCam(mc, false, 0); serverKeep(mc, sp -> { var c = sp.serverLevel().getEntity(hillVeh); if (c != null) sp.startRiding(c, true); }); }
            case 15, 17, 19 -> { o.setCameraType(CameraType.FIRST_PERSON); o.hideGui = true; var v = mc.player.getVehicle(); mc.player.setYRot(v != null ? v.getYRot() : 0); mc.player.yRotO = mc.player.getYRot(); mc.player.setXRot(12); }
            case 20 -> { shot(mc, "base" + k + "_fp"); var v = mc.player.getVehicle();
                System.out.printf("[AUTOTEST] v4386 base%d riding=%s ign=%d eye=%.2f units%n", k, v != null, v instanceof com.tycooncraft.vehicle.VehicleEntity ve ? ve.ignition() : -1, v == null ? -1 : (mc.player.getEyeY() - v.getY()) * 8); }
            case 21 -> mc.player.setYRot(mc.player.getYRot() + 62);
            case 23 -> shot(mc, "base" + k + "_fp_side");
            case 24 -> { o.hideGui = false; serverKeep(mc, sp -> { if (sp.getVehicle() != null) { var v = sp.getVehicle(); sp.stopRiding(); v.discard(); } }); }
            default -> {
            }
        }
    }

    /** v0.43.77 시동 검사 구간에서만 손으로 시동 (나머지 검사는 타면 바로 시동) */
    static boolean manualIgnition;

    private static void step(Minecraft mc) {
        var o = mc.options;
        com.tycooncraft.vehicle.VehicleEntity.autoIgnition = !manualIgnition;
        if (System.getenv("TC_ANIMONLY") != null) {
            if (t >= 60) phases(mc);
            return;
        }
        if (t >= 1080) phases(mc);
        Entity v = mc.player.getVehicle();
        if (t > 478 && t < 506 && v != null) jetMaxSide = Math.max(jetMaxSide, Math.abs(v.position().subtract(jetP0).dot(jetRight)));
        switch (t) {
            case 1 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 115 -> shot(mc, "01_overview");
            case 195 -> shot(mc, "02_car_front");
            case 275 -> shot(mc, "03_helicopter");
            case 355 -> shot(mc, "04_locomotive");
            // ── 자동차 ──
            case 400 -> {
                if (v != null) mc.player.setYRot(v.getYRot());
                mc.player.setXRot(12);
            }
            case 420 -> shot(mc, "05_car_cockpit");
            case 425 -> {
                key(o.keyUp, true);
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 470 -> key(o.keyLeft, true);
            case 490 -> key(o.keyLeft, false);
            case 500 -> {
                key(o.keyJump, true);
                shot(mc, "06_car_driving");
            }
            case 503 -> key(o.keyJump, false);
            case 560 -> key(o.keyUp, false);
            case 600 -> shot(mc, "07_car_stopped");
            // ── 헬기 ──
            case 640 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                if (v != null) mc.player.setYRot(v.getYRot());
                mc.player.setXRot(8);
            }
            case 700 -> shot(mc, "08_heli_cockpit");
            case 735 -> {
                key(o.keyJump, true);
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 785 -> {
                key(o.keyJump, false);
                shot(mc, "09_heli_hover");
                key(o.keyUp, true);
            }
            case 840 -> shot(mc, "10_heli_forward");
            case 870 -> key(o.keyUp, false);
            // ── 기관차 ──
            case 930 -> {
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.player.setYRot(-90);
                mc.player.setXRot(15);
                key(o.keyUp, true);
            }
            case 1000 -> {
                key(o.keyJump, true);
                shot(mc, "11_loco_moving");
            }
            case 1003 -> key(o.keyJump, false);
            case 1010 -> {
                key(o.keyUp, false);
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.player.setYRot(-90);
                mc.player.setXRot(10);
            }
            case 1030 -> shot(mc, "12_loco_cab");
            // ── 소음기 총 & 드론 ──
            case 1075 -> o.setCameraType(CameraType.FIRST_PERSON);
            default -> {
            }
        }
    }

    private AutoTestClient() {}
}
