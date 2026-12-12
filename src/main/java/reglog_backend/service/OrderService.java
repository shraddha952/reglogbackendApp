
package reglog_backend.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import reglog_backend.entity.Order;
import reglog_backend.entity.User;
import reglog_backend.entity.CartItem;
import reglog_backend.repository.OrderRepository;
import reglog_backend.repository.CartItemRepository;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;

    public OrderService(
            OrderRepository orderRepository,
            CartItemRepository cartItemRepository) {

        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
    }

    // SAVE ORDER AND CLEAR DATABASE CART
    @Transactional
    public Order saveOrder(Order order) {

        // Save order in database
        Order savedOrder = orderRepository.save(order);

        // Get logged-in user's cart
        User user = order.getUser();

        List<CartItem> cartItems =
                cartItemRepository.findByUser(user);

        // Delete user's cart items from MySQL
        cartItemRepository.deleteAll(cartItems);

        return savedOrder;
    }

    // FETCH USER ORDERS
    public List<Order> getUserOrders(User user) {

        return orderRepository.findByUserOrderByCreatedAtDesc(user);
    }
}
