package com.example.books.chat;

import com.example.books.chat.ChatAgentGateway.ToolResult;
import com.example.books.dto.PageQuery;
import com.example.books.exception.NotFoundException;
import com.example.books.service.BookService;
import com.example.books.service.CategoryService;
import com.example.books.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Herramientas de solo lectura del asistente. La identidad llega del backend, nunca de la entrada,
 * y los resultados no incluyen datos personales.
 */
@Component
@RequiredArgsConstructor
public class ChatToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(ChatToolExecutor.class);
    private static final int DEFAULT_LIMIT = 5;

    private final BookService books;
    private final CategoryService categories;
    private final OrderService orders;
    private final ObjectMapper json;

    record Book(Long id, String title, String author, BigDecimal price, boolean available) {
    }

    record BookDetail(Long id, String title, String author, BigDecimal price, boolean available, String category,
                      String description) {
    }

    record OrderSummary(Long id, String status, BigDecimal total, Instant createdAt) {
    }

    record Line(String title, int quantity, BigDecimal unitPrice, BigDecimal subtotal) {
    }

    record Order(Long id, String status, BigDecimal total, Instant createdAt, List<Line> items) {
    }

    private static final class InvalidInput extends RuntimeException {
        InvalidInput(String message) {
            super(message);
        }
    }

    private static final class LoginRequired extends RuntimeException {
    }

    /** @param userId cliente de la conversación; nulo si es anónima */
    public ToolResult execute(Long userId, String name, Map<String, Object> input) {
        try {
            return new ToolResult(json.writeValueAsString(run(userId, name, input)), false);
        } catch (InvalidInput ex) {
            return new ToolResult("INVALID_INPUT: " + ex.getMessage(), true);
        } catch (LoginRequired ex) {
            return new ToolResult("LOGIN_REQUIRED: pide al usuario que inicie sesión", true);
        } catch (NotFoundException ex) {
            return new ToolResult("NOT_FOUND", true);
        } catch (RuntimeException ex) {
            log.error("Falló la herramienta del chat {}", name, ex);
            return new ToolResult("TOOL_ERROR", true);
        }
    }

    private Object run(Long userId, String name, Map<String, Object> input) {
        return switch (name) {
            case "search_books" -> {
                allow(input, "query", "categoryId", "maxPrice", "limit");
                yield books.recommend(text(input, "query"), id(input, "categoryId"), price(input), limit(input))
                        .stream()
                        .map(b -> new Book(b.id(), b.title(), b.author(), b.price(), b.available()))
                        .toList();
            }
            case "get_book" -> {
                allow(input, "bookId");
                var b = books.findPublished(required(input, "bookId"));
                yield new BookDetail(b.id(), b.title(), b.author(), b.price(), b.available(), b.category().name(),
                        b.description());
            }
            case "list_categories" -> {
                allow(input);
                yield categories.findAll();
            }
            case "list_my_orders" -> {
                Long user = signedIn(userId);
                allow(input, "limit");
                yield orders.list(user, new PageQuery(0, limit(input))).content().stream()
                        .map(o -> new OrderSummary(o.id(), o.status().name(), o.total(), o.createdAt()))
                        .toList();
            }
            case "get_my_order" -> {
                Long user = signedIn(userId);
                allow(input, "orderId");
                var o = orders.get(user, required(input, "orderId"));
                yield new Order(o.id(), o.status().name(), o.total(), o.createdAt(), o.items().stream()
                        .map(i -> new Line(i.title(), i.quantity(), i.unitPrice(), i.subtotal()))
                        .toList());
            }
            default -> throw new InvalidInput("herramienta desconocida");
        };
    }

    private static Long signedIn(Long userId) {
        if (userId == null) {
            throw new LoginRequired();
        }
        return userId;
    }

    private static void allow(Map<String, Object> input, String... fields) {
        if (!Set.of(fields).containsAll(input.keySet())) {
            throw new InvalidInput("solo se admiten los campos " + List.of(fields));
        }
    }

    private static String text(Map<String, Object> input, String field) {
        Object value = input.get(field);
        if (value == null) {
            return null;
        }
        if (value instanceof String text && text.length() <= 100) {
            return text;
        }
        throw new InvalidInput(field + " debe ser un texto de hasta 100 caracteres");
    }

    /** Entero positivo opcional; no admite decimales ni texto. */
    private static Long id(Map<String, Object> input, String field) {
        Object value = input.get(field);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            try {
                long exact = new BigDecimal(number.toString()).longValueExact();
                if (exact > 0) {
                    return exact;
                }
            } catch (ArithmeticException | NumberFormatException ex) {
                // Cae en el error de abajo
            }
        }
        throw new InvalidInput(field + " debe ser un entero positivo");
    }

    private static long required(Map<String, Object> input, String field) {
        Long value = id(input, field);
        if (value == null) {
            throw new InvalidInput("falta " + field);
        }
        return value;
    }

    private static int limit(Map<String, Object> input) {
        Long value = id(input, "limit");
        if (value == null) {
            return DEFAULT_LIMIT;
        }
        if (value > 10) {
            throw new InvalidInput("limit admite de 1 a 10");
        }
        return value.intValue();
    }

    private static BigDecimal price(Map<String, Object> input) {
        Object value = input.get("maxPrice");
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            BigDecimal price = new BigDecimal(number.toString());
            if (price.signum() > 0 && price.compareTo(BigDecimal.valueOf(1_000_000)) <= 0) {
                return price;
            }
        }
        throw new InvalidInput("maxPrice debe ser un número mayor que 0");
    }
}
