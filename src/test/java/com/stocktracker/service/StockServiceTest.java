package com.stocktracker.service;

import com.stocktracker.model.Stock;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StockServiceTest {
    private final StockService service = new StockService("");

    @Test
    void knownDemoSymbolReturnsQuote() {
        List<Stock> stocks = service.getStocks(List.of("TCS:NSE"));
        assertEquals(1, stocks.size());
        assertEquals("TCS:NSE", stocks.get(0).symbol());
        assertFalse(stocks.get(0).live());
    }

    @Test
    void tataSteelCompanyNameResolvesToTicker() {
        var results = service.search("Tata Steel");
        assertFalse(results.isEmpty());
        assertEquals("TATASTEEL:NSE", results.get(0).symbol());
    }

    @Test
    void smallTataSteelTypoStillFindsCompany() {
        var results = service.search("Tata Steen");
        assertFalse(results.isEmpty());
        assertEquals("TATASTEEL:NSE", results.get(0).symbol());
    }

    @Test
    void unknownSymbolDoesNotInventPrice() {
        assertThrows(StockService.StockNotFoundException.class,
                () -> service.getStocks(List.of("NOTAREALSTOCK")));
    }

    @Test
    void emojiDoesNotBecomeAStock() {
        assertThrows(StockService.StockNotFoundException.class,
                () -> service.getStocks(List.of("🚀")));
    }

    @Test
    void emojiSearchIsRejected() {
        assertThrows(StockService.StockNotFoundException.class,
                () -> service.search("🚀"));
    }
}
