package com.stocktracker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stocktracker.model.PricePoint;
import com.stocktracker.model.Stock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class StockService {
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String apiKey;

    private static final Map<String, String> NAMES = new LinkedHashMap<>();
    private static final Map<String, Double> DEMO_PRICES = new LinkedHashMap<>();

    static {
        addDemo("RELIANCE:NSE", "Reliance Industries", 1468.35);
        addDemo("TCS:NSE", "Tata Consultancy Services", 3215.20);
        addDemo("TATASTEEL:NSE", "Tata Steel", 164.75);
        addDemo("TATAMOTORS:NSE", "Tata Motors", 684.30);
        addDemo("INFY:NSE", "Infosys", 1542.60);
        addDemo("HDFCBANK:NSE", "HDFC Bank", 1984.10);
        addDemo("ICICIBANK:NSE", "ICICI Bank", 1418.55);
        addDemo("SBIN:NSE", "State Bank of India", 818.40);
        addDemo("ITC:NSE", "ITC", 421.35);
        addDemo("LT:NSE", "Larsen & Toubro", 3658.20);
        addDemo("HINDUNILVR:NSE", "Hindustan Unilever", 2538.10);
        addDemo("AAPL", "Apple", 215.30);
        addDemo("MSFT", "Microsoft", 529.40);
        addDemo("GOOGL", "Alphabet", 194.80);
        addDemo("TSLA", "Tesla", 312.60);
        addDemo("AMZN", "Amazon", 221.10);
    }

    private static void addDemo(String symbol, String name, double price) {
        NAMES.put(symbol, name);
        DEMO_PRICES.put(symbol, price);
    }

    private static final Pattern SYMBOL_PATTERN =
            Pattern.compile("^[A-Z0-9]{1,15}(?::[A-Z]{2,5})?$");

    public StockService(@Value("${stock.api.key:}") String apiKey) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public List<Stock> getStocks(List<String> symbols) {
        return symbols.stream().map(this::quote).toList();
    }

    /**
     * Search by ticker or company name. With a Twelve Data key this uses the
     * provider's symbol_search endpoint; without a key it searches the safe
     * built-in demo catalogue. Unknown input never receives a generated price.
     */
    public List<StockSearchResult> search(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        validateSearchText(query);

        if (query.isBlank()) return List.of();

        if (!apiKey.isBlank()) {
            List<StockSearchResult> live = liveSearch(query);
            if (!live.isEmpty()) return live;
        }

        return demoSearch(query);
    }

    public List<PricePoint> history(String symbol) {
        Stock stock = quote(symbol);

        if (!apiKey.isBlank()) {
            return liveHistory(stock.symbol());
        }

        List<PricePoint> points = new ArrayList<>();
        double base = stock.price();
        Random random = new Random(stock.symbol().hashCode());
        for (int i = 1; i <= 30; i++) {
            double factor = 1 + (random.nextDouble() - 0.48) * 0.018;
            base *= factor;
            points.add(new PricePoint("Day " + i, round(base)));
        }
        return points;
    }

    private List<PricePoint> liveHistory(String symbol) {
        try {
            String encoded = encode(symbol);
            String url = "https://api.twelvedata.com/time_series?symbol=" + encoded
                    + "&interval=1day&outputsize=30&apikey=" + encode(apiKey);
            JsonNode root = getJson(url);

            if (isApiError(root)) {
                throw new StockNotFoundException(apiError(root, "Unable to retrieve history for '" + symbol + "'."));
            }

            List<PricePoint> points = new ArrayList<>();
            JsonNode values = root.path("values");
            if (!values.isArray() || values.isEmpty()) {
                throw new StockNotFoundException("No price history is available for '" + symbol + "'.");
            }

            for (int i = values.size() - 1; i >= 0; i--) {
                JsonNode item = values.get(i);
                double close = item.path("close").asDouble(Double.NaN);
                if (!Double.isNaN(close)) {
                    points.add(new PricePoint(item.path("datetime").asText(""), round(close)));
                }
            }
            return points;
        } catch (StockNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new StockNotFoundException("Unable to retrieve history for '" + symbol + "' right now.");
        }
    }

    private Stock quote(String rawSymbol) {
        String symbol = normalize(rawSymbol);
        validateFormat(symbol);

        if (!apiKey.isBlank()) return liveQuote(symbol);

        if (!DEMO_PRICES.containsKey(symbol)) {
            throw new StockNotFoundException(
                    "Stock '" + symbol + "' is not available in demo mode. Search by company name or try TATASTEEL:NSE, TCS:NSE, RELIANCE:NSE, AAPL or MSFT."
            );
        }
        return demoQuote(symbol);
    }

    private Stock liveQuote(String symbol) {
        try {
            String url = "https://api.twelvedata.com/quote?symbol=" + encode(symbol)
                    + "&apikey=" + encode(apiKey);
            JsonNode root = getJson(url);

            if (isApiError(root)) {
                throw new StockNotFoundException(
                        "Stock '" + symbol + "' was not found by the market-data provider."
                );
            }

            double price = root.path("close").asDouble(Double.NaN);
            double previous = root.path("previous_close").asDouble(Double.NaN);
            if (Double.isNaN(price) || Double.isNaN(previous)) {
                throw new StockNotFoundException("No valid quote was returned for '" + symbol + "'.");
            }

            double change = price - previous;
            double pct = previous == 0 ? 0 : change / previous * 100;
            String currency = root.path("currency").asText("");
            if (currency.isBlank()) currency = symbol.endsWith(":NSE") ? "INR" : "USD";

            String name = root.path("name").asText("");
            if (name.isBlank()) name = NAMES.getOrDefault(symbol, symbol);

            return new Stock(symbol, name, round(price), round(change), round(pct), currency, true);
        } catch (StockNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new StockNotFoundException(
                    "Unable to retrieve a quote for '" + symbol + "' right now. Please try again."
            );
        }
    }

    private List<StockSearchResult> liveSearch(String query) {
        try {
            String url = "https://api.twelvedata.com/symbol_search?symbol="
                    + encode(query) + "&apikey=" + encode(apiKey);
            JsonNode root = getJson(url);

            if (isApiError(root)) return List.of();

            List<StockSearchResult> results = new ArrayList<>();
            JsonNode data = root.path("data");
            if (!data.isArray()) return results;

            for (JsonNode item : data) {
                String symbol = item.path("symbol").asText("");
                String name = item.path("instrument_name").asText(
                        item.path("name").asText("")
                );
                String exchange = item.path("exchange").asText("");
                String country = item.path("country").asText("");
                String type = item.path("type").asText("");

                if (symbol.isBlank() || name.isBlank()) continue;
                if ("Common Stock".equalsIgnoreCase(type) || type.isBlank()) {
                    String canonical = exchange.equalsIgnoreCase("NSE") && !symbol.contains(":")
                            ? symbol + ":NSE"
                            : symbol;
                    results.add(new StockSearchResult(canonical, name, exchange, country));
                }
                if (results.size() >= 8) break;
            }
            return results;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private List<StockSearchResult> demoSearch(String query) {
        String q = normalizeSearch(query);
       List<ScoredResult> results = new ArrayList<>();

for (Map.Entry<String, String> entry : NAMES.entrySet()) {
    String symbol = entry.getKey();
    String name = entry.getValue();

    String ns = normalizeSearch(name);
    String sy = normalizeSearch(symbol.replace(":NSE", ""));

    int score = searchScore(q, ns, sy);

    if (score >= 0) {
        results.add(new ScoredResult(
                new StockSearchResult(
                        symbol,
                        name,
                        symbol.endsWith(":NSE") ? "NSE" : "NASDAQ",
                        symbol.endsWith(":NSE") ? "India" : "United States"
                ),
                score
        ));
    }
}

results.sort(Comparator.comparingInt(ScoredResult::score));

return results.stream()
        .limit(8)
        .map(ScoredResult::result)
        .toList();
    }

    private int searchScore(String q, String name, String symbol) {
        if (symbol.equals(q) || name.equals(q)) return 0;
        if (symbol.startsWith(q) || name.startsWith(q)) return 1;
        if (symbol.contains(q) || name.contains(q)) return 2;

        String[] tokens = q.split("\\s+");
        boolean allTokens = Arrays.stream(tokens)
                .filter(t -> !t.isBlank())
                .allMatch(t -> name.contains(t) || symbol.contains(t));
        if (allTokens) return 3;

        int nameDistance = levenshtein(q, name);
        int symbolDistance = levenshtein(q, symbol);
        int best = Math.min(nameDistance, symbolDistance);
        return best <= Math.max(1, Math.min(3, q.length() / 3)) ? 4 + best : -1;
    }

    private void validateSearchText(String query) {
        if (query.isBlank()) return;
        // Search accepts letters, numbers, spaces, dots, ampersands, hyphens and colon.
        // Emoji and other arbitrary symbols are rejected before any lookup.
        if (!query.matches("[\\p{L}\\p{N}][\\p{L}\\p{N}\\s.&'’:+\\-]{0,59}")) {
            throw new StockNotFoundException("Search accepts company names or stock tickers only. Emojis and random symbols are not valid.");
        }
    }

    private JsonNode getJson(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new StockNotFoundException("Market-data provider returned HTTP " + response.statusCode() + ".");
        }
        return mapper.readTree(response.body());
    }

    private boolean isApiError(JsonNode root) {
        return root.has("code") || "error".equalsIgnoreCase(root.path("status").asText(""));
    }

    private String apiError(JsonNode root, String fallback) {
        String message = root.path("message").asText("");
        return message.isBlank() ? fallback : message;
    }

    private Stock demoQuote(String symbol) {
        double price = DEMO_PRICES.get(symbol);
        double change = Math.round((((symbol.hashCode() % 200) - 100) / 10.0) * 100.0) / 100.0;
        return new Stock(
                symbol,
                NAMES.get(symbol),
                price,
                change,
                round(change / price * 100),
                symbol.endsWith(":NSE") ? "INR" : "USD",
                false
        );
    }

    private String normalize(String rawSymbol) {
        if (rawSymbol == null) throw new StockNotFoundException("Please enter a stock symbol.");
        return rawSymbol.trim().toUpperCase(Locale.ROOT);
    }

    private void validateFormat(String symbol) {
        if (symbol.isBlank()) throw new StockNotFoundException("Please enter a stock symbol.");
        if (!SYMBOL_PATTERN.matcher(symbol).matches()) {
            throw new StockNotFoundException("Invalid stock symbol '" + symbol + "'. Search by company name or use a ticker such as TCS:NSE.");
        }
    }

    private String normalizeSearch(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;

        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(
                        Math.min(curr[j - 1] + 1, prev[j] + 1),
                        prev[j - 1] + cost
                );
            }
            int[] temp = prev; prev = curr; curr = temp;
        }
        return prev[b.length()];
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record ScoredResult(StockSearchResult result, int score) {}

    public record StockSearchResult(String symbol, String name, String exchange, String country) {}

    public static class StockNotFoundException extends RuntimeException {
        public StockNotFoundException(String message) {
            super(message);
        }
    }
}
