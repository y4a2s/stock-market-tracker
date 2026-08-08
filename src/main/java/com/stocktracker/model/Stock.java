package com.stocktracker.model;

public record Stock(String symbol, String name, double price, double change, double changePercent, String currency, boolean live) {}
