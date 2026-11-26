package com.bharatpal.flashsale;
import com.bharatpal.flashsale.service.DynamicPricingService;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;
class DynamicPricingServiceTest {
    private final DynamicPricingService pricingService = new DynamicPricingService(new BigDecimal("1.45"));
    @Test
    void returnsBasePriceWhenStockIsFullAndVelocityIsZero() {
        BigDecimal price = pricingService.calculateDynamicPrice(new BigDecimal("1000.00"), 100, 100, 0);
        assertThat(price).isEqualByComparingTo("1000.00");
    }
    @Test
    void surgesPriceAsStockDepletesAndVelocityIncreases() {
        BigDecimal earlyPrice = pricingService.calculateDynamicPrice(new BigDecimal("1000.00"), 100, 90, 5);
        BigDecimal scarcePrice = pricingService.calculateDynamicPrice(new BigDecimal("1000.00"), 100, 10, 40);
        assertThat(scarcePrice).isGreaterThan(earlyPrice);
        assertThat(scarcePrice).isLessThanOrEqualTo(new BigDecimal("1450.00"));
    }
    @Test
    void neverExceedsConfiguredMaxMultiplierCap() {
        BigDecimal cappedPrice = pricingService.calculateDynamicPrice(new BigDecimal("100.00"), 10, 0, 500);
        assertThat(cappedPrice).isEqualByComparingTo("145.00");
    }
}
