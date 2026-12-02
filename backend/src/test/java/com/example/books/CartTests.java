package com.example.books;

import com.example.books.model.Book;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CartTests extends ShopTestSupport {

    @Test
    void onlyCustomersCanUseTheCart() throws Exception {
        mvc.perform(get("/api/v1/cart")).andExpect(status().isUnauthorized());
        getCart(admin()).andExpect(status().isForbidden());
    }

    @Test
    void newCustomerHasAnEmptyCart() throws Exception {
        getCart(customer()).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0.0));
    }

    @Test
    void addingTheSameBookSumsQuantitiesAndComputesTotals() throws Exception {
        Book first = book("Uno", "15.50", 10);
        Book second = book("Dos", "4.00", 10);
        String auth = customer();

        addToCart(auth, first, 2).andExpect(status().isOk());
        addToCart(auth, first, 1).andExpect(status().isOk());
        addToCart(auth, second, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].bookId").value(first.getId()))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[0].unitPrice").value(15.5))
                .andExpect(jsonPath("$.items[0].subtotal").value(46.5))
                .andExpect(jsonPath("$.items[0].stock").value(10))
                .andExpect(jsonPath("$.items[0].available").value(true))
                .andExpect(jsonPath("$.total").value(50.5));
    }

    @Test
    void exceedingTheStockIsAConflictThatReportsTheMaximum() throws Exception {
        Book book = book("Poco stock", "10.00", 3);
        String auth = customer();

        addToCart(auth, book, 4)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.bookId").value(book.getId()))
                .andExpect(jsonPath("$.availableStock").value(3));

        addToCart(auth, book, 2).andExpect(status().isOk());
        addToCart(auth, book, 2).andExpect(status().isConflict()); // 2 + 2 > 3
        setQuantity(auth, book, 4).andExpect(status().isConflict());
        getCart(auth).andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void unknownOrDisabledBooksCannotBeAdded() throws Exception {
        Book disabled = book("Oculto", "10.00", 5);
        disabled.setEnabled(false);
        books.save(disabled);
        String auth = customer();

        addToCart(auth, disabled, 1).andExpect(status().isNotFound());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/cart/items")
                        .header("Authorization", auth).contentType("application/json")
                        .content("{\"bookId\":999999,\"quantity\":1}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidQuantitiesAreRejected() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 0).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        addToCart(auth, book, -1).andExpect(status().isBadRequest());
        addToCart(auth, book, 1).andExpect(status().isOk());
        setQuantity(auth, book, 0).andExpect(status().isBadRequest());
    }

    @Test
    void quantityCanBeChangedAndBooksRemoved() throws Exception {
        Book book = book("Libro", "10.00", 5);
        Book other = book("Otro", "1.00", 5);
        String auth = customer();
        addToCart(auth, book, 1).andExpect(status().isOk());

        setQuantity(auth, book, 4)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(4))
                .andExpect(jsonPath("$.total").value(40.0));
        setQuantity(auth, other, 1).andExpect(status().isNotFound());

        removeFromCart(auth, book)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
        removeFromCart(auth, book).andExpect(status().isNotFound());
    }

    @Test
    void cartShowsCurrentPricesAndAvailability() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String auth = customer();
        addToCart(auth, book, 3).andExpect(status().isOk());

        book.setPrice(new java.math.BigDecimal("12.00"));
        book.setStock(2);
        books.save(book);

        getCart(auth)
                .andExpect(jsonPath("$.items[0].unitPrice").value(12.0))
                .andExpect(jsonPath("$.items[0].available").value(false))
                .andExpect(jsonPath("$.total").value(36.0));

        book.setEnabled(false);
        books.save(book);
        getCart(auth).andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].available").value(false));
    }

    @Test
    void cartsAreIsolatedBetweenCustomers() throws Exception {
        Book book = book("Libro", "10.00", 5);
        String ana = customer();
        String luis = customer();
        addToCart(ana, book, 2).andExpect(status().isOk());

        getCart(luis).andExpect(jsonPath("$.items", hasSize(0)));
        removeFromCart(luis, book).andExpect(status().isNotFound());
        getCart(ana).andExpect(jsonPath("$.items", hasSize(1)));
    }
}
