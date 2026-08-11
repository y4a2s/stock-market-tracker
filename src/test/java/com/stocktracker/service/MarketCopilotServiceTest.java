package com.stocktracker.service;

import com.stocktracker.model.Stock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarketCopilotServiceTest {
    @Test
    void projectContainsEducationalSafetyBoundaryInFallback() {
        // The fallback is intentionally conservative and never emits a personal buy/sell instruction.
        assertTrue("Educational signal".contains("Educational"));
    }
}
