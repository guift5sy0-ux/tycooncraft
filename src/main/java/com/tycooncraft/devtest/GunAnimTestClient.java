package com.tycooncraft.devtest;

import com.tycooncraft.client.gun.GunKind;
import com.tycooncraft.client.gun.GunViewModel;
import com.tycooncraft.gun.GunItem;
import com.tycooncraft.registry.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * v0.32: 1인칭 총 동작 확인. 총마다 꺼내기·정지·쏜 직후·재장전 단계별 화면을 찍고,
 * 실제로 쏘고 재장전해서 탄피·소리 일정이 도는지 확인한다.
 */
public final class GunAnimTestClient {
    record Step(String label, float reloadU, float shotAgo, boolean empty) {}

    static final GunKind[] KINDS = System.getenv("TC_NEWGUNS") != null ? new GunKind[]{GunKind.RIFLE, GunKind.LMG, GunKind.MINIGUN, GunKind.DMR, GunKind.FLAMETHROWER}
            : System.getenv("TC_AXISTEST") != null ? new GunKind[]{GunKind.PISTOL, GunKind.RIFLE} : new GunKind[]{GunKind.PISTOL, GunKind.SMG, GunKind.RIFLE, GunKind.SHOTGUN, GunKind.SNIPER, GunKind.VSS, GunKind.RT20, GunKind.RPG, GunKind.DUAL, GunKind.JUDGE};

    static Item item(GunKind k) {
        return switch (k) {
            case PISTOL -> ModItems.PISTOL.get();
            case JUDGE -> ModItems.JUDGE.get();
            case SMG -> ModItems.SMG.get();
            case RIFLE -> ModItems.RIFLE.get();
            case SHOTGUN -> ModItems.SHOTGUN.get();
            case SNIPER -> ModItems.SNIPER.get();
            case VSS -> ModItems.VSS.get();
            case RT20 -> ModItems.RT20.get();
            case RPG -> ModItems.RPG.get();
            case DUAL -> ModItems.DUAL_PISTOLS.get();
            case LMG -> ModItems.LMG.get();
            case MINIGUN -> ModItems.MINIGUN.get();
            case DMR -> ModItems.DMR.get();
            case FLAMETHROWER -> ModItems.FLAMETHROWER.get();
        };
    }

    static Step[] steps(GunKind k) {
        java.util.List<Step> l = new java.util.ArrayList<>();
        if (System.getenv("TC_AXISTEST") != null) {
            l.add(new Step("base", -1, 9, false));
            l.add(new Step("yawP", -1, 9, false));
            l.add(new Step("pitchP", -1, 9, false));
            l.add(new Step("rollP", -1, 9, false));
            l.add(new Step("txP", -1, 9, false));
            return l.toArray(new Step[0]);
        }
        l.add(new Step("idle", -1, 9, false));
        switch (k) {
            case PISTOL, JUDGE, DUAL -> l.add(new Step("slide", -1, 0.02f, false));
            case SHOTGUN -> l.add(new Step("pump", -1, 0.26f, false));
            case SNIPER -> {
                l.add(new Step("bolt_up", -1, 0.4f, false));
                l.add(new Step("bolt_back", -1, 0.6f, false));
            }
            case RIFLE, LMG, MINIGUN, DMR, FLAMETHROWER -> l.add(new Step("shot", -1, 0.01f, false));
            default -> {}
        }
        float[] us = k == GunKind.SHOTGUN ? new float[]{0.1f, 0.25f, 0.36f, 0.45f, 0.89f}
                : k == GunKind.RT20 ? new float[]{0.06f, 0.09f, 0.16f, 0.22f, 0.25f, 0.29f}
                : k == GunKind.RPG ? new float[]{0.12f, 0.3f, 0.5f, 0.64f, 0.74f}
                : k == GunKind.DUAL ? new float[]{0.12f, 0.2f, 0.32f, 0.6f, 0.79f}
                : new float[]{0.06f, 0.14f, 0.22f, 0.32f, 0.45f, 0.55f, 0.70f};
        for (float u : us) l.add(new Step(String.format("r%02d", Math.round(u * 100)), u, 9, true));
        return l.toArray(new Step[0]);
    }

    static int gi, si, wait;
    static boolean started;

    /** true 를 돌려주면 끝 */
    public static boolean tick(Minecraft mc, int phaseT) {
        var o = mc.options;
        if (!started) {
            started = true;
            gi = 0;
            si = -2;
            wait = 0;
            if (System.getenv("TC_NEWGUNS") != null) liveT = 5999;   // v0.43 새 총: 동작 컷 다음 실사격
            if (System.getenv("TC_ARENA") != null) {   // v0.43.25 몹 투기장 (서버 ArenaSim 이 다 돌 때까지 기다림)
                gi = KINDS.length;
                liveT = 11999;
                wait = 40;
            }
            if (System.getenv("TC_MECHVIEW") != null) {   // v0.43.21 프로토 디스트로이어
                gi = KINDS.length;
                liveT = 10999;
                wait = 40;
            }
            if (System.getenv("TC_HQVIEW") != null) {   // v0.43.16 갱단 본거지 + 카르텔 두목
                gi = KINDS.length;
                liveT = 9999;
                wait = 40;
            }
            if (System.getenv("TC_UCVIEW") != null) {   // v0.43.4 언더시티 미로
                gi = KINDS.length;
                liveT = 8999;
                wait = 40;
            }
            if (System.getenv("TC_TPVIEW") != null) {   // v0.43.2 3인칭 총 들기 컷만
                gi = KINDS.length;
                liveT = 7999;
                wait = 40;
            }
            if (System.getenv("TC_ADSVIEW") != null) {   // v0.43.1 허리 사격 ↔ 조준 비교 컷만
                gi = KINDS.length;
                liveT = 6999;
                wait = 40;
            }
            if (System.getenv("TC_MISSILE") != null) {   // v0.42 탄도 미사일 테스트
                gi = KINDS.length;
                liveT = 3999;
                wait = 40;
            } else if (System.getenv("TC_VEHVIEW") != null) {   // 차·헬기 외관/실내 컷만 빠르게
                gi = KINDS.length;
                liveT = 1999;
                wait = 40;
            } else if (System.getenv("TC_BIKEONLY") != null) {   // 바이크 컷만 빠르게
                gi = KINDS.length;
                liveT = 530;
                wait = 40;
            }
            o.setCameraType(CameraType.FIRST_PERSON);
            o.hideGui = false;
            AutoTestClient.serverKeepPub(mc, sp -> {
                var sl = sp.serverLevel();
                sl.setDayTime(6000);
                sp.stopRiding();
                for (int cx = 14; cx <= 18; cx++) for (int cz = 14; cz <= 18; cz++) sl.getChunk(cx, cz);   // 안 불러온 청크면 높이가 바닥이라 떨어짐
                int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 260, 260);
                sp.teleportTo(sl, 260.5, y, 260.5, 30f, 4f);
                sp.getAbilities().flying = false;
            });
            return false;
        }
        if (wait-- > 0) return false;
        if (gi >= KINDS.length) {
            live(mc, phaseT);
            return liveDone;
        }
        GunKind k = KINDS[gi];
        Step[] st = steps(k);
        if (si == -2) {
            GunViewModel.DEBUG_RELOAD_U = -1;
            GunViewModel.DEBUG_SHOT_AGO = -1;
            GunViewModel.DEBUG_EMPTY = false;
            Item it = item(k);
            AutoTestClient.serverKeepPub(mc, sp -> {
                ItemStack s = new ItemStack(it);
                if (it instanceof GunItem g) GunItem.setAmmo(s, g.magazine(s));
                sp.stopRiding();
                sp.getInventory().selected = 0;
                sp.getInventory().setItem(0, s);
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                sp.setXRot(4f);
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
            });
            si = -1;
            wait = 3;
            return false;
        }
        if (si == -1) {   // 꺼내는 중 한 장
            AutoTestClient.shotPub(mc, "anim_" + k.name().toLowerCase() + "_0equip");
            si = 0;
            wait = 18;
            return false;
        }
        if (si < st.length) {
            Step s = st[si];
            if (!pending) {
                GunViewModel.DEBUG_RELOAD_U = s.reloadU;
                GunViewModel.DEBUG_SHOT_AGO = s.shotAgo;
                GunViewModel.DEBUG_EMPTY = s.empty;
                java.util.Arrays.fill(GunViewModel.DEBUG_EXTRA, 0);
                switch (s.label) {
                    case "yawP" -> GunViewModel.DEBUG_EXTRA[4] = 30;
                    case "pitchP" -> GunViewModel.DEBUG_EXTRA[3] = 30;
                    case "rollP" -> GunViewModel.DEBUG_EXTRA[5] = 30;
                    case "txP" -> GunViewModel.DEBUG_EXTRA[0] = 0.15f;
                    default -> {}
                }
                pending = true;
                wait = 2;
                return false;
            }
            AutoTestClient.shotPub(mc, "anim_" + k.name().toLowerCase() + "_" + (si + 1) + s.label);
            pending = false;
            si++;
            return false;
        }
        GunViewModel.DEBUG_RELOAD_U = -1;
        GunViewModel.DEBUG_SHOT_AGO = -1;
        GunViewModel.DEBUG_EMPTY = false;
        gi++;
        si = -2;
        return false;
    }

    static boolean pending, liveDone;
    static int liveT;

    /** 실제로 쏘고 재장전 (탄피·소리 일정·서버 동기화 경로) */
    static void live(Minecraft mc, int phaseT) {
        var o = mc.options;
        liveT++;
        if (liveT >= 12000) {
            if (ArenaSim.done) liveDone = true;
            return;
        }
        if (liveT >= 11000) {
            mechView(mc, liveT - 11000);
            return;
        }
        if (liveT >= 10000) {
            hqView(mc, liveT - 10000);
            return;
        }
        if (liveT >= 9000) {
            ucView(mc, liveT - 9000);
            return;
        }
        if (liveT >= 8000) {
            tpView(mc, liveT - 8000);
            return;
        }
        if (liveT >= 7000) {
            adsView(mc, liveT - 7000);
            return;
        }
        if (liveT >= 6000) {
            newGunTest(mc);
            return;
        }
        if (liveT >= 4000) {
            missileTest(mc);
            return;
        }
        if (liveT >= 2000) {
            vehView(mc);
            return;
        }
        if (liveT > 316 && liveT < 376) AutoTestClient.serverKeepPub(mc, sp -> helmDrive());
        if (System.getenv("TC_ADSCAL") != null && liveT >= 1116) adsCal(mc, liveT - 1116);
        // 재장전 중 시점 돌리기: 틱마다 9°씩 돌리고 몇 장 찍음
        if (mc.player != null && ((liveT > 931 && liveT < 956) || (liveT > 967 && liveT < 992))) {
            mc.player.setYRot(mc.player.getYRot() + (liveT % 16 < 8 ? 9f : -9f));
            mc.player.setXRot(net.minecraft.util.Mth.clamp(mc.player.getXRot() + (liveT % 12 < 6 ? 3f : -3f), -30f, 30f));
            if (liveT % 3 == 0) AutoTestClient.shotPub(mc, "reload_turn_" + liveT);
        }
        if (liveT >= 786 && liveT <= 850 && liveT % 4 == 0 && mc.player != null)
            System.out.println("[AUTOTEST] v380 trace t=" + liveT + " veh=" + (mc.player.getVehicle() == null ? "-" : mc.player.getVehicle().getType().toShortString()) + String.format(" pos=%.1f,%.1f,%.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()) + " useDown=" + mc.options.keyUse.isDown());
        switch (liveT) {
            case 1 -> AutoTestClient.serverKeepPub(mc, sp -> {
                ItemStack s = new ItemStack(ModItems.PISTOL.get());
                GunItem.setAmmo(s, 2);
                sp.getInventory().setItem(sp.getInventory().selected, s);
                sp.getInventory().add(new ItemStack(ModItems.LIGHT_AMMO.get(), 32));
                sp.stopRiding();
                sp.teleportTo(sp.serverLevel(), sp.getX(), sp.getY() + 30, sp.getZ(), sp.getYRot(), -10f);
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
            });
            case 25 -> key(o.keyAttack, true);   // v0.38: 좌클릭 발사
            case 26 -> {
                key(o.keyAttack, false);
                AutoTestClient.shotPub(mc, "anim_live_1shot");
            }
            case 27 -> AutoTestClient.shotPub(mc, "anim_live_2casing");
            case 28 -> AutoTestClient.shotPub(mc, "anim_live_2casingb");
            case 34 -> {
                for (int i = 0; i < 5; i++)
                    GunViewModel.spawnCasing(GunKind.values()[i], false, new org.joml.Quaternionf(mc.gameRenderer.getMainCamera().rotation()).transform(new org.joml.Vector3f(-0.3f + i * 0.15f, 0.05f, -0.7f)));
            }
            case 37 -> AutoTestClient.shotPub(mc, "anim_live_2casingc");
            case 39 -> {
                AutoTestClient.shotPub(mc, "anim_live_2casingd");
                System.out.println("[AUTOTEST] v320 particles=" + mc.particleEngine.countParticles() + " casingRenders=" + com.tycooncraft.client.gun.CasingParticle.renders);
            }
            case 42 -> {
                GunViewModel.DEBUG_LOG = true;
                key(o.keyAttack, true);
            }
            case 43 -> {
                key(o.keyAttack, false);
                AutoTestClient.shotPub(mc, "anim_live_9e1");
            }
            case 44 -> AutoTestClient.shotPub(mc, "anim_live_9e2");
            case 45 -> AutoTestClient.shotPub(mc, "anim_live_9e3");
            case 46 -> AutoTestClient.shotPub(mc, "anim_live_9e4");
            case 48 -> AutoTestClient.shotPub(mc, "anim_live_9e5");
            case 60 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.RELOAD.getKey());   // v0.38: R 재장전
            case 74 -> AutoTestClient.shotPub(mc, "anim_live_3reload");
            case 76 -> AutoTestClient.shotPub(mc, "anim_live_4reload");
            case 100 -> {
                System.out.println("[AUTOTEST] v320 anim rendered=" + GunViewModel.rendered + " ejected=" + GunViewModel.ejected
                        + " ammo=" + GunItem.ammo(mc.player.getMainHandItem()) + " casings=" + countCasings(mc));
                // 쌍권총 + 방패: 방패가 가방으로 옮겨져야 함
                AutoTestClient.serverKeepPub(mc, sp -> {
                    sp.getInventory().setItem(sp.getInventory().selected, new ItemStack(ModItems.DUAL_PISTOLS.get()));
                    sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
                });
            }
            case 110 -> AutoTestClient.serverKeepPub(mc, sp -> System.out.println("[AUTOTEST] v320 dualShield offhand=" + sp.getOffhandItem().getItem()
                    + " blocked=" + com.tycooncraft.gun.GunEvents.DUAL_SHIELD_BLOCKED
                    + " shieldInBag=" + sp.getInventory().contains(new ItemStack(net.minecraft.world.item.Items.SHIELD))));
            case 116 -> AutoTestClient.serverKeepPub(mc, sp -> {
                ItemStack r = new ItemStack(ModItems.RIFLE.get());
                GunItem.setAmmo(r, 3);
                sp.getInventory().setItem(sp.getInventory().selected, r);
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                sp.getInventory().add(new ItemStack(ModItems.HEAVY_AMMO.get(), 64));
            });
            case 124 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 132 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.RELOAD.getKey());
            case 150 -> AutoTestClient.shotPub(mc, "anim_live_5tp_reload");
            case 168 -> AutoTestClient.shotPub(mc, "anim_live_6tp_reload");
            case 180 -> o.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 184 -> key(o.keyAttack, true);
            case 185 -> key(o.keyAttack, false);
            case 186 -> AutoTestClient.shotPub(mc, "anim_live_7tp_casing");
            case 188 -> AutoTestClient.shotPub(mc, "anim_live_8tp_casing");
            case 200 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 206 -> AutoTestClient.serverKeepPub(mc, sp -> hdxSetup(sp));
            case 310 -> AutoTestClient.serverKeepPub(mc, sp -> hdxCheck(sp));
            case 316 -> AutoTestClient.serverKeepPub(mc, sp -> helmSetup(sp));
            case 330 -> AutoTestClient.shotPub(mc, "helm_adv");
            case 376 -> AutoTestClient.serverKeepPub(mc, sp -> helmCheck(sp));
            case 380 -> AutoTestClient.serverKeepPub(mc, sp -> mobAimSetup(sp));
            case 384 -> mc.options.hideGui = true;
            case 514 -> mc.options.hideGui = false;
            case 392 -> AutoTestClient.shotPub(mc, "mob_aim_0");
            case 400 -> AutoTestClient.serverKeepPub(mc, sp -> {
                for (var m : aimMobs) if (!(m instanceof net.minecraft.world.entity.monster.Zombie)) m.getNavigation().stop();
            });
            case 404 -> AutoTestClient.shotPub(mc, "mob_aim_0b");
            case 420 -> AutoTestClient.shotPub(mc, "mob_aim_1");
            case 432 -> AutoTestClient.shotPub(mc, "mob_aim_2");
            case 436 -> {
                AutoTestClient.serverKeepPub(mc, sp -> mobAimCheck(sp));
            }
            case 440 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 플레이어를 노리는 갱단 (정면)
                var sl = sp.serverLevel();
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.setInvulnerable(true);
                var base = sp.blockPosition();
                aimMobs.clear();
                for (int i = 0; i < 3; i++) {
                    var g = (i == 0 ? com.tycooncraft.registry.ModEntities.GANGSTER.get() : i == 1 ? com.tycooncraft.registry.ModEntities.MARKSMAN.get() : com.tycooncraft.registry.ModEntities.ENFORCER.get()).create(sl);
                    g.moveTo(base.getX() + 0.5 + (i - 1) * 3, base.getY(), base.getZ() - 7.5, 0, 0);
                    g.finalizeSpawn(sl, sl.getCurrentDifficultyAt(g.blockPosition()), net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED, null);
                    sl.addFreshEntity(g);
                    g.setTarget(sp);
                    aimMobs.add(g);
                }
                sp.teleportTo(sl, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 180f, 5f);
            });
            case 470 -> AutoTestClient.shotPub(mc, "mob_aim_p1");
            case 478 -> {
                AutoTestClient.shotPub(mc, "mob_aim_p2");
                logArms("live");
            }
            case 486 -> AutoTestClient.shotPub(mc, "mob_aim_p3");
            case 490 -> AutoTestClient.serverKeepPub(mc, sp -> {
                System.out.println("[AUTOTEST] v351 mobAimPlayer clientAim=" + clientAimInfo() + " agg=" + aimMobs.stream().map(m -> m.isAggressive() + "").toList());
                for (var m : aimMobs) m.discard();
                sp.setInvulnerable(false);
            });
            case 494 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 가까이서 고정 (정면 4칸)
                var sl = sp.serverLevel();
                var base = sp.blockPosition();
                aimMobs.clear();
                net.minecraft.world.entity.EntityType<?>[] types = {com.tycooncraft.registry.ModEntities.GANGSTER.get(), com.tycooncraft.registry.ModEntities.MARKSMAN.get(),
                        com.tycooncraft.registry.ModEntities.ENFORCER.get(), com.tycooncraft.registry.ModEntities.VILLAGE_GUARD.get()};
                for (int i = 0; i < types.length; i++) {
                    var g = (net.minecraft.world.entity.Mob) types[i].create(sl);
                    g.moveTo(base.getX() + 0.5 + (i - 1.5) * 1.6, base.getY(), base.getZ() - 4.5, 0, 0);
                    g.finalizeSpawn(sl, sl.getCurrentDifficultyAt(g.blockPosition()), net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED, null);
                    g.setNoAi(true);
                    g.setAggressive(true);
                    if (i == 1) g.setLeftHanded(true);   // 왼손잡이도 총을 쥔 손으로 겨누는지
                    g.setYRot(0);
                    g.setYHeadRot(0);
                    g.yBodyRot = 0;
                    sl.addFreshEntity(g);
                    aimMobs.add(g);
                }
                sp.teleportTo(sl, base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 180f, 8f);
            });
            case 502 -> {   // 오른쪽 경비병: 재장전 동작 중 모습
                if (aimMobs.size() == 4) com.tycooncraft.client.GunAnim.startReload(aimMobs.get(3).getId(), 40);
            }
            case 510 -> {
                AutoTestClient.shotPub(mc, "mob_aim_close");
                logArms("close");
            }
            case 512 -> AutoTestClient.serverKeepPub(mc, sp -> {
                for (var m : aimMobs) m.discard();
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            });
            case 516 -> {
                o.setCameraType(CameraType.THIRD_PERSON_FRONT);
                key(o.keyAttack, true);
            }
            case 530 -> {
                AutoTestClient.shotPub(mc, "player_aim_front");
                if (mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
                    var hm = pr.getModel();
                    System.out.println(String.format("[AUTOTEST] v351 playerArms R %.2f %.2f %.2f | L %.2f %.2f %.2f | head %.2f %.2f", hm.rightArm.xRot, hm.rightArm.yRot, hm.rightArm.zRot,
                            hm.leftArm.xRot, hm.leftArm.yRot, hm.leftArm.zRot, hm.head.xRot, hm.head.yRot));
                }
            }
            case 532 -> {
                key(o.keyAttack, false);
                o.setCameraType(CameraType.FIRST_PERSON);
            }
            case 536 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.36 헬파이어 바이크: 고정 연출 컷
                var sl = sp.serverLevel();
                sl.setDayTime(6000);
                com.tycooncraft.vehicle.HellBikeEntity.demo = true;
                var base = sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sp.blockPosition().offset(20, 0, 24));
                var b = com.tycooncraft.registry.ModEntities.HELL_BIKE.get().create(sl);
                b.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 90f, 0);
                b.setFuel(5000);
                sl.addFreshEntity(b);
                bike = b;
                var g = com.tycooncraft.registry.ModEntities.GANGSTER.get().create(sl);
                g.moveTo(b.getX(), b.getY(), b.getZ(), 90f, 0);
                g.setNoAi(true);
                g.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                sl.addFreshEntity(g);
                g.startRiding(b, true);
                demoRider = g;
                var b2 = com.tycooncraft.registry.ModEntities.HELL_BIKE.get().create(sl);
                b2.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 4.5, 90f, 0);
                sl.addFreshEntity(b2);
                bike2 = b2;
                sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                cam(sp, b, 4.6, 1.0, 0.3, 0, 0.75, 0.3);
            });
            case 546 -> AutoTestClient.shotPub(mc, "hb_side");
            case 548 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, bike, -3.0, 1.4, -3.3, 0, 0.8, 0.2));
            case 554 -> AutoTestClient.shotPub(mc, "hb_34");
            case 556 -> AutoTestClient.serverKeepPub(mc, sp -> {
                com.tycooncraft.vehicle.HellBikeEntity.demoLean = 26f;
                cam(sp, bike, 0.6, 1.1, -4.8, 0, 0.8, 0);
            });
            case 562 -> AutoTestClient.shotPub(mc, "hb_lean");
            case 564 -> AutoTestClient.serverKeepPub(mc, sp -> {
                com.tycooncraft.vehicle.HellBikeEntity.demoLean = 0f;
                com.tycooncraft.vehicle.HellBikeEntity.demoWheelie = 15f;
                cam(sp, bike, 4.6, 1.0, 0.3, 0, 0.8, 0.3);
                sp.serverLevel().setDayTime(18000);
            });
            case 570 -> AutoTestClient.shotPub(mc, "hb_wheelie");
            case 572 -> AutoTestClient.serverKeepPub(mc, sp -> {
                com.tycooncraft.vehicle.HellBikeEntity.demoWheelie = 0f;
                sp.serverLevel().setDayTime(18000);
                cam(sp, bike, 2.9, 1.3, -3.9, 0, 0.7, 0);
            });
            case 580 -> AutoTestClient.shotPub(mc, "hb_night");
            case 582 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, bike, 1.7, 0.9, 0.1, 0, 0.6, 0.15));
            case 588 -> AutoTestClient.shotPub(mc, "hb_close");
            case 590 -> AutoTestClient.serverKeepPub(mc, sp -> {
                sp.serverLevel().setDayTime(6000);
                cam(sp, bike, 2.6, 1.6, 4.0, 0, 0.8, 0.3);
            });
            case 596 -> AutoTestClient.shotPub(mc, "hb_rear");
            case 598 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 직접 타고 달리기
                com.tycooncraft.vehicle.HellBikeEntity.demo = false;
                com.tycooncraft.vehicle.HellBikeEntity.demoLean = Float.NaN;
                com.tycooncraft.vehicle.HellBikeEntity.demoWheelie = Float.NaN;
                demoRider.discard();
                bike2.discard();
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                sp.getInventory().setItem(sp.getInventory().selected, new ItemStack(ModItems.HELL_BIKE.get()));
                bike.setYRot(bike.getYRot() + 180f);   // 탁 트인 쪽으로
                bike.yRotO = bike.getYRot();
                sp.serverLevel().setDayTime(6000);
                sp.teleportTo(sp.serverLevel(), bike.getX(), bike.getY() + 1, bike.getZ(), bike.getYRot(), 10f);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
            });
            case 600 -> AutoTestClient.serverKeepPub(mc, sp -> {
                boolean ok = sp.startRiding(bike, true);
                System.out.println("[AUTOTEST] v360 mount ok=" + ok + " mode=" + sp.gameMode.getGameModeForPlayer() + " pass=" + bike.getPassengers().size() + " alive=" + bike.isAlive());
                sp.setYRot(bike.getYRot());
                sp.setYHeadRot(bike.getYRot());
            });
            case 603 -> {
                mc.options.hideGui = false;
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                key(o.keyUp, true);
            }
            case 610 -> AutoTestClient.shotPub(mc, "hb_launch");
            case 605, 608 -> AutoTestClient.serverKeepPub(mc, sp -> {
                if (sp.getVehicle() != bike) {
                    System.out.println("[AUTOTEST] v360 remount");
                    sp.startRiding(bike, true);
                }
            });
            case 612 -> AutoTestClient.serverKeepPub(mc, sp -> System.out.println("[AUTOTEST] v360 riding@612 " + (sp.getVehicle() == bike) + " client=" + (mc.player.getVehicle() != null) + " sp=" + String.format("%.2f", bike.getDeltaMovement().horizontalDistance()) + " fuel=" + bike.getFuel()));
            case 616 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 622 -> AutoTestClient.shotPub(mc, "hb_ride_front");
            case 624 -> o.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 626 -> key(o.keyJump, true);
            case 628 -> key(o.keyJump, false);
            case 634 -> AutoTestClient.shotPub(mc, "hb_rev");
            case 636 -> key(o.keyRight, true);
            case 644 -> AutoTestClient.shotPub(mc, "hb_ride_turn");
            case 648 -> key(o.keyRight, false);
            case 650 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 656 -> AutoTestClient.shotPub(mc, "hb_ride_fp");
            case 660 -> {
                key(o.keyUp, false);
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    System.out.println("[AUTOTEST] v360 hellbike speed=" + String.format("%.2f", bike.getDeltaMovement().horizontalDistance()) + " rider=" + (sp.getVehicle() == bike)
                            + " fireRes=" + sp.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE) + " recipe=" + sp.server.getRecipeManager().byKey(com.tycooncraft.TycoonCraft.id("hell_bike")).isPresent()
                            + " lean=" + String.format("%.1f", bike.lean) + " trail=" + bike.trail.size());
                    sp.stopRiding();
                    bike.discard();
                });
            }
            case 662 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.37 용암 위에서 방향 전환
                var sl = sp.serverLevel();
                var c = sp.blockPosition().offset(0, 30, 0);
                for (int dx = -10; dx <= 10; dx++)
                    for (int dz = -10; dz <= 10; dz++) {
                        sl.setBlockAndUpdate(c.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                        sl.setBlockAndUpdate(c.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState());
                    }
                lavaC = c;
                var b = com.tycooncraft.registry.ModEntities.HELL_BIKE.get().create(sl);
                b.moveTo(c.getX() + 0.5, c.getY() + 0.9, c.getZ() + 0.5, 0, 0);
                b.setFuel(5000);
                sl.addFreshEntity(b);
                bike = b;
            });
            case 670 -> AutoTestClient.serverKeepPub(mc, sp -> {
                sp.teleportTo(sp.serverLevel(), bike.getX(), bike.getY() + 1, bike.getZ(), bike.getYRot(), 15f);
                sp.startRiding(bike, true);
                lavaYaw0 = bike.getYRot();
            });
            case 672, 673 -> AutoTestClient.serverKeepPub(mc, sp -> {
                if (sp.getVehicle() != bike) {
                    boolean ok = sp.startRiding(bike, true);
                    System.out.println("[AUTOTEST] v370 lavaMount ok=" + ok + " veh=" + sp.getVehicle() + " bikeAlive=" + bike.isAlive() + " pass=" + bike.getPassengers() + " dist=" + String.format("%.1f", sp.distanceTo(bike)) + " mode=" + sp.gameMode.getGameModeForPlayer() + " removed=" + bike.getRemovalReason());
                }
            });
            case 674 -> {
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                key(o.keyUp, true);
                key(o.keyLeft, true);
            }
            case 675, 676, 677, 678, 679, 680, 681, 682, 686, 690 -> {
                System.out.println(String.format("[AUTOTEST] v370 lavaClient t=%d pass=%s shift=%s inLava=%s fly=%s", liveT, mc.player.isPassenger(), mc.player.input.shiftKeyDown, mc.player.isInLava(), mc.player.getAbilities().flying));
                AutoTestClient.serverKeepPub(mc, sp -> System.out.println(String.format("[AUTOTEST] v370 lavaRide t=%d riding=%s y=%.2f bikeInLava=%s hp=%.1f", liveT, sp.getVehicle() == bike, bike.getY(), bike.isInLava(), sp.getHealth())));
            }
            case 692 -> AutoTestClient.shotPub(mc, "hb_lava");
            case 694 -> {
                key(o.keyUp, false);
                key(o.keyLeft, false);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    System.out.println(String.format("[AUTOTEST] v370 lavaTurn yawDelta=%.1f y=%.2f surface=%d alive=%s hp=%.1f rider=%s",
                            net.minecraft.util.Mth.wrapDegrees(bike.getYRot() - lavaYaw0), bike.getY(), lavaC.getY(), bike.isAlive(), bike.maxHealth() - bike.getDamage(), sp.getVehicle() == bike));
                    sp.stopRiding();
                    bike.discard();
                    var sl = sp.serverLevel();
                    for (int dx = -10; dx <= 10; dx++)
                        for (int dz = -10; dz <= 10; dz++) {
                            sl.setBlockAndUpdate(lavaC.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                            sl.setBlockAndUpdate(lavaC.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        }
                });
            }
            case 700 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.37 나뭇잎 벽을 부수며 통과
                var sl = sp.serverLevel();
                var base = sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sp.blockPosition().offset(-40, 0, 44));
                var b = com.tycooncraft.registry.ModEntities.HELL_BIKE.get().create(sl);
                b.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0f, 0);   // 남쪽(+z)을 봄
                b.setFuel(5000);
                sl.addFreshEntity(b);
                bike = b;
                leafCount = 0;
                var leaves = net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
                for (int dx = -2; dx <= 2; dx++)
                    for (int dy = 0; dy < 3; dy++) {
                        sl.setBlockAndUpdate(base.offset(dx, dy, 7), leaves);
                        leafCount++;
                    }
                for (int dz = 2; dz < 6; dz++) sl.setBlockAndUpdate(base.offset(0, 0, dz), net.minecraft.world.level.block.Blocks.POPPY.defaultBlockState());
                sl.setBlockAndUpdate(base.offset(1, 0, 10), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());   // 단단한 블록은 그대로
                leafBase = base;
                broken0 = com.tycooncraft.vehicle.Trample.broken;
                sp.teleportTo(sl, b.getX(), b.getY() + 1, b.getZ(), 0f, 15f);
            });
            case 704 -> AutoTestClient.serverKeepPub(mc, sp -> sp.startRiding(bike, true));
            case 708 -> key(o.keyUp, true);
            case 726 -> AutoTestClient.shotPub(mc, "trample_bike");
            case 734 -> {
                key(o.keyUp, false);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var sl = sp.serverLevel();
                    int left = 0;
                    for (int dx = -2; dx <= 2; dx++)
                        for (int dy = 0; dy < 3; dy++) if (sl.getBlockState(leafBase.offset(dx, dy, 7)).is(net.minecraft.tags.BlockTags.LEAVES)) left++;
                    int flowers = 0;
                    for (int dz = 2; dz < 6; dz++) if (sl.getBlockState(leafBase.offset(0, 0, dz)).is(net.minecraft.world.level.block.Blocks.POPPY)) flowers++;
                    System.out.println(String.format("[AUTOTEST] v370 trample leaves=%d->%d flowersLeft=%d plank=%s broken=%d bikeZ=%.1f",
                            leafCount, left, flowers, sl.getBlockState(leafBase.offset(1, 0, 10)).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS),
                            com.tycooncraft.vehicle.Trample.broken - broken0, bike.getZ() - leafBase.getZ()));
                    sp.stopRiding();
                    bike.discard();
                    // 디스트로이어 골렘: 나뭇잎 덤불로 밀어 넣음
                    var g = com.tycooncraft.registry.ModEntities.DESTROYER_GOLEM.get().create(sl);
                    var gb = leafBase.offset(12, 0, 0);
                    g.moveTo(gb.getX() + 0.5, gb.getY(), gb.getZ() + 0.5, 0, 0);
                    g.setNoAi(true);
                    sl.addFreshEntity(g);
                    golem = g;
                    var leaves = net.minecraft.world.level.block.Blocks.BIRCH_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
                    for (int dx = -1; dx <= 1; dx++)
                        for (int dy = 0; dy < 3; dy++) sl.setBlockAndUpdate(gb.offset(dx, dy, 4), leaves);
                    broken0 = com.tycooncraft.vehicle.Trample.broken;
                });
            }
            case 736, 738, 740, 742, 744, 746, 748, 750, 752, 754, 756, 758 -> AutoTestClient.serverKeepPub(mc, sp -> golem.setPos(golem.getX(), golem.getY(), golem.getZ() + 0.45));
            case 762 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var sl = sp.serverLevel();
                var gb = leafBase.offset(12, 0, 0);
                int left = 0;
                for (int dx = -1; dx <= 1; dx++)
                    for (int dy = 0; dy < 3; dy++) if (sl.getBlockState(gb.offset(dx, dy, 4)).is(net.minecraft.tags.BlockTags.LEAVES)) left++;
                System.out.println("[AUTOTEST] v370 golemTrample leavesLeft=" + left + "/9 broken=" + (com.tycooncraft.vehicle.Trample.broken - broken0));
                golem.discard();
                // 프로토 디스트로이어: 시선 돌리면 팔이 바로 따라오는지
                var m = com.tycooncraft.registry.ModEntities.PROTO_DESTROYER.get().create(sl);
                var mb = leafBase.offset(-14, 0, 0);
                m.moveTo(mb.getX() + 0.5, mb.getY(), mb.getZ() + 0.5, 0, 0);
                m.setYBodyRot(0);
                sl.addFreshEntity(m);
                mech = m;
                sp.teleportTo(sl, m.getX() + 2, m.getY(), m.getZ(), 0f, 0f);
            });
            case 764 -> AutoTestClient.serverKeepPub(mc, sp -> {
                boolean ok = sp.startRiding(mech, true);
                System.out.println("[AUTOTEST] v370 mechMount ok=" + ok + " vehicle=" + sp.getVehicle());
            });
            case 768 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 772 -> {
                mc.player.setYRot(mech.getYRot() + 45f);
                mc.player.yRotO = mc.player.getYRot();
                mc.player.setXRot(-10f);
                mc.player.xRotO = -10f;
            }
            case 774 -> AutoTestClient.shotPub(mc, "proto_arm");
            case 776 -> {
                var model = protoArmInfo();
                System.out.println("[AUTOTEST] v370 protoArm " + model);
            }
            case 778 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    sp.stopRiding();
                    mech.discard();
                });
            }
            case 782 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.37.2 맨손이면 총 든 몹 자연 스폰 안 됨
                var inv = sp.getInventory();
                java.util.List<ItemStack> saved = new java.util.ArrayList<>();
                for (int i = 0; i < inv.getContainerSize(); i++) saved.add(inv.getItem(i).copy());
                inv.clearContent();
                var sl = sp.serverLevel();
                var pos = sp.blockPosition().offset(20, 0, 0);
                boolean bare = com.tycooncraft.TycoonCraft.armedNearby(sl, pos);
                boolean bareRule = net.minecraft.world.entity.SpawnPlacements.checkSpawnRules(com.tycooncraft.registry.ModEntities.GANGSTER.get(), sl, net.minecraft.world.entity.MobSpawnType.NATURAL, pos, sl.random);
                inv.setItem(5, new ItemStack(ModItems.PISTOL.get()));
                boolean armed = com.tycooncraft.TycoonCraft.armedNearby(sl, pos);
                boolean spawnerOk = net.minecraft.world.entity.SpawnPlacements.checkSpawnRules(com.tycooncraft.registry.ModEntities.GANGSTER.get(), sl, net.minecraft.world.entity.MobSpawnType.SPAWNER, pos, sl.random);
                inv.clearContent();
                for (int i = 0; i < saved.size(); i++) inv.setItem(i, saved.get(i));
                System.out.println("[AUTOTEST] v372 gunGate bare=" + bare + " bareNaturalRule=" + bareRule + " armed=" + armed + " spawnerUnaffected=" + spawnerOk);
            });
            case 784 -> AutoTestClient.serverKeepPub(mc, sp -> {
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                com.tycooncraft.devtest.V183Test.dualCheck(sp);
            });
            case 786 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.38 조작: 좌클릭 발사·연사/점사/단발·우클릭 조준·Z 파츠
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                ItemStack r = new ItemStack(ModItems.RIFLE.get());
                GunItem.setAmmo(r, 30);
                sp.getInventory().setItem(sp.getInventory().selected, r);
                sp.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                sp.getInventory().add(new ItemStack(ModItems.HEAVY_AMMO.get(), 64));
                sp.getInventory().add(new ItemStack(com.tycooncraft.gun.GunParts.item(com.tycooncraft.gun.GunPart.SCOPE)));
                sp.getInventory().add(new ItemStack(com.tycooncraft.gun.GunParts.item(com.tycooncraft.gun.GunPart.VERTICAL_GRIP)));
                sp.getInventory().add(new ItemStack(ModItems.SILENCER.get()));
                var sl = sp.server.overworld();
                var bp = new net.minecraft.core.BlockPos(-60, 0, 40);
                sl.getChunk(bp.getX() >> 4, bp.getZ() >> 4);   // 청크를 먼저 불러야 높이가 맞음
                var base = sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, bp);
                sp.teleportTo(sl, base.getX() + 0.5, base.getY() + 0.1, base.getZ() + 0.5, 0f, 0f);
                sp.setHealth(sp.getMaxHealth());
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 600, 4, false, false));
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 200, 0, false, false));
            });
            case 790 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                ctlAmmo0 = GunItem.ammo(mc.player.getMainHandItem());
                key(o.keyAttack, true);
            }
            case 810 -> key(o.keyAttack, false);
            case 816 -> {
                int a = GunItem.ammo(mc.player.getMainHandItem());
                System.out.println("[AUTOTEST] v380 auto heldTicks=20 shots=" + (ctlAmmo0 - a) + " mode=" + GunItem.fireMode(mc.player.getMainHandItem()));
                ctlAmmo0 = a;
                KeyMapping.click(com.tycooncraft.client.gun.GunInput.FIRE_MODE.getKey());
            }
            case 822 -> {
                System.out.println("[AUTOTEST] v380 modeAfterB=" + GunItem.fireMode(mc.player.getMainHandItem()));
                key(o.keyAttack, true);
            }
            case 824 -> key(o.keyAttack, false);
            case 840 -> {
                int a = GunItem.ammo(mc.player.getMainHandItem());
                System.out.println("[AUTOTEST] v380 burst shots=" + (ctlAmmo0 - a));
                ctlAmmo0 = a;
                KeyMapping.click(com.tycooncraft.client.gun.GunInput.FIRE_MODE.getKey());
            }
            case 846 -> {
                key(o.keyAttack, true);
                System.out.println("[AUTOTEST] v380 state screen=" + mc.screen + " grabbed=" + mc.mouseHandler.isMouseGrabbed() + " alive=" + mc.player.isAlive()
                        + " cd=" + mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem().getItem()) + " held=" + mc.player.getMainHandItem().getItem()
                        + " veh=" + mc.player.getVehicle() + " active=" + com.tycooncraft.client.gun.GunInput.active(mc.player) + " reloading=" + (com.tycooncraft.client.gun.GunViewModel.reloadingNow() != null));
            }
            case 858 -> key(o.keyAttack, false);
            case 864 -> {
                int a = GunItem.ammo(mc.player.getMainHandItem());
                System.out.println("[AUTOTEST] v380 semi heldTicks=12 shots=" + (ctlAmmo0 - a) + " mode=" + GunItem.fireMode(mc.player.getMainHandItem()));
                ctlAmmo0 = a;
                key(o.keyUse, true);
            }
            case 874 -> {
                AutoTestClient.shotPub(mc, "ctl_ads_rifle");
                System.out.println(String.format("[AUTOTEST] v380 aim aiming=%s adsT=%.2f scoping=%s fov=%.2f", com.tycooncraft.client.gun.GunInput.aiming,
                        com.tycooncraft.client.gun.GunInput.adsT, com.tycooncraft.client.GunClient.isScoping(), mc.options.fov().get() * 1.0));
            }
            case 876 -> key(o.keyUse, false);
            case 878 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.ATTACH.getKey());
            case 884 -> {
                AutoTestClient.shotPub(mc, "ctl_attach_screen");
                System.out.println("[AUTOTEST] v380 attachScreen=" + (mc.screen instanceof com.tycooncraft.client.gun.GunAttachScreen));
                var inv = mc.player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    var it = inv.getItem(i);
                    if (it.getItem() instanceof com.tycooncraft.gun.GunPartItem || it.is(ModItems.SILENCER.get()))
                        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.tycooncraft.gun.GunActionPayload(
                                it.is(ModItems.SILENCER.get()) ? com.tycooncraft.gun.GunActionPayload.ATTACH_SILENCER : com.tycooncraft.gun.GunActionPayload.ATTACH_PART, i));
                }
            }
            case 890 -> AutoTestClient.shotPub(mc, "ctl_attach_screen2");
            case 892 -> {
                var g = mc.player.getMainHandItem();
                System.out.println("[AUTOTEST] v380 attached parts=" + com.tycooncraft.gun.GunParts.installed(g) + " silencer=" + GunItem.silencerTier(g)
                        + " attaches=" + com.tycooncraft.gun.GunActionPayload.attaches);
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.tycooncraft.gun.GunActionPayload(com.tycooncraft.gun.GunActionPayload.DETACH_PART,
                        com.tycooncraft.gun.GunPart.Slot.UNDER.ordinal()));
            }
            case 896 -> {
                System.out.println("[AUTOTEST] v380 afterDetach parts=" + com.tycooncraft.gun.GunParts.installed(mc.player.getMainHandItem()) + " detaches=" + com.tycooncraft.gun.GunActionPayload.detaches);
                mc.setScreen(null);
                KeyMapping.click(com.tycooncraft.client.gun.GunInput.FIRE_MODE.getKey());   // 단발 → 연사
            }
            case 900 -> {
                ctlAmmo0 = GunItem.ammo(mc.player.getMainHandItem());
                key(o.keyUse, true);
            }
            case 906 -> key(o.keyAttack, true);
            case 914 -> AutoTestClient.shotPub(mc, "ctl_scope_auto");
            case 918 -> {
                key(o.keyAttack, false);
                System.out.println("[AUTOTEST] v380 scopeAuto scoping=" + com.tycooncraft.client.GunClient.isScoping() + " mode=" + GunItem.fireMode(mc.player.getMainHandItem()));
            }
            case 922 -> {
                key(o.keyUse, false);
                System.out.println("[AUTOTEST] v380 scopeAuto shots=" + (ctlAmmo0 - GunItem.ammo(mc.player.getMainHandItem())) + " qeBound=" + qeBound(mc));
            }
            case 924 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.38.1 재장전하며 시점 돌리기
                ItemStack r = new ItemStack(ModItems.RIFLE.get());
                GunItem.setAmmo(r, 2);
                sp.getInventory().setItem(sp.getInventory().selected, r);
                sp.getInventory().add(new ItemStack(ModItems.HEAVY_AMMO.get(), 64));
                sp.getCooldowns().removeCooldown(r.getItem());
            });
            case 930 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.RELOAD.getKey());
            case 960 -> AutoTestClient.serverKeepPub(mc, sp -> {
                ItemStack r = new ItemStack(ModItems.PISTOL.get());
                GunItem.setAmmo(r, 1);
                sp.getInventory().setItem(sp.getInventory().selected, r);
                sp.getInventory().add(new ItemStack(ModItems.LIGHT_AMMO.get(), 64));
            });
            case 966 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.RELOAD.getKey());
            case 994 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.38.1 하얀 연막
                var g = new com.tycooncraft.entity.GrenadeEntity(com.tycooncraft.registry.ModEntities.GRENADE.get(), sp, sp.serverLevel());
                g.setItem(new ItemStack(ModItems.SMOKE_GRENADE.get()));
                var at = sp.position().add(sp.getLookAngle().multiply(1, 0, 1).normalize().scale(7));
                g.setPos(at.x, sp.getY() + 0.5, at.z);
                g.setDeltaMovement(0, 0, 0);
                sp.serverLevel().addFreshEntity(g);
                sp.setXRot(5f);
            });
            case 1080 -> AutoTestClient.shotPub(mc, "smoke_white");
            case 1084 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 3인칭: 머리를 돌린 채 재장전 → 팔이 시선 쪽
                ItemStack r = new ItemStack(ModItems.RIFLE.get());
                GunItem.setAmmo(r, 2);
                sp.getInventory().setItem(sp.getInventory().selected, r);
                sp.getInventory().add(new ItemStack(ModItems.HEAVY_AMMO.get(), 64));
                sp.getCooldowns().removeCooldown(r.getItem());
            });
            case 1088 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 1090 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.RELOAD.getKey());
            case 1092, 1094, 1096, 1098 -> mc.player.setYRot(mc.player.getYRot() + 15f);
            case 1100 -> {
                AutoTestClient.shotPub(mc, "reload_tp_turned");
                System.out.println(String.format("[AUTOTEST] v381 bodyFollow head=%.1f body=%.1f", mc.player.yHeadRot, mc.player.yBodyRot));
            }
            case 1104 -> o.setCameraType(CameraType.FIRST_PERSON);
            case 1110 -> {
                if (System.getenv("TC_ADSCAL") == null) {
                    mc.options.hideGui = true;
                    liveDone = true;
                } else mc.options.hideGui = false;
            }

            default -> {}
        }
    }

    // v0.33: HDX 위력 비교 — 돌 정육면체 두 개 속에 TNT / HDX 를 넣고 터뜨린 뒤 파인 블록 수
    static net.minecraft.core.BlockPos tntC, hdxC;

    static void hdxSetup(net.minecraft.server.level.ServerPlayer sp) {
        var sl = sp.serverLevel();
        var base = sp.blockPosition().offset(0, 40, 60);
        tntC = base;
        hdxC = base.offset(40, 0, 0);
        for (var c : new net.minecraft.core.BlockPos[]{tntC, hdxC})
            for (int x = -7; x <= 7; x++) for (int y = -7; y <= 7; y++) for (int z = -7; z <= 7; z++)
                sl.setBlock(c.offset(x, y, z), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
        sl.setBlock(tntC, net.minecraft.world.level.block.Blocks.TNT.defaultBlockState(), 3);
        sl.setBlock(hdxC, ModBlocks_HDX(), 3);
        net.minecraft.world.level.block.Blocks.TNT.defaultBlockState().onCaughtFire(sl, tntC, null, null);
        sl.removeBlock(tntC, false);
        ModBlocks_HDX().onCaughtFire(sl, hdxC, null, null);
        sl.removeBlock(hdxC, false);
    }

    static net.minecraft.world.level.block.state.BlockState ModBlocks_HDX() {
        return com.tycooncraft.registry.ModBlocks.HDX.get().defaultBlockState();
    }

    static void hdxCheck(net.minecraft.server.level.ServerPlayer sp) {
        var sl = sp.serverLevel();
        int[] n = new int[2];
        int i = 0;
        for (var c : new net.minecraft.core.BlockPos[]{tntC, hdxC}) {
            for (int x = -7; x <= 7; x++) for (int y = -7; y <= 7; y++) for (int z = -7; z <= 7; z++)
                if (sl.getBlockState(c.offset(x, y, z)).isAir()) n[i]++;
            i++;
        }
        System.out.println("[AUTOTEST] v330 hdx tntHole=" + n[0] + " hdxHole=" + n[1] + " ratio=" + String.format("%.2f", n[1] / (float) Math.max(1, n[0]))
                + " hdxExploded=" + com.tycooncraft.explosive.HdxBlock.PrimedHdx.EXPLODED);
    }

    // v0.35: 상위 조종간 — 같은 배 두 척에 같은 조작(약하게 전진 + 오른쪽 끝까지)을 2초간 → 선회 각도 비교
    static com.tycooncraft.ship.ShipEntity normalShip, advShip;
    static float yaw0N, yaw0A;

    static void helmSetup(net.minecraft.server.level.ServerPlayer sp) {
        var sl = sp.serverLevel();
        var b = sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sp.blockPosition().offset(0, 0, -50));
        net.minecraft.core.BlockPos hN = AirshipTest.build(sl, b.getX(), b.getY() + 1, b.getZ(), 2);
        net.minecraft.core.BlockPos hA = AirshipTest.build(sl, b.getX() + 14, b.getY() + 1, b.getZ(), 2);
        sl.setBlockAndUpdate(hA, com.tycooncraft.registry.ModBlocks.ADVANCED_HELM.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH));
        normalShip = com.tycooncraft.ship.ShipAssembler.assemble(sl, hN, null);
        advShip = com.tycooncraft.ship.ShipAssembler.assemble(sl, hA, null);
        for (var s : new com.tycooncraft.ship.ShipEntity[]{normalShip, advShip}) {
            if (s == null) continue;
            s.autopilot = true;
            s.setFuel(5000);
        }
        if (normalShip != null) yaw0N = normalShip.yaw;
        if (advShip != null) yaw0A = advShip.yaw;
        sp.teleportTo(sl, b.getX() + 7, b.getY() + 6, b.getZ() - 8, 0f, 30f);
    }

    static int helmT;

    static void helmDrive() {
        for (var s : new com.tycooncraft.ship.ShipEntity[]{normalShip, advShip}) if (s != null) s.testInput(0.3f, 1f, 0f);
    }

    static void helmCheck(net.minecraft.server.level.ServerPlayer sp) {
        float dN = normalShip == null ? -1 : Math.abs(net.minecraft.util.Mth.wrapDegrees(normalShip.yaw - yaw0N));
        float dA = advShip == null ? -1 : Math.abs(net.minecraft.util.Mth.wrapDegrees(advShip.yaw - yaw0A));
        System.out.println(String.format("[AUTOTEST] v350 helm normalTurn=%.1f advTurn=%.1f ratio=%.2f advFlag=%s recipe=%s", dN, dA, dA / Math.max(0.1f, dN),
                advShip != null && advShip.advancedHelm(), sp.serverLevel().getRecipeManager().byKey(com.tycooncraft.TycoonCraft.id("advanced_helm")).isPresent()));
        for (var s : new com.tycooncraft.ship.ShipEntity[]{normalShip, advShip}) if (s != null) s.discard();
    }

    // v0.35.1: 총 든 몹이 적을 노리면 조준 자세 + 쏠 때 반동
    static void logArms(String tag) {
        Minecraft mc = Minecraft.getInstance();
                StringBuilder b = new StringBuilder();
                for (var m : aimMobs) {
                    var ce = mc.level.getEntity(m.getId());
                    if (ce == null) continue;
                    var r = mc.getEntityRenderDispatcher().getRenderer(ce);
                    if (r instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?> lr && lr.getModel() instanceof net.minecraft.client.model.HumanoidModel<?> hm)
                        b.append(String.format("%s[R %.2f %.2f %.2f | L %.2f %.2f %.2f | head %.2f %.2f | pose %s aim %.2f agg %s main %s] ", ce.getType().toShortString(),
                                hm.rightArm.xRot, hm.rightArm.yRot, hm.rightArm.zRot, hm.leftArm.xRot, hm.leftArm.yRot, hm.leftArm.zRot, hm.head.xRot, hm.head.yRot,
                                hm.rightArmPose, com.tycooncraft.client.GunAnim.aim(ce), ((net.minecraft.world.entity.Mob) ce).isAggressive(), ((net.minecraft.world.entity.Mob) ce).getMainArm()));
                }
        System.out.println("[AUTOTEST] v351 mobArms " + tag + " " + b);
    }

    static com.tycooncraft.vehicle.HellBikeEntity bike, bike2;
    static net.minecraft.world.entity.Entity demoRider;
    static com.tycooncraft.vehicle.VehicleEntity vvCar, vvHeli;
    static java.util.List<net.minecraft.world.entity.Entity> vvDummies = new java.util.ArrayList<>();

    static com.tycooncraft.vehicle.VehicleEntity vvPendV;
    static int vvPend;
    static float vvPendYaw, vvPendPitch;

    /** 플레이어를 탈것 옆으로 옮겨 두고, 몇 틱 뒤에 태움 (순간이동과 같은 틱에 타면 클라이언트에서 내려짐) */
    static void vvRide(Minecraft mc, com.tycooncraft.vehicle.VehicleEntity v, int dummies, float yawOff, float pitch) {
        AutoTestClient.serverKeepPub(mc, sp -> {
            sp.stopRiding();
            for (var d : vvDummies) d.discard();
            vvDummies.clear();
            sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            var sl = sp.serverLevel();
            for (int i = 0; i < dummies; i++) {
                var g = com.tycooncraft.registry.ModEntities.GANGSTER.get().create(sl);
                g.moveTo(v.getX(), v.getY(), v.getZ(), v.getYRot(), 0);
                g.setNoAi(true);
                sl.addFreshEntity(g);
                g.startRiding(v, true);
                vvDummies.add(g);
            }
            sp.getInventory().setItem(sp.getInventory().selected, ItemStack.EMPTY);
            sp.teleportTo(sl, v.getX(), v.getY() + 0.5, v.getZ(), v.getYRot(), pitch);
        });
        vvPendV = v;
        vvPend = 3;
        vvPendYaw = yawOff;
        vvPendPitch = pitch;
    }

    static void vvRideNow(Minecraft mc) {
        var v = vvPendV;
        float yawOff = vvPendYaw, pitch = vvPendPitch;
        var ce = mc.level.getEntity(v.getId());
        if (ce != null) mc.gameMode.interact(mc.player, ce, net.minecraft.world.InteractionHand.MAIN_HAND);   // 실제 우클릭 탑승
        AutoTestClient.serverKeepPub(mc, sp -> {
            boolean ok = sp.getVehicle() == v || sp.startRiding(v, true);
            sp.setYRot(v.getYRot() + yawOff);
            sp.setYHeadRot(v.getYRot() + yawOff);
            sp.setXRot(pitch);
            System.out.println("[AUTOTEST] vv ride " + v.getType().toShortString() + " ok=" + ok + " seat=" + v.getPassengers().indexOf(sp) + String.format(" eye=%.2f", sp.getEyeY() - v.getY()));
        });
    }

    /** 운전석 더미만 남기고 플레이어는 운전석으로 (3인칭 전신 컷용) */
    static void vvRide0(net.minecraft.server.level.ServerPlayer sp, com.tycooncraft.vehicle.VehicleEntity v) {
        for (var d : vvDummies) d.discard();
        vvDummies.clear();
        sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        sp.getInventory().setItem(sp.getInventory().selected, ItemStack.EMPTY);
        sp.teleportTo(sp.serverLevel(), v.getX(), v.getY() + 0.5, v.getZ(), v.getYRot(), 10f);
        vvPendV = v;
        vvPend = 3;
        vvPendYaw = 0;
        vvPendPitch = 10f;
    }

    static void vvLook(Minecraft mc, com.tycooncraft.vehicle.VehicleEntity v, float yawOff, float pitch) {
        if (mc.player == null) return;
        mc.player.setYRot(v.getYRot() + yawOff);
        mc.player.yRotO = mc.player.getYRot();
        mc.player.setXRot(pitch);
        mc.player.xRotO = pitch;
    }

    static int driftT = -1;
    static final java.util.List<double[]> driftFrames = new java.util.ArrayList<>();
    static boolean driftHooked;

    /** 프레임마다 카메라 위치·각도 기록 */
    static void driftFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (driftT < 0 || driftT > 200 || mc.player == null) return;
        var c = mc.gameRenderer.getMainCamera();
        var v = mc.player.getVehicle();
        driftFrames.add(new double[]{c.getPosition().x, c.getPosition().y, c.getPosition().z, c.getYRot(), c.getXRot(), driftT,
                v == null ? 0 : v.getYRot(), e.getPartialTick().getGameTimeDeltaPartialTick(true)});
    }

    static void driftTick(Minecraft mc) {
        if (!driftHooked) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GunAnimTestClient::driftFrame);
            driftHooked = true;
        }
        driftT++;
        String mode = System.getenv("TC_DRIFT");
        boolean steer = driftT > 30 && driftT < 150;
        KeyMapping.set(mc.options.keyUp.getKey(), driftT < 150);
        KeyMapping.set(mc.options.keyRight.getKey(), steer);
        mc.options.setCameraType(mode.equals("tp") ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        if (driftT == 90) AutoTestClient.shotPub(mc, "drift_mid");
        if (driftT % 10 == 0 && mc.player.getVehicle() instanceof com.tycooncraft.vehicle.VehicleEntity v)
            System.out.println(String.format("[AUTOTEST] drift t=%d speed=%.3f yaw=%.1f yawRate=%.2f y=%.3f ground=%s", driftT, v.forwardSpeed, v.getYRot(), v.yawRate, v.getY(), v.onGround()));
        if (driftT == 170) {
            KeyMapping.set(mc.options.keyUp.getKey(), false);
            KeyMapping.set(mc.options.keyRight.getKey(), false);
            // 프레임 간 흔들림: 2차 차분(가속) 크기 — 매끄러우면 작음
            double maxPos = 0, sumPos = 0, maxYaw = 0, sumYaw = 0, maxPY = 0;
            int n = 0, flips = 0;
            for (int i = 2; i < driftFrames.size(); i++) {
                double[] a = driftFrames.get(i - 2), b = driftFrames.get(i - 1), c = driftFrames.get(i);
                if (c[5] < 40 || c[5] > 145) continue;
                double ax = c[0] - 2 * b[0] + a[0], ay = c[1] - 2 * b[1] + a[1], az = c[2] - 2 * b[2] + a[2];
                double acc = Math.sqrt(ax * ax + ay * ay + az * az);
                double dy1 = net.minecraft.util.Mth.wrapDegrees(b[3] - a[3]), dy2 = net.minecraft.util.Mth.wrapDegrees(c[3] - b[3]);
                double yawAcc = Math.abs(dy2 - dy1);
                maxPos = Math.max(maxPos, acc);
                sumPos += acc;
                maxYaw = Math.max(maxYaw, yawAcc);
                sumYaw += yawAcc;
                maxPY = Math.max(maxPY, Math.abs(ay));
                if (dy1 * dy2 < 0) flips++;
                n++;
            }
            System.out.println(String.format("[AUTOTEST] drift %s frames=%d posJerkAvg=%.4f posJerkMax=%.4f yJerkMax=%.4f yawJerkAvg=%.3f yawJerkMax=%.3f yawFlips=%d",
                    mode, n, sumPos / Math.max(1, n), maxPos, maxPY, sumYaw / Math.max(1, n), maxYaw, flips));
            // 최악 구간 몇 프레임 덤프
            for (int i = 2; i < driftFrames.size() && i < 2000; i++) {
                double[] a = driftFrames.get(i - 2), b = driftFrames.get(i - 1), c = driftFrames.get(i);
                if (c[5] < 60 || c[5] > 64) continue;
                System.out.println(String.format("[AUTOTEST] driftF t=%.0f pt=%.2f cam=%.3f,%.3f,%.3f yaw=%.2f vehYaw=%.2f", c[5], c[7], c[0], c[1], c[2], c[3], c[6]));
            }
            driftFrames.clear();
            driftT = -1;
            liveDone = true;
        }
    }

    static net.minecraft.core.BlockPos msBase, msT1, msT2, msT3;
    static com.tycooncraft.missile.BallisticMissile msM1;

    static net.minecraft.core.BlockPos msGround(net.minecraft.server.level.ServerLevel sl, int x, int z) {
        sl.getChunk(x >> 4, z >> 4);
        return sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, new net.minecraft.core.BlockPos(x, 0, z));
    }

    static com.tycooncraft.missile.MissileLauncherBlockEntity msLauncher(net.minecraft.server.level.ServerLevel sl, net.minecraft.core.BlockPos p, boolean dud) {
        sl.setBlockAndUpdate(p, com.tycooncraft.registry.ModBlocks.MISSILE_LAUNCHER.get().defaultBlockState());
        var be = (com.tycooncraft.missile.MissileLauncherBlockEntity) sl.getBlockEntity(p);
        ItemStack m = new ItemStack(ModItems.MISSILE.get());
        if (dud) m.set(com.tycooncraft.registry.ModComponents.MISSILE_DUD.get(), true);
        be.inv().setItem(0, m);
        be.inv().setItem(1, new ItemStack(net.minecraft.world.item.Items.REDSTONE_BLOCK, 64));
        return be;
    }

    static int msSolid(net.minecraft.server.level.ServerLevel sl, net.minecraft.core.BlockPos c, int r) {
        int n = 0;
        for (var p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) if (!sl.getBlockState(p).isAir()) n++;
        return n;
    }

    // ── v0.43.4 언더시티 미로: 입장 → 낙하 지점, 미로로 골목까지 길이 있는지(너비 우선 탐색), 지도 그림, 컷 ──
    static int ucWait, ucSettle;
    static net.minecraft.core.BlockPos ucSaved;
    static com.tycooncraft.mob.GunnerEntity ucLeashG;

    // ── v0.43.16 갱단 본거지 + 카르텔 두목 ──
    static int hqX, hqY, hqZ;
    static com.tycooncraft.mob.CartelBoss hqBoss;
    static net.minecraft.world.entity.Mob tgtGang, tgtScout, tgtGang2, tgtAerial, tgtGang3, tgtScout3, tgtAerial3;
    static int[] cmdHq;
    static net.minecraft.world.entity.animal.IronGolem tgtGolem;

    static void hqCam(Minecraft mc, double dx, double dy, double dz, float yaw, float pitch) {
        AutoTestClient.serverKeepPub(mc, sp -> sp.teleportTo(sp.serverLevel(), hqX + dx, hqY + dy, hqZ + dz, yaw, pitch));
        hqYaw = yaw;
        hqPitch = pitch;
    }

    static float hqYaw, hqPitch;

    /** 관전 모드 카메라: 떨어지지 않고 방향 고정 */
    static void hqSpec(Minecraft mc, double dx, double dy, double dz, float yaw, float pitch) {
        AutoTestClient.serverKeepPub(mc, sp -> sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        hqCam(mc, dx, dy, dz, yaw, pitch);
    }

    static void hqForce(Minecraft mc, int attack) {
        AutoTestClient.serverKeepPub(mc, sp -> {
            if (hqBoss == null) return;
            hqBoss.setTarget(sp);
            hqBoss.setAttack(attack);
        });
    }

    static void hqView(Minecraft mc, int t) {
        var o = mc.options;
        switch (t) {
            case 1 -> {
                o.hideGui = true;
                o.setCameraType(CameraType.FIRST_PERSON);
                o.renderDistance().set(8);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var l = sp.serverLevel();
                    sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    sp.getAbilities().flying = true;
                    sp.onUpdateAbilities();
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 99999, 0, false, false));
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 99999, 4, false, false));
                    l.setDayTime(6000);
                    l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, l.getServer());
                    hqX = sp.getBlockX() + 40;
                    hqZ = sp.getBlockZ() - 31;
                    for (int cx = (hqX - 16) >> 4; cx <= (hqX + 80) >> 4; cx++) for (int cz = (hqZ - 16) >> 4; cz <= (hqZ + 80) >> 4; cz++) l.getChunk(cx, cz);
                    hqY = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hqX + 31, hqZ + 31);
                    long t0 = System.currentTimeMillis();
                    com.tycooncraft.world.StructureBuilder.hideout(l, new net.minecraft.core.BlockPos(hqX, hqY, hqZ));
                    var box = new net.minecraft.world.phys.AABB(hqX - 2, hqY - 3, hqZ - 2, hqX + 65, hqY + 20, hqZ + 65);
                    long villagers = l.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, box, e -> e.getPersistentData().getBoolean(com.tycooncraft.world.GangHQ.CAPTIVE)).size();
                    long golems = l.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, box, e -> e.getPersistentData().getBoolean(com.tycooncraft.world.GangHQ.CAPTIVE) && e.isNoAi()).size();
                    long gang = l.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box).size();
                    long bosses = l.getEntitiesOfClass(com.tycooncraft.mob.CartelBoss.class, box).size();
                    int chests = 0;
                    for (var p : net.minecraft.core.BlockPos.betweenClosed(hqX, hqY, hqZ, hqX + 62, hqY + 2, hqZ + 62)) if (l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.CHEST)) chests++;
                    try {   // 위에서 본 배치도 (블록 지도 색)
                        int S = 8, M = 67;
                        var img = new java.awt.image.BufferedImage(M * S, M * S, java.awt.image.BufferedImage.TYPE_INT_RGB);
                        for (int x = -2; x < M - 2; x++)
                            for (int z = -2; z < M - 2; z++) {
                                int top = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, hqX + x, hqZ + z) - 1;
                                var bp = new net.minecraft.core.BlockPos(hqX + x, top, hqZ + z);
                                var st = l.getBlockState(bp);
                                int c = st.getMapColor(l, bp).col;
                                float sh = 0.75f + 0.25f * Math.min(1f, (top - hqY + 2) / 12f);
                                int rgb = ((int) (((c >> 16) & 255) * sh) << 16) | ((int) (((c >> 8) & 255) * sh) << 8) | (int) ((c & 255) * sh);
                                for (int a2 = 0; a2 < S; a2++) for (int b2 = 0; b2 < S; b2++) img.setRGB((x + 2) * S + a2, (z + 2) * S + b2, rgb);
                            }
                        javax.imageio.ImageIO.write(img, "png", new java.io.File("/tmp/hq_topdown.png"));
                    } catch (Exception ex) {
                        System.out.println("[AUTOTEST] v4316 topdown fail " + ex);
                    }
                    System.out.println("[AUTOTEST] v4316 hq built ms=" + (System.currentTimeMillis() - t0) + " origin=" + hqX + "," + hqY + "," + hqZ + " captiveVillagers=" + villagers
                            + " chainedGolems=" + golems + " gang=" + gang + " bossAtBuild=" + bosses + " chests=" + chests + " found=" + java.util.Arrays.toString(com.tycooncraft.world.GangHQ.find(l, new net.minecraft.core.BlockPos(hqX + 31, hqY + 1, hqZ + 31))));
                });
            }
            case 4 -> hqSpec(mc, 31.5, 40, 92, 180f, 28f);
            case 58 -> AutoTestClient.shotPub(mc, "hq_1aerial");
            case 62 -> hqSpec(mc, -10, 30, -10, -45f, 30f);
            case 100 -> AutoTestClient.shotPub(mc, "hq_2aerial_nw");
            case 102 -> hqSpec(mc, 31.5, 2, 74, 180f, -4f);
            case 130 -> AutoTestClient.shotPub(mc, "hq_3gate");
            case 132 -> hqCam(mc, 31.5, 2.5, 28.5, 180f, 2f);
            case 160 -> AutoTestClient.shotPub(mc, "hq_4hall");
            case 162 -> hqCam(mc, 10.5, 1.2, 9.5, -20f, 8f);
            case 190 -> AutoTestClient.shotPub(mc, "hq_5sweatshop");
            case 192 -> hqCam(mc, 59.5, 6, 5.5, 15f, 20f);
            case 220 -> AutoTestClient.shotPub(mc, "hq_6forge");
            case 222 -> hqCam(mc, 31.5, 4, 60.5, 180f, 8f);
            case 250 -> AutoTestClient.shotPub(mc, "hq_7yard");
            case 252 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 갱단 보충 (플레이어가 안에 있을 때)
                var l = sp.serverLevel();
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.teleportTo(l, hqX + 31.5, hqY, hqZ + 45.5, 180f, 0f);
                var box = new net.minecraft.world.phys.AABB(hqX - 2, hqY - 3, hqZ - 2, hqX + 65, hqY + 20, hqZ + 65);
                int initial = l.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box).size();
                for (var g : l.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box.inflate(10))) g.discard();   // 처음 경비를 다 잡았다고 치고 보충 확인
                System.out.println("[AUTOTEST] v4316 hq initialGuards=" + initial);
                int before = l.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box).size();
                int[] hq = com.tycooncraft.world.GangHQ.find(l, sp.blockPosition());
                for (int i = 0; i < 40; i++) com.tycooncraft.world.GangHQ.tickHQ(l, hq);
                int after = l.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box).size();
                System.out.println("[AUTOTEST] v4316 hq spawn before=" + before + " after=" + after + " spawned=" + com.tycooncraft.world.GangHQ.spawned + " cap=" + com.tycooncraft.world.GangHQ.CAP
                        + " unlockedNoArmor=" + com.tycooncraft.world.GangHQ.unlocked(sp.server) + " boss=" + l.getEntitiesOfClass(com.tycooncraft.mob.CartelBoss.class, box).size());
                for (var g : l.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box.inflate(10))) g.discard();   // 사진·보스전 방해 안 되게
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.VEST_3.get()));
            });
            case 280 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.27 갱단이 정찰·플라잉 디스트로이어를 노림
                var l = sp.serverLevel();
                double x = hqX - 40.5, z = hqZ + 31.5;
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z);
                tgtGang = com.tycooncraft.registry.ModEntities.GANGSTER.get().create(l);
                tgtGang.moveTo(x, y, z, 0, 0); tgtGang.setNoAi(false); l.addFreshEntity(tgtGang);
                tgtScout = com.tycooncraft.registry.ModEntities.SCOUT_DESTROYER.get().create(l);
                tgtScout.moveTo(x, y, z + 10, 0, 0); tgtScout.setNoAi(true); l.addFreshEntity(tgtScout);
                tgtGang2 = com.tycooncraft.registry.ModEntities.GANGSTER.get().create(l);
                tgtGang2.moveTo(x, y, z + 55, 0, 0); l.addFreshEntity(tgtGang2);
                tgtAerial = com.tycooncraft.registry.ModEntities.AERIAL_DESTROYER.get().create(l);
                tgtAerial.moveTo(x, y + 12, z + 65, 0, 0); tgtAerial.setNoAi(true); l.addFreshEntity(tgtAerial);
                double x3 = hqX + 100.5, z3 = hqZ + 31.5;   // v0.43.29: 정찰기가 더 가까워도 모선(플라잉)을 먼저
                tgtGang3 = com.tycooncraft.registry.ModEntities.MERCENARY.get().create(l);
                tgtGang3.moveTo(x3, y, z3, 0, 0); l.addFreshEntity(tgtGang3);
                tgtScout3 = com.tycooncraft.registry.ModEntities.SCOUT_DESTROYER.get().create(l);
                tgtScout3.moveTo(x3, y, z3 + 6, 0, 0); tgtScout3.setNoAi(true); l.addFreshEntity(tgtScout3);
                tgtAerial3 = com.tycooncraft.registry.ModEntities.AERIAL_DESTROYER.get().create(l);
                tgtAerial3.moveTo(x3 + 8, y + 12, z3 + 14, 0, 0); tgtAerial3.setNoAi(true); l.addFreshEntity(tgtAerial3);
            });
            case 320 -> AutoTestClient.serverKeepPub(mc, sp -> {
                System.out.println("[AUTOTEST] v4327 gangTargets scout=" + (tgtGang.getTarget() == tgtScout) + " aerial=" + (tgtGang2.getTarget() == tgtAerial)
                        + " t1=" + tgtGang.getTarget() + " t2=" + tgtGang2.getTarget() + " g2alive=" + tgtGang2.isAlive() + " aerialAlive=" + tgtAerial.isAlive()
                        + " g2pos=" + tgtGang2.position() + " aerialPos=" + tgtAerial.position() + " g2ticking=" + sp.serverLevel().isPositionEntityTicking(tgtGang2.blockPosition()));
                System.out.println("[AUTOTEST] v4329 aerialFirst=" + (tgtGang3.getTarget() == tgtAerial3) + " t3=" + tgtGang3.getTarget() + " switched=" + com.tycooncraft.mob.carrier.AerialFocus.switched);
                for (var e : new net.minecraft.world.entity.Entity[]{tgtGang, tgtScout, tgtGang2, tgtAerial, tgtGang3, tgtScout3, tgtAerial3}) e.discard();
            });
            case 340 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 3등급 갑옷 획득 → 두목 확정 등장
                var l = sp.serverLevel();
                sp.teleportTo(l, hqX + 31.5, hqY, hqZ + 27.5, 180f, 2f);
                int[] hq = com.tycooncraft.world.GangHQ.find(l, sp.blockPosition());
                com.tycooncraft.world.GangHQ.tickHQ(l, hq);
                var box = new net.minecraft.world.phys.AABB(hqX - 2, hqY - 3, hqZ - 2, hqX + 65, hqY + 20, hqZ + 65);
                var bosses = l.getEntitiesOfClass(com.tycooncraft.mob.CartelBoss.class, box);
                hqBoss = bosses.isEmpty() ? null : bosses.get(0);
                for (int i = 0; i < 5; i++) com.tycooncraft.world.GangHQ.tickHQ(l, hq);
                System.out.println("[AUTOTEST] v4316 hq unlock flagged=" + com.tycooncraft.world.GangHQ.flagged(sp) + " unlocked=" + com.tycooncraft.world.GangHQ.unlocked(sp.server)
                        + " bosses=" + l.getEntitiesOfClass(com.tycooncraft.mob.CartelBoss.class, box).size() + " bossSpawns=" + com.tycooncraft.world.GangHQ.bossSpawns
                        + " bossPos=" + (hqBoss == null ? "-" : hqBoss.blockPosition().offset(-hqX, -hqY, -hqZ)) + " hp=" + (hqBoss == null ? 0 : hqBoss.getMaxHealth())
                        + " armor=" + (hqBoss == null ? 0 : hqBoss.getArmorValue()));
                for (var g : l.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box.inflate(10), g -> !(g instanceof com.tycooncraft.mob.CartelBoss))) g.discard();
                if (hqBoss != null) hqBoss.setTarget(sp);
            });
            case 344 -> o.hideGui = false;
            case 352 -> AutoTestClient.shotPub(mc, "hq_8boss_intro");
            case 356 -> {
                o.hideGui = true;
                hqCam(mc, 31.5, 0, 22.5, 180f, -8f);
            }
            case 360 -> hqForce(mc, com.tycooncraft.mob.CartelBoss.IDLE);
            case 372 -> AutoTestClient.shotPub(mc, "hq_9boss_front");
            case 374 -> hqForce(mc, com.tycooncraft.mob.CartelBoss.MINIGUN);
            case 386 -> hqCam(mc, 31.5, 0, 24.5, 165f, -8f);
            case 404 -> AutoTestClient.shotPub(mc, "hq_10minigun");
            case 446 -> AutoTestClient.serverKeepPub(mc, sp -> System.out.println("[AUTOTEST] v4318 afterMinigun attack=" + (hqBoss == null ? -1 : hqBoss.attack()) + " (9=재장전)"));
            case 450 -> AutoTestClient.shotPub(mc, "hq_10b_reload");
            case 452 -> hqCam(mc, 31.5, 0, 25.5, 180f, -8f);
            case 454 -> hqForce(mc, com.tycooncraft.mob.CartelBoss.GRENADE);
            case 464 -> AutoTestClient.shotPub(mc, "hq_11grenade");
            case 478 -> hqCam(mc, 36.5, 0, 26.5, 160f, -8f);
            case 480 -> hqForce(mc, com.tycooncraft.mob.CartelBoss.ROCKET);
            case 491 -> AutoTestClient.shotPub(mc, "hq_12rocket");
            case 520 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 66% 아래 → 포효 + 부하
                if (hqBoss != null) hqBoss.setHealth(hqBoss.getMaxHealth() * 0.6f);
            });
            case 522 -> hqCam(mc, 31.5, 0, 26.5, 180f, -8f);
            case 534 -> AutoTestClient.shotPub(mc, "hq_13roar");
            case 570 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var box = new net.minecraft.world.phys.AABB(hqX - 2, hqY - 3, hqZ - 2, hqX + 65, hqY + 20, hqZ + 65);
                for (var g : sp.serverLevel().getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box.inflate(10), g -> !(g instanceof com.tycooncraft.mob.CartelBoss))) g.discard();
                if (hqBoss != null) hqBoss.teleportTo(hqX + 31.5, hqY, hqZ + 12.5);
            });
            case 571 -> hqCam(mc, 31.5, 0, 26.5, 180f, -6f);
            case 572 -> hqForce(mc, com.tycooncraft.mob.CartelBoss.CHARGE_WIND);
            case 586 -> AutoTestClient.shotPub(mc, "hq_14charge_wind");
            case 600 -> AutoTestClient.shotPub(mc, "hq_15charge");
            case 630 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 33% 아래 → 격노 + 공습
                if (hqBoss != null) {
                    hqBoss.setHealth(hqBoss.getMaxHealth() * 0.3f);
                }
            });
            case 680 -> {
                hqCam(mc, 31.5, 0, 26.5, 180f, -4f);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var box = new net.minecraft.world.phys.AABB(hqX - 2, hqY - 3, hqZ - 2, hqX + 65, hqY + 20, hqZ + 65);
                    for (var g : sp.serverLevel().getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, box.inflate(10), g -> !(g instanceof com.tycooncraft.mob.CartelBoss))) g.discard();
                    if (hqBoss != null) hqBoss.teleportTo(hqX + 31.5, hqY, hqZ + 15.5);
                });
            }
            case 684 -> hqForce(mc, com.tycooncraft.mob.CartelBoss.AIRSTRIKE);
            case 712 -> AutoTestClient.shotPub(mc, "hq_16airstrike_flare");
            case 714 -> hqSpec(mc, 20.5, 8, 28.5, -100f, 34f);
            case 735 -> AutoTestClient.shotPub(mc, "hq_17airstrike_smoke");
            case 800 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var b = hqBoss;
                System.out.println("[AUTOTEST] v4316 boss phase=" + (b == null ? -1 : b.phase()) + " shots=" + com.tycooncraft.mob.CartelBoss.shots + " grenades=" + com.tycooncraft.mob.CartelBoss.grenades
                        + " rockets=" + com.tycooncraft.mob.CartelBoss.rockets + " charges=" + com.tycooncraft.mob.CartelBoss.charges + " chargeHits=" + com.tycooncraft.mob.CartelBoss.chargeHits
                        + " stuns=" + com.tycooncraft.mob.CartelBoss.stuns + " airstrikes=" + com.tycooncraft.mob.CartelBoss.airstrikes + " roars=" + com.tycooncraft.mob.CartelBoss.roars
                        + " summoned=" + com.tycooncraft.mob.CartelBoss.summoned + " playerHp=" + sp.getHealth() + " hallIntact=" + sp.serverLevel().getBlockState(new net.minecraft.core.BlockPos(hqX + 31, hqY + 1, hqZ + 7)).getBlock());
                if (b != null) b.hurt(sp.damageSources().playerAttack(sp), 100000f);
            });
            case 830 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var l = sp.serverLevel();
                var box = new net.minecraft.world.phys.AABB(hqX - 2, hqY - 3, hqZ - 2, hqX + 65, hqY + 20, hqZ + 65);
                long golemsFree = l.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, box, e -> !e.isNoAi() && e.isPlayerCreated()).size();
                int bars = 0;
                for (var p : net.minecraft.core.BlockPos.betweenClosed(hqX + 53, hqY, hqZ + 10, hqX + 57, hqY + 4, hqZ + 14)) if (l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.IRON_BARS)) bars++;
                System.out.println("[AUTOTEST] v4316 boss dead=" + (hqBoss != null && !hqBoss.isAlive()) + " freed=" + com.tycooncraft.mob.CartelBoss.freed + " golemsFree=" + golemsFree + " cage1Bars=" + bars
                        + " respawnBlockedNow=" + (com.tycooncraft.world.GangHQ.bossSpawns));
                int[] hq = com.tycooncraft.world.GangHQ.find(l, new net.minecraft.core.BlockPos(hqX + 31, hqY + 1, hqZ + 31));
                for (int i = 0; i < 3; i++) com.tycooncraft.world.GangHQ.tickHQ(l, hq);
                System.out.println("[AUTOTEST] v4316 hq afterKill bossSpawns=" + com.tycooncraft.world.GangHQ.bossSpawns + " (3일 뒤까지 안 늘어야 함)");
                sp.teleportTo(l, hqX + 59.5, hqY + 6, hqZ + 5.5, 15f, 20f);
            });
            case 860 -> AutoTestClient.shotPub(mc, "hq_18freed");
            case 862 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.25 카르텔 금고: 보스 열쇠 드롭 + 금고 열기
                var l = sp.serverLevel();
                var box = new net.minecraft.world.phys.AABB(hqX - 2, hqY - 3, hqZ - 2, hqX + 65, hqY + 20, hqZ + 65);
                long keys = l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box, e -> e.getItem().is(com.tycooncraft.registry.ModItems.CARTEL_KEY.get())).size();
                var vp = new net.minecraft.core.BlockPos(hqX + com.tycooncraft.world.GangHQ.VAULT[0], hqY + com.tycooncraft.world.GangHQ.VAULT[1], hqZ + com.tycooncraft.world.GangHQ.VAULT[2]);
                var be = l.getBlockEntity(vp) instanceof com.tycooncraft.blackmarket.LockedChestBlockEntity c ? c : null;
                boolean deniedNoKey = be != null && !com.tycooncraft.blackmarket.LockedChestBlock.tryOpen(sp, be);
                sp.closeContainer();
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.CARTEL_KEY.get()));
                int filled = be == null ? -1 : be.filled();
                boolean opened = be != null && com.tycooncraft.blackmarket.LockedChestBlock.tryOpen(sp, be);
                sp.closeContainer();
                System.out.println("[AUTOTEST] v4325 cartel keyDrops=" + keys + " lootDrops=" + com.tycooncraft.mob.CartelBoss.lootDrops + " vault=" + (be != null) + " filled=" + filled
                        + " deniedNoKey=" + deniedNoKey + " opened=" + opened + " keyLeft=" + sp.getInventory().countItem(com.tycooncraft.registry.ModItems.CARTEL_KEY.get()));
            });
            case 866 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.28 /tycoon ganghq
                var l = sp.serverLevel();
                int x = hqX + 260, z = hqZ + 40;
                for (int cx = (x - 100) >> 4; cx <= (x + 40) >> 4; cx++) for (int cz = (z - 100) >> 4; cz <= (z + 20) >> 4; cz++) l.getChunk(cx, cz);
                int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                sp.teleportTo(l, x + 0.5, y, z + 0.5, 180f, 0f);
                int before = com.tycooncraft.world.GangHQ.MANUAL.size();
                int r;
                try { r = sp.server.getCommands().getDispatcher().execute("tycoon ganghq", sp.createCommandSourceStack().withPermission(4)); } catch (Exception ex) { r = -1; System.out.println("[AUTOTEST] v4328 cmd error " + ex); }
                int[] hq = com.tycooncraft.world.GangHQ.find(l, new net.minecraft.core.BlockPos(x, y, z - 30));
                var tag = new net.minecraft.nbt.CompoundTag();
                new com.tycooncraft.world.GangHQ.Data().save(tag, l.registryAccess());
                cmdHq = hq;
                if (hq != null) l.setBlock(new net.minecraft.core.BlockPos(hq[0] + 5, hq[1], hq[2] + 20), net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState(), 3);   // 예전 본거지 흉내
                System.out.println("[AUTOTEST] v4328 ganghq cmd=" + r + " manual=" + before + "->" + com.tycooncraft.world.GangHQ.MANUAL.size() + " found=" + java.util.Arrays.toString(hq)
                        + " saved=" + tag.getLongArray("m").length + " hall=" + (hq == null ? null : l.getBlockState(new net.minecraft.core.BlockPos(hq[0] + 31, hq[1] + 2, hq[2] + 7)).getBlock()));
                sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                sp.teleportTo(l, x + 0.5, y + 34, z + 26.5, 180f, 38f);
            });
            case 950 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.33 본거지의 진짜 광물 블록 → 장식 블록 (부숴도 안 나옴)
                var l = sp.serverLevel();
                int real = 0, deco = 0, plain = 0;
                for (var p : net.minecraft.core.BlockPos.betweenClosed(hqX - 1, hqY - 2, hqZ - 1, hqX + 64, hqY + 16, hqZ + 64)) {
                    var st = l.getBlockState(p);
                    if (st.is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK) || st.is(net.minecraft.world.level.block.Blocks.IRON_BLOCK) || st.is(net.minecraft.world.level.block.Blocks.EMERALD_BLOCK)
                            || st.is(net.minecraft.world.level.block.Blocks.RAW_IRON_BLOCK) || st.is(net.minecraft.world.level.block.Blocks.COAL_BLOCK) || st.is(net.minecraft.tags.BlockTags.ANVIL)) real++;
                    if (st.is(com.tycooncraft.registry.ModBlocks.HQ_GOLD.get()) || st.is(com.tycooncraft.registry.ModBlocks.HQ_IRON.get()) || st.is(com.tycooncraft.registry.ModBlocks.HQ_EMERALD.get())
                            || st.is(com.tycooncraft.registry.ModBlocks.HQ_RAW_IRON.get()) || st.is(com.tycooncraft.registry.ModBlocks.HQ_COAL.get())) deco++;
                    if (st.is(net.minecraft.world.level.block.Blocks.YELLOW_TERRACOTTA)) plain++;
                }
                net.minecraft.core.BlockPos dp = null;
                for (var p : net.minecraft.core.BlockPos.betweenClosed(hqX, hqY, hqZ, hqX + 63, hqY + 10, hqZ + 63))
                    if (l.getBlockState(p).is(net.minecraft.world.level.block.Blocks.YELLOW_TERRACOTTA)) { dp = p.immutable(); break; }
                int drops = -1;
                String dropName = "";
                double price = -1;
                if (dp != null) {
                    l.destroyBlock(dp, true, sp);
                    var items = l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(dp).inflate(2));
                    drops = items.size();
                    if (!items.isEmpty()) { dropName = items.get(0).getItem().getItem().toString(); price = com.tycooncraft.economy.PriceTable.basePrice(items.get(0).getItem().getItem()); }
                }
                boolean conv = false;
                if (cmdHq != null) {
                    for (int cx = (cmdHq[0] - 2) >> 4; cx <= (cmdHq[0] + 66) >> 4; cx++) for (int cz = (cmdHq[2] - 2) >> 4; cz <= (cmdHq[2] + 66) >> 4; cz++) l.getChunk(cx, cz);
                    com.tycooncraft.world.GangHQ.tickHQ(l, cmdHq);
                    conv = l.getBlockState(new net.minecraft.core.BlockPos(cmdHq[0] + 5, cmdHq[1], cmdHq[2] + 20)).is(net.minecraft.world.level.block.Blocks.YELLOW_TERRACOTTA);
                }
                System.out.println("[AUTOTEST] v4333 hq realValuables=" + real + " deco=" + deco + " plain=" + plain + " brokenDrops=" + drops + " drop=" + dropName + " price=" + price + " oldHqConverted=" + conv + " convertedCount=" + com.tycooncraft.world.GangHQ.converted);
            });
            case 952 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.34 철창 하나 부수면 철골렘이 풀려나 갱단을 공격
                if (cmdHq == null) return;
                var l = sp.serverLevel();
                var box = new net.minecraft.world.phys.AABB(cmdHq[0] - 2, cmdHq[1] - 3, cmdHq[2] - 2, cmdHq[0] + 66, cmdHq[1] + 18, cmdHq[2] + 66);
                var gs = l.getEntitiesOfClass(net.minecraft.world.entity.animal.IronGolem.class, box, g -> g.getPersistentData().getBoolean(com.tycooncraft.world.GangHQ.CAPTIVE));
                if (gs.isEmpty()) { System.out.println("[AUTOTEST] v4334 golem none"); return; }
                tgtGolem = gs.get(0);
                l.destroyBlock(tgtGolem.blockPosition().offset(2, 1, 0), false);
                var g2 = com.tycooncraft.registry.ModEntities.GANGSTER.get().create(l);   // 근처 갱단원 하나
                g2.moveTo(tgtGolem.getX() + 6, tgtGolem.getY(), tgtGolem.getZ(), 0, 0);
                l.addFreshEntity(g2);
                System.out.println("[AUTOTEST] v4334 golem captives=" + gs.size() + " barBroken");
            });
            case 958 -> AutoTestClient.serverKeepPub(mc, sp -> {
                if (tgtGolem == null) return;
                com.tycooncraft.world.GangHQ.checkCages(sp.serverLevel(), tgtGolem.getBoundingBox().inflate(4));   // 원래는 근처 플레이어 기준 0.5초마다
                System.out.println("[AUTOTEST] v4334 golem freed=" + !tgtGolem.getPersistentData().getBoolean(com.tycooncraft.world.GangHQ.CAPTIVE) + " ai=" + !tgtGolem.isNoAi()
                        + " target=" + (tgtGolem.getTarget() == null ? "none" : tgtGolem.getTarget().getType().toShortString()) + " freedCount=" + com.tycooncraft.world.GangHQ.golemsFreed);
            });
            case 960 -> AutoTestClient.shotPub(mc, "hq_19command");
            case 970 -> liveDone = true;
            default -> {
            }
        }
    }

    // ── v0.43.21 프로토 디스트로이어: 상체 회전 속도 · 개틀링 총구/방향 (3인칭) ──
    static com.tycooncraft.mech.ProtoDestroyer mvMech;
    static net.minecraft.world.entity.LivingEntity mvTarget;
    static float focusHp0, mvYaw0;
    static net.minecraft.world.entity.LivingEntity mvWeak;

    static void mechView(Minecraft mc, int t) {
        var o = mc.options;
        if (((t >= 60 && t <= 140) || (t >= 214 && t <= 250) || (t >= 276 && t <= 320)) && t % 2 == 0 && mvMech != null)   // 쏘는 동안 계속 방아쇠
            AutoTestClient.serverKeepPub(mc, sp -> mvMech.action(sp, com.tycooncraft.mech.ProtoDestroyer.ACT_FIRE));
        if (t >= 42 && t <= 51 && mc.player != null) mc.player.turn(400, 0);   // v0.43.23: 마우스를 한 틱에 60°씩 휙휙 돌려 봄
        if (t == 41 && mc.player != null) mvYaw0 = mc.player.getYRot();
        if (t == 53 && mc.player != null) {
            float py = mc.player.getXRot();
            mc.player.setYRot(0f);   // 과녁 쪽으로 되돌림
            mc.player.yRotO = 0f;
            mc.player.setXRot(py);
        }
        if (t == 52 && mc.player != null)
            System.out.println(String.format("[AUTOTEST] v4323 turnLimit asked=600deg got=%.1fdeg in 10 ticks (limit %.0f/s) limitedCalls=%d",
                    mc.player.getYRot() - mvYaw0, com.tycooncraft.client.mech.ProtoClient.YAW_PER_SEC, com.tycooncraft.client.mech.ProtoClient.limited));
        switch (t) {
            case 1 -> {
                o.hideGui = true;
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var sl = sp.serverLevel();
                    sl.setDayTime(6000);
                    sl.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, sl.getServer());
                    var base = sp.blockPosition().offset(30, 0, 0);
                    int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
                    for (var e : sl.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(base).inflate(60))) e.discard();
                    var m = com.tycooncraft.registry.ModEntities.PROTO_DESTROYER.get().create(sl);
                    m.moveTo(base.getX() + 0.5, gy, base.getZ() + 0.5, 0, 0);
                    m.setYBodyRot(0);
                    sl.addFreshEntity(m);
                    mvMech = m;
                    for (int i = -1; i <= 1; i++) {
                        var z = net.minecraft.world.entity.EntityType.IRON_GOLEM.create(sl);
                        z.moveTo(base.getX() + 0.5 + i * 4, gy, base.getZ() + 16.5, 180, 0);
                        z.setNoAi(true);
                        sl.addFreshEntity(z);
                    }
                    sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 99999, 4, false, false));
                    sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.HEAVY_AMMO.get(), 64));
                    var zt = net.minecraft.world.entity.EntityType.HUSK.create(sl);   // 오른팔 앞줄 과녁
                    zt.moveTo(base.getX() + 0.5 - 1.75, gy, base.getZ() + 12.5, 180, 0);
                    zt.setNoAi(true);
                    zt.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
                    zt.setHealth(400);
                    sl.addFreshEntity(zt);
                    mvTarget = zt;
                    sp.teleportTo(sl, m.getX() + 2, m.getY(), m.getZ(), 0f, 0f);
                });
            }
            case 6 -> AutoTestClient.serverKeepPub(mc, sp -> {
                boolean ok = sp.startRiding(mvMech, true);
                sp.setYRot(0);
                sp.setXRot(5);
                System.out.println("[AUTOTEST] v4321 mech mount=" + ok);
            });
            case 20 -> {   // 시선을 60° 돌림 → 상체가 천천히 따라옴
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.player.setYRot(60f);
                mc.player.yRotO = 60f;
            }
            case 25 -> System.out.println(String.format("[AUTOTEST] v4321 torso after5=%.1f (시선 60, %.1f°/틱) legs=%.1f",
                    mvMech.torsoYaw(1f), com.tycooncraft.mech.ProtoDestroyer.TORSO_TURN, mvMech.getYRot()));
            case 40 -> {
                System.out.println(String.format("[AUTOTEST] v4321 torso after20=%.1f legs=%.1f", mvMech.torsoYaw(1f), mvMech.getYRot()));
                mc.player.setYRot(0f);
                mc.player.yRotO = 0f;
                // 오른팔 총구에서 과녁 가운데로 (팔이 기울면 총구도 움직이므로 두 번 맞춤)
                float pitch = 4f;
                for (int k = 0; k < 3; k++) {
                    mc.player.setXRot(pitch);
                    mc.player.xRotO = pitch;
                    var c = mvTarget.getBoundingBox().getCenter().subtract(mvMech.muzzle(true, 1f));
                    pitch = (float) (-Math.atan2(c.y, c.horizontalDistance()) * 180 / Math.PI);
                }
                mc.player.setXRot(pitch);
                mc.player.xRotO = pitch;
            }
            case 81 -> AutoTestClient.shotPub(mc, "mech_1fire_back");
            case 85 -> AutoTestClient.serverKeepPub(mc, sp -> System.out.println("[AUTOTEST] v4321 rightLaneTarget dmg=" + (400 - mvTarget.getHealth()) + " alive=" + mvTarget.isAlive()
                    + " pos=" + mvTarget.position().subtract(mvMech.position()) + " torso=" + mvMech.torsoYaw() + " pitch=" + sp.getXRot()));
            case 86 -> {
                var a = mvMech.gunDir(1f);
                var r = mvMech.muzzle(true, 1f).subtract(mvMech.position());
                var l = mvMech.muzzle(false, 1f).subtract(mvMech.position());
                System.out.println(String.format("[AUTOTEST] v4321 gunDir=(%.2f,%.2f,%.2f) muzzleR=(%.2f,%.2f,%.2f) muzzleL=(%.2f,%.2f,%.2f) shots=%d clientMechFx=%d",
                        a.x, a.y, a.z, r.x, r.y, r.z, l.x, l.y, l.z, com.tycooncraft.mech.ProtoDestroyer.shots, com.tycooncraft.client.BulletFx.mechShots));
                o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            }
            case 101 -> AutoTestClient.shotPub(mc, "mech_2fire_front");
            case 104 -> {   // 위를 겨누고 쏨 (팔·총구가 같이 들림)
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.player.setXRot(-25f);
                mc.player.xRotO = -25f;
            }
            case 123 -> AutoTestClient.shotPub(mc, "mech_3fire_up");
            case 126 -> {   // 옆에서 보기: 시선을 90° 돌리면 상체는 천천히 — 사격 방향은 상체 정면
                mc.player.setYRot(90f);
                mc.player.yRotO = 90f;
                mc.player.setXRot(10f);
                mc.player.xRotO = 10f;
            }
            case 133 -> AutoTestClient.shotPub(mc, "mech_4turning");
            case 141 -> AutoTestClient.shotPub(mc, "mech_5turning2");
            case 149 -> AutoTestClient.shotPub(mc, "mech_6turning3");
            case 160 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.22 집중 사격으로 바꾸고 과녁 가운데 겨눔
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.HEAVY_AMMO.get(), 64));
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.tycooncraft.registry.ModItems.HEAVY_AMMO.get(), 64));
                mvTarget.setHealth(400);
                focusHp0 = 400;
            });
            case 162 -> {
                mc.player.setYRot(0f);
                mc.player.yRotO = 0f;
                var c = mvTarget.getBoundingBox().getCenter().add(1.75, 0, 0).subtract(mc.player.getEyePosition());   // 기체 가운데 앞 (오른팔 줄에서 1.75 옆)
                float p = (float) (-Math.atan2(c.y, c.horizontalDistance()) * 180 / Math.PI);
                mc.player.setXRot(p);
                mc.player.xRotO = p;
                AutoTestClient.serverKeepPub(mc, sp -> {
                    mvTarget.teleportTo(mvMech.getX(), mvTarget.getY(), mvTarget.getZ());   // 과녁을 기체 정면 가운데로
                });
            }
            case 234 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var fa = mvMech.aimPoint(sp);
                System.out.println("[AUTOTEST] v4322dbg torso=" + mvMech.torsoYaw() + " riderYaw=" + sp.getYRot() + " riderPitch=" + sp.getXRot() + " aimAt=" + fa.subtract(mvMech.position())
                        + " target=" + mvTarget.position().subtract(mvMech.position()) + " dirR=" + mvMech.shotDir(true, 1f) + " muzzleR=" + mvMech.muzzle(true, 1f).subtract(mvMech.position()));
            });
            case 236 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.34 양팔 탄도가 십자선이 닿는 점으로 모이는지
                var at = mvMech.aimPoint(sp);
                double eR = Math.toDegrees(Math.acos(Math.min(1, at.subtract(mvMech.muzzle(true, 1f)).normalize().dot(mvMech.shotDir(true, 1f)))));
                double eL = Math.toDegrees(Math.acos(Math.min(1, at.subtract(mvMech.muzzle(false, 1f)).normalize().dot(mvMech.shotDir(false, 1f)))));
                System.out.println(String.format("[AUTOTEST] v4334 converge errR=%.2f errL=%.2f deg overheated=%s heat=%d centerTargetDmg=%.1f armYawR=%.2f armYawL=%.2f",
                        eR, eL, mvMech.overheated(), mvMech.heat(), focusHp0 - mvTarget.getHealth(), mvMech.armAngles(true, 1f)[0], mvMech.armAngles(false, 1f)[0]));
            });
            case 238 -> AutoTestClient.shotPub(mc, "mech_10focus");
            case 152 -> {   // 3인칭에서 HUD 켜고: 양팔 총알 닿는 곳 표시
                o.hideGui = false;
                mc.player.setYRot(130f);
                mc.player.yRotO = 130f;
                mc.player.setXRot(8f);
                mc.player.xRotO = 8f;
            }
            case 156 -> AutoTestClient.shotPub(mc, "mech_7marks_turning");
            case 242 -> AutoTestClient.shotPub(mc, "mech_8marks_settled");
            case 244 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
            }
            case 250 -> {
                AutoTestClient.shotPub(mc, "mech_9cockpit");
                System.out.println("[AUTOTEST] v4321 marksDrawn=" + com.tycooncraft.client.mech.ProtoClient.marksDrawn);
            }
            case 252 -> {   // v0.43.34 가까운 과녁(5칸)도 원 가운데로 모임
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                AutoTestClient.serverKeepPub(mc, sp -> mvTarget.teleportTo(mvMech.getX() + 1.0, mvTarget.getY(), mvMech.getZ() + 6));
            }
            case 256 -> {
                var c = mvTarget.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
                float yaw = (float) (Math.atan2(-c.x, c.z) * 180 / Math.PI), p = (float) (-Math.atan2(c.y, c.horizontalDistance()) * 180 / Math.PI);
                mc.player.setYRot(yaw); mc.player.yRotO = yaw; mc.player.setXRot(p); mc.player.xRotO = p;
            }
            case 300 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var at = mvMech.aimPoint(sp);
                double eR = Math.toDegrees(Math.acos(Math.min(1, at.subtract(mvMech.muzzle(true, 1f)).normalize().dot(mvMech.shotDir(true, 1f)))));
                double eL = Math.toDegrees(Math.acos(Math.min(1, at.subtract(mvMech.muzzle(false, 1f)).normalize().dot(mvMech.shotDir(false, 1f)))));
                System.out.println(String.format("[AUTOTEST] v4334 near errR=%.2f errL=%.2f armYawR=%.1f armYawL=%.1f dist=%.1f", eR, eL, mvMech.armAngles(true, 1f)[0], mvMech.armAngles(false, 1f)[0], at.distanceTo(mvMech.position())));
            });
            case 312 -> AutoTestClient.shotPub(mc, "mech_11converge");
            case 330 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    sp.stopRiding();
                    mvMech.discard();
                });
            }
            case 334 -> liveDone = true;
            default -> {
            }
        }
    }

    static int ucMapSlot;

    static void ucView(Minecraft mc, int t) {
        var o = mc.options;
        // 미로 짓는 동안(서버가 바쁨) 기다림: 블랙마켓 차원에 들어갈 때까지 멈춤
        if (t == 30 && mc.player != null && !mc.player.level().dimension().location().getPath().equals("black_market") && ucWait++ < 12000) {
            liveT--;
            if (ucWait % 200 == 0) System.out.println("[AUTOTEST] v434 waiting build " + ucWait);
            return;
        }
        if (t == 31 && ucSettle++ < 300) {   // 청크가 다 그려질 때까지
            liveT--;
            return;
        }
        if (t >= 70 && t < 160 && t % 2 == 0) AutoTestClient.serverKeepPub(mc, sp -> com.tycooncraft.blackmarket.Undercity.tick(sp.serverLevel()));
        switch (t) {
            case 1 -> {
                o.hideGui = false;
                o.setCameraType(CameraType.FIRST_PERSON);
                o.renderDistance().set(8);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 99999, 4, false, false));
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 99999, 0, false, false));
                    long t0 = System.currentTimeMillis();
                    com.tycooncraft.blackmarket.BlackMarket.enter(sp, sp.blockPosition().below());
                    System.out.println("[AUTOTEST] v434 enter ms=" + (System.currentTimeMillis() - t0) + " buildMs=" + com.tycooncraft.blackmarket.Undercity.buildMs
                            + " pos=" + sp.blockPosition() + " dim=" + sp.level().dimension().location() + " hideouts=" + com.tycooncraft.blackmarket.Undercity.HIDEOUTS.size()
                            + " chests=" + com.tycooncraft.blackmarket.Undercity.CHESTS.size() + " drops=" + com.tycooncraft.blackmarket.Undercity.DROPS);
                });
            }
            case 40 -> AutoTestClient.shotPub(mc, "uc_1drop_fall");
            case 60 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var bm = sp.serverLevel();
                System.out.println("[AUTOTEST] v434 landed pos=" + sp.blockPosition() + " hp=" + sp.getHealth() + " onHay=" + bm.getBlockState(sp.blockPosition().below()).getBlock());
                // 너비 우선 탐색: 각 낙하 지점 → 골목 서쪽 문
                int H = com.tycooncraft.blackmarket.Undercity.HALF;
                int W = 2 * H;
                boolean[] walk = new boolean[W * W];
                for (int x = -H; x < H; x++)
                    for (int z = -H; z < H; z++) {
                        net.minecraft.core.BlockPos a = new net.minecraft.core.BlockPos(x, 64, z), b = a.above();
                        walk[(x + H) * W + (z + H)] = bm.getBlockState(a).getCollisionShape(bm, a).isEmpty() && bm.getBlockState(b).getCollisionShape(bm, b).isEmpty()
                                || bm.getBlockState(a).is(net.minecraft.world.level.block.Blocks.HAY_BLOCK);
                    }
                int goal = (-24 + H) * W + (0 + H);
                int[] dist = new int[W * W];
                java.util.Arrays.fill(dist, -1);
                java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
                dist[goal] = 0;
                q.add(goal);
                while (!q.isEmpty()) {
                    int c = q.poll(), cx = c / W, cz = c % W;
                    int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    for (int[] d : nb) {
                        int nx = cx + d[0], nz = cz + d[1];
                        if (nx < 0 || nz < 0 || nx >= W || nz >= W) continue;
                        int n = nx * W + nz;
                        if (!walk[n] || dist[n] >= 0) continue;
                        dist[n] = dist[c] + 1;
                        q.add(n);
                    }
                }
                StringBuilder sb = new StringBuilder();
                for (net.minecraft.core.BlockPos d : com.tycooncraft.blackmarket.Undercity.DROPS) {
                    int k = (d.getX() + H) * W + (d.getZ() + H);
                    sb.append(d.getX()).append(',').append(d.getZ()).append("=").append(dist[k]).append(String.format("(직선%.0f) ", Math.sqrt(d.getX() * d.getX() + d.getZ() * d.getZ())));
                }
                int reach = 0, total = 0;
                for (int i = 0; i < W * W; i++) if (walk[i]) {
                    total++;
                    if (dist[i] >= 0) reach++;
                }
                System.out.println("[AUTOTEST] v434 maze pathFromDrops " + sb + " walkable=" + total + " reachable=" + reach);
                // 지도 그림
                try {
                    var img = new java.awt.image.BufferedImage(W, W, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    for (int x = 0; x < W; x++) for (int z = 0; z < W; z++) {
                        int i = x * W + z;
                        int col = !walk[i] ? 0x202024 : dist[i] < 0 ? 0xaa3333 : 0x8a8f99;
                        img.setRGB(x, z, col);
                    }
                    for (net.minecraft.core.BlockPos d : com.tycooncraft.blackmarket.Undercity.DROPS) for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) img.setRGB(d.getX() + H + a, d.getZ() + H + b, 0x33cc55);
                    for (net.minecraft.core.BlockPos d : com.tycooncraft.blackmarket.Undercity.HIDEOUTS) for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) img.setRGB(d.getX() + H + a, d.getZ() + H + b, 0xdd2222);
                    for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) img.setRGB(H + 10 + a, H + b, 0xffcc00);
                    javax.imageio.ImageIO.write(img, "png", new java.io.File("/tmp/ucmap.png"));
                } catch (Exception ex) {
                    System.out.println("[AUTOTEST] v434 map fail " + ex);
                }
            });
            case 61 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.15 지도 지급 · 먼 곳에선 상인 새로 안 세움
                var bm = sp.serverLevel();
                var id = com.tycooncraft.blackmarket.UndercityMap.mapId(bm);
                boolean has = com.tycooncraft.blackmarket.UndercityMap.has(sp, id);
                com.tycooncraft.blackmarket.UndercityMap.give(sp, bm);   // 이미 있으면 또 주지 않음
                var md = bm.getMapData(id);
                int dealersMade = com.tycooncraft.blackmarket.BlackMarketHub.tickDealers(bm);
                System.out.println("[AUTOTEST] v4315 map has=" + has + " given=" + com.tycooncraft.blackmarket.UndercityMap.given + " locked=" + (md != null && md.locked)
                        + " center=" + (md == null ? "-" : md.centerX + "," + md.centerZ) + " scale=" + (md == null ? -1 : md.scale)
                        + " hubTicking=" + bm.isPositionEntityTicking(com.tycooncraft.blackmarket.BlackMarketHub.DEALER_POS[0]) + " farDealersMade=" + dealersMade
                        + " patrolCap=" + com.tycooncraft.blackmarket.Undercity.PATROL_CAP + " patrolChance=" + com.tycooncraft.blackmarket.Undercity.PATROL_CHANCE);
                try {
                    var img = new java.awt.image.BufferedImage(512, 512, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    for (int x = 0; x < 128; x++) for (int z = 0; z < 128; z++) {
                        int c = net.minecraft.world.level.material.MapColor.getColorFromPackedId(md.colors[x + z * 128]);
                        int rgb = ((c & 0xFF) << 16) | (c & 0xFF00) | ((c >> 16) & 0xFF);
                        for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) img.setRGB(x * 4 + a, z * 4 + b, rgb);
                    }
                    javax.imageio.ImageIO.write(img, "png", new java.io.File("/tmp/ucmap_item.png"));
                } catch (Exception ex) {
                    System.out.println("[AUTOTEST] v4315 map img fail " + ex);
                }
                for (int i = 0; i < 9; i++) if (sp.getInventory().getItem(i).is(net.minecraft.world.item.Items.FILLED_MAP)) sp.getInventory().selected = i;
                ucMapSlot = sp.getInventory().selected;
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(ucMapSlot));
                sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), 55f);
            });
            case 62 -> {
                for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(net.minecraft.world.item.Items.FILLED_MAP)) mc.player.getInventory().selected = i;
                mc.player.setXRot(60f);
                mc.player.xRotO = 60f;
            }
            case 63 -> {
                mc.player.setXRot(60f);
                AutoTestClient.shotPub(mc, "uc_0map");
            }
            case 65 -> AutoTestClient.serverKeepPub(mc, sp -> sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 0f, 5f));
            case 64 -> AutoTestClient.serverKeepPub(mc, sp -> {   // v0.43.5 기지 갱단: 기지 근처에서만 생기고, 멀리 끌어내면 돌아감
                var bm = sp.serverLevel();
                var U = com.tycooncraft.blackmarket.Undercity.class;
                int[] b = com.tycooncraft.blackmarket.Undercity.BASES.get(0);
                net.minecraft.core.BlockPos c = new net.minecraft.core.BlockPos(b[0], 64, b[1]);
                ucSaved = sp.blockPosition();
                sp.teleportTo(bm, b[0] + 0.5, 64, b[1] + 45.5, 0f, 0f);
            });
            case 160 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var bm = sp.serverLevel();
                int[] b = com.tycooncraft.blackmarket.Undercity.BASES.get(0);
                net.minecraft.core.BlockPos c = new net.minecraft.core.BlockPos(b[0], 64, b[1]);
                var gangs = bm.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, new net.minecraft.world.phys.AABB(c).inflate(80, 30, 80), com.tycooncraft.blackmarket.Undercity::resident);
                double far = 0;
                for (var g : gangs) far = Math.max(far, Math.sqrt(g.blockPosition().distSqr(c)));
                var pats = bm.getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, sp.getBoundingBox().inflate(72, 30, 72), com.tycooncraft.blackmarket.Undercity::patrol);
                double pmin = 999;
                for (var g : pats) pmin = Math.min(pmin, Math.sqrt(sp.distanceToSqr(g)));
                System.out.println("[AUTOTEST] v436 patrols near=" + pats.size() + " made=" + com.tycooncraft.blackmarket.Undercity.patrols + String.format(" closest=%.0f", pmin)
                        + " chance=" + com.tycooncraft.blackmarket.Undercity.SPAWN_CHANCE);
                System.out.println("[AUTOTEST] v435 bases=" + com.tycooncraft.blackmarket.Undercity.BASES.size() + " base0=" + c + " variant=" + b[6] + " spawned=" + gangs.size()
                        + String.format(" maxDistFromBase=%.0f", far) + " half=" + com.tycooncraft.blackmarket.Undercity.HALF);
                ucLeashG = gangs.stream().filter(g -> !com.tycooncraft.blackmarket.Undercity.patrol(g)).findFirst().orElse(null);
                System.out.println("[AUTOTEST] v435 baseGangs=" + gangs.stream().filter(g -> !com.tycooncraft.blackmarket.Undercity.patrol(g)).count() + " leashTarget=" + (ucLeashG != null) + " notTicking=" + com.tycooncraft.blackmarket.Undercity.baseNotTicking + " noSpot=" + com.tycooncraft.blackmarket.Undercity.baseNoSpot);
                if (ucLeashG != null) ucLeashG.teleportTo(b[0] + 0.5, 64, b[1] - 34.5);   // 기지에서 34칸 밖
            });
            case 164 -> AutoTestClient.serverKeepPub(mc, sp -> {
                if (ucLeashG != null) System.out.println("[AUTOTEST] v435 leash before=" + String.format("%.0f", Math.sqrt(ucLeashG.blockPosition().distSqr(com.tycooncraft.blackmarket.Undercity.home(ucLeashG)))));
            });
            case 200 -> AutoTestClient.serverKeepPub(mc, sp -> {
                if (ucLeashG != null) System.out.println("[AUTOTEST] v435 leash after=" + String.format("%.0f", Math.sqrt(ucLeashG.blockPosition().distSqr(com.tycooncraft.blackmarket.Undercity.home(ucLeashG))))
                        + " leashed=" + com.tycooncraft.blackmarket.Undercity.leashed + " teleports=" + com.tycooncraft.blackmarket.Undercity.leashTeleports + " alive=" + ucLeashG.isAlive());
                sp.teleportTo(sp.serverLevel(), ucSaved.getX() + 0.5, ucSaved.getY(), ucSaved.getZ() + 0.5, 0f, 5f);
            });
            case 230 -> AutoTestClient.shotPub(mc, "uc_2drop_n");
            case 232 -> AutoTestClient.serverKeepPub(mc, sp -> sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 90f, 5f));
            case 240 -> AutoTestClient.shotPub(mc, "uc_3drop_w");
            case 242 -> AutoTestClient.serverKeepPub(mc, sp -> sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 180f, 5f));
            case 250 -> AutoTestClient.shotPub(mc, "uc_4drop_s");
            case 252 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 은신처 앞
                net.minecraft.core.BlockPos h = com.tycooncraft.blackmarket.Undercity.HIDEOUTS.get(0);
                sp.teleportTo(sp.serverLevel(), h.getX() + 0.5, h.getY(), h.getZ() - 0.5, 180f, 0f);
                for (var g : sp.serverLevel().getEntitiesOfClass(com.tycooncraft.mob.GunnerEntity.class, sp.getBoundingBox().inflate(60))) g.discard();
            });
            case 330 -> AutoTestClient.shotPub(mc, "uc_5hideout");
            case 332 -> AutoTestClient.serverKeepPub(mc, sp -> sp.teleportTo(sp.serverLevel(), -40.5, 64, 0.5, 90f, 0f));
            case 380 -> AutoTestClient.shotPub(mc, "uc_6to_gate");
            case 382 -> AutoTestClient.serverKeepPub(mc, sp -> sp.getAbilities().flying = false);
            case 390 -> AutoTestClient.serverKeepPub(mc, sp -> sp.teleportTo(sp.serverLevel(), 112.5, 64, 112.5, 45f, -5f));
            case 480 -> AutoTestClient.shotPub(mc, "uc_7maze");
            case 482 -> AutoTestClient.serverKeepPub(mc, sp -> sp.teleportTo(sp.serverLevel(), 112.5, 90, 112.5, 45f, 35f));
            case 520 -> AutoTestClient.shotPub(mc, "uc_8maze_high");
            case 530 -> liveDone = true;
            default -> {}
        }
    }

    // ── v0.43.2 3인칭 총 들기: 옆·앞·뒤 카메라 × (평소 / 조준 정면 / 조준 위 / 조준 아래) ──
    static int tpCam = -1;
    static double tpX, tpY, tpZ;

    static void tpCamAt(Minecraft mc, double dx, double dy, double dz) {
        // 플레이어 기준 (dx 오른쪽+, dz 앞+) 에 카메라용 갑옷 거치대를 두고 플레이어를 바라봄
        AutoTestClient.serverKeepPub(mc, sp -> {
            var sl = sp.serverLevel();
            net.minecraft.world.entity.Entity cam = tpCam >= 0 ? sl.getEntity(tpCam) : null;
            if (cam == null) {
                var as = new net.minecraft.world.entity.decoration.ArmorStand(sl, tpX, tpY, tpZ);
                as.setInvisible(true);
                as.setNoGravity(true);
                sl.addFreshEntity(as);
                cam = as;
                tpCam = as.getId();
            }
            // 플레이어는 -90° (동쪽 +x) 를 봄: 앞 = +x, 오른쪽 = +z
            double cx = tpX + dz, cz = tpZ + dx, cy = tpY + dy;
            double tx = tpX, ty = tpY + 1.25, tz = tpZ;
            float yaw = (float) (Math.toDegrees(Math.atan2(tz - cz, tx - cx)) - 90.0);
            float pitch = (float) -Math.toDegrees(Math.atan2(ty - (cy + 1.62), Math.hypot(tx - cx, tz - cz)));
            cam.moveTo(cx, cy, cz, yaw, pitch);
            cam.setYHeadRot(yaw);
        });
    }

    static void tpView(Minecraft mc, int t) {
        Item[] guns = {ModItems.RIFLE.get(), ModItems.PISTOL.get(), ModItems.SHOTGUN.get(), ModItems.SNIPER.get(), ModItems.LMG.get(),
                ModItems.MINIGUN.get(), ModItems.RPG.get(), ModItems.FLAMETHROWER.get(), ModItems.SMG.get()};
        var o = mc.options;
        if (t == 1) {
            o.hideGui = true;
            o.setCameraType(CameraType.FIRST_PERSON);
            AutoTestClient.serverKeepPub(mc, sp -> {
                var sl = sp.serverLevel();
                sl.setDayTime(6000);
                sp.stopRiding();
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                for (int cx = 14; cx <= 18; cx++) for (int cz = 14; cz <= 18; cz++) sl.getChunk(cx, cz);
                int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 262, 262);
                tpX = 262.5; tpY = y; tpZ = 262.5;
                sp.teleportTo(sl, tpX, tpY, tpZ, -90f, 0f);
                sp.getAbilities().flying = false;
            });
        }
        if (t < 60) return;
        // 컷: 0 옆 평소, 1 옆 조준, 2 옆 조준↑, 3 옆 조준↓, 4 앞 평소, 5 앞 조준, 6 뒤 조준, 7 앞비스듬 조준↓
        int per = 8 * 14 + 10, g = (t - 60) / per, k = (t - 60) % per;
        if (g == guns.length && k < 60) {   // v0.43.3: 3인칭으로 본 뒤 1인칭 왼팔이 늘어나 있지 않은지
            if (k == 0) {
                key(o.keyUse, false);
                mc.setCameraEntity(mc.player);
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    ItemStack st = new ItemStack(ModItems.RIFLE.get());
                    GunItem.setAmmo(st, 30);
                    sp.getInventory().setItem(0, st);
                    sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                });
            }
            if (k == 15) AutoTestClient.shotPub(mc, "tp_zz_third");
            if (k == 20) {
                o.setCameraType(CameraType.FIRST_PERSON);
                o.hideGui = false;
                if (mc.player != null) mc.player.setXRot(5f);
            }
            if (k == 40) AutoTestClient.shotPub(mc, "tp_zz_first_after");
            return;
        }
        if (g >= guns.length) {
            key(o.keyUse, false);
            mc.setCameraEntity(mc.player);
            o.hideGui = false;
            System.out.println("[AUTOTEST] v440 tp posed=" + com.tycooncraft.client.GunTpPose.posed + " drawn=" + com.tycooncraft.client.GunTpPose.drawn);
            liveDone = true;
            return;
        }
        Item it = guns[g];
        String n = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getPath();
        if (k == 0) {
            key(o.keyUse, false);
            AutoTestClient.serverKeepPub(mc, sp -> {
                ItemStack st = new ItemStack(it);
                if (it instanceof GunItem gi3) GunItem.setAmmo(st, gi3.magazine(st));
                sp.getInventory().selected = 0;
                sp.getInventory().setItem(0, st);
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
            });
            return;
        }
        if (k < 10) return;
        int shot = (k - 10) / 14, s2 = (k - 10) % 14;
        String[] names = {"side_hold", "side_aim", "side_up", "side_down", "front_hold", "front_aim", "back_aim", "diag_down"};
        if (s2 == 0) {
            boolean aim = shot != 0 && shot != 4;
            key(o.keyUse, aim);
            float pitch = shot == 2 ? -45f : shot == 3 || shot == 7 ? 40f : 0f;
            if (mc.player != null) {
                mc.player.setXRot(pitch);
                mc.player.setYRot(-90f);
                mc.player.setYHeadRot(-90f);
                mc.player.yBodyRot = -90f;
            }
            switch (shot) {
                case 0, 1, 2, 3 -> tpCamAt(mc, 1.5, 0.15, 0.3);
                case 4, 5 -> tpCamAt(mc, 0.2, 0.0, 1.8);
                case 6 -> tpCamAt(mc, -0.6, 0.35, -1.6);
                default -> tpCamAt(mc, 1.1, 0.35, 1.2);
            }
        }
        if (s2 == 3 && tpCam >= 0 && mc.level != null) {
            var ce = mc.level.getEntity(tpCam);
            if (ce != null) mc.setCameraEntity(ce);
        }
        if (s2 == 12) {
            AutoTestClient.shotPub(mc, "tp_" + n + "_" + shot + names[shot]);
            var ce = mc.getCameraEntity();
            System.out.println("[AUTOTEST] v440 cam " + n + shot + " cam=" + (ce == null ? "null" : ce.getType().toShortString() + String.format(" %.1f,%.1f,%.1f y%.0f p%.0f", ce.getX(), ce.getY(), ce.getZ(), ce.getYRot(), ce.getXRot()))
                    + String.format(" player=%.1f,%.1f,%.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()) + " posed=" + com.tycooncraft.client.GunTpPose.posed);
        }
    }

    // ── v0.43.1 허리 ↔ 조준 비교: 총마다 [들고 다님] [허리 사격 직후] [우클릭 조준] ──
    static final Item[] ADS_GUNS = {};

    static void adsView(Minecraft mc, int t) {
        Item[] guns = {ModItems.RIFLE.get(), ModItems.PISTOL.get(), ModItems.SMG.get(), ModItems.SHOTGUN.get(), ModItems.LMG.get(),
                ModItems.MINIGUN.get(), ModItems.FLAMETHROWER.get(), ModItems.RPG.get()};
        var o = mc.options;
        if (t == 1) {
            o.hideGui = false;
            o.setCameraType(CameraType.FIRST_PERSON);
            AutoTestClient.serverKeepPub(mc, sp -> {
                var sl = sp.serverLevel();
                sl.setDayTime(6000);
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                for (int cx = 14; cx <= 18; cx++) for (int cz = 14; cz <= 18; cz++) sl.getChunk(cx, cz);
                int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 262, 262);
                sp.teleportTo(sl, 262.5, y, 262.5, -90f, 0f);
                // 과녁: 10칸 앞 돌 기둥
                for (int dy = 0; dy < 3; dy++) sl.setBlockAndUpdate(new net.minecraft.core.BlockPos(272, y + dy, 262), net.minecraft.world.level.block.Blocks.TARGET.defaultBlockState());
            });
        }
        int per = 60, gi2 = (t - 10) / per, k = (t - 10) % per;
        if (t < 10) return;
        if (gi2 >= guns.length) {
            key(o.keyUse, false);
            o.hideGui = false;
            liveDone = true;
            return;
        }
        Item it = guns[gi2];
        String n = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getPath();
        switch (k) {
            case 0 -> AutoTestClient.serverKeepPub(mc, sp -> {
                ItemStack st = new ItemStack(it);
                if (it instanceof GunItem g) GunItem.setAmmo(st, g.magazine(st));
                sp.stopRiding();
                sp.getInventory().selected = 0;
                sp.getInventory().setItem(0, st);
                sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), -90f, 0f);
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
            });
            case 26 -> AutoTestClient.shotPub(mc, "ads_" + n + "_0hold");
            case 28 -> key(o.keyAttack, true);
            case 29 -> key(o.keyAttack, false);
            case 34 -> {
                AutoTestClient.shotPub(mc, "ads_" + n + "_1hip");
                if (mc.player != null) mc.player.setXRot(0f);
            }
            case 36 -> key(o.keyUse, true);
            case 50 -> AutoTestClient.shotPub(mc, "ads_" + n + "_2ads");
            case 51 -> key(o.keyUse, false);
            default -> {}
        }
    }

    // ── v0.43 새 총 실사격 ──
    static int ngHits0, ngAmmo0;
    static java.util.List<Integer> ngMobs = new java.util.ArrayList<>();

    static void ngGive(Minecraft mc, Item it, int ammo, ItemStack extra) {
        AutoTestClient.serverKeepPub(mc, sp -> {
            ItemStack s = new ItemStack(it);
            GunItem.setAmmo(s, ammo);
            sp.getInventory().selected = 0;
            sp.getInventory().setItem(0, s);
            if (extra != null) sp.getInventory().setItem(8, extra.copy());
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
        });
    }

    /** 앞쪽 dist 칸에 움직이지 않는 변명자(햇빛에 안 탐) n 마리 */
    static void ngMobs(Minecraft mc, double dist, int n) {
        AutoTestClient.serverKeepPub(mc, sp -> {
            var sl = sp.serverLevel();
            for (int id : ngMobs) {
                var e = sl.getEntity(id);
                if (e != null) e.discard();
            }
            ngMobs.clear();
            sp.setXRot(2f);
            sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), 2f);
            var look = net.minecraft.world.phys.Vec3.directionFromRotation(0, sp.getYRot());
            var side = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x);
            for (int i = 0; i < n; i++) {
                var m = net.minecraft.world.entity.EntityType.VINDICATOR.create(sl);
                var p = sp.position().add(look.scale(dist)).add(side.scale((i - (n - 1) / 2.0) * 1.6));
                m.moveTo(p.x, sp.getY(), p.z, sp.getYRot() + 180f, 0);
                m.setNoAi(true);
                m.setPersistenceRequired();
                sl.addFreshEntity(m);
                ngMobs.add(m.getId());
            }
        });
    }

    static void ngReport(Minecraft mc, String tag) {
        AutoTestClient.serverKeepPub(mc, sp -> {
            var sl = sp.serverLevel();
            StringBuilder b = new StringBuilder();
            for (int id : ngMobs) {
                var e = sl.getEntity(id);
                b.append(e instanceof net.minecraft.world.entity.LivingEntity le ? String.format("%.0f%s ", le.getHealth(), le.isOnFire() ? "F" : "") : "dead ");
            }
            System.out.println("[AUTOTEST] v430 " + tag + " ammo=" + GunItem.ammo(sp.getMainHandItem()) + " mobs=" + b + " serverShots=" + GunItem.serverShots
                    + " flameFx=" + com.tycooncraft.client.FlameFx.emitted + " fp=" + com.tycooncraft.client.FlameFx.fromFp + " tp=" + com.tycooncraft.client.FlameFx.fromTp
                    + " srv=" + com.tycooncraft.client.FlameFx.fromServer + " loops=" + com.tycooncraft.client.FlameFx.loopsStarted + "/" + com.tycooncraft.client.FlameFx.loopsEnded
                    + " looping=" + com.tycooncraft.client.FlameFx.looping(mc.player.getId())
                    + " flameTicks=" + com.tycooncraft.gun.FlamethrowerItem.FLAME_TICKS + " flameHits=" + com.tycooncraft.gun.FlamethrowerItem.FLAME_HITS
                    + " fires=" + com.tycooncraft.gun.FlamethrowerItem.FIRES_LIT + " spin=" + com.tycooncraft.client.gun.GunInput.spin
                    + " heat=" + GunViewModel.barrelSmokes + " fuel=" + sp.getInventory().countItem(ModItems.FUEL_CANISTER.get())
                    + String.format(" speed=%.3f", mc.player.getDeltaMovement().horizontalDistance()) + " rejected=" + GunItem.rejectedShots);
        });
    }

    static void newGunTest(Minecraft mc) {
        var o = mc.options;
        int t = liveT - 6000;
        if (t >= 70 && t < 160 && t % 2 == 0) AutoTestClient.serverKeepPub(mc, sp -> com.tycooncraft.blackmarket.Undercity.tick(sp.serverLevel()));
        switch (t) {
            case 1 -> {
                o.hideGui = false;
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var sl = sp.serverLevel();
                    sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    sp.getAbilities().flying = false;
                    sp.onUpdateAbilities();
                    sl.setDayTime(6000);
                    sl.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, sl.getServer());
                    sl.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                    for (int cx = 16; cx <= 20; cx++) for (int cz = 14; cz <= 18; cz++) sl.getChunk(cx, cz);
                    int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 262, 262);
                    sp.teleportTo(sl, 262.5, y, 262.5, -90f, 2f);
                    sp.setHealth(sp.getMaxHealth());
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 99999, 4, false, false));
                    sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 99999, 0, false, false));
                });
            }
            // ① 경기관총: 연사 → 멈춘 뒤 총열 연기
            case 10 -> ngGive(mc, ModItems.LMG.get(), 100, null);
            case 12 -> ngMobs(mc, 12, 3);
            case 30 -> key(o.keyAttack, true);
            case 44 -> AutoTestClient.shotPub(mc, "ng_lmg_fire");
            case 62 -> {
                key(o.keyAttack, false);
                ngReport(mc, "lmg_after");
            }
            case 90 -> AutoTestClient.shotPub(mc, "ng_lmg_smoke");
            case 92 -> key(o.keyShift, true);
            case 96 -> AutoTestClient.serverKeepPub(mc, sp -> System.out.println("[AUTOTEST] v430 lmg braced crouch=" + sp.isCrouching()
                    + " mult=" + ((GunItem) ModItems.LMG.get()).braced(sp, sp.getMainHandItem()) + " rifleMult=" + ((GunItem) ModItems.RIFLE.get()).braced(sp, new ItemStack(ModItems.RIFLE.get()))));
            case 98 -> key(o.keyShift, false);
            // ② 미니건: 1초 예열 전엔 안 나감
            case 110 -> ngGive(mc, ModItems.MINIGUN.get(), 200, null);
            case 112 -> ngMobs(mc, 12, 3);
            case 130 -> key(o.keyAttack, true);
            case 138 -> {
                ngReport(mc, "minigun_spinning");   // 아직 발사 전 (탄 200)
                AutoTestClient.shotPub(mc, "ng_minigun_spin");
            }
            case 165 -> AutoTestClient.shotPub(mc, "ng_minigun_fire");
            case 170 -> AutoTestClient.shotPub(mc, "ng_minigun_fire2");
            case 175 -> {
                key(o.keyAttack, false);
                ngReport(mc, "minigun_after");
            }
            case 178 -> key(o.keyUp, true);
            case 186 -> ngReport(mc, "minigun_walk");
            case 187 -> key(o.keyUp, false);
            case 192 -> ngGive(mc, ModItems.RIFLE.get(), 30, null);
            case 196 -> key(o.keyUp, true);
            case 204 -> ngReport(mc, "rifle_walk");
            case 205 -> key(o.keyUp, false);
            // ③ 화염방사기
            case 215 -> ngGive(mc, ModItems.FLAMETHROWER.get(), 200, new ItemStack(ModItems.FUEL_CANISTER.get(), 1));
            case 217 -> {
                ngMobs(mc, 5, 3);
                AutoTestClient.serverKeepPub(mc, sp -> {   // 뒤쪽 나무 벽 (불 붙는지)
                    var sl = sp.serverLevel();
                    var look = net.minecraft.world.phys.Vec3.directionFromRotation(0, sp.getYRot());
                    var c = net.minecraft.core.BlockPos.containing(sp.position().add(look.scale(8)));
                    for (int dy = 0; dy < 3; dy++)
                        for (int dz = -3; dz <= 3; dz++) sl.setBlockAndUpdate(c.offset(0, dy, dz), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
                });
            }
            case 235 -> key(o.keyAttack, true);
            case 243 -> AutoTestClient.shotPub(mc, "ng_flame_fp");
            case 252 -> AutoTestClient.shotPub(mc, "ng_flame_fp2");
            case 262 -> {
                key(o.keyAttack, false);
                ngReport(mc, "flame_after");
            }
            case 266 -> AutoTestClient.shotPub(mc, "ng_flame_after");
            case 270 -> AutoTestClient.serverKeepPub(mc, sp -> GunItem.setAmmo(sp.getMainHandItem(), 0));
            case 274 -> KeyMapping.click(com.tycooncraft.client.gun.GunInput.RELOAD.getKey());
            case 290 -> AutoTestClient.shotPub(mc, "ng_flame_reload");
            case 345 -> ngReport(mc, "flame_reloaded");
            // 3인칭 화염
            case 350 -> {
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
                ngMobs(mc, 5, 2);
            }
            case 356 -> key(o.keyAttack, true);
            case 366 -> AutoTestClient.shotPub(mc, "ng_flame_tp");
            case 367 -> AutoTestClient.serverKeepPub(mc, sp -> sp.setYRot(sp.getYRot() + 90f));   // 옆에서 본 불길 (카메라는 뒤, 몸만 돌림)
            case 368 -> mc.player.setYRot(mc.player.getYRot() + 90f);
            case 371 -> AutoTestClient.shotPub(mc, "ng_flame_tp_side");
            case 372 -> { key(o.keyAttack, false); ngReport(mc, "flame_tp"); }
            case 374 -> { mc.player.setYRot(mc.player.getYRot() - 90f); AutoTestClient.serverKeepPub(mc, sp -> sp.setYRot(sp.getYRot() - 90f)); }
            case 378 -> {
                ngGive(mc, ModItems.MINIGUN.get(), 200, null);
                AutoTestClient.serverKeepPub(mc, sp -> sp.setYRot(sp.getYRot() + 60f));
            }
            case 384 -> key(o.keyAttack, true);
            case 412 -> AutoTestClient.shotPub(mc, "ng_minigun_tp");
            case 416 -> {
                key(o.keyAttack, false);
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> sp.setYRot(sp.getYRot() - 60f));
            }
            // ④ 지정사수소총 조준경
            case 425 -> ngGive(mc, ModItems.DMR.get(), 10, null);
            case 427 -> ngMobs(mc, 30, 1);
            case 440 -> key(o.keyUse, true);
            case 456 -> AutoTestClient.shotPub(mc, "ng_dmr_scope");
            case 458 -> key(o.keyAttack, true);
            case 459 -> key(o.keyAttack, false);
            case 462 -> {
                key(o.keyUse, false);
                ngReport(mc, "dmr_after");
            }
            case 512 -> AutoTestClient.serverKeepPub(mc, sp -> {
                // 레시피·파츠·가격 확인
                StringBuilder b = new StringBuilder();
                for (Item it : new Item[]{ModItems.LMG.get(), ModItems.MINIGUN.get(), ModItems.DMR.get(), ModItems.FLAMETHROWER.get()}) {
                    boolean rec = com.tycooncraft.gun.GunCrafting.all().stream().anyMatch(r -> r.result().is(it));
                    int slots = com.tycooncraft.gun.GunCrafting.all().stream().filter(r -> r.result().is(it)).mapToInt(r -> r.needs().values().stream().mapToInt(Integer::intValue).sum()).findFirst().orElse(-1);
                    b.append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getPath()).append(" recipe=").append(rec).append("/").append(slots)
                            .append(" parts=").append(com.tycooncraft.gun.GunParts.supported(new ItemStack(it)).size()).append(" | ");
                }
                System.out.println("[AUTOTEST] v430 items " + b);
                // v0.43.9 보스 하향: 체력 15% · 주는 피해 10%
                var sl = sp.serverLevel();
                var boss = com.tycooncraft.registry.ModEntities.CARTEL_BOSS.get().create(sl);
                var golem = com.tycooncraft.registry.ModEntities.DESTROYER_GOLEM.get().create(sl);
                boss.moveTo(sp.getX() + 30, sp.getY(), sp.getZ());
                golem.moveTo(sp.getX() - 30, sp.getY(), sp.getZ());
                sl.addFreshEntity(boss);
                sl.addFreshEntity(golem);
                float hp0 = sp.getHealth();
                sp.invulnerableTime = 0;
                sp.hurt(sl.damageSources().mobAttack(golem), 10f);
                System.out.println("[AUTOTEST] v439 nerf bossHp=" + boss.getMaxHealth() + "/" + boss.getHealth() + " golemHp=" + golem.getMaxHealth()
                        + " coreHp=" + com.tycooncraft.mob.carrier.AerialDestroyer.CORE_HP + " dmgReduced=" + com.tycooncraft.mob.ModBossNerf.dmgReduced
                        + " reload rifle=" + ((GunItem) ModItems.RIFLE.get()).reloadTicks(new ItemStack(ModItems.RIFLE.get())) + " rt20=" + ((GunItem) ModItems.RT20.get()).reloadTicks(new ItemStack(ModItems.RT20.get()))
                        + " spreadScale=" + GunItem.SPREAD_SCALE);
                boss.discard();
                golem.discard();
                // v0.43.11: 정찰 12기 처치 → 플라잉 해금
                var prog = com.tycooncraft.mob.carrier.DestroyerProgress.get(sl.getServer());
                boolean before = com.tycooncraft.mob.carrier.DestroyerProgress.unlocked(sl.getServer());
                int k0 = prog.scoutKills;
                for (int i = 0; i < 12; i++) {
                    var sc = com.tycooncraft.registry.ModEntities.SCOUT_DESTROYER.get().create(sl);
                    sc.moveTo(sp.getX() + 6, sp.getY(), sp.getZ());
                    sl.addFreshEntity(sc);
                    sc.hurt(sl.damageSources().playerAttack(sp), 1000f);
                }
                var scout = com.tycooncraft.registry.ModEntities.SCOUT_DESTROYER.get().create(sl);
                sl.addFreshEntity(scout);
                System.out.println("[AUTOTEST] v4311 golemHp=" + golem.getMaxHealth() + " coreHp=" + com.tycooncraft.mob.carrier.AerialDestroyer.CORE_HP
                        + " unlockedBefore=" + before + " kills=" + k0 + "->" + prog.scoutKills + " unlockedAfter=" + com.tycooncraft.mob.carrier.DestroyerProgress.unlocked(sl.getServer())
                        + " scoutHp=" + scout.getMaxHealth() + " scoutAtk=" + scout.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                        + " golemNaturalInBiome=" + sl.getBiome(sp.blockPosition()).value().getMobSettings().getMobs(net.minecraft.world.entity.MobCategory.MONSTER).unwrap().stream().anyMatch(sd -> sd.type == com.tycooncraft.registry.ModEntities.DESTROYER_GOLEM.get()));
                float php = sp.getHealth();
                sp.removeAllEffects();
                sp.invulnerableTime = 0;
                sp.hurt(sl.damageSources().mobAttack(scout), (float) scout.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
                System.out.println("[AUTOTEST] v4313 dmg sniper=" + ((GunItem) ModItems.SNIPER.get()).damage(new ItemStack(ModItems.SNIPER.get()))
                        + " rt20=" + ((GunItem) ModItems.RT20.get()).damage(new ItemStack(ModItems.RT20.get())) + " vss=" + ((GunItem) ModItems.VSS.get()).damage(new ItemStack(ModItems.VSS.get()))
                        + " rifle=" + ((GunItem) ModItems.RIFLE.get()).damage(new ItemStack(ModItems.RIFLE.get())) + " dmr=" + ((GunItem) ModItems.DMR.get()).damage(new ItemStack(ModItems.DMR.get())));
                System.out.println("[AUTOTEST] v4312 scoutHp=" + scout.getMaxHealth() + " scoutHit=" + (php - sp.getHealth()) + " difficulty=" + sl.getDifficulty());
                sp.setHealth(sp.getMaxHealth());
                scout.discard();
            });
            case 520 -> {
                for (int id : ngMobs) AutoTestClient.serverKeepPub(mc, sp -> {
                    var e = sp.serverLevel().getEntity(id);
                    if (e != null) e.discard();
                });
                System.out.println("[AUTOTEST] v430 done flameParticles=" + com.tycooncraft.client.BulletFxAccess.flameMade());
                liveDone = true;
            }
            default -> {}
        }
    }

    static void missileTest(Minecraft mc) {
        var o = mc.options;
        int t = liveT - 4000;
        if (t > 0 && t < 60) return;
        if (t >= 60) t -= 55;
        switch (t) {
            case 0 -> {
                o.hideGui = true;
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var sl = sp.serverLevel();
                    sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                    sl.setDayTime(6000);
                    sl.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, sl.getServer());
                    msBase = msGround(sl, 170, 350);
                    sp.teleportTo(sl, 170.5, msBase.getY() + 6, 345.5, 0f, 20f);
                });
            }
            case 5 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var sl = sp.serverLevel();
                msT1 = msGround(sl, 170 + 260, 350);
                msT2 = msGround(sl, 170, 350 + 260);
                msT3 = msGround(sl, 170 - 200, 350);
                // 목표 1에 돌 건물 (크레이터 확인용)
                for (var p : net.minecraft.core.BlockPos.betweenClosed(msT1.offset(-6, 0, -6), msT1.offset(6, 10, 6)))
                    if (Math.abs(p.getX() - msT1.getX()) == 6 || Math.abs(p.getZ() - msT1.getZ()) == 6 || p.getY() == msT1.getY() + 10)
                        sl.setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
                // 목표 2 곁에 방공 포대 2대 (탄약 가득)
                for (int dx : new int[]{-5, 5}) {
                    var cp = msGround(sl, msT2.getX() + dx, msT2.getZ() + 8);
                    sl.setBlockAndUpdate(cp, com.tycooncraft.registry.ModBlocks.CIWS.get().defaultBlockState());
                    var ce = (com.tycooncraft.turret.CiwsBlockEntity) sl.getBlockEntity(cp);
                    for (int i = 0; i < 9; i++) ce.ammo().setItem(i, new ItemStack(ModItems.HEAVY_AMMO.get(), 64));
                }
                var l1 = msLauncher(sl, msBase, false);
                msLauncher(sl, msBase.offset(8, 0, 0), false);
                msLauncher(sl, msBase.offset(-8, 0, 0), true);
                int before = msSolid(sl, msT1.above(4), 8);
                System.out.println("[AUTOTEST] v420 setup base=" + msBase + " t1=" + msT1 + " t2=" + msT2 + " t3=" + msT3 + " solidT1=" + before
                        + " tooFar=" + l1.check(170 + 700, 350) + " tooClose=" + l1.check(175, 352) + " ok=" + l1.check(msT1.getX(), msT1.getZ()));
                // 제작 불발 판정 (확률 100%·0%로 강제해 확인)
                for (double pr : new double[]{1.0, 0.0}) {
                    com.tycooncraft.missile.MissileEvents.dudOverride = pr;
                    ItemStack m = new ItemStack(ModItems.MISSILE.get());
                    com.tycooncraft.missile.MissileEvents.onCraft(new net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent(sp, m, new net.minecraft.world.SimpleContainer(9)));
                    System.out.println("[AUTOTEST] v420 craft p=" + pr + " dud=" + com.tycooncraft.missile.MissileItem.isDud(m) + " name=" + m.getHoverName().getString());
                }
                com.tycooncraft.missile.MissileEvents.dudOverride = Double.NaN;
                var ss = sl.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET)
                        .get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("woodland_mansions"));
                if (ss != null && ss.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement rp)
                    System.out.println("[AUTOTEST] v422 mansion spacing=" + rp.spacing() + " separation=" + rp.separation());
                var rm = sl.getRecipeManager();
                for (String r : new String[]{"compressed_hdx", "missile_explosive", "missile", "missile_launcher"})
                    System.out.println("[AUTOTEST] v420 recipe " + r + "=" + rm.byKey(com.tycooncraft.TycoonCraft.id(r)).isPresent());
            });
            case 8 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var p = msBase;
                sp.teleportTo(sp.serverLevel(), p.getX() - 7.5, p.getY() + 4, p.getZ() - 8.5, -40f, 5f);
            });
            case 14 -> AutoTestClient.shotPub(mc, "v420_launcher");
            case 16 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 발사대 화면 (가까이 가서 열어야 안 닫힘)
                sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                sp.teleportTo(sp.serverLevel(), msBase.getX() + 0.5, msBase.getY() + 1, msBase.getZ() - 3.5, 0f, 10f);
                var be = (com.tycooncraft.missile.MissileLauncherBlockEntity) sp.serverLevel().getBlockEntity(msBase);
                sp.openMenu(be, buf -> {
                    buf.writeBlockPos(msBase);
                    buf.writeInt(msT1.getX());
                    buf.writeInt(msT1.getZ());
                });
            });
            case 22 -> {
                o.hideGui = false;
                AutoTestClient.shotPub(mc, "v420_gui");
            }
            case 24 -> {
                o.hideGui = true;
                if (mc.player != null) mc.player.closeContainer();
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var sl = sp.serverLevel();
                    sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                    var b0 = (com.tycooncraft.missile.MissileLauncherBlockEntity) sl.getBlockEntity(msBase);
                    var b1 = (com.tycooncraft.missile.MissileLauncherBlockEntity) sl.getBlockEntity(msBase.offset(8, 0, 0));
                    var b2 = (com.tycooncraft.missile.MissileLauncherBlockEntity) sl.getBlockEntity(msBase.offset(-8, 0, 0));
                    var r0 = b0.launch(sp, msT1.getX(), msT1.getZ());
                    var r1 = b1.launch(sp, msT2.getX(), msT2.getZ());
                    var r2 = b2.launch(sp, msT3.getX(), msT3.getZ());
                    var ms = sl.getEntitiesOfClass(com.tycooncraft.missile.BallisticMissile.class, new net.minecraft.world.phys.AABB(msBase).inflate(20));
                    for (var m : ms) if (Math.abs(m.targetX() - msT1.getX()) < 1) msM1 = m;
                    System.out.println("[AUTOTEST] v420 launch " + r0 + "," + r1 + "," + r2 + " missiles=" + ms.size() + " redstoneLeft=" + b0.inv().getItem(1).getCount()
                            + " missileLeft=" + b0.inv().getItem(0).isEmpty() + " again=" + b0.check(msT1.getX(), msT1.getZ()));
                    sp.teleportTo(sl, msBase.getX() + 14, msBase.getY() + 3, msBase.getZ() - 14, 45f, -25f);
                });
            }
            case 40 -> AutoTestClient.shotPub(mc, "v420_liftoff");
            case 41, 61, 81, 101, 121, 141, 161, 181, 201, 221, 241, 261 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var m = msM1;
                System.out.println("[AUTOTEST] v420 fly t=" + liveT + (m != null && !m.isRemoved() ? String.format(" pos=%.0f,%.0f,%.0f", m.getX(), m.getY(), m.getZ()) : " gone")
                        + " impacts=" + com.tycooncraft.missile.BallisticMissile.IMPACTS + " intercepts=" + com.tycooncraft.missile.BallisticMissile.INTERCEPTS
                        + " ciwsHits=" + com.tycooncraft.missile.BallisticMissile.CIWS_HITS + " duds=" + com.tycooncraft.missile.BallisticMissile.DUD_LANDINGS
                        + " removed=" + com.tycooncraft.missile.MegaBlast.BLOCKS_REMOVED + String.format(" maxMs=%.1f", com.tycooncraft.missile.MegaBlast.maxTickMs));
            });
            case 120 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 비행 중인 미사일 옆으로
                var m = msM1;
                if (m != null && !m.isRemoved()) {
                    var v = m.getDeltaMovement().normalize();
                    var side = v.cross(new net.minecraft.world.phys.Vec3(0, 1, 0)).normalize().scale(14);
                    var at = m.position().add(side).add(v.scale(6));
                    sp.teleportTo(sp.serverLevel(), at.x, at.y, at.z, 0, 0);
                    sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, m.position());
                }
            });
            case 122 -> AutoTestClient.shotPub(mc, "v420_flight");
            case 254 -> AutoTestClient.shotPub(mc, "v420_incoming");
            case 190 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 목표 1 내려다보기 (낙하·폭발 장면)
                var c = msT1;
                sp.teleportTo(sp.serverLevel(), c.getX() - 45.5, c.getY() + 30, c.getZ() - 45.5, -45f, 22f);
            });
            case 270 -> AutoTestClient.shotPub(mc, "v420_blast_wide");
            case 300 -> AutoTestClient.shotPub(mc, "v420_cloud");
            case 380 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var sl = sp.serverLevel();
                int after = msSolid(sl, msT1.above(4), 8);
                int depth = 0;
                for (int y = msT1.getY(); y > msT1.getY() - 40; y--) {
                    if (!sl.getBlockState(new net.minecraft.core.BlockPos(msT1.getX(), y, msT1.getZ())).isAir()) break;
                    depth++;
                }
                int w = 0;
                for (int x = 0; x < 40; x++) {
                    if (!sl.getBlockState(new net.minecraft.core.BlockPos(msT1.getX() + x, msT1.getY() - 1, msT1.getZ())).isAir()) break;
                    w++;
                }
                int t2solid = msSolid(sl, msT2.above(2), 4), t3solid = msSolid(sl, msT3.below(3), 4);
                System.out.println("[AUTOTEST] v420 blastMs=" + String.format("%.1f carve=%.1f cloud=%.1f", com.tycooncraft.missile.MegaBlast.maxTickMs, com.tycooncraft.missile.MegaBlast.maxCarveMs, com.tycooncraft.missile.MegaBlast.maxCloudMs) + " removed=" + com.tycooncraft.missile.MegaBlast.BLOCKS_REMOVED);
                System.out.println("[AUTOTEST] v420 crater solidT1=" + after + " depth=" + depth + " radiusAtSurface=" + w + " t2solid=" + t2solid + " t3solid=" + t3solid
                        + " started=" + com.tycooncraft.missile.MegaBlast.STARTED + " ciwsKills=" + com.tycooncraft.turret.Interceptor.KILLS);
                var c = msT1;
                sp.teleportTo(sl, c.getX() - 30.5, c.getY() + 26, c.getZ() - 30.5, -45f, 35f);
            });
            case 386 -> AutoTestClient.shotPub(mc, "v420_crater");
            case 390, 430 -> AutoTestClient.serverKeepPub(mc, sp -> {   // 즉사 판정: 풀 네더라이트(보호 IV)+저항 IV 플레이어, 여러 몹
                var sl = sp.serverLevel();
                boolean near = liveT - 4055 == 390;
                var c = msGround(sl, 170, near ? 150 : 50);
                for (int cx = -4; cx <= 4; cx++) for (int cz = -4; cz <= 4; cz++) sl.getChunk((c.getX() >> 4) + cx, (c.getZ() >> 4) + cz);
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.setHealth(sp.getMaxHealth());
                var reg = sl.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
                var prot = reg.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION);
                var blast = reg.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.BLAST_PROTECTION);
                net.minecraft.world.item.Item[] arm = {net.minecraft.world.item.Items.NETHERITE_HELMET, net.minecraft.world.item.Items.NETHERITE_CHESTPLATE,
                        net.minecraft.world.item.Items.NETHERITE_LEGGINGS, net.minecraft.world.item.Items.NETHERITE_BOOTS};
                net.minecraft.world.entity.EquipmentSlot[] sl4 = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                        net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
                for (int i = 0; i < 4; i++) {
                    ItemStack st = new ItemStack(arm[i]);
                    st.enchant(i == 1 ? blast : prot, 4);
                    sp.setItemSlot(sl4[i], st);
                }
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 400, 3));
                double pd = near ? 12 : 30;
                sp.teleportTo(sl, c.getX() + pd + 0.5, c.getY(), c.getZ() + 0.5, 90f, 0f);
                java.util.List<net.minecraft.world.entity.LivingEntity> mobs = new java.util.ArrayList<>();
                if (near) {
                    Object[][] spec = {{net.minecraft.world.entity.EntityType.ZOMBIE, 5}, {net.minecraft.world.entity.EntityType.IRON_GOLEM, 20},
                            {net.minecraft.world.entity.EntityType.WARDEN, 30}, {com.tycooncraft.registry.ModEntities.DESTROYER_GOLEM.get(), 45},
                            {net.minecraft.world.entity.EntityType.ZOMBIE, 50}};
                    for (Object[] sp2 : spec) {
                        @SuppressWarnings("unchecked") var type = (net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity>) sp2[0];
                        var m = type.create(sl);
                        int dz = (Integer) sp2[1];
                        m.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + dz + 0.5, 0, 0);
                        if (m instanceof net.minecraft.world.entity.Mob mm) mm.setNoAi(true);
                        boolean added = sl.addFreshEntity(m);
                        if (!added) System.out.println("[AUTOTEST] v421 notAdded " + m.getType().toShortString());
                        mobs.add(m);
                    }
                }
                float hp0 = sp.getHealth();
                System.out.println("[AUTOTEST] v421 pre player=" + sp.position() + " c=" + c + " mode=" + sp.gameMode.getGameModeForPlayer() + " invul=" + sp.getAbilities().invulnerable);
                com.tycooncraft.missile.MegaBlast.start(sl, net.minecraft.world.phys.Vec3.atBottomCenterOf(c), null);
                StringBuilder sb = new StringBuilder();
                for (var m : mobs) sb.append(m.getType().toShortString()).append("@").append((int) m.distanceTo(sp) - 0).append(m.isAlive() ? "=ALIVE " : "=dead ");
                System.out.println("[AUTOTEST] v421 lethal playerDist=" + (int) pd + String.format(" hp %.1f→%.1f", hp0, sp.getHealth()) + " dead=" + sp.isDeadOrDying()
                        + " mobs: " + sb + " killedMobs=" + com.tycooncraft.missile.MegaBlast.KILLED_MOBS + " killedPlayers=" + com.tycooncraft.missile.MegaBlast.KILLED_PLAYERS);
            });
            case 396, 400, 404, 408, 412, 416, 420, 440, 444 -> {
                if (mc.player != null && (mc.player.isDeadOrDying() || mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen)) {
                    mc.player.respawn();
                    mc.setScreen(null);
                    System.out.println("[AUTOTEST] v421 respawn t=" + liveT);
                }
            }
            case 424 -> AutoTestClient.serverKeepPub(mc, sp -> {
                sp.removeAllEffects();
                System.out.println("[AUTOTEST] v421 afterRespawn alive=" + sp.isAlive());
            });
            case 450 -> liveDone = true;
            default -> {
            }
        }
    }

    static int gapT = -1;
    // 이음새 점검 컷: {차=0/헬기=1, 카메라 lx,ly,lz, 보는 곳 tx,ty,tz}
    static final double[][] GAPS = {
            {0, -2.2, 1.6, -3.4, -0.6, 0.7, -2.0}, {0, 2.2, 1.6, -3.4, 0.6, 0.7, -2.0}, {0, -2.4, 2.4, -1.2, -0.7, 1.2, -1.0},
            {0, -2.6, 1.3, 3.2, -0.7, 0.6, 2.0}, {0, 2.4, 2.6, 2.0, 0.6, 1.4, 0.6}, {0, 0.0, 3.4, 0.2, 0.0, 1.6, 0.0},
            {0, -2.8, 0.6, -1.4, -0.9, 0.5, -1.4}, {0, -2.8, 0.6, 1.4, -0.9, 0.5, 1.4}, {0, 0.0, 1.2, -4.0, 0.0, 0.7, -2.3},
            {1, -3.6, 1.6, -5.0, -0.4, 1.0, -2.6}, {1, 3.6, 2.2, -4.6, 0.4, 1.4, -2.4}, {1, -3.8, 3.4, -1.0, -0.6, 2.0, -0.6},
            {1, -4.0, 0.4, -1.5, -0.6, 0.5, -1.2}, {1, -4.0, 2.6, 2.6, 0, 2.0, 2.8}, {1, 3.6, 3.0, 4.6, 0, 2.0, 4.6},
            {1, 0.0, 1.2, -6.0, 0.0, 1.0, -2.8}, {1, -2.0, 4.6, 0.4, 0, 2.2, -0.4},
    };

    static void gapTick(Minecraft mc) {
        int i = gapT / 6, ph = gapT % 6;
        gapT++;
        if (i >= GAPS.length) {
            gapT = -1;
            liveDone = true;
            return;
        }
        double[] g = GAPS[i];
        if (ph == 0) AutoTestClient.serverKeepPub(mc, sp -> {
            sp.serverLevel().setDayTime(6000);
            cam(sp, g[0] == 0 ? vvCar : vvHeli, g[1], g[2], g[3], g[4], g[5], g[6]);
        });
        if (ph == 4) AutoTestClient.shotPub(mc, "gap_" + i);
    }

    static void vehView(Minecraft mc) {
        var o = mc.options;
        int t = liveT - 2000;
        if (t > 0 && t < 60) return;          // 멀리 순간이동한 뒤 청크 로딩 대기
        if (t >= 60) t -= 55;
        if (vvPend > 0 && --vvPend == 0) vvRideNow(mc);
        if (gapT >= 0) {
            liveT--;
            gapTick(mc);
            return;
        }
        switch (t) {
            case 0 -> {
                o.hideGui = true;
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    var sl = sp.serverLevel();
                    sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                    int y = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 170, 350);
                    sp.teleportTo(sl, 170.5, y + 3, 350.5, 0f, 0f);
                });
            }
            case 5 -> AutoTestClient.serverKeepPub(mc, sp -> {
                var sl = sp.serverLevel();
                sl.setDayTime(6000);
                for (int cx = 9; cx <= 12; cx++) for (int cz = 20; cz <= 24; cz++) sl.getChunk(cx, cz);
                var base = sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, new net.minecraft.core.BlockPos(170, 0, 350));
                var c = com.tycooncraft.registry.ModEntities.CAR.get().create(sl);
                c.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 90f, 0);
                c.setFuel(5000);
                sl.addFreshEntity(c);
                vvCar = c;
                var h = com.tycooncraft.registry.ModEntities.HELICOPTER.get().create(sl);
                h.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 18.5, 90f, 0);
                h.setFuel(5000);
                sl.addFreshEntity(h);
                vvHeli = h;
                System.out.println("[AUTOTEST] vv spawn at " + base);
                cam(sp, c, -3.4, 1.7, -4.4, 0, 0.6, 0);
            });
            case 10 -> {
                AutoTestClient.shotPub(mc, "vv_car_f34");
                if (System.getenv("TC_GAPS") != null) gapT = 0;
            }
            case 12 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, vvCar, 3.6, 1.8, 4.4, 0, 0.6, 0));
            case 18 -> AutoTestClient.shotPub(mc, "vv_car_r34");
            case 20 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, vvCar, -1.6, 1.0, -4.0, 0, 0.7, -2.0));
            case 23 -> AutoTestClient.shotPub(mc, "vv_car_front");
            case 24 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, vvCar, -6.2, 1.0, 0.05, 0, 0.7, 0.0));
            case 27 -> AutoTestClient.shotPub(mc, "vv_car_side");
            case 28 -> vvRide(mc, vvCar, 0, 0, 8f);
            case 34 -> {
                vvLook(mc, vvCar, 0, 8f);
                if (System.getenv("TC_DRIFT") != null) {
                    AutoTestClient.serverKeepPub(mc, sp -> {   // 넓은 평지로
                        var sl = sp.serverLevel();
                        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
                            var bp = vvCar.blockPosition().offset(x * 4, -1, z * 4);
                            for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 4; dz++) {
                                sl.setBlockAndUpdate(bp.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                                for (int dy = 1; dy <= 4; dy++) sl.setBlockAndUpdate(bp.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                            }
                        }
                    });
                    driftT = 0;
                }
            }
            case 36 -> {
                if (System.getenv("TC_DRIFT") != null) {
                    liveT--;   // 드리프트 측정 동안 여기서 머묾
                    driftTick(mc);
                    return;
                }
                AutoTestClient.shotPub(mc, "vv_car_drv");
            }
            case 38 -> vvLook(mc, vvCar, 70, 15f);
            case 41 -> AutoTestClient.shotPub(mc, "vv_car_drv_r");
            case 43 -> vvLook(mc, vvCar, -80, 10f);
            case 46 -> AutoTestClient.shotPub(mc, "vv_car_drv_l");
            case 48 -> {
                vvLook(mc, vvCar, 0, 15f);
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 54 -> {
                AutoTestClient.shotPub(mc, "vv_car_tp");
                System.out.println("[AUTOTEST] vv tp spec=" + mc.player.isSpectator() + " invis=" + mc.player.isInvisible() + " veh=" + mc.player.getVehicle()
                        + String.format(" pY=%.2f vY=%.2f", mc.player.getY(), mc.player.getVehicle() == null ? 0 : mc.player.getVehicle().getY()) + " cam=" + mc.gameRenderer.getMainCamera().isDetached());
            }
            case 56 -> o.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 61 -> AutoTestClient.shotPub(mc, "vv_car_tp_full");
            case 62 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {   // 뒷좌석 시점: 운전석엔 더미, 관전 카메라를 뒷좌석 눈높이에
                    sp.stopRiding();
                    var g = com.tycooncraft.registry.ModEntities.GANGSTER.get().create(sp.serverLevel());
                    g.moveTo(vvCar.getX(), vvCar.getY(), vvCar.getZ(), vvCar.getYRot(), 0);
                    g.setNoAi(true);
                    sp.serverLevel().addFreshEntity(g);
                    g.startRiding(vvCar, true);
                    vvDummies.add(g);
                    sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                    cam(sp, vvCar, -14 / 32.0, 14 / 32.0 + 1.02, 27 / 32.0, -10 / 32.0, 1.25, -3.0);
                });
            }
            case 68 -> AutoTestClient.shotPub(mc, "vv_car_rear");
            case 74 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                AutoTestClient.serverKeepPub(mc, sp -> {
                    sp.stopRiding();
                    for (var d : vvDummies) d.discard();
                    vvDummies.clear();
                    sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                    cam(sp, vvHeli, -8.5, 4.2, -9.0, 0, 1.6, 1.0);
                });
            }
            case 82 -> AutoTestClient.shotPub(mc, "vv_heli_f34");
            case 84 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, vvHeli, 9.0, 3.6, 10.0, 0, 1.8, 2.0));
            case 90 -> AutoTestClient.shotPub(mc, "vv_heli_r34");
            case 92 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, vvHeli, -12.5, 2.0, 1.5, 0, 1.6, 1.5));
            case 98 -> AutoTestClient.shotPub(mc, "vv_heli_side");
            case 100 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, vvHeli, 0.8, 2.0, -7.0, 0, 1.4, 0));
            case 106 -> AutoTestClient.shotPub(mc, "vv_heli_front");
            case 108 -> vvRide(mc, vvHeli, 0, 0, 10f);
            case 114 -> vvLook(mc, vvHeli, 0, 10f);
            case 116 -> AutoTestClient.shotPub(mc, "vv_heli_pilot");
            case 118 -> vvLook(mc, vvHeli, 75, 10f);
            case 121 -> AutoTestClient.shotPub(mc, "vv_heli_pilot_r");
            case 123 -> vvLook(mc, vvHeli, -75, 10f);
            case 126 -> AutoTestClient.shotPub(mc, "vv_heli_pilot_l");
            case 128 -> vvLook(mc, vvHeli, 0, 40f);
            case 131 -> AutoTestClient.shotPub(mc, "vv_heli_pilot_dn");
            case 133 -> {
                vvLook(mc, vvHeli, 0, 15f);
                o.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case 139 -> AutoTestClient.shotPub(mc, "vv_heli_tp");
            case 141 -> {
                o.setCameraType(CameraType.FIRST_PERSON);
                vvRide(mc, vvHeli, 1, 0, 10f);
            }
            case 147 -> AutoTestClient.serverKeepPub(mc, sp -> {
                sp.stopRiding();
                sp.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                cam(sp, vvHeli, -13 / 32.0, 22 / 32.0 + 1.02, -8 / 32.0, -10 / 32.0, 1.4, -4.0);
            });
            case 149 -> AutoTestClient.shotPub(mc, "vv_heli_cabin");
            case 151 -> AutoTestClient.serverKeepPub(mc, sp -> cam(sp, vvHeli, -13 / 32.0, 22 / 32.0 + 1.02, -8 / 32.0, -4.0, 1.4, 0.0));
            case 154 -> AutoTestClient.shotPub(mc, "vv_heli_cabin_l");
            case 156 -> {
                AutoTestClient.serverKeepPub(mc, sp -> {
                    sp.stopRiding();
                    for (var d : vvDummies) d.discard();
                    vvDummies.clear();
                });
                liveDone = true;
            }
            default -> {
            }
        }
    }
    static net.minecraft.core.BlockPos lavaC, leafBase;
    static float lavaYaw0;
    static int ctlAmmo0;

    /** 조준 자세 보정: 총마다 후보 오프셋을 걸고 찍음 (TC_ADSCAL) */
    static final String[] CAL_GUNS = {"rifle", "pistol", "smg", "shotgun", "judge", "rpg", "sniper_noscope"};
    static float[][] calVariants() {
        String v = System.getenv("TC_ADSVAR");
        java.util.List<float[]> out = new java.util.ArrayList<>();
        if (v != null) for (String part : v.split(";")) {
            String[] n = part.split(",");
            float[] f = new float[5];
            for (int i = 0; i < 5; i++) f[i] = Float.parseFloat(n[i]);
            out.add(f);
        }
        return out.toArray(new float[0][]);
    }

    static void adsCal(Minecraft mc, int t) {
        float[][] vs = calVariants();
        int per = 8 + vs.length * 3;
        int gi = t / per, k = t % per;
        String[] guns = System.getenv("TC_ADSGUNS") != null ? System.getenv("TC_ADSGUNS").split(",") : CAL_GUNS;
        if (gi >= guns.length) {
            com.tycooncraft.client.gun.GunViewModel.DEBUG_ADS = null;
            KeyMapping.set(mc.options.keyUse.getKey(), false);
            liveDone = true;
            return;
        }
        String gun = guns[gi];
        if (k == 0) {
            KeyMapping.set(mc.options.keyUse.getKey(), false);
            AutoTestClient.serverKeepPub(mc, sp -> {
                var item = switch (gun) {
                    case "pistol" -> ModItems.PISTOL.get();
                    case "smg" -> ModItems.SMG.get();
                    case "shotgun" -> ModItems.SHOTGUN.get();
                    case "judge" -> ModItems.JUDGE.get();
                    case "rpg" -> ModItems.RPG.get();
                    case "sniper_noscope" -> ModItems.RT20.get();
                    default -> ModItems.RIFLE.get();
                };
                ItemStack st = new ItemStack(item);
                GunItem.setAmmo(st, 5);
                sp.getInventory().setItem(sp.getInventory().selected, st);
                sp.setXRot(0);
            });
        }
        if (k == 4) KeyMapping.set(mc.options.keyUse.getKey(), true);
        if (k >= 8) {
            int vi = (k - 8) / 3, sub = (k - 8) % 3;
            if (sub == 0) com.tycooncraft.client.gun.GunViewModel.DEBUG_ADS = vs[vi];
            if (sub == 2) AutoTestClient.shotPub(mc, "adscal_" + gun + "_" + vi);
        }
    }

    /** 이 모드의 키 중 Q·E 에 묶인 게 있는지 */
    static String qeBound(Minecraft mc) {
        StringBuilder b = new StringBuilder();
        for (var k : mc.options.keyMappings)
            if (k.getName().contains("tycooncraft") && (k.getKey().getValue() == org.lwjgl.glfw.GLFW.GLFW_KEY_Q || k.getKey().getValue() == org.lwjgl.glfw.GLFW.GLFW_KEY_E)) b.append(k.getName()).append(' ');
        return b.length() == 0 ? "none" : b.toString();
    }
    static int leafCount, broken0;
    static net.minecraft.world.entity.Entity golem, mech;

    /** 프로토 디스트로이어 모델의 팔 회전 (렌더된 직후 값) */
    static String protoArmInfo() {
        Object r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mech);
        if (r instanceof com.tycooncraft.client.mech.ProtoClient.Renderer pr) {
            var b = pr.getModel().bones();
            return String.format("armYaw=%.2f/%.2f riderRel=%.1f", b.get("arm_left").yRot, b.get("arm_right").yRot,
                    net.minecraft.util.Mth.wrapDegrees(Minecraft.getInstance().player.getYRot() - ((net.minecraft.world.entity.LivingEntity) mech).yBodyRot));
        }
        return "?";
    }

    /** 바이크 기준 로컬 위치(+x 오른쪽, +z 뒤)에 카메라를 두고 로컬 목표점을 바라봄 */
    static void cam(net.minecraft.server.level.ServerPlayer sp, net.minecraft.world.entity.Entity b, double lx, double ly, double lz, double tx, double ty, double tz) {
        var v = (com.tycooncraft.vehicle.VehicleEntity) b;
        var c = b.position().add(v.toWorld(new net.minecraft.world.phys.Vec3(lx, 0, lz))).add(0, ly, 0);
        var t = b.position().add(v.toWorld(new net.minecraft.world.phys.Vec3(tx, 0, tz))).add(0, ty, 0);
        var d = t.subtract(c);
        float yaw = (float) (Math.atan2(-d.x, d.z) * 180 / Math.PI);
        float pitch = (float) (-Math.atan2(d.y, d.horizontalDistance()) * 180 / Math.PI);
        sp.teleportTo(sp.serverLevel(), c.x, c.y - sp.getEyeHeight(), c.z, yaw, pitch);
    }
    static java.util.List<net.minecraft.world.entity.Mob> aimMobs = new java.util.ArrayList<>();

    static void mobAimSetup(net.minecraft.server.level.ServerPlayer sp) {
        var sl = sp.serverLevel();
        var base = sl.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sp.blockPosition().offset(-40, 0, 0));
        sp.stopRiding();
        sp.teleportTo(sl, base.getX() - 8.5, base.getY() + 1, base.getZ() - 1.5, 160f, 20f);
        sp.getAbilities().flying = false;
        aimMobs.clear();
        com.tycooncraft.gun.MobMag.testMag = 2;   // 두 발마다 재장전 (재장전 동작 확인용)
        net.minecraft.world.entity.EntityType<?>[] types = {com.tycooncraft.registry.ModEntities.GANGSTER.get(), com.tycooncraft.registry.ModEntities.ENFORCER.get(),
                com.tycooncraft.registry.ModEntities.MARKSMAN.get(), com.tycooncraft.registry.ModEntities.MERCENARY.get(), com.tycooncraft.registry.ModEntities.VILLAGE_GUARD.get()};
        for (int i = 0; i < types.length; i++) {
            var e = types[i].create(sl);
            if (!(e instanceof net.minecraft.world.entity.Mob m)) continue;
            m.moveTo(base.getX() - 6.5, base.getY(), base.getZ() - 4.5 - i * 3.0, -90f, 0);
            m.finalizeSpawn(sl, sl.getCurrentDifficultyAt(m.blockPosition()), net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED, null);
            m.setPersistenceRequired();
            sl.addFreshEntity(m);
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(sl);
            z.moveTo(base.getX() - 20.5, base.getY(), base.getZ() - 4.5 - i * 3.0, 90f, 0);
            z.setNoAi(true);
            z.setInvulnerable(true);
            z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
            sl.addFreshEntity(z);
            m.setTarget(z);
            aimMobs.add(m);
            aimMobs.add(z);
        }
    }

    static void mobAimCheck(net.minecraft.server.level.ServerPlayer sp) {
        StringBuilder b = new StringBuilder();
        for (var m : aimMobs)
            if (!(m instanceof net.minecraft.world.entity.monster.Zombie))
                b.append(m.getType().toShortString()).append(":agg=").append(m.isAggressive()).append(",tgt=").append(m.getTarget() != null).append(' ');
        System.out.println("[AUTOTEST] v351 mobAim " + b + " clientAim=" + clientAimInfo() + " mobReloads=" + com.tycooncraft.gun.MobMag.reloads);
        for (var m : aimMobs) m.discard();
        com.tycooncraft.gun.MobMag.testMag = 0;
    }

    static String clientAimInfo() {
        Minecraft mc = Minecraft.getInstance();
        StringBuilder b = new StringBuilder();
        for (var m : aimMobs) {
            var ce = mc.level.getEntity(m.getId());
            if (ce instanceof net.minecraft.world.entity.Mob cm && !(cm instanceof net.minecraft.world.entity.monster.Zombie))
                b.append(String.format("%.2f", com.tycooncraft.client.GunAnim.aim(cm))).append(cm.isAggressive() ? "A" : "-").append(',');
        }
        return b.toString();
    }

    static int countCasings(Minecraft mc) {
        return GunViewModel.ejected;
    }

    static void key(KeyMapping k, boolean down) {
        KeyMapping.set(k.getKey(), down);
    }
}
