package com.example.books.service.impl;

import com.example.books.dto.AdminOrderQuery;
import com.example.books.dto.CheckoutRequest;
import com.example.books.dto.OrderResponse;
import com.example.books.dto.OrderSummaryResponse;
import com.example.books.dto.PageQuery;
import com.example.books.dto.PageResponse;
import com.example.books.exception.ConflictException;
import com.example.books.exception.NotFoundException;
import com.example.books.mapper.OrderMapper;
import com.example.books.model.Book;
import com.example.books.model.Cart;
import com.example.books.model.CartItem;
import com.example.books.model.Order;
import com.example.books.model.OrderItem;
import com.example.books.model.OrderStatus;
import com.example.books.repository.BookRepo;
import com.example.books.repository.CartItemRepo;
import com.example.books.repository.CartRepo;
import com.example.books.repository.OrderRepo;
import com.example.books.repository.StockInfo;
import com.example.books.repository.UserRepository;
import com.example.books.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final OrderRepo orders;
    private final CartRepo carts;
    private final CartItemRepo cartItems;
    private final BookRepo books;
    private final UserRepository users;

    @Override
    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        // El bloqueo del carrito serializa los envíos del mismo usuario: un segundo envío lo encuentra vacío
        Cart cart = carts.lockByUserId(userId).orElseThrow(OrderServiceImpl::emptyCart);
        // Orden por id de libro para que dos compras simultáneas no se bloqueen entre sí
        List<CartItem> lines = cartItems.findByCartIdOrderById(cart.getId()).stream()
                .sorted(Comparator.comparing(line -> line.getBook().getId()))
                .toList();
        if (lines.isEmpty()) {
            throw emptyCart();
        }

        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (CartItem line : lines) {
            Book book = line.getBook();
            if (!book.isEnabled()) {
                throw unavailable(book.getId());
            }
            total = total.add(book.getPrice().multiply(BigDecimal.valueOf(line.getQuantity())));
        }
        if (total.compareTo(request.expectedTotal()) != 0) {
            throw new ConflictException("TOTAL_CHANGED", "El total del carrito cambió; revísalo antes de confirmar",
                    Map.of("currentTotal", total));
        }

        Instant now = Instant.now();
        for (CartItem line : lines) {
            if (books.decrementStock(line.getBook().getId(), line.getQuantity(), now) == 0) {
                throw stockFailure(line.getBook().getId());
            }
        }

        Order order = new Order(users.getReferenceById(userId), total,
                request.shippingName().strip(), request.shippingAddress().strip());
        for (CartItem line : lines) {
            Book book = line.getBook();
            order.addItem(book.getId(), book.getTitle(), book.getPrice(), line.getQuantity());
        }
        orders.save(order);
        cartItems.deleteAll(lines);
        return OrderMapper.toResponse(order);
    }

    @Override
    public PageResponse<OrderSummaryResponse> list(Long userId, PageQuery query) {
        return PageResponse.from(orders.findByUserId(userId, query.pageable(DEFAULT_PAGE_SIZE, NEWEST_FIRST))
                .map(OrderMapper::toSummary));
    }

    @Override
    public OrderResponse get(Long userId, Long orderId) {
        return orders.findByIdAndUserId(orderId, userId)
                .map(OrderMapper::toResponse)
                .orElseThrow(OrderServiceImpl::notFound);
    }

    @Override
    @Transactional
    public OrderResponse pay(Long userId, Long orderId) {
        Order order = lockedOrder(userId, orderId);
        requireTransition(order, OrderStatus.PAID);
        order.setStatus(OrderStatus.PAID);
        return OrderMapper.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse cancel(Long userId, Long orderId) {
        Order order = lockedOrder(userId, orderId);
        // El cliente solo cancela pedidos sin pagar; cancelar un pedido pagado es cosa del administrador
        if (order.getStatus() != OrderStatus.PENDING) {
            throw invalidTransition(order, OrderStatus.CANCELLED);
        }
        order.setStatus(OrderStatus.CANCELLED);
        restock(order);
        return OrderMapper.toResponse(order);
    }

    @Override
    public PageResponse<OrderSummaryResponse> listAll(AdminOrderQuery query) {
        var pageable = query.pageQuery().pageable(DEFAULT_PAGE_SIZE, NEWEST_FIRST);
        var page = query.status() == null ? orders.findBy(pageable) : orders.findByStatus(query.status(), pageable);
        return PageResponse.from(page.map(OrderMapper::toAdminSummary));
    }

    @Override
    public OrderResponse getAny(Long orderId) {
        return orders.findWithUserAndItemsById(orderId)
                .map(OrderMapper::toAdminResponse)
                .orElseThrow(OrderServiceImpl::notFound);
    }

    @Override
    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus status) {
        // El bloqueo impide que dos cancelaciones simultáneas repongan el stock dos veces
        Order order = orders.lockById(orderId).orElseThrow(OrderServiceImpl::notFound);
        requireTransition(order, status);
        order.setStatus(status);
        if (status == OrderStatus.CANCELLED) {
            restock(order);
        }
        return OrderMapper.toAdminResponse(order);
    }

    /** Orden por id de libro para que reposiciones simultáneas no se bloqueen entre sí. */
    private void restock(Order order) {
        Instant now = Instant.now();
        order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getBookId))
                .forEach(item -> books.incrementStock(item.getBookId(), item.getQuantity(), now));
    }

    private Order lockedOrder(Long userId, Long orderId) {
        return orders.lockByIdAndUserId(orderId, userId).orElseThrow(OrderServiceImpl::notFound);
    }

    private static void requireTransition(Order order, OrderStatus next) {
        if (!order.getStatus().canTransitionTo(next)) {
            throw invalidTransition(order, next);
        }
    }

    private static ConflictException invalidTransition(Order order, OrderStatus next) {
        return new ConflictException("INVALID_STATUS_TRANSITION",
                "No se puede pasar de %s a %s".formatted(order.getStatus(), next),
                Map.of("currentStatus", order.getStatus().name()));
    }

    /** El descuento no afectó filas: se consulta la base para informar el motivo exacto. */
    private ConflictException stockFailure(Long bookId) {
        StockInfo info = books.findStockInfo(bookId).orElse(null);
        if (info == null || !info.enabled()) {
            return unavailable(bookId);
        }
        return new ConflictException("INSUFFICIENT_STOCK", "Stock insuficiente",
                Map.of("bookId", bookId, "availableStock", info.stock()));
    }

    private static ConflictException unavailable(Long bookId) {
        return new ConflictException("BOOK_UNAVAILABLE", "El libro ya no está disponible", Map.of("bookId", bookId));
    }

    private static ConflictException emptyCart() {
        return new ConflictException("EMPTY_CART", "El carrito está vacío");
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Pedido no encontrado");
    }
}
