# StockPulse 3D — Stock Market Tracker

A Java 17 + Spring Boot stock market tracker with a cinematic 3D-inspired UI, smart company-name search, watchlist, price history and optional Twelve Data live quotes.

## Highlights

- Cursor-follow light and floating particle animation
- 3D card tilt and animated selected-stock highlighting
- Animated market orb that reacts to the pointer
- Search by **company name or ticker**
- Fuzzy demo search, so inputs such as `Tata Steel` and common small typos can resolve to `TATASTEEL:NSE`
- Twelve Data `symbol_search` integration when `TWELVE_DATA_API_KEY` is configured
- Unknown symbols and emoji/random input are rejected
- No generated price is returned for an unknown ticker
- Click a stock card/watchlist row to focus its chart
- Automatic quote refresh when live API mode is enabled
- Responsive mobile UI and reduced-motion support
- JUnit tests for invalid ticker handling

## Run locally

Java 17 and Maven are required.

```powershell
mvn clean test
mvn spring-boot:run
```

Open:

```text
http://localhost:8080
```

## Live market data

The app works in a safe demo mode without an API key. For real market quotes and provider-backed company search, configure the environment variable:

```text
TWELVE_DATA_API_KEY=your_key_here
```

The application reads the key from `application.properties` and does not hard-code it.

Twelve Data provides `/symbol_search` for matching company/ticker queries and `/quote` for current quote data. Availability and data freshness depend on your Twelve Data plan. See the official documentation for current limits.

## Example searches

```text
Tata Steel
Tata Steel Limited
TCS
Reliance
Infosys
AAPL
MSFT
```

In demo mode, the built-in catalogue includes:

- TATASTEEL:NSE
- TATAMOTORS:NSE
- TCS:NSE
- RELIANCE:NSE
- INFY:NSE
- HDFCBANK:NSE
- ICICIBANK:NSE
- SBIN:NSE
- ITC:NSE
- LT:NSE
- HINDUNILVR:NSE
- AAPL
- MSFT
- GOOGL
- TSLA
- AMZN

## Deployment

The project includes a `Dockerfile` and is suitable for deployment on Render or another Docker-capable platform.

Do not commit API keys to GitHub. Store `TWELVE_DATA_API_KEY` in the deployment platform's environment-variable/secret settings.

## Disclaimer

Educational project. Stock prices and market data are informational and are not financial advice.


## New account and AI features

- Session-based login/register/logout with BCrypt password hashing.
- H2-backed user store for local/demo deployments. For production, use a managed PostgreSQL database via `DB_URL`, `DB_USER`, and `DB_PASSWORD`.
- Authenticated stock APIs.
- Market Copilot chatbot.
- Optional OpenAI Responses API integration using `OPENAI_API_KEY` and `OPENAI_MODEL`.
- The Copilot is intentionally an educational decision-support feature; it does not make personalized buy/sell recommendations.
- If `OPENAI_API_KEY` is not configured, a deterministic market-analysis fallback keeps the feature usable.

### Environment variables

`TWELVE_DATA_API_KEY` — optional market-data key.

`OPENAI_API_KEY` — optional AI key. Keep this secret and configure it only in your deployment environment.

`OPENAI_MODEL` — optional OpenAI model name; defaults to `gpt-5`.

For Render, configure secrets in the service's Environment Variables instead of committing them to GitHub.
