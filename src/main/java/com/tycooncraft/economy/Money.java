package com.tycooncraft.economy;

/**
 * v0.43.66 재화 개편: 최소 단위 100원.
 * 모든 금액은 100원 단위 (값이 있으면 최소 100원). 경제 규모는 v0.43.65의 40배.
 */
public final class Money {
    /** v0.43.66 물가 배율 (v0.43.65 대비) */
    public static final long X = 40;
    public static final long UNIT = 100;

    /** 반올림해서 100원 단위, 0보다 크면 최소 100원 */
    public static long unit(double v) {
        if (v <= 0) return 0;
        return Math.max(UNIT, Math.round(v / UNIT) * UNIT);
    }

    /** 내림해서 100원 단위 (지급·출금처럼 넘치면 안 될 때) */
    public static long floor(double v) {
        if (v <= 0) return 0;
        return (long) Math.floor(v / UNIT + 1e-9) * UNIT;
    }

    /** 올림해서 100원 단위 (수수료처럼 모자라면 안 될 때) */
    public static long ceil(double v) {
        if (v <= 0) return 0;
        return (long) Math.ceil(v / UNIT - 1e-9) * UNIT;
    }

    private Money() {}
}
