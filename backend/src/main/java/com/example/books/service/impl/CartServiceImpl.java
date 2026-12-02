package com.example.books.service.impl;

import com.example.books.dto.AddCartItemRequest;
import com.example.books.dto.CartResponse;
import com.example.books.dto.UpdateCartItemRequest;
import com.example.books.exception.ConflictException;
import com.example.books.exception.NotFoundException;
import com.example.books.mapper.CartMapper;
import com.example.books.model.Book;
import com.example.books.model.Cart;
import com.example.books.model.CartItem;
import com.example.books.repository.BookRepo;
import com.example.books.repository.CartItemRepo;
import com.example.books.repository.CartRepo;
import com.example.books.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartServiceImpl implements CartService {

    private final CartRepo carts;
    private final CartItemRepo items;
    private final BookRepo books;

    @Override
    public CartResponse get(Long userId) {
        return carts.findByUserId(userId)
                .map(cart -> CartMapper.toResponse(items.findByCartIdOrderById(cart.getId())))
                .orElseGet(() -> CartMapper.toResponse(List.of()));
    }

    @Override
    @Transactional
    public CartResponse add(Long userId, AddCartItemRequest request) {
        Cart cart = lockedCart(userId);
        Book book = books.findByIdAndEnabledTrue(request.bookId())
                .orElseThrow(() -> new NotFoundException("Libro no encontrado"));
        CartItem item = items.findByCartIdAndBookId(cart.getId(), book.getId()).orElse(null);

        long quantity = (long) request.quantity() + (item == null ? 0 : item.getQuantity());
        ensureStock(book, quantity);
        if (item == null) {
            items.save(new CartItem(cart.getId(), book, (int) quantity));
        } else {
            item.setQuantity((int) quantity);
        }
        return view(cart);
    }

    @Override
    @Transactional
    public CartResponse update(Long userId, Long bookId, UpdateCartItemRequest request) {
        Cart cart = lockedCart(userId);
        CartItem item = existingItem(cart, bookId);
        Book book = item.getBook();
        if (!book.isEnabled()) {
            throw new ConflictException("BOOK_UNAVAILABLE", "El libro ya no está disponible",
                    Map.of("bookId", bookId));
        }
        ensureStock(book, request.quantity());
        item.setQuantity(request.quantity());
        return view(cart);
    }

    @Override
    @Transactional
    public CartResponse remove(Long userId, Long bookId) {
        Cart cart = lockedCart(userId);
        items.delete(existingItem(cart, bookId));
        return view(cart);
    }

    /** Crea el carrito si no existe y lo bloquea hasta el final de la transacción. */
    private Cart lockedCart(Long userId) {
        carts.createIfAbsent(userId);
        return carts.lockByUserId(userId).orElseThrow();
    }

    private CartItem existingItem(Cart cart, Long bookId) {
        return items.findByCartIdAndBookId(cart.getId(), bookId)
                .orElseThrow(() -> new NotFoundException("El libro no está en el carrito"));
    }

    private static void ensureStock(Book book, long quantity) {
        if (quantity > book.getStock()) {
            throw new ConflictException("INSUFFICIENT_STOCK", "Stock insuficiente",
                    Map.of("bookId", book.getId(), "availableStock", book.getStock()));
        }
    }

    private CartResponse view(Cart cart) {
        return CartMapper.toResponse(items.findByCartIdOrderById(cart.getId()));
    }
}
