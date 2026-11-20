package com.collecta.item.repository;

import com.collecta.item.entity.Item;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Recherche d'elements : filtre/recherche par tag + recherche full-text (tsvector) + tolerance aux fautes (pg_trgm).
 * Requete SQL native construite dynamiquement ; le tri est limite a une liste blanche (pas d'injection SQL).
 */
@Repository
public class ItemSearchRepository {

    /** Seuil de similarite trigramme : "Nueromancien" ~ "Neuromancien" = 0,53. */
    private static final double SIMILARITY_THRESHOLD = 0.3;

    public record SearchResult(List<Item> items, long total) {
    }

    @PersistenceContext
    private EntityManager em;

    @SuppressWarnings("unchecked")
    public SearchResult search(UUID ownerId, UUID collectionId, String tag, String q, String sort, int page, int size) {
        Map<String, Object> params = new HashMap<>();
        StringBuilder where = new StringBuilder(" WHERE i.owner_id = :owner AND i.collection_id = :cid");
        params.put("owner", ownerId);
        params.put("cid", collectionId);

        if (tag != null && !tag.isBlank()) {
            where.append(" AND EXISTS (SELECT 1 FROM item_tags it JOIN tags t ON t.id = it.tag_id"
                    + " WHERE it.item_id = i.id AND t.name = :tag)");
            params.put("tag", tag.trim().toLowerCase(Locale.ROOT));
        }

        boolean hasQuery = q != null && !q.isBlank();
        if (hasQuery) {
            where.append(" AND (i.search_vector @@ plainto_tsquery('simple', :q)")
                    .append(" OR i.title ILIKE :like")
                    .append(" OR similarity(i.title, :q) > ").append(SIMILARITY_THRESHOLD)
                    .append(" OR similarity(COALESCE(i.creator, ''), :q) > ").append(SIMILARITY_THRESHOLD)
                    .append(" OR EXISTS (SELECT 1 FROM item_tags it JOIN tags t ON t.id = it.tag_id")
                    .append(" WHERE it.item_id = i.id AND (t.name ILIKE :like OR similarity(t.name, :q) > ")
                    .append(SIMILARITY_THRESHOLD).append("))")
                    .append(")");
            params.put("q", q.trim());
            params.put("like", "%" + escapeLike(q.trim()) + "%");
        }

        String orderBy = switch (sort == null ? "" : sort) {
            case "title" -> "i.title ASC";
            case "rating" -> "i.rating DESC NULLS LAST";
            case "relevance" -> hasQuery
                    ? "GREATEST(similarity(i.title, :q), ts_rank(i.search_vector, plainto_tsquery('simple', :q))) DESC"
                    : "i.created_at DESC";
            default -> hasQuery
                    ? "GREATEST(similarity(i.title, :q), ts_rank(i.search_vector, plainto_tsquery('simple', :q))) DESC"
                    : "i.created_at DESC";
        };

        Query data = em.createNativeQuery("SELECT i.* FROM items i" + where + " ORDER BY " + orderBy + ", i.id", Item.class);
        Query count = em.createNativeQuery("SELECT count(*) FROM items i" + where);
        params.forEach((k, v) -> {
            data.setParameter(k, v);
            count.setParameter(k, v);
        });
        data.setFirstResult(page * size).setMaxResults(size);

        return new SearchResult(data.getResultList(), ((Number) count.getSingleResult()).longValue());
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
