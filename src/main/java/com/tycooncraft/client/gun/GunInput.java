package com.tycooncraft.client.gun;

import com.mojang.blaze3d.platform.InputConstants;
import com.tycooncraft.TycoonCraft;
import com.tycooncraft.gun.GunActionPayload;
import com.tycooncraft.gun.GunItem;
import com.tycooncraft.registry.ModItems;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;

/**
 * v0.38 총 조작 (TaCZ 식).
 * 좌클릭 발사 — 단발은 한 번에 한 발, 연사는 누르는 동안, 점사는 3발 / 우클릭(누르는 동안) 조준 — 스코프 총은 스코프 화면.
 * 조준 중에도 연사 가능 / R 재장전 / B 사격 모드 / Z 파츠 화면. Q·E 는 쓰지 않음.
 */
@EventBusSubscriber(modid = TycoonCraft.MODID, value = Dist.CLIENT)
public final class GunInput {
    public static final String CATEGORY = "key.categories.tycooncraft.gun";

    /** 총을 오른손에 들고 있을 때만 켜지는 키 (차량 하강 Z 와 겹쳐도 충돌 아님) */
    public static final IKeyConflictContext HOLDING_GUN = new IKeyConflictContext() {
        @Override
        public boolean isActive() {
            LocalPlayer p = Minecraft.getInstance().player;
            return Minecraft.getInstance().screen == null && p != null && p.getMainHandItem().getItem() instanceof GunItem && !controlling(p);
        }

        @Override
        public boolean conflicts(IKeyConflictContext other) {
            return other == this;
        }
    };

    public static final KeyMapping RELOAD = new KeyMapping("key.tycooncraft.gun_reload", HOLDING_GUN, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping FIRE_MODE = new KeyMapping("key.tycooncraft.gun_mode", HOLDING_GUN, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping ATTACH = new KeyMapping("key.tycooncraft.gun_attach", HOLDING_GUN, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);

    /** 지금 우클릭 조준 중 */
    public static boolean aiming;
    /** 조준 정도 0~1 (부드럽게) */
    public static float adsT, adsO;
    public static int shotsFired;

    private static boolean wasDown;
    private static long tick, nextShot, queuedUntil = -1;
    private static int burstLeft;
    private static boolean meleeThisClick;
    /** v0.43 미니건 총열 회전: 예열 0~1, 회전각(도) */
    public static float spin, spinAngle, spinAngleO;
    private static boolean spinning, flaming;
    private static long lastFlameTick = -99, loopAt;

    public static float spinAngle(float pt) {
        return spinAngleO + (spinAngle - spinAngleO) * pt;
    }

    /** 서버가 아직 탄 수를 갱신해 주지 않은 발사 (빈 탄창으로 헛쏘지 않게 미리 셈) */
    private static final ArrayDeque<Long> pending = new ArrayDeque<>();
    private static int lastSeenAmmo = -1;
    private static ItemStack lastStack = ItemStack.EMPTY;

    /** 탈것(차·메카 등)을 직접 조종 중이면 총 조작을 하지 않음 (그쪽 무기가 좌클릭을 씀) */
    static boolean controlling(LocalPlayer p) {
        Entity v = p.getVehicle();
        return v != null && v.getControllingPassenger() == p;
    }

    static GunItem gun(LocalPlayer p) {
        return p.getMainHandItem().getItem() instanceof GunItem g ? g : null;
    }

    public static boolean active(LocalPlayer p) {
        return p != null && gun(p) != null && !controlling(p) && !p.isSpectator();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        adsO = adsT;
        if (p == null || mc.level == null) {
            aiming = false;
            return;
        }
        tick++;
        spinAngleO = spinAngle;
        spinAngle += spin * 60f;
        if (spinAngle > 3600f) {
            spinAngle -= 3600f;
            spinAngleO -= 3600f;
        }
        if (!(p.getMainHandItem().getItem() instanceof com.tycooncraft.gun.MinigunItem)) {
            spin = Math.max(0f, spin - 0.05f);
            spinning = false;
        }
        boolean on = active(p);
        GunItem g = on ? gun(p) : null;
        ItemStack stack = p.getMainHandItem();
        boolean free = mc.screen == null && mc.mouseHandler.isMouseGrabbed();
        if (!mc.options.keyUse.isDown()) useHeld = false;
        aiming = on && free && !useHeld && mc.options.keyUse.isDown() && !(g.isDual() && !p.getOffhandItem().isEmpty());
        if (aiming) p.setSprinting(false);
        adsT += ((aiming ? 1f : 0f) - adsT) * 0.38f;

        while (RELOAD.consumeClick()) if (on) {
            g.startReload(p.level(), p, stack);
            PacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.RELOAD, 0));
        }
        while (FIRE_MODE.consumeClick()) if (on) PacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.MODE, 0));
        while (ATTACH.consumeClick()) if (on && p.getVehicle() == null) mc.setScreen(new GunAttachScreen());

        // ── 발사 ──
        if (!ItemStack.isSameItem(stack, lastStack)) {
            pending.clear();
            lastSeenAmmo = -1;
            burstLeft = 0;
            queuedUntil = -1;
        }
        lastStack = stack;
        if (!on) {
            wasDown = false;
            burstLeft = 0;
            return;
        }
        int ammo = GunItem.ammo(stack);
        if (lastSeenAmmo >= 0 && ammo < lastSeenAmmo) for (int i = 0; i < lastSeenAmmo - ammo && !pending.isEmpty(); i++) pending.pollFirst();
        if (ammo > lastSeenAmmo && lastSeenAmmo >= 0) pending.clear();   // 재장전됨
        lastSeenAmmo = ammo;
        while (!pending.isEmpty() && tick - pending.peekFirst() > 12) pending.pollFirst();
        int predicted = p.getAbilities().instabuild ? ammo : ammo - pending.size();

        boolean down = free && mc.options.keyAttack.isDown() && !meleeThisClick;
        if (!mc.options.keyAttack.isDown()) meleeThisClick = false;
        // v0.43 미니건: 누르고 있으면 총열이 돌며 예열, 다 돌아야 발사
        boolean minigun = g instanceof com.tycooncraft.gun.MinigunItem;
        if (minigun) {
            boolean want = down && GunViewModel.reloadingNow() == null && !p.getCooldowns().isOnCooldown(g);
            spin = want ? Math.min(1f, spin + 1f / com.tycooncraft.gun.MinigunItem.SPIN_UP) : Math.max(0f, spin - 0.035f);
            if (want && !spinning) {
                spinning = true;
                GunCues.play(p.getId(), com.tycooncraft.registry.ModSounds.MINIGUN_SPINUP, 0.9f, 1f);
                PacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.SPIN, 1));
                loopAt = tick + com.tycooncraft.gun.MinigunItem.SPIN_UP;
            } else if (!want && spinning) {
                spinning = false;
                if (spin > 0.25f) {
                    GunCues.play(p.getId(), com.tycooncraft.registry.ModSounds.MINIGUN_SPINDOWN, 0.9f, 0.9f + 0.1f * spin);
                    PacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.SPIN, 0));
                }
            }
            if (spinning && spin >= 1f && tick >= loopAt) {
                GunCues.play(p.getId(), com.tycooncraft.registry.ModSounds.MINIGUN_LOOP, 0.55f, 1f);
                loopAt = tick + 10;
            }
            if (spin < 1f) down = false;
        }
        // v0.43 화염방사기: 손을 떼면 밸브 잠기는 소리
        if (g instanceof com.tycooncraft.gun.FlamethrowerItem && flaming && tick - lastFlameTick > 2) {
            flaming = false;
            GunCues.play(p.getId(), com.tycooncraft.registry.ModSounds.FLAME_END, 0.7f, 1f);
        }
        boolean edge = down && !wasDown;
        wasDown = down;
        int mode = g.mode(stack);
        if (edge) {
            if (mode == GunItem.BURST) {
                if (burstLeft == 0) burstLeft = GunItem.BURST_COUNT;
            } else queuedUntil = tick + 3;   // 살짝 일찍 눌러도 다음 발이 나감
        }
        boolean want = switch (mode) {
            case GunItem.AUTO -> down || tick <= queuedUntil;
            case GunItem.BURST -> burstLeft > 0;
            default -> tick <= queuedUntil;
        };
        boolean ready = tick >= nextShot && !p.getCooldowns().isOnCooldown(g) && GunViewModel.reloadingNow() == null;
        if (!want || !ready) return;
        queuedUntil = -1;
        if (predicted <= 0) {
            PacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.FIRE, aiming ? 1 : 0));   // 서버가 딸깍 소리
            nextShot = tick + 8;
            burstLeft = 0;
            return;
        }
        g.clientShoot(p, stack);
        shotsFired++;
        if (g instanceof com.tycooncraft.gun.FlamethrowerItem) {
            flaming = true;
            lastFlameTick = tick;
        }
        if (!p.getAbilities().instabuild) pending.addLast(tick);
        PacketDistributor.sendToServer(new GunActionPayload(GunActionPayload.FIRE, aiming ? 1 : 0));
        nextShot = tick + g.fireDelay(stack);
        if (mode == GunItem.BURST && --burstLeft == 0) nextShot += 4;
    }

    /** 총을 들고 있으면: 좌클릭은 발사(블록 부수기·근접 공격 대신), 우클릭은 조준 (문·상자·탈것 같은 건 그대로 사용) */
    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (!active(p)) return;
        HitResult hr = mc.hitResult;
        if (event.isAttack()) {
            // 이계의 심판자: 바로 앞 적은 총검으로 근접 공격
            if (p.getMainHandItem().is(ModItems.JUDGE.get()) && hr instanceof EntityHitResult eh && eh.getEntity().distanceTo(p) < 3.2) {
                meleeThisClick = true;
                return;
            }
            event.setCanceled(true);
            event.setSwingHand(false);
        } else if (event.isUseItem()) {
            if (hr instanceof EntityHitResult eh) {   // 탈것 타기·주민 거래 등
                if (eh.getEntity() instanceof com.tycooncraft.blackmarket.BlackMarketDealer || eh.getEntity() instanceof net.minecraft.world.entity.npc.AbstractVillager) useHeld = true;
                return;
            }
            if (hr instanceof BlockHitResult bh && hr.getType() == HitResult.Type.BLOCK && interactable(mc, bh)) {
                useHeld = true;   // v0.43.15: 이 우클릭은 조준이 아니라 사용 (불법 개조점·카지노·금고 등) — 손 뗄 때까지 조준 안 함
                return;
            }
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** 우클릭이 사용으로 쓰였으면 버튼을 뗄 때까지 조준하지 않음 */
    static boolean useHeld;
    private static final java.util.Map<Class<?>, Boolean> MOD_USE = new java.util.concurrent.ConcurrentHashMap<>();

    /** 우리 모드 블록 중 우클릭 동작이 있는 것 (불법 개조점·카지노·의뢰 게시판·금고·맨홀·총기 제작대 등) */
    static boolean modUsable(net.minecraft.world.level.block.Block b) {
        if (!"tycooncraft".equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getNamespace())) return false;
        return MOD_USE.computeIfAbsent(b.getClass(), c -> {
            for (Class<?> k = c; k != null && k.getName().startsWith("com.tycooncraft"); k = k.getSuperclass())
                for (var m : k.getDeclaredMethods())
                    if (m.getName().equals("useWithoutItem") || m.getName().equals("useItemOn")) return true;
            return false;
        });
    }

    private static boolean interactable(Minecraft mc, BlockHitResult bh) {
        var level = mc.level;
        BlockState st = level.getBlockState(bh.getBlockPos());
        var b = st.getBlock();
        return modUsable(b) || level.getBlockEntity(bh.getBlockPos()) != null || st.getMenuProvider(level, bh.getBlockPos()) != null
                || b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof ButtonBlock || b instanceof LeverBlock;
    }

    /** 조준 중엔 천천히 걸음. v0.43 미니건을 들면 무거워 느려지고 (돌리는 중엔 더) 달릴 수 없음 */
    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && p.getMainHandItem().getItem() instanceof com.tycooncraft.gun.MinigunItem && !controlling(p)) {
            float k = spin > 0.05f ? 0.42f : 0.62f;
            event.getInput().forwardImpulse *= k;
            event.getInput().leftImpulse *= k;
            p.setSprinting(false);
        }
        if (!aiming) return;
        event.getInput().forwardImpulse *= 0.55f;
        event.getInput().leftImpulse *= 0.55f;
    }

    private GunInput() {}
}
