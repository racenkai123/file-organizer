package com.racenkai.fileorganizer.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TokenizerTest {
    @Test
    void splitsOnUnderscoresAndDashes() {
        assertEquals(List.of("smith", "invoice", "march"), Tokenizer.tokenize("Smith_invoice-March"));
    }

    @Test
    void splitsCamelCaseAndKeepsYears() {
        assertEquals(List.of("tax", "return", "2024"), Tokenizer.tokenize("TaxReturn2024"));
    }

    @Test
    void dropsRandomNumbersAndStopwords() {
        assertEquals(List.of(), Tokenizer.tokenize("IMG_20240101_123456"));
        assertEquals(List.of("report"), Tokenizer.tokenize("final report copy"));
    }

    @Test
    void simplePlurals() {
        assertEquals(List.of("invoice"), Tokenizer.tokenize("Invoices"));
        assertEquals(List.of("physics"), Tokenizer.tokenize("Physics"));
    }

    @Test
    void esPlurals() {
        assertEquals(List.of("tax"), Tokenizer.tokenize("Taxes"));
        assertEquals(List.of("match"), Tokenizer.tokenize("Matches"));
        assertEquals(List.of("class"), Tokenizer.tokenize("Classes"));
        assertEquals(List.of("study"), Tokenizer.tokenize("Studies"));
    }

    @Test
    void platformWordsDontCount() {
        assertEquals(List.of(), Tokenizer.tokenize("Manifest_NonUFSFiles_Win64"));
        assertEquals(List.of("tavern", "gamble"), Tokenizer.tokenize("TavernGamble"));
    }
}
