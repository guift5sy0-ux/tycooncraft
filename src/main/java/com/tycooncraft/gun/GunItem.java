package com.tycooncraft.gun;

import com.tycooncraft.registry.ModComponents;
import com.tycooncraft.registry.ModItems;
import com.tycooncraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 총. 우클릭 발사 (연사형은 누르고 있기, 저격형은 꾹 눌러 조준 후 떼서 발사).
 * 웅크리고 우클릭 = 재장전 (인벤토리의 탄약 사용).
 */
public class GunItem extends Item {
    /** 전체 총기 피해 배율 (v0.15.6: 하향 평준화 — 기본값 자체를 낮춤) */
    public static final float DAMAGE_SCALE = 0.68f;   // v0.43.4: 15% 감소(0.85) → v0.43.8: 20% 더 감소 (0.85 × 0.8)

    private static final int USE_DURATION = 72000;
    private final GunStats stats;

    public GunItem(Properties properties, GunStats stats) {
        super(properties.stacksTo(1));
        this.stats = stats;
    }

    public GunStats stats() {
        return stats;
    }

    public static int ammo(ItemStack stack) {
        return stack.getOrDefault(ModComponents.AMMO.get(), 0);
    }

    public static void setAmmo(ItemStack stack, int n) {
        stack.set(ModComponents.AMMO.get(), n);
    }

    /** 소음기 등급: 0 없음, 1 소음기, 2 상위 소음기 (VSS 는 일체형이라 항상 2) */
    public static int silencerTier(ItemStack stack) {
        if (stack.is(ModItems.VSS.get())) return 2;
        int t = stack.getOrDefault(ModComponents.SILENCER_TIER.get(), 0);
        if (t == 0 && stack.getOrDefault(ModComponents.SILENCED.get(), false)) t = 1;
        return t;
    }

    public static boolean silenced(ItemStack stack) {
        return silencerTier(stack) > 0;
    }

    /** 소음기를 달 수 있는 총 (단발 총열) */
    public static boolean canTakeSilencer(ItemStack stack) {
        return stack.is(ModItems.PISTOL.get()) || stack.is(ModItems.SMG.get()) || stack.is(ModItems.RIFLE.get())
                || stack.is(ModItems.SHOTGUN.get()) || stack.is(ModItems.SNIPER.get());
    }

    // ── 인챈트 반영 수치 ──
    public int magazine(ItemStack stack) {
        return Math.round(stats.magazine() * (1 + 0.25f * GunEnchants.level(stack, GunEnchants.EXTENDED_MAG)) * GunParts.magMult(stack) * com.tycooncraft.blackmarket.IllegalMods.magMult(stack));
    }

    public int fireDelay(ItemStack stack) {
        if (stack.is(ModItems.VSS.get()) && fireMode(stack) == AUTO) return 3;
        return Math.max(1, Math.round(stats.fireDelay() * (1 - 0.15f * GunEnchants.level(stack, GunEnchants.RAPID_FIRE)) * com.tycooncraft.blackmarket.IllegalMods.delayMult(stack)));
    }

    /** v0.32: 클라이언트 총 동작 훅 (ClientModEvents 가 채움; 서버에선 아무것도 안 함) */
    public static java.util.function.Consumer<ItemStack> CLIENT_SHOT = s -> {};
    public interface ReloadHook {
        void start(ItemStack stack, int ticks, int shells, boolean wasEmpty);
    }
    public static ReloadHook CLIENT_RELOAD = (a, b, c, d) -> {};

    public static final int RT20_RELOAD = 308;   // 15.4초 고정 (인챈트·파츠 무시) — v0.43.10: 14초에서 10% 늘림
    /** v0.43.10 재장전 시간 10% 늘림 */
    public static final float RELOAD_SCALE = 1.1f;
    /** v0.43.9 탄 퍼짐 25% 넓게 (밀집도 하향) */
    public static final float SPREAD_SCALE = 1.25f;
    public static final float RT20_RECOIL_DMG = 4f;

    public int reloadTicks(ItemStack stack) {
        if (stack.is(ModItems.RT20.get())) return RT20_RELOAD;
        return Math.max(5, Math.round(stats.reloadTicks() * RELOAD_SCALE * (1 - 0.2f * GunEnchants.level(stack, GunEnchants.QUICK_RELOAD)) * GunParts.reloadMult(stack)));
    }

    /** v0.43.42 방어 상한 75% 와 함께 플레이어 총알 피해 전체 12% 하향, v0.43.43: 20% 하향 (화염방사기 제외) */
    public static final float BULLET_SCALE = 0.65f;   // v0.43.44: 0.80 → 0.72, v0.43.45: 0.65 (RT-20 은 0.72 그대로)
    public static final float RT20_SCALE = 0.72f;
    /** v0.43.46 볼트액션 RT-20 ×1.35 */
    public static final float BOLT_BUFF = 1.35f;

    /**
     * v0.43.47 총별 배율: 무빙하는 상대(좌우 ADAD, 0.2초 늦게 따라가는 정조준)를 거리 6·15·30 블록에서
     * 시뮬레이션해 각 총이 잘 맞는 거리에서 비슷하게(저거넛+총알 보호 IV 기준 7~13초) 잡히도록 맞춤.
     */
    public float gunMult() {
        // 쌍권총·경기관총 1.0 (v0.43.46 의 ×0.8 되돌림), RT-20 은 위 BOLT_BUFF
        if (this == com.tycooncraft.registry.ModItems.PISTOL.get()) return 1.2f;
        if (this == com.tycooncraft.registry.ModItems.SMG.get()) return 1.35f;
        if (this == com.tycooncraft.registry.ModItems.MINIGUN.get()) return 0.85f;
        if (this == com.tycooncraft.registry.ModItems.VSS.get()) return 1.3f;
        if (this == com.tycooncraft.registry.ModItems.JUDGE.get()) return 0.9f;
        if (this == com.tycooncraft.registry.ModItems.SHOTGUN.get()) return 1.7f;
        if (this == com.tycooncraft.registry.ModItems.SNIPER.get()) return 1.5f;
        if (this == com.tycooncraft.registry.ModItems.RIFLE.get()) return 1.15f;
        if (this == com.tycooncraft.registry.ModItems.DMR.get()) return 1.25f;
        return 1f;
    }

    public float damage(ItemStack stack) {
        if (this == com.tycooncraft.registry.ModItems.RT20.get()) return baseDamage(stack) * RT20_SCALE * BOLT_BUFF;
        if (!(this instanceof FlamethrowerItem)) return baseDamage(stack) * BULLET_SCALE * gunMult();
        return baseDamage(stack);
    }

    private float baseDamage(ItemStack stack) {
        float sil = silencerTier(stack) == 1 && !stack.is(ModItems.VSS.get()) ? 0.93f : 1f;
        return stats.damage() * damageScale(stack) * (1 + 0.15f * GunEnchants.level(stack, GunEnchants.FIREPOWER)) * sil * com.tycooncraft.blackmarket.IllegalMods.damageMult(stack);
    }

    /** v0.43.13: 저격총류(저격총·RT-20·VSS)는 전체 피해 하향(0.68) 대상에서 빠짐 — 한 방 가치 유지 */
    public static float damageScale(ItemStack stack) {
        return stack.is(ModItems.SNIPER.get()) || stack.is(ModItems.RT20.get()) || stack.is(ModItems.VSS.get()) ? 1f : DAMAGE_SCALE;
    }

    private float precision(ItemStack stack) {
        return (1 - 0.25f * GunEnchants.level(stack, GunEnchants.PRECISION)) * GunParts.spreadMult(stack) * com.tycooncraft.blackmarket.IllegalMods.spreadMult(stack);
    }

    // ── v0.43.19: 총은 인챈트 불가 (마법부여대·모루 모두) — 대신 파츠 ──
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public int getEnchantmentValue() {
        return 0;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
        return false;
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
        return false;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return false;
    }

    // ── 사용 ──

    /**
     * v0.38 조작: 좌클릭 발사(연사 모드면 누르는 동안 연사), 우클릭 조준, R 재장전, B 사격 모드, Z 파츠.
     * 우클릭은 클라이언트에서 조준으로 쓰이므로 여기서는 아무것도 하지 않음.
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    /** 서버: 쏜 사람이 보낸 발사 1회. 연사 속도는 서버가 다시 확인 */
    public static final java.util.Map<java.util.UUID, Long> LAST_SHOT = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Float> CREDIT = new java.util.HashMap<>();
    public static int serverShots, rejectedShots;

    public void serverTrigger(net.minecraft.server.level.ServerPlayer player, boolean aiming) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() != this || player.isSpectator()) return;
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (isDual() && !player.getOffhandItem().isEmpty()) return;
        long now = player.level().getGameTime();
        Long last = LAST_SHOT.get(player.getUUID());
        int fd = fireDelay(stack);
        if (fd <= 2) {
            // v0.43 초고속 연사(미니건·화염방사기): 패킷이 한 틱에 몰려 와도 평균 속도만 지키면 받음 (토큰 3개)
            float c = Math.min(3f, CREDIT.getOrDefault(player.getUUID(), 3f) + (last == null ? 3f : (now - last) / (float) fd));
            if (c < 1f) {
                rejectedShots++;
                return;
            }
            CREDIT.put(player.getUUID(), c - 1f);
        } else if (last != null && now - last < Math.max(1, fd - 1)) {
            rejectedShots++;
            return;
        }
        if (ammo(stack) <= 0) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.DRY_FIRE.get(), SoundSource.PLAYERS, 0.8f, 1.0f);
            return;
        }
        LAST_SHOT.put(player.getUUID(), now);
        serverShots++;
        AIMING.set(aiming);
        try {
            shoot(player.level(), player, stack);
        } finally {
            AIMING.set(false);
        }
    }

    private static final ThreadLocal<Boolean> AIMING = ThreadLocal.withInitial(() -> false);

    /** 클라이언트: 쏜 사람 화면의 반동·소리·총 동작 (서버에는 GunActionPayload 로 알림) */
    public void clientShoot(Player player, ItemStack stack) {
        shoot(player.level(), player, stack);
    }

    /** R: 재장전 (클라이언트는 동작만 미리 시작, 서버가 탄을 채움) */
    public void startReload(Level level, Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        reload(level, player, stack);
    }

    // ── 사격 모드 (B) ──
    public static final int SEMI = 0, AUTO = 1, BURST = 2;
    public static final int BURST_COUNT = 3;

    /** 이 총이 고를 수 있는 사격 모드 (첫 번째가 기본값) */
    public int[] modes(ItemStack stack) {
        if (stack.is(ModItems.VSS.get())) return new int[]{SEMI, AUTO};
        if (stats.auto()) return new int[]{AUTO, BURST, SEMI};
        return new int[]{SEMI};
    }

    public int mode(ItemStack stack) {
        int[] ms = modes(stack);
        Integer m = stack.get(ModComponents.FIRE_MODE.get());
        if (m != null) for (int x : ms) if (x == m) return m;
        return ms[0];
    }

    /** 다음 사격 모드로 (고를 수 있는 게 하나뿐이면 그대로) */
    public int cycleMode(ItemStack stack) {
        int[] ms = modes(stack);
        int cur = mode(stack), i = 0;
        for (int k = 0; k < ms.length; k++) if (ms[k] == cur) i = k;
        int next = ms[(i + 1) % ms.length];
        stack.set(ModComponents.FIRE_MODE.get(), next);
        return next;
    }

    public static String modeKey(int m) {
        return m == AUTO ? "message.tycooncraft.gun.mode_auto" : m == BURST ? "message.tycooncraft.gun.mode_burst" : "message.tycooncraft.gun.mode_semi";
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    // ── 발사 ──

    private void shoot(Level level, Player player, ItemStack stack) {
        if (isDual() && !player.getOffhandItem().isEmpty()) return;
        int tier = silencerTier(stack);
        float recoil = stats.recoil() * (1 - 0.2f * GunEnchants.level(stack, GunEnchants.PRECISION)) * (tier == 2 ? 0.75f : tier == 1 ? 0.85f : 1f) * GunParts.recoilMult(stack) * com.tycooncraft.blackmarket.IllegalMods.recoilMult(stack)
                * braced(player, stack);
        if (level.isClientSide) {
            CLIENT_SHOT.accept(stack);
            // 반동: 화면이 살짝 위로
            player.setXRot(player.getXRot() - recoil);
            player.setYRot(player.getYRot() + (player.getRandom().nextFloat() - 0.5f) * recoil * 0.5f);
            // 쏜 사람은 서버 왕복 없이 바로 총소리를 듣는다 (다른 사람에겐 서버가 들려줌)
            float p0 = 0.96f + player.getRandom().nextFloat() * 0.08f;
            if (!shotSound(player)) return;
            if (tier == 2) level.playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SILENCED_FIRE.get(), SoundSource.PLAYERS, 0.75f, p0);
            else if (tier == 1) level.playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SILENCED_FIRE.get(), SoundSource.PLAYERS, 1.0f, p0 * 0.92f);
            else level.playSound(player, player.getX(), player.getY(), player.getZ(), stats.fireSound().get(), SoundSource.PLAYERS, 1.0f, p0);
            return;
        }
        ServerLevel server = (ServerLevel) level;
        // v0.26.0 밀수품: 5% 확률로 탄 걸림 (발사 안 됨, 잠깐 멈춤)
        if (com.tycooncraft.blackmarket.DealerTrades.smuggled(stack) && player.getRandom().nextFloat() < 0.05f) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.DRY_FIRE.get(), SoundSource.PLAYERS, 1.0f, 0.7f);
            player.getCooldowns().addCooldown(this, 16);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.tycooncraft.jam"), true);
            return;
        }
        int saver = GunEnchants.level(stack, GunEnchants.AMMO_SAVER);
        int before = ammo(stack);
        if (!player.getAbilities().instabuild && player.getRandom().nextFloat() >= 0.15f * saver) setAmmo(stack, before - 1);
        fire(server, player, stack, tier);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp && !com.tycooncraft.blackmarket.IllegalMods.has(stack, com.tycooncraft.blackmarket.IllegalMods.SCRUB))
            com.tycooncraft.village.GuardAlert.onGunfire(sp);   // 일련번호 세탁한 총은 경비병이 못 알아챔
        if (stack.is(ModItems.RT20.get())) rt20Kick(server, player);
        // 쌍권총: 다음 발은 반대쪽 총
        if (isDual()) player.getPersistentData().putBoolean("tycooncraft_dual_left", !player.getPersistentData().getBoolean("tycooncraft_dual_left"));
        float pitch = 0.96f + player.getRandom().nextFloat() * 0.08f;
        if (!shotSound(player)) return;
        if (tier == 2) {
            level.playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SILENCED_FIRE.get(), SoundSource.PLAYERS, 0.75f, pitch);
        } else if (tier == 1) {
            // 일반 소음기: 생각보다 크게 들림 (약 32블록)
            level.playSound(player, player.getX(), player.getY(), player.getZ(), ModSounds.SILENCED_FIRE.get(), SoundSource.PLAYERS, 2.0f, pitch * 0.92f);
        } else {
            level.playSound(player, player.getX(), player.getY(), player.getZ(), stats.fireSound().get(), SoundSource.PLAYERS, 4.0f, pitch);
            farSound(server, player, stack);
        }
        // 총구 화염 + 연기 (소음기면 화염 없음). 쌍권총은 좌우 번갈아
        Vec3 look = player.getViewVector(1f);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        double side = isDual() ? (player.getPersistentData().getBoolean("tycooncraft_dual_left") ? 0.32 : -0.32) : 0.25;
        Vec3 muzzle = player.getEyePosition().add(look.scale(tier > 0 ? 1.7 : 1.3)).add(right.scale(side)).add(0, -0.18, 0);
        // v0.20.0: 총구 연기·섬광·탄피는 클라이언트(BulletFx)가 현실적으로 그림
    }

    /** v0.43: 이번 발에 사격음을 낼지 (화염방사기는 몇 틱에 한 번만) */
    protected boolean shotSound(Player player) {
        return true;
    }

    /** v0.43 경기관총: 웅크리면(거치 사격) 반동·퍼짐이 절반 이하 */
    public float braced(Player player, ItemStack stack) {
        return stack.is(ModItems.LMG.get()) && player.isCrouching() ? 0.45f : 1f;
    }

    /** v0.32: 멀리 있는 사람(40블록 밖)에겐 둔탁하게 울리는 원거리 총성 */
    public static void farSound(ServerLevel level, Entity src, ItemStack stack) {
        net.minecraft.sounds.SoundEvent far = farSoundFor(stack);
        if (far == null) return;
        float range = stack.is(ModItems.RT20.get()) ? 320f : stack.is(ModItems.SNIPER.get()) ? 240f : stack.is(ModItems.PISTOL.get()) || stack.is(ModItems.DUAL_PISTOLS.get()) ? 140f : 190f;
        var holder = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(far);
        long seed = level.random.nextLong();
        for (var sp : level.players()) {
            double d = sp.distanceTo(src);
            if (d < 40 || d > range || sp == src) continue;
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(holder, SoundSource.PLAYERS,
                    src.getX(), src.getY(), src.getZ(), range / 16f, 0.95f + level.random.nextFloat() * 0.1f, seed));
        }
    }

    private static net.minecraft.sounds.SoundEvent farSoundFor(ItemStack s) {
        if (s.is(ModItems.PISTOL.get()) || s.is(ModItems.DUAL_PISTOLS.get()) || s.is(ModItems.JUDGE.get())) return ModSounds.PISTOL_FAR.get();
        if (s.is(ModItems.SMG.get())) return ModSounds.SMG_FAR.get();
        if (s.is(ModItems.RIFLE.get())) return ModSounds.RIFLE_FAR.get();
        if (s.is(ModItems.SHOTGUN.get())) return ModSounds.SHOTGUN_FAR.get();
        if (s.is(ModItems.SNIPER.get())) return ModSounds.SNIPER_FAR.get();
        if (s.is(ModItems.RT20.get())) return ModSounds.RT20_FAR.get();
        if (s.is(ModItems.RPG.get())) return ModSounds.RIFLE_FAR.get();
        if (s.is(ModItems.LMG.get()) || s.is(ModItems.MINIGUN.get())) return ModSounds.RIFLE_FAR.get();
        if (s.is(ModItems.DMR.get())) return ModSounds.SNIPER_FAR.get();
        return null;
    }

    /** 사격 모드 (0 단발 / 1 연사 / 2 점사) — 총 종류에 맞게 보정된 값 */
    public static int fireMode(ItemStack stack) {
        return stack.getItem() instanceof GunItem g ? g.mode(stack) : SEMI;
    }

    public boolean isAuto(ItemStack stack) {
        return mode(stack) == AUTO;
    }

    /** 우클릭 조준 때 스코프 화면으로 보는 총 */
    public boolean isScoped(ItemStack stack) {
        return hasScope(stack);
    }

    /** 스코프가 달린 총 */
    public boolean hasScope(ItemStack stack) {
        return stack.is(ModItems.VSS.get()) || stats.scoped() || GunParts.has(stack, GunPart.SCOPE);
    }

    public boolean isDual() {
        return this == ModItems.DUAL_PISTOLS.get();
    }

    /** 실제 발사 (RPG 는 로켓으로 덮어씀) */
    protected void fire(ServerLevel level, Player player, ItemStack stack, int silencerTier) {
        for (int i = 0; i < stats.pellets(); i++) fireRay(level, player, stack, silencerTier > 0);
    }

    private void fireRay(ServerLevel level, Player player, ItemStack stack, boolean quiet) {
        RandomSource r = player.getRandom();
        // 우클릭 조준: 스코프 총은 거의 정확히, 나머지도 크게 모임 (연사도 그대로 가능)
        boolean aim = AIMING.get();
        // v0.43.13: 스코프로 조준하면 탄 퍼짐 없음 (정확히 십자선으로)
        float spread = aim && isScoped(stack) ? 0f : stats.spread() * SPREAD_SCALE * precision(stack) * (aim ? 0.4f : GunParts.hipMult(stack)) * braced(player, stack);
        Vec3 dir = player.getViewVector(1f)
                .add(r.nextGaussian() * spread, r.nextGaussian() * spread, r.nextGaussian() * spread).normalize();
        int hunter = GunEnchants.level(stack, GunEnchants.HEADHUNTER);
        Vec3 origin = player.getEyePosition();
        if (isDual()) {
            // 오른쪽·왼쪽 총구에서 번갈아 (탄도 궤적도 그 총에서 나감)
            boolean left = player.getPersistentData().getBoolean("tycooncraft_dual_left");
            Vec3 right = player.getViewVector(1f).cross(new Vec3(0, 1, 0)).normalize();
            origin = origin.add(right.scale(left ? -0.32 : 0.32)).add(0, -0.2, 0).add(player.getViewVector(1f).scale(0.6));
        }
        boolean rt20 = stack.is(ModItems.RT20.get());
        Ballistics.nextAntiMaterial = rt20;
        Ballistics.nextHollow = GunParts.has(stack, GunPart.HOLLOW_POINT);
        Ballistics.nextPiercing = GunEnchants.level(stack, GunEnchants.PIERCING) > 0 || GunParts.has(stack, GunPart.AP_ROUNDS);
        Ballistics.shoot(level, player, origin, dir, stats.range(), damage(stack),
                GunEnchants.level(stack, GunEnchants.PIERCING) + (rt20 ? 1 : 0), 1.5f + 0.5f * hunter,
                GunEnchants.level(stack, GunEnchants.INCENDIARY) > 0, !quiet, level.damageSources().playerAttack(player),
                e -> !player.isPassengerOfSameVehicle(e) && e != player.getVehicle());
    }

    /** RT-20 반동: 고정 피해 4 (방어구·저항 무시) + 뒤로 2칸 (웅크리면 1칸) */
    public static void rt20Kick(ServerLevel level, Player player) {
        var type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, com.tycooncraft.TycoonCraft.id("recoil")));
        player.invulnerableTime = 0;
        player.hurt(new net.minecraft.world.damagesource.DamageSource(type), RT20_RECOIL_DMG);
        Vec3 back = player.getLookAngle().multiply(1, 0, 1);
        if (back.lengthSqr() < 1e-4) back = Vec3.directionFromRotation(0, player.getYRot());
        double v = player.isShiftKeyDown() ? 0.46 : 0.9;   // 지면 마찰(0.546) 기준 약 1칸 / 2칸
        back = back.normalize().scale(-v);
        player.setDeltaMovement(back.x, player.getDeltaMovement().y, back.z);
        player.hurtMarked = true;
        RT20_KICKS++;
    }

    public static int RT20_KICKS;

    // ── 재장전 ──

    protected void reload(Level level, Player player, ItemStack stack) {
        int current = ammo(stack);
        int need = magazine(stack) - current;
        if (need <= 0) return;
        if (level.isClientSide) {
            // v0.32: 재장전 동작은 서버 응답을 기다리지 않고 바로 시작 (서버가 확정값을 다시 보냄)
            int avail = player.getAbilities().instabuild ? need : countAmmo(player.getInventory(), stats.ammo().get());
            if (avail > 0) CLIENT_RELOAD.start(stack, reloadTicks(stack), Math.min(need, avail), current == 0);
            return;
        }

        int loaded;
        if (player.getAbilities().instabuild) {
            loaded = need;
        } else {
            loaded = takeAmmo(player.getInventory(), stats.ammo().get(), need);
        }
        if (loaded <= 0) {
            {} /* v0.18.9: 전투 안내 문구 제거 */
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.DRY_FIRE.get(), SoundSource.PLAYERS, 0.8f, 0.9f);
            return;
        }
        setAmmo(stack, current + loaded);
        int rt = com.tycooncraft.blackmarket.BlackMarket.reloadTicks(player, reloadTicks(stack));
        player.getCooldowns().addCooldown(this, rt);
        // v0.32: 재장전 소리는 각 클라이언트가 손동작에 맞춰 낸다 (탄창 빠짐·꽂힘·장전)
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new com.tycooncraft.network.ReloadAnimPayload(player.getId(), rt, loaded, current == 0));
        {} /* v0.18.9: 전투 안내 문구 제거 */
    }

    protected static int countAmmo(Inventory inv, Item ammo) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(ammo)) n += inv.getItem(i).getCount();
        return n;
    }

    private static int takeAmmo(Inventory inv, Item ammo, int need) {
        int taken = 0;
        for (int i = 0; i < inv.getContainerSize() && taken < need; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ammo)) {
                int t = Math.min(need - taken, s.getCount());
                s.shrink(t);
                taken += t;
            }
        }
        return taken;
    }

    // ── 표시 ──

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * ammo(stack) / magazine(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float f = (float) ammo(stack) / magazine(stack);
        return Mth.hsvToRgb(f / 3f, 1f, 1f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tycooncraft.gun.ammo", ammo(stack), magazine(stack)).withStyle(ChatFormatting.YELLOW));
        com.tycooncraft.blackmarket.IllegalMods.tooltip(stack, tooltip);
        String one = String.format(java.util.Locale.ROOT, "%.1f", damage(stack)).replace(".0", "");
        String dmg = stats.pellets() > 1 ? one + " x" + stats.pellets() : one;
        tooltip.add(Component.translatable("tooltip.tycooncraft.gun.stats", dmg, (int) stats.range()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.tycooncraft.gun.uses", stats.ammo().get().getDescription()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(stats.scoped() ? "tooltip.tycooncraft.gun.how_scoped"
                : stats.auto() ? "tooltip.tycooncraft.gun.how_auto" : "tooltip.tycooncraft.gun.how_semi").withStyle(ChatFormatting.DARK_GRAY));
        int st = silencerTier(stack);
        if (stack.is(ModItems.RT20.get())) {
            tooltip.add(Component.translatable("tooltip.tycooncraft.rt20").withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("tooltip.tycooncraft.rt20_2").withStyle(ChatFormatting.GOLD));
        }
        String extra = "tooltip.tycooncraft." + GunParts.gunId(stack) + "_info";
        if (net.minecraft.locale.Language.getInstance().has(extra)) tooltip.add(Component.translatable(extra).withStyle(ChatFormatting.GOLD));
        if (stack.is(ModItems.VSS.get())) {
            tooltip.add(Component.translatable("tooltip.tycooncraft.gun.integral").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable(fireMode(stack) == 1 ? "tooltip.tycooncraft.gun.mode_auto" : "tooltip.tycooncraft.gun.mode_semi").withStyle(ChatFormatting.YELLOW));
        }
        else if (hasScope(stack))
            tooltip.add(Component.translatable(fireMode(stack) == 1 ? "tooltip.tycooncraft.gun.mode_hip" : "tooltip.tycooncraft.gun.mode_scope").withStyle(ChatFormatting.YELLOW));
        else if (st > 0) tooltip.add(Component.translatable(st == 2 ? "tooltip.tycooncraft.gun.silenced2" : "tooltip.tycooncraft.gun.silenced").withStyle(ChatFormatting.AQUA));
        for (GunPart p : GunParts.installed(stack))
            tooltip.add(Component.literal("⚙ ").append(Component.translatable("item.tycooncraft.part_" + p.id)).withStyle(ChatFormatting.GREEN));
        if (!GunParts.supported(stack).isEmpty()) tooltip.add(Component.translatable("tooltip.tycooncraft.gun.parts_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
