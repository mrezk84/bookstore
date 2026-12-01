package com.example.books.repository;

import com.example.books.model.Book;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BookSpecifications {

    private static final char ESCAPE = '\\';

    private BookSpecifications() {
    }

    /** Libros visibles al público, filtrados por texto (título, autor o ISBN) y categoría. */
    public static Specification<Book> publicCatalog(String text, Long categoryId) {
        return (book, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            filters.add(cb.isTrue(book.get("enabled")));
            if (categoryId != null) {
                filters.add(cb.equal(book.get("category").get("id"), categoryId));
            }
            if (StringUtils.hasText(text)) {
                String pattern = containsPattern(text);
                filters.add(cb.or(
                        cb.like(cb.lower(book.get("title")), pattern, ESCAPE),
                        cb.like(cb.lower(book.get("author")), pattern, ESCAPE),
                        cb.like(book.get("isbn"), pattern, ESCAPE)));
            }
            return cb.and(filters.toArray(Predicate[]::new));
        };
    }

    /** Los comodines que escriba el usuario se buscan como texto literal. */
    private static String containsPattern(String text) {
        String literal = text.strip()
                .replace("\0", "")
                .toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + literal + "%";
    }
}
