package com.collecta.insights_service.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CsvParserTest {

    // --- parse ---

    @Test
    void parse_contenu_vide_ou_null_renvoie_liste_vide() {
        assertThat(CsvParser.parse(null)).isEmpty();
        assertThat(CsvParser.parse("")).isEmpty();
    }

    @Test
    void parse_supprime_le_bom_et_gere_crlf() {
        List<List<String>> rows = CsvParser.parse("﻿Title,Author\r\nDune,Frank Herbert\r\n");

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).containsExactly("Title", "Author");
        assertThat(rows.get(1)).containsExactly("Dune", "Frank Herbert");
    }

    @Test
    void parse_gere_les_virgules_entre_guillemets() {
        List<List<String>> rows = CsvParser.parse("Title,Author\n\"Dune, tome 1\",\"Herbert, Frank\"\n");

        assertThat(rows.get(1)).containsExactly("Dune, tome 1", "Herbert, Frank");
    }

    @Test
    void parse_gere_les_guillemets_doubles() {
        List<List<String>> rows = CsvParser.parse("Review\n\"il a dit \"\"genial\"\"\"\n");

        assertThat(rows.get(1)).containsExactly("il a dit \"genial\"");
    }

    @Test
    void parse_gere_un_retour_a_la_ligne_dans_un_champ() {
        List<List<String>> rows = CsvParser.parse("Title,Review\nDune,\"ligne 1\nligne 2\"\n");

        assertThat(rows).hasSize(2);
        assertThat(rows.get(1).get(1)).isEqualTo("ligne 1\nligne 2");
    }

    @Test
    void parse_ignore_les_lignes_vides() {
        List<List<String>> rows = CsvParser.parse("a,b\n\n , \n1,2\n");

        assertThat(rows).hasSize(2);
        assertThat(rows.get(1)).containsExactly("1", "2");
    }

    @Test
    void parse_lit_la_derniere_ligne_sans_retour_final() {
        List<List<String>> rows = CsvParser.parse("a,b\n1,2");

        assertThat(rows).hasSize(2);
        assertThat(rows.get(1)).containsExactly("1", "2");
    }

    @Test
    void parse_conserve_les_champs_vides() {
        List<List<String>> rows = CsvParser.parse("a,b,c\n1,,3\n");

        assertThat(rows.get(1)).containsExactly("1", "", "3");
    }

    // --- headerIndex ---

    @Test
    void headerIndex_met_les_colonnes_en_minuscules_sans_espaces() {
        Map<String, Integer> index = CsvParser.headerIndex(List.of(" Title ", "My Rating"));

        assertThat(index).containsEntry("title", 0).containsEntry("my rating", 1);
    }

    // --- detectSource ---

    @Test
    void detectSource_reconnait_goodreads() {
        assertThat(CsvParser.detectSource(List.of("Book Id", "Title", "Author", "My Rating")))
                .isEqualTo(CsvParser.SOURCE_GOODREADS);
    }

    @Test
    void detectSource_reconnait_letterboxd() {
        assertThat(CsvParser.detectSource(List.of("Date", "Name", "Year", "Letterboxd URI")))
                .isEqualTo(CsvParser.SOURCE_LETTERBOXD);
    }

    @Test
    void detectSource_renvoie_null_pour_un_format_inconnu() {
        assertThat(CsvParser.detectSource(List.of("foo", "bar"))).isNull();
    }

    // --- value ---

    @Test
    void value_renvoie_la_valeur_sans_espaces() {
        Map<String, Integer> index = CsvParser.headerIndex(List.of("title"));

        assertThat(CsvParser.value(List.of("  Dune  "), index, "title")).isEqualTo("Dune");
    }

    @Test
    void value_renvoie_null_si_colonne_absente_hors_limites_ou_vide() {
        Map<String, Integer> index = CsvParser.headerIndex(List.of("title", "author"));

        assertThat(CsvParser.value(List.of("Dune", "x"), index, "isbn")).isNull();   // colonne absente
        assertThat(CsvParser.value(List.of("Dune"), index, "author")).isNull();      // ligne trop courte
        assertThat(CsvParser.value(List.of("Dune", "   "), index, "author")).isNull(); // valeur vide
    }
}