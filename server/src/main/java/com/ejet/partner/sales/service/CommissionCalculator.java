package com.ejet.partner.sales.service;

import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure BigDecimal commission calculator supporting 4-category differentiated rules:
 * - FIXED_RATE (e.g. CONSUMABLE 8%, SOFTWARE 18%)
 * - GROSS_PROFIT_RATE (e.g. PC_HARDWARE 25% of gross profit, INTEGRATION 30% of net profit)
 * with minMarginRate red-line threshold and belowLineFactor discount/zeroing.
 * Formula description is strictly redacted (never exposes raw internal cost or supplier).
 */
@Component
public class CommissionCalculator {

    public record CalcResult(
            BigDecimal commissionBase,
            BigDecimal effectiveRate,
            BigDecimal expectedCommission,
            BigDecimal marginRate,
            String redactedFormulaDesc
    ) {}

    public CalcResult calculate(CommissionRuleVersion rule, BigDecimal salesAmount, BigDecimal internalCost) {
        BigDecimal safeSales = MoneyUtils.scale2(salesAmount).max(MoneyUtils.ZERO);
        BigDecimal safeCost = MoneyUtils.scale2(internalCost).max(MoneyUtils.ZERO);

        if (!MoneyUtils.isPositive(safeSales)) {
            return new CalcResult(MoneyUtils.ZERO, MoneyUtils.scale6(BigDecimal.ZERO), MoneyUtils.ZERO,
                    null, "订单金额为 ¥0.00，佣金为 ¥0.00");
        }

        String calcMode = rule.getCalcMode() == null ? "FIXED_RATE" : rule.getCalcMode();
        BigDecimal baseRate = MoneyUtils.scale6(rule.getRate());

        if ("FIXED_RATE".equals(calcMode)) {
            BigDecimal expected = MoneyUtils.multiplyMoney(safeSales, baseRate);
            String desc = String.format("按成交基数 ¥%s × %s%% = ¥%s",
                    safeSales.toPlainString(),
                    baseRate.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).toPlainString(),
                    expected.toPlainString());
            return new CalcResult(safeSales, baseRate, expected, null, desc);
        }

        // GROSS_PROFIT_RATE (PC_HARDWARE gross profit / INTEGRATION net profit)
        BigDecimal grossProfit = MoneyUtils.scale2(safeSales.subtract(safeCost));
        BigDecimal marginRate = grossProfit.divide(safeSales, 6, RoundingMode.HALF_UP);

        if (!MoneyUtils.isPositive(grossProfit)) {
            return new CalcResult(MoneyUtils.ZERO, MoneyUtils.scale6(BigDecimal.ZERO), MoneyUtils.ZERO,
                    marginRate, "未产生正向毛利，佣金为 ¥0.00");
        }

        BigDecimal minMargin = rule.getMinMarginRate() == null ? BigDecimal.ZERO : rule.getMinMarginRate();
        BigDecimal belowFactor = rule.getBelowLineFactor() == null ? BigDecimal.ONE : rule.getBelowLineFactor();

        BigDecimal effectiveRate = baseRate;
        String note = "达标毛利档位";
        if (marginRate.compareTo(minMargin) < 0) {
            effectiveRate = MoneyUtils.scale6(baseRate.multiply(belowFactor));
            if (belowFactor.compareTo(BigDecimal.ZERO) == 0) {
                note = "低于毛利率红线，按规则不计提成";
            } else {
                note = "低于毛利率红线，按折算系数 " + belowFactor.stripTrailingZeros().toPlainString() + " 计佣";
            }
        }

        BigDecimal expected = MoneyUtils.multiplyMoney(grossProfit, effectiveRate);
        // Redacted description: displays commission base & effective rate, NEVER internal cost
        String desc = String.format("计佣基数 ¥%s × %s%%（%s）= ¥%s",
                grossProfit.toPlainString(),
                effectiveRate.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP).toPlainString(),
                note,
                expected.toPlainString());
        return new CalcResult(grossProfit, effectiveRate, expected, marginRate, desc);
    }
}
