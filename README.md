# StockPulse — Java Stock Market Tracker

A portfolio-ready stock market tracker built with **Java 17 + Spring Boot + HTML/CSS/JavaScript**.

## Features
- Stock dashboard and watchlist
- Add any symbol (examples: `TCS:NSE`, `RELIANCE:NSE`, `AAPL`)
- Interactive 30-session price chart
- Responsive dark UI
- Browser localStorage watchlist
- Optional live quotes using Twelve Data API
- Demo data fallback so the app runs without an API key
- REST API endpoints for stocks and history

## Tech stack
- Java 17
- Spring Boot 3.5
- Maven
- REST API
- Chart.js
- HTML5 / CSS3 / JavaScript

## Run locally
Prerequisites: JDK 17+ and Maven 3.9+.

```bash
mvn clean test
mvn spring-boot:run
```
Open `http://localhost:8080`.

## Live market data
Create a Twelve Data API key and set it as an environment variable:

Windows PowerShell:
```powershell
$env:TWELVE_DATA_API_KEY="YOUR_KEY"
mvn spring-boot:run
```

Linux/macOS:
```bash
export TWELVE_DATA_API_KEY=YOUR_KEY
mvn spring-boot:run
```

Without the key, the project automatically uses clearly labeled demo data.

## API
- `GET /api/stocks?symbols=RELIANCE:NSE,TCS:NSE`
- `GET /api/history/RELIANCE:NSE`

## Docker
```bash
docker build -t stock-market-tracker .
docker run -p 8080:8080 -e TWELVE_DATA_API_KEY=YOUR_KEY stock-market-tracker
```

## Deploy on Render
1. Push this repository to GitHub.
2. Create a new **Web Service** on Render and connect the repository.
3. Runtime: Docker.
4. Add environment variable `TWELVE_DATA_API_KEY`.
5. Deploy. The application reads Render's `PORT` automatically.

## GitHub
```bash
git init
git add .
git commit -m "Initial StockPulse stock market tracker"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/stock-market-tracker.git
git push -u origin main
```

## Project structure
```text
stock-market-tracker/
├── src/main/java/com/stocktracker/
│   ├── controller/StockController.java
│   ├── model/PricePoint.java
│   ├── model/Stock.java
│   ├── service/StockService.java
│   └── StockMarketTrackerApplication.java
├── src/main/resources/
│   ├── static/index.html
│   ├── static/css/style.css
│   ├── static/js/app.js
│   └── application.properties
├── Dockerfile
├── .gitignore
├── pom.xml
└── README.md
```

> Educational project only. Market data can be delayed and is not financial advice.
