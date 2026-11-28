package com.collecta.insights_service.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Petit parseur CSV (RFC 4180) sans dépendance externe.
 * Gère les champs entre guillemets contenant des virgules ("Herbert, Frank"),
 * les guillemets doublés ("") et les retours à la ligne dans un champ.
 */
public final class CsvParser {

    public static final String SOURCE_GOODREADS = "GOODREADS";
    public static final String SOURCE_LETTERBOXD = "LETTERBOXD";

    private CsvParser() {
    }

    public static List<List<String>> parse(String content) {
        List<List<String>> rows = new ArrayList<>();
        if (content == null || content.isEmpty()) {
            return rows;
        }
        // Supprime le BOM UTF-8 éventuel (fichiers enregistrés par Excel)
        if (content.charAt(0) == '\uFEFF') {
            content = content.substring(1);
        }

        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
            } else {
                switch (c) {
                    case '"' -> inQuotes = true;
                    case ',' -> {
                        row.add(field.toString());
                        field.setLength(0);
                    }
                    case '\r' -> {
                        // ignoré (fin de ligne Windows)
                    }
                    case '\n' -> {
                        row.add(field.toString());
                        field.setLength(0);
                        addRow(rows, row);
                        row = new ArrayList<>();
                    }
                    default -> field.append(c);
                }
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            addRow(rows, row);
        }
        return rows;
    }

    private static void addRow(List<List<String>> rows, List<String> row) {
        boolean empty = row.stream().allMatch(String::isBlank);
        if (!empty) {
            rows.add(row);
        }
    }

    /** Associe chaque nom de colonne (en minuscules) à son index. */
    public static Map<String, Integer> headerIndex(List<String> header) {
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            index.put(header.get(i).trim().toLowerCase(), i);
        }
        return index;
    }

    /** Détecte le format à partir de l'en-tête : GOODREADS, LETTERBOXD ou null. */
    public static String detectSource(List<String> header) {
        Map<String, Integer> index = headerIndex(header);
        if (index.containsKey("title") && index.containsKey("author")) {
            return SOURCE_GOODREADS;
        }
        if (index.containsKey("name") && index.containsKey("year")) {
            return SOURCE_LETTERBOXD;
        }
        return null;
    }

    /** Valeur d'une colonne, ou null si la colonne est absente ou vide. */
    public static String value(List<String> row, Map<String, Integer> index, String column) {
        Integer i = index.get(column);
        if (i == null || i >= row.size()) {
            return null;
        }
        String v = row.get(i).trim();
        return v.isEmpty() ? null : v;
    }
}