package com.bharatpal.flashsale.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
@Service
public class DynamicPricingService {
    private final BigDecimal maxMultiplier;
    public DynamicPricingService(@Value("${flashsale.pricing.max-multiplier:1.45}") BigDecimal maxMultiplier) {
        this.maxMultiplier = maxMultiplier;
    }
    public BigDecimal calculateDynamicPrice(BigDecimal basePrice, int totalStock, int availableStock, long recentUnitsSold) {
        if (totalStock <= 0) return basePrice.setScale(2, RoundingMode.HALF_UP);
        double boundedAvailable = Math.max(0, Math.min(availableStock, totalStock));
        double depletionRatio = 1.0 - (boundedAvailable / totalStock);
        double scarcitySurge = 0.25 * depletionRatio * depletionRatio;
        double velocityDenominator = Math.max(10.0, totalStock);
        double velocitySurge = Math.min(0.20, (Math.max(0, recentUnitsSold) / velocityDenominator) * 0.50);
        BigDecimal effectiveMultiplier = BigDecimal.valueOf(1.0 + scarcitySurge + velocitySurge).min(maxMultiplier);
        return basePrice.multiply(effectiveMultiplier).setScale(2, RoundingMode.HALF_UP);
    }
}
