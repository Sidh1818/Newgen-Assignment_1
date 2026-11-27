package org.example.miniloanoriginationapplication.domain;

public enum Product {
    PERSONAL, EDUCATION;

    public static Product parse(String s) {
        if (s == null || s.isBlank()) {
            throw new BusinessException("Product is required (PERSONAL or EDUCATION)");
        }
        try {
            return valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Unknown product '" + s + "'. Allowed: PERSONAL, EDUCATION");
        }
    }
}
