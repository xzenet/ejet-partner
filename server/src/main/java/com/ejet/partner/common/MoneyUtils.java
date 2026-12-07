package com.ejet.partner.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyUtils {
    public static final BigDecimal ZERO = new BigDecimal("0.00");

    private MoneyUtils() {}

    public static BigDecimal scale2(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal scale6(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(6, RoundingMode.HALF_UP);
    }

    public static BigDecimal multiplyMoney(BigDecimal base, BigDecimal rate) {
        return scale2(base.multiply(rate));
    }

    public static boolean isPositive(BigDecimal v) {
        return v != null && v.compareTo(BigDecimal.ZERO) > 0;
    }

    public static boolean isNegative(BigDecimal v) {
        return v != null && v.compareTo(BigDecimal.ZERO) < 0;
    }

    public static BigDecimal min(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) <= 0 ? a : b;
    }
}
