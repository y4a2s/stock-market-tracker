package com.stocktracker.controller;

import com.stocktracker.model.PricePoint;
import com.stocktracker.model.Stock;
import com.stocktracker.service.StockService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class StockController {
    private final StockService service;
    public StockController(StockService service) { this.service = service; }

    @GetMapping("/stocks")
    public List<Stock> stocks(@RequestParam(defaultValue = "RELIANCE:NSE,TCS:NSE,INFY:NSE,HDFCBANK:NSE,ICICIBANK:NSE") String symbols) {
        return service.getStocks(Arrays.stream(symbols.split(",")).filter(s -> !s.isBlank()).limit(20).toList());
    }

    @GetMapping("/history/{symbol}")
    public List<PricePoint> history(@PathVariable String symbol) { return service.history(symbol); }
}
