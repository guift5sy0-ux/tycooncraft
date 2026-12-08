package com.tycooncraft.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.43.51 지상 탈것 서스펜션 (보이는 쪽, 클라이언트 틱마다):
 * 바퀴(접지점) 아래 지면 높이를 재서 차체를 그 면에 맞춰 앞뒤(피치)·좌우(롤)로 기울이고 높이를 맞춤.
 * 실제 위치는 블록 단차만큼 순간적으로 바뀌어도 차체는 스프링처럼 따라가 '툭' 대신 '쑥' 오르내림.
 * 바퀴는 면에서 벗어난 만큼 각자 위아래로 (한쪽 바퀴만 턱에 올라탄 모습).
 *
 * 접지점은 탈것 로컬 좌표 (x 오른쪽 +, z 앞 = -), 블록 단위. 같은 좌표계로 렌더러 모델과 맞음.
 */
public final class Suspension {
    /** 차체 기준 높이(월드 절대 y) · 피치(앞 들림 +, 도) · 롤(오른쪽 들림 +, 도) */
    public double bodyY, bodyYO, bodyVel;
    public float pitch, pitchO, pitchVel, roll, rollO, rollVel;
    public final float[] wheel, wheelO;
    /** 이번 틱 턱 충격 (카메라 흔들림용, 0~1) */
    public float jolt, joltO;
    private boolean init;
    private final float[][] contacts;
    private final float maxPitch, maxRoll, stiff, damp, travel;
    /** 바퀴 반지름: 바퀴 앞뒤 둘레 지점도 재서 턱에 닿는 순간부터 타고 오름 */
    private float radius = 0.42f;

    public Suspension radius(float r) {
        this.radius = r;
        return this;
    }

    /**
     * @param contacts 접지점 {x, z} (블록)
     * @param stiff    스프링 세기 (0.2 부드러움 ~ 0.45 단단)
     * @param damp     감쇠 (1 이면 출렁임 없음, 0.5 정도가 살짝 출렁)
     * @param travel   바퀴 상하 여유 (블록)
     */
    public Suspension(float[][] contacts, float maxPitch, float maxRoll, float stiff, float damp, float travel) {
        this.contacts = contacts;
        this.wheel = new float[contacts.length];
        this.wheelO = new float[contacts.length];
        this.maxPitch = maxPitch;
        this.maxRoll = maxRoll;
        this.stiff = stiff;
        this.damp = damp;
        this.travel = travel;
    }

    /** 로컬 → 월드 (VehicleEntity.toWorld 와 같은 규칙) */
    static Vec3 toWorld(float yaw, double x, double y, double z) {
        return new Vec3(-x, y, -z).yRot(-yaw * Mth.DEG_TO_RAD);
    }

    /**
     * (x, z) 기둥에서 top 이하로 가장 높은 충돌면 높이. 반블록·계단·눈 층도 실제 높이.
     * 없으면 (절벽) top - depth.
     */
    public static double groundAt(Level level, double x, double z, double top, double depth) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(top), Mth.floor(z));
        int minY = Mth.floor(top - depth);
        for (; p.getY() >= minY; p.move(Direction.DOWN)) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            VoxelShape sh = s.getCollisionShape(level, p);
            if (sh.isEmpty()) continue;
            double h = p.getY() + sh.max(Direction.Axis.Y);
            if (h <= top + 1e-4) return h;
        }
        return top - depth;
    }

    /** 접지점마다 지면 높이 (엔티티 y 기준 상대값). 단차 넘기(1칸)보다 높은 면은 무시 */
    public double[] sample(Entity e) {
        double[] h = new double[contacts.length];
        float yaw = e.getYRot();
        double top = e.getY() + 1.05;
        for (int i = 0; i < contacts.length; i++) {
            double best = -9;
            for (float dz : new float[]{0, -radius * 0.85f, radius * 0.85f}) {
                Vec3 w = toWorld(yaw, contacts[i][0], 0, contacts[i][1] + dz).add(e.getX(), 0, e.getZ());
                double g = groundAt(e.level(), w.x, w.z, top, 2.6) - e.getY();
                // 둘레 지점은 반지름만큼 높아야 닿음: 턱이 높을수록 바퀴가 그만큼 들림 (원 위의 점)
                if (dz != 0) g -= radius * 0.47;
                best = Math.max(best, g);
            }
            h[i] = best;
        }
        return h;
    }

    /** 앞뒤 경사 (앞이 높으면 +, 높이차/거리) — 주행 저항용, 서버·클라 모두 */
    public double slope(Entity e) {
        double[] h = sample(e);
        double f = 0, r = 0, fz = 0, rz = 0;
        int nf = 0, nr = 0;
        for (int i = 0; i < h.length; i++) {
            if (contacts[i][1] < 0) { f += h[i]; fz += contacts[i][1]; nf++; } else { r += h[i]; rz += contacts[i][1]; nr++; }
        }
        if (nf == 0 || nr == 0) return 0;
        double base = rz / nr - fz / nf;
        return (f / nf - r / nr) / base;
    }

    public void tick(Entity e, float speed) {
        double[] h = sample(e);
        // 면 맞추기: 단단한 차체는 앞·뒤(왼·오) 각각 가장 높은 접지점 위에 얹힘 (평균이면 궤도 앞끝만 턱에 걸릴 때 차체가 통째로 뜸)
        double f = -9, r = -9, fz = 0, rz = 0, l = -9, ri = -9, lx = 0, rx = 0;
        for (int i = 0; i < h.length; i++) {
            float x = contacts[i][0], z = contacts[i][1];
            if (z < 0) { if (h[i] > f + 1e-3 || (h[i] > f - 1e-3 && z < fz)) { f = h[i]; fz = z; } }
            else if (h[i] > r + 1e-3 || (h[i] > r - 1e-3 && z > rz)) { r = h[i]; rz = z; }
            if (x < 0) { if (h[i] > l + 1e-3 || (h[i] > l - 1e-3 && x < lx)) { l = h[i]; lx = x; } }
            else if (h[i] > ri + 1e-3 || (h[i] > ri - 1e-3 && x > rx)) { ri = h[i]; rx = x; }
        }
        double base = Math.max(0.5, rz - fz), track = Math.max(0.5, rx - lx);
        double tp = Math.toDegrees(Math.atan2(f - r, base));
        double tr = Math.toDegrees(Math.atan2(ri - l, track));
        tp = Mth.clamp(tp, -maxPitch, maxPitch);
        tr = Mth.clamp(tr, -maxRoll, maxRoll);
        // 차체 중심 높이: 접지면 중심 (턱에 앞바퀴가 먼저 걸리면 +, 뒤만 남으면 -)
        double mid = Mth.clamp(f + (r - f) * (0 - fz) / base, -1.0, 1.0);   // 앞·뒤 받침점을 잇는 선의 중심 높이
        double ty = e.getY() + mid;

        if (!init) {
            init = true;
            bodyY = bodyYO = ty;
            pitch = pitchO = (float) tp;
            roll = rollO = (float) tr;
        }
        bodyYO = bodyY;
        pitchO = pitch;
        rollO = roll;
        joltO = jolt;
        // 큰 차이(순간이동·낙하 2칸 이상)는 바로 맞춤
        if (Math.abs(ty - bodyY) > 2.2) { bodyY = ty; bodyVel = 0; }
        double prevVel = bodyVel;
        bodyVel = bodyVel * damp + (ty - bodyY) * stiff;
        bodyY += bodyVel;
        pitchVel = pitchVel * damp + ((float) tp - pitch) * stiff;
        pitch += pitchVel;
        rollVel = rollVel * damp + ((float) tr - roll) * stiff;
        roll += rollVel;
        // 턱 충격: 차체 속도가 갑자기 바뀐 만큼 (빠를수록 큼)
        float kick = (float) Math.abs(bodyVel - prevVel) * (0.6f + Math.min(1f, Math.abs(speed) * 2.5f));
        jolt = Math.max(jolt * 0.7f, Math.min(1f, kick * 3f));

        // 바퀴가 땅을 파고들 만큼 차체가 낮으면 (스프링이 늦을 때) 바로 밀어올림: 서스펜션이 끝까지 눌린 상태
        double pr = Math.toRadians(pitch), rr = Math.toRadians(roll);
        double cy = bodyY - e.getY();
        double push = 0;
        for (int i = 0; i < h.length; i++) {
            double plane = cy - contacts[i][1] * Math.tan(pr) + contacts[i][0] * Math.tan(rr);
            push = Math.max(push, h[i] - plane - travel);
        }
        if (push > 0) {   // 먼저 기울기를 지형에 바로 맞추고(한쪽 바퀴만 걸린 경우 통째로 뜨지 않게), 그래도 파고들면 들어올림
            pitch = (float) tp; roll = (float) tr;
            pitchVel *= 0.3f; rollVel *= 0.3f;
            pr = Math.toRadians(pitch); rr = Math.toRadians(roll);
            push = 0;
            for (int i = 0; i < h.length; i++) {
                double plane = cy - contacts[i][1] * Math.tan(pr) + contacts[i][0] * Math.tan(rr);
                push = Math.max(push, h[i] - plane - travel);
            }
        }
        if (push > 0) {
            bodyY += push;
            cy += push;
            bodyVel = Math.max(bodyVel, push * 0.3);
        }
        // 바퀴: 면에서 벗어난 만큼 (위로 + / 아래로 -), 여유 안에서
        for (int i = 0; i < h.length; i++) {
            float x = contacts[i][0], z = contacts[i][1];
            double plane = cy - z * Math.tan(pr) + x * Math.tan(rr);
            double d = Mth.clamp(h[i] - plane, -travel, travel);
            wheelO[i] = wheel[i];
            wheel[i] += ((float) d - wheel[i]) * 0.5f;
        }
    }

    public double bodyY(float pt) {
        return Mth.lerp(pt, bodyYO, bodyY);
    }

    public float pitch(float pt) {
        return Mth.lerp(pt, pitchO, pitch);
    }

    public float roll(float pt) {
        return Mth.lerp(pt, rollO, roll);
    }

    public float wheel(int i, float pt) {
        return Mth.lerp(pt, wheelO[i], wheel[i]);
    }

    public float jolt(float pt) {
        return Mth.lerp(pt, joltO, jolt);
    }

    public int size() {
        return contacts.length;
    }

    /** 로컬 점을 차체 자세(높이·피치·롤)에 맞게 옮긴 로컬 좌표 (탑승자 자리용). 엔티티 y 기준 */
    public Vec3 pose(Vec3 local, double entityY, float pt) {
        double pr = Math.toRadians(pitch(pt)), rr = Math.toRadians(roll(pt));
        // 렌더러와 같은 순서: 롤(Z) → 피치(X) 를 로컬에 적용 (모델 공간: 앞 = -Z, 오른쪽 = +X)
        double x = local.x, y = local.y, z = local.z;
        double x1 = x * Math.cos(rr) - y * Math.sin(rr), y1 = x * Math.sin(rr) + y * Math.cos(rr);
        double y2 = y1 * Math.cos(pr) - z * Math.sin(pr), z2 = y1 * Math.sin(pr) + z * Math.cos(pr);
        return new Vec3(x1, y2 + (bodyY(pt) - entityY), z2);
    }
}
