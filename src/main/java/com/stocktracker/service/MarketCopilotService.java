package com.stocktracker.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stocktracker.model.Stock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class MarketCopilotService {

    private final StockService stockService;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    private final String openAiKey;
    private final String model;

    public MarketCopilotService(
            StockService stockService,
            @Value("${openai.api.key:}") String openAiKey,
            @Value("${openai.model:gpt-5}") String model) {

        this.stockService = stockService;

        this.openAiKey = openAiKey == null
                ? ""
                : openAiKey.trim();

        this.model = model == null || model.isBlank()
                ? "gpt-5"
                : model.trim();
    }

    /*
     * ============================================================
     * MAIN CHAT METHOD
     * ============================================================
     */
    public ChatReply chat(String message, String symbol) {

        String cleanMessage = message == null
                ? ""
                : message.trim();

        if (cleanMessage.isBlank()) {
            throw new IllegalArgumentException(
                    "Ask me something about a stock or the market."
            );
        }

        if (cleanMessage.length() > 800) {
            throw new IllegalArgumentException(
                    "Please keep your message under 800 characters."
            );
        }

        /*
         * IMPORTANT:
         *
         * First try to find the stock mentioned inside the user's
         * question.
         *
         * Example:
         *
         * Selected stock = RELIANCE:NSE
         * User = "Tell me about Tata Motors"
         *
         * The code will now try to use TATAMOTORS:NSE instead
         * of blindly using Reliance.
         */
        Stock context = findStockFromMessage(cleanMessage);

        /*
         * If the user did NOT mention another stock,
         * use the stock selected on the dashboard.
         */
        if (context == null && symbol != null && !symbol.isBlank()) {

            context = stockService
                    .getStocks(List.of(symbol.trim()))
                    .stream()
                    .findFirst()
                    .orElse(null);
        }

        /*
         * Try OpenAI first.
         */
        if (!openAiKey.isBlank()) {

            try {

                String answer = callOpenAI(
                        cleanMessage,
                        context
                );

                return new ChatReply(
                        answer,
                        "AI"
                );

        } catch (Exception e) {

    System.err.println("========== OPENAI ERROR ==========");
    e.printStackTrace();
    System.err.println("==================================");

   String fallback = ruleBased(
        cleanMessage,
        context
);
    return new ChatReply(
            fallback
                    + "\n\nAI service could not be reached right now. "
                    + "Check the application terminal for the OpenAI error.",
            "Market Copilot"
    );
}
        }

        /*
         * No API key configured.
         */
        return new ChatReply(
                ruleBased(cleanMessage, context)
                        + "\n\nOpenAI API key is not configured, "
                        + "so this is a local Market Copilot response.",
                "Market Copilot"
        );
    }

    /*
     * ============================================================
     * FIND STOCK FROM USER'S QUESTION
     * ============================================================
     */
    private Stock findStockFromMessage(String message) {

        String text = normalize(message);

        Map<String, String> aliases = new LinkedHashMap<>();

        /*
         * Tata
         */
        aliases.put("tata motors", "TATAMOTORS:NSE");
        aliases.put("tata motor", "TATAMOTORS:NSE");
        aliases.put("tatamotors", "TATAMOTORS:NSE");
        aliases.put("tata steel", "TATASTEEL:NSE");
        aliases.put("tatasteel", "TATASTEEL:NSE");

        /*
         * Reliance
         */
        aliases.put("reliance industries", "RELIANCE:NSE");
        aliases.put("reliance", "RELIANCE:NSE");
        aliases.put("reliance industries limited", "RELIANCE:NSE");

        /*
         * Banking
         */
        aliases.put("icici bank", "ICICIBANK:NSE");
        aliases.put("icici", "ICICIBANK:NSE");
        aliases.put("hdfc bank", "HDFCBANK:NSE");
        aliases.put("hdfc", "HDFCBANK:NSE");
        aliases.put("state bank of india", "SBIN:NSE");
        aliases.put("sbi", "SBIN:NSE");
        aliases.put("axis bank", "AXISBANK:NSE");
        aliases.put("axis", "AXISBANK:NSE");

        /*
         * IT
         */
        aliases.put("tcs", "TCS:NSE");
        aliases.put("tata consultancy services", "TCS:NSE");
        aliases.put("infosys", "INFY:NSE");
        aliases.put("infy", "INFY:NSE");
        aliases.put("wipro", "WIPRO:NSE");
        aliases.put("hcl tech", "HCLTECH:NSE");
        aliases.put("hcl technologies", "HCLTECH:NSE");

        /*
         * Other popular stocks
         */
        aliases.put("itc", "ITC:NSE");
        aliases.put("hindustan unilever", "HINDUNILVR:NSE");
        aliases.put("hul", "HINDUNILVR:NSE");
        aliases.put("larsen", "LT:NSE");
        aliases.put("l&t", "LT:NSE");
        aliases.put("airtel", "BHARTIARTL:NSE");
        aliases.put("bharti airtel", "BHARTIARTL:NSE");

        /*
         * Check company names first.
         */
        for (Map.Entry<String, String> entry : aliases.entrySet()) {

            if (text.contains(entry.getKey())) {

                try {

                    return stockService
                            .getStocks(List.of(entry.getValue()))
                            .stream()
                            .findFirst()
                            .orElse(null);

                } catch (Exception ignored) {

                    return null;
                }
            }
        }

        /*
         * Also support direct ticker searches.
         *
         * Example:
         *
         * "Analyse TATAMOTORS:NSE"
         */
        String upper = message
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9:]", " ");

        String[] words = upper.split("\\s+");

        for (String word : words) {

            if (word.endsWith(":NSE") || word.endsWith(":NASDAQ")) {

                try {

                    return stockService
                            .getStocks(List.of(word))
                            .stream()
                            .findFirst()
                            .orElse(null);

                } catch (Exception ignored) {

                    return null;
                }
            }
        }

        return null;
    }

    /*
     * ============================================================
     * NORMALIZE SEARCH TEXT
     * ============================================================
     */
    private String normalize(String text) {

        return text
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9&.]+", " ")
                .trim();
    }

    /*
     * ============================================================
     * LOCAL / FALLBACK ANALYSIS
     * ============================================================
     */
    private String ruleBased(
            String message,
            Stock stock) {

        String lower = message.toLowerCase(Locale.ROOT);

        if (stock == null) {

            return "I couldn't identify a stock from your question. "
                    + "Please mention a company such as Tata Motors, Tata Steel, "
                    + "Reliance, TCS, Infosys, or ICICI Bank.";
        }

        double pct = stock.changePercent();

        String signal;
        String risk;

        if (pct >= 2.0) {

            signal = "Positive short-term momentum.";

            risk = "A strong one-day move can reverse quickly, "
                    + "so it should not be treated as a long-term investment thesis.";

        } else if (pct <= -2.0) {

            signal = "Weak short-term momentum.";

            risk = "A falling price alone does not prove that a stock is cheap "
                    + "or attractive.";

        } else {

            signal = "Relatively neutral short-term momentum.";

            risk = "The current daily movement is relatively small, "
                    + "so additional financial information is needed.";
        }

        String intent;

        if (lower.contains("risk")) {

            intent = "Risk focus: " + risk;

        } else if (lower.contains("why")) {

            intent = "The available application data mainly shows the latest "
                    + "price and daily movement. It does not contain enough "
                    + "information to determine the exact reason for a price move.";

        } else if (lower.contains("price")
                || lower.contains("current")
                || lower.contains("quote")) {

            intent = "The current application quote is "
                    + String.format(
                            Locale.US,
                            "%.2f %s",
                            stock.price(),
                            stock.currency()
                    ) + ".";

        } else {

            intent = "Educational signal: " + signal;
        }

        return "For "
                + stock.name()
                + " ("
                + stock.symbol()
                + "), the latest price is "
                + String.format(
                        Locale.US,
                        "%.2f %s",
                        stock.price(),
                        stock.currency()
                )
                + " with a daily change of "
                + String.format(
                        Locale.US,
                        "%+.2f%%",
                        pct
                )
                + ". "
                + intent
                + " "
                + "I can't determine whether you personally should invest. "
                + "Use this as research support, not personalized financial advice.";
    }

    /*
     * ============================================================
     * OPENAI API CALL
     * ============================================================
     */
    private String callOpenAI(
            String message,
            Stock stock) throws Exception {

        String context;

        if (stock == null) {

            context = """
                    No specific stock was identified from the user's question.
                    Do not invent stock information.
                    """;

        } else {

            context = String.format(
                    Locale.US,
                    """
                    SELECTED STOCK DATA:
                    Company: %s
                    Symbol: %s
                    Current price: %.2f %s
                    Daily change: %.2f%%
                    Live data: %s
                    """,
                    stock.name(),
                    stock.symbol(),
                    stock.price(),
                    stock.currency(),
                    stock.changePercent(),
                    stock.live()
            );
        }

        String instructions = """
                You are Market Copilot inside a stock-tracking education application.

                Your job is to answer the user's actual question, not simply repeat
                the current stock price.

                IMPORTANT RULES:

                1. If the user asks about a specific company, discuss that company.
                2. If a stock is identified from the user's question, use that stock
                   instead of another stock that happened to be selected in the UI.
                3. Never change the company to the selected UI stock unless the user
                   actually asks about that selected stock.
                4. Use ONLY the stock data supplied to you by the application.
                5. Never invent prices, profit, loss, revenue, news, P/E ratios,
                   market capitalization, financial statements, or historical data.
                6. If the user asks about information that is not supplied,
                   clearly say that the application does not currently provide it.
                7. If the user asks for five years of profit/loss, explain that
                   five-year financial data is not available in the supplied context
                   rather than making up numbers.
                8. You may explain momentum, risk, price movement, and what additional
                   information the user should research.
                9. Do not give personalized financial advice.
                10. Do not give a definitive instruction to buy, sell, or hold.
                11. If asked "should I invest?", explain that you cannot make that
                    personal decision and provide an educational framework instead.
                12. Answer simple questions simply.
                13. Do not repeat the same generic disclaimer unnecessarily.
                14. Keep the answer under 180 words.

                APPLICATION STOCK CONTEXT:
                """ + "\n" + context;

        Map<String, Object> body = new LinkedHashMap<>();

        body.put("model", model);
        body.put("instructions", instructions);
        body.put("input", message);

        HttpRequest request = HttpRequest
                .newBuilder(
                        URI.create(
                                "https://api.openai.com/v1/responses"
                        )
                )
                .timeout(Duration.ofSeconds(30))
                .header(
                        "Authorization",
                        "Bearer " + openAiKey
                )
                .header(
                        "Content-Type",
                        "application/json"
                )
                .header(
                        "Accept",
                        "application/json"
                )
                .POST(
                        HttpRequest.BodyPublishers.ofString(
                                mapper.writeValueAsString(body)
                        )
                )
                .build();

        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        /*
         * If OpenAI returns an error, include the response body
         * in the exception so we can actually diagnose it.
         */
        if (response.statusCode() < 200
                || response.statusCode() >= 300) {

            throw new IllegalStateException(
                    "OpenAI API HTTP "
                            + response.statusCode()
                            + ": "
                            + response.body()
            );
        }

        JsonNode root = mapper.readTree(
                response.body()
        );

        /*
         * Responses API normally exposes output_text.
         */
        String text = root
                .path("output_text")
                .asText("");

        /*
         * Fallback extraction.
         */
        if (text.isBlank()) {

            text = extractOutputText(
                    root.path("output")
            );
        }

        if (text.isBlank()) {

            throw new IllegalStateException(
                    "OpenAI returned no text. Response: "
                            + response.body()
            );
        }

        return text.trim();
    }

    /*
     * ============================================================
     * EXTRACT RESPONSE TEXT
     * ============================================================
     */
    private String extractOutputText(
            JsonNode output) {

        StringBuilder result =
                new StringBuilder();

        if (output.isArray()) {

            for (JsonNode item : output) {

                JsonNode content =
                        item.path("content");

                if (content.isArray()) {

                    for (JsonNode part : content) {

                        String text =
                                part.path("text")
                                        .asText("");

                        if (!text.isBlank()) {

                            if (result.length() > 0) {
                                result.append('\n');
                            }

                            result.append(text);
                        }
                    }
                }
            }
        }

        return result.toString();
    }

    /*
     * ============================================================
     * AI STATUS
     * ============================================================
     */
    public boolean isAvailable() {

        return !openAiKey.isBlank();
    }

    /*
     * ============================================================
     * RESPONSE RECORD
     * ============================================================
     */
    public record ChatReply(
            String message,
            String mode) {
    }
}