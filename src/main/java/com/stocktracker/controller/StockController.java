package com.stocktracker.controller;

import com.stocktracker.model.PricePoint;
import com.stocktracker.model.Stock;
import com.stocktracker.service.StockService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class StockController {
    private final StockService service;

    public StockController(StockService service) {
        this.service = service;
    }

    @GetMapping("/stocks")
    public List<Stock> stocks(@RequestParam(defaultValue = "RELIANCE:NSE,TCS:NSE,INFY:NSE,HDFCBANK:NSE,ICICIBANK:NSE") String symbols) {
        return Arrays.stream(symbols.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .limit(20)
                .map(s -> service.getStocks(List.of(s)).get(0))
                .toList();
    }

    @GetMapping("/search")
    public List<StockService.StockSearchResult> search(@RequestParam String q) {
        return service.search(q);
    }

    @GetMapping("/history/{symbol}")
    public List<PricePoint> history(@PathVariable String symbol) {
        return service.history(symbol);
    }

    @ExceptionHandler(StockService.StockNotFoundException.class)
    public ResponseEntity<Map<String, String>> stockNotFound(StockService.StockNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", exception.getMessage()));
    }
}
