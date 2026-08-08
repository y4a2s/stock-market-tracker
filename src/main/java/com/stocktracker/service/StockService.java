package com.stocktracker.service;

import com.stocktracker.model.PricePoint;
import com.stocktracker.model.Stock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class StockService {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String apiKey;

    private static final Map<String, String> NAMES = Map.of(
        "RELIANCE:NSE", "Reliance Industries",
        "TCS:NSE", "Tata Consultancy Services",
        "INFY:NSE", "Infosys",
        "HDFCBANK:NSE", "HDFC Bank",
        "ICICIBANK:NSE", "ICICI Bank",
        "AAPL", "Apple",
        "MSFT", "Microsoft",
        "GOOGL", "Alphabet"
    );

    public StockService(@Value("${stock.api.key:}") String apiKey) { this.apiKey = apiKey; }

    public List<Stock> getStocks(List<String> symbols) {
        return symbols.stream().map(this::quote).toList();
    }

    public List<PricePoint> history(String symbol) {
        // Deterministic demo history so the application works without an API key.
        Stock s = quote(symbol);
        List<PricePoint> points = new ArrayList<>();
        double base = s.price();
        Random random = new Random(symbol.hashCode());
        for (int i = 29; i >= 0; i--) {
            double factor = 1 + (random.nextDouble() - 0.48) * 0.018;
            base *= factor;
            points.add(new PricePoint("Day " + (30 - i), Math.round(base * 100.0) / 100.0));
        }
        return points;
    }

    private Stock quote(String symbol) {
        String normalized = symbol.toUpperCase(Locale.ROOT).trim();
        if (!apiKey.isBlank()) {
            try {
                String encoded = normalized.replace(":", "%3A");
                String url = "https://api.twelvedata.com/quote?symbol=" + encoded + "&apikey=" + apiKey;
                HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(7)).GET().build();
                String body = client.send(request, HttpResponse.BodyHandlers.ofString()).body();
                if (!body.contains("\"code\"")) return parseQuote(normalized, body);
            } catch (Exception ignored) { }
        }
        return demoQuote(normalized);
    }

    private Stock parseQuote(String symbol, String json) {
        double price = number(json, "close", 100.0);
        double previous = number(json, "previous_close", price);
        double change = price - previous;
        double pct = previous == 0 ? 0 : change / previous * 100;
        return new Stock(symbol, NAMES.getOrDefault(symbol, symbol), round(price), round(change), round(pct), "INR", true);
    }

    private Stock demoQuote(String symbol) {
        double price = switch (symbol) {
            case "RELIANCE:NSE" -> 1468.35;
            case "TCS:NSE" -> 3215.20;
            case "INFY:NSE" -> 1542.60;
            case "HDFCBANK:NSE" -> 1984.10;
            case "ICICIBANK:NSE" -> 1418.55;
            case "AAPL" -> 215.30;
            case "MSFT" -> 529.40;
            case "GOOGL" -> 194.80;
            default -> 1000 + Math.abs(symbol.hashCode() % 5000) / 10.0;
        };
        double change = Math.round(((symbol.hashCode() % 200) - 100) / 10.0 * 100.0) / 100.0;
        return new Stock(symbol, NAMES.getOrDefault(symbol, symbol), price, change, round(change / price * 100), symbol.contains(":NSE") ? "INR" : "USD", false);
    }

    private double number(String json, String key, double fallback) {
        Matcher m = Pattern.compile("\\\"" + Pattern.quote(key) + "\\\"\\s*:\\s*\\\"?(-?\\d+(?:\\.\\d+)?)").matcher(json);
        return m.find() ? Double.parseDouble(m.group(1)) : fallback;
    }

    private double round(double n) { return Math.round(n * 100.0) / 100.0; }
}
