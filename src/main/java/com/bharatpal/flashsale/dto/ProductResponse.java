package com.bharatpal.flashsale.dto;
import java.math.BigDecimal;
public record ProductResponse(
        Long id, String sku, String name, BigDecimal basePrice,
        BigDecimal currentDynamicPrice, int totalStock, int availableStock
) {}
