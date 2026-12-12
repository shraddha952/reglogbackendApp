
package reglog_backend.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import reglog_backend.entity.User;
import reglog_backend.repository.CartItemRepository;
import reglog_backend.repository.OrderRepository;
import reglog_backend.repository.UserRepository;
import reglog_backend.repository.WishlistRepository;

@RestController
@RequestMapping("/api/admin/customers")
public class AdminCustomerController {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final WishlistRepository wishlistRepository;

    public AdminCustomerController(
            UserRepository userRepository,
            OrderRepository orderRepository,
            CartItemRepository cartItemRepository,
            WishlistRepository wishlistRepository) {

        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
        this.wishlistRepository = wishlistRepository;
    }

    @GetMapping
    public List<Map<String, Object>> getAllCustomers() {

        List<User> users =
            userRepository.findByRoleIgnoreCaseOrderByIdDesc("CUSTOMER");

        return users.stream().map(user -> {

            Map<String, Object> customer = new LinkedHashMap<>();

            customer.put("id", user.getId());
            customer.put("fullName", user.getFullName());
            customer.put("email", user.getEmail());
            customer.put("username", user.getUsername());
            customer.put("phoneNumber", user.getPhoneNumber());

            return customer;

        }).toList();
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> deleteCustomer(@PathVariable Long id) {

        User customer = userRepository.findById(id).orElse(null);

        if (customer == null ||
                !"CUSTOMER".equalsIgnoreCase(customer.getRole())) {

            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", "Customer not found."));
        }

        // Prevent deletion if customer has existing orders
        if (orderRepository.existsByUser_Id(id)) {

            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of(
                    "message",
                    "Cannot delete this customer because they have existing orders."
                ));
        }

        // DELETE ONLY THIS CUSTOMER'S CART
        int deletedItems =
            cartItemRepository.deleteAllByCustomerId(customer.getId());

        System.out.println(
            "Cart items deleted for customer "
            + customer.getId() + ": " + deletedItems
        );

        // Delete only this customer's wishlist
        wishlistRepository.deleteByUser_Id(id);

        // Delete customer
        userRepository.delete(customer);

        return ResponseEntity.ok(
            Map.of("message", "Customer deleted successfully.")
        );
    }
}
