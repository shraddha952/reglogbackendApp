
package reglog_backend.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import reglog_backend.entity.Order;
import reglog_backend.entity.OrderItem;
import reglog_backend.entity.Product;
import reglog_backend.entity.User;
import reglog_backend.repository.CartItemRepository;
import reglog_backend.repository.OrderItemRepository;
import reglog_backend.repository.OrderRepository;
import reglog_backend.repository.ProductRepository;
import reglog_backend.repository.UserRepository;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CartItemRepository cartItemRepository;

    public OrderController(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            CartItemRepository cartItemRepository) {

        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
    }

    private User getLoggedInUser(Authentication authentication) {

        if (authentication == null) {
            return null;
        }

        return userRepository.findByEmail(authentication.getName());
    }

    private boolean isAdmin(Authentication authentication) {

        if (authentication == null) {
            return false;
        }

        return authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private String getValue(Map<?, ?> map, String... keys) {

        for (String key : keys) {
            Object value = map.get(key);

            if (value != null) {
                return value.toString();
            }
        }

        return "";
    }

    // CUSTOMER ORDER RESPONSE
    private Map<String, Object> orderResponse(Order order) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("id", order.getId());
        result.put("orderId", "LW" + order.getId());
        result.put("orderDate", order.getCreatedAt().toString());
        result.put("status", order.getOrderStatus());
        result.put("payment", order.getPaymentMethod());
        result.put("total", order.getTotalAmount());

        List<Map<String, Object>> items = new ArrayList<>();

        for (OrderItem item : orderItemRepository.findByOrder(order)) {

            Map<String, Object> product = new LinkedHashMap<>();

            product.put("id", item.getProductId());
            product.put("name", item.getProductName());
            product.put("image", item.getImage());
            product.put("price", item.getPrice());
            product.put("quantity", item.getQuantity());

            items.add(product);
        }

        result.put("items", items);

        return result;
    }

    // ADMIN ORDER RESPONSE
    private Map<String, Object> adminOrderResponse(Order order) {

        Map<String, Object> result = orderResponse(order);

        result.put("customerName", order.getCustomerName());
        result.put("email", order.getUser().getEmail());
        result.put("phone", order.getPhone());
        result.put("address", order.getAddress());
        result.put("city", order.getCity());
        result.put("pincode", order.getPincode());

        result.put("paymentMethod", order.getPaymentMethod());
        result.put("paymentStatus", order.getPaymentStatus());
        result.put("orderStatus", order.getOrderStatus());

        result.put("razorpayOrderId", order.getRazorpayOrderId());
        result.put("razorpayPaymentId", order.getRazorpayPaymentId());

        return result;
    }

    // RESTORE STOCK
    private void restoreStock(Order order) {

        List<OrderItem> items = orderItemRepository.findByOrder(order);

        for (OrderItem item : items) {

            try {

                Long productId = Long.parseLong(item.getProductId());

                Product product = productRepository
                        .findById(productId)
                        .orElse(null);

                if (product != null) {

                    product.setStock(
                            product.getStock() + item.getQuantity());

                    productRepository.save(product);
                }

            } catch (NumberFormatException e) {
                // Skip invalid legacy product IDs
            }
        }
    }

    // ADMIN: GET ALL ORDERS
    @GetMapping("/admin/all")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getAllOrders(
            Authentication authentication) {

        if (!isAdmin(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Admin access required");
        }

        List<Order> orders = orderRepository.findAll();

        List<Map<String, Object>> response = new ArrayList<>();

        for (Order order : orders) {
            response.add(adminOrderResponse(order));
        }

        return ResponseEntity.ok(response);
    }

    // ADMIN: UPDATE ORDER STATUS
    @PatchMapping("/admin/{orderId}/status")
    @Transactional
    public ResponseEntity<?> updateOrderStatus(
            @PathVariable Long orderId,
            @RequestBody Map<String, String> request,
            Authentication authentication) {

        if (!isAdmin(authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Admin access required");
        }

        Order order = orderRepository.findById(orderId)
                .orElse(null);

        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Order not found");
        }

        String newStatus = request.get("status");

        if (newStatus == null || newStatus.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body("Order status is required");
        }

        newStatus = newStatus.trim();

        List<String> allowedStatuses = List.of(
                "Confirmed",
                "Processing",
                "Shipped",
                "Delivered",
                "Cancelled"
        );

        if (!allowedStatuses.contains(newStatus)) {
            return ResponseEntity.badRequest()
                    .body("Invalid order status");
        }

        String currentStatus = order.getOrderStatus();

        if ("Cancelled".equals(currentStatus) ||
                "Delivered".equals(currentStatus)) {

            return ResponseEntity.badRequest()
                    .body("This order can no longer be updated");
        }

        if ("Cancelled".equals(newStatus)) {
            restoreStock(order);
        }

        order.setOrderStatus(newStatus);

        order = orderRepository.save(order);

        return ResponseEntity.ok(adminOrderResponse(order));
    }

    // CUSTOMER: PLACE ORDER
    @PostMapping
    @Transactional
    public ResponseEntity<?> createOrder(
            @RequestBody Map<String, Object> request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not found");
        }

        // BUY NOW FLAG
        boolean buyNow = Boolean.parseBoolean(
                getValue(request, "buyNow"));

        Object customerObject = request.get("customer");

        if (!(customerObject instanceof Map)) {
            return ResponseEntity.badRequest()
                    .body("Customer details are required");
        }

        Map<?, ?> customer = (Map<?, ?>) customerObject;

        Object itemsObject = request.get("items");

        if (!(itemsObject instanceof List) ||
                ((List<?>) itemsObject).isEmpty()) {

            return ResponseEntity.badRequest()
                    .body("Order items are required");
        }

        List<?> requestedItems = (List<?>) itemsObject;

        Map<Long, Product> products = new LinkedHashMap<>();
        Map<Long, Integer> quantities = new LinkedHashMap<>();

        BigDecimal totalAmount = BigDecimal.ZERO;

        // VALIDATE PRODUCTS AND QUANTITIES
        for (Object object : requestedItems) {

            if (!(object instanceof Map)) {
                return ResponseEntity.badRequest()
                        .body("Invalid product details");
            }

            Map<?, ?> item = (Map<?, ?>) object;

            try {

                String productId = getValue(item, "id", "productId");

                if (productId.isEmpty()) {
                    return ResponseEntity.badRequest()
                            .body("Product ID is required");
                }

                Long id = Long.parseLong(productId);

                Object quantityObject = item.get("quantity");

                if (quantityObject == null) {
                    return ResponseEntity.badRequest()
                            .body("Product quantity is required");
                }

                int quantity = Integer.parseInt(
                        quantityObject.toString());

                if (quantity <= 0) {
                    return ResponseEntity.badRequest()
                            .body("Invalid product quantity");
                }

                Product product = products.get(id);

                if (product == null) {

                    product = productRepository.findById(id)
                            .orElse(null);

                    if (product == null) {
                        return ResponseEntity.badRequest()
                                .body("Product not found: " + id);
                    }

                    products.put(id, product);
                }

                int totalQuantity = Math.addExact(
                        quantities.getOrDefault(id, 0), quantity);

                quantities.put(id, totalQuantity);

            } catch (NumberFormatException | ArithmeticException e) {

                return ResponseEntity.badRequest()
                        .body("Invalid product ID or quantity");
            }
        }

        // CHECK STOCK AND CALCULATE TOTAL
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {

            Product product = products.get(entry.getKey());

            int requestedQuantity = entry.getValue();

            if (product.getStock() < requestedQuantity) {
                return ResponseEntity.badRequest()
                        .body("Insufficient stock for "
                                + product.getName()
                                + ". Available stock: "
                                + product.getStock());
            }

            if (product.getPrice() < 0 ||
                    !Double.isFinite(product.getPrice())) {

                return ResponseEntity.badRequest()
                        .body("Invalid product price");
            }

            BigDecimal itemTotal = BigDecimal.valueOf(
                    product.getPrice()).multiply(
                            BigDecimal.valueOf(requestedQuantity));

            totalAmount = totalAmount.add(itemTotal);
        }

        // REDUCE STOCK
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {

            Product product = products.get(entry.getKey());

            product.setStock(
                    product.getStock() - entry.getValue());

            productRepository.save(product);
        }

        // CREATE ORDER
        Order order = new Order();

        order.setUser(user);

        order.setCustomerName(
                getValue(customer, "customerName", "fullName", "name"));

        order.setPhone(getValue(customer, "phone", "mobile"));
        order.setAddress(getValue(customer, "address"));
        order.setCity(getValue(customer, "city"));
        order.setPincode(getValue(customer, "pincode", "pinCode"));

        order.setTotalAmount(totalAmount);
        order.setPaymentMethod(getValue(request, "payment"));
        order.setPaymentStatus("Pending");
        order.setOrderStatus("Confirmed");

        order = orderRepository.save(order);

        // SAVE ORDER ITEMS
        for (Object object : requestedItems) {

            Map<?, ?> requestedProduct = (Map<?, ?>) object;

            Long id = Long.parseLong(
                    getValue(requestedProduct, "id", "productId"));

            Product product = products.get(id);

            int quantity = Integer.parseInt(
                    requestedProduct.get("quantity").toString());

            OrderItem item = new OrderItem();

            item.setProductId(product.getId().toString());
            item.setProductName(product.getName());
            item.setImage(product.getImage());
            item.setPrice(
                    BigDecimal.valueOf(product.getPrice()));
            item.setQuantity(quantity);
            item.setOrder(order);

            orderItemRepository.save(item);
        }

        // CLEAR DATABASE CART ONLY FOR NORMAL CART CHECKOUT
        if (!buyNow) {

            int deletedItems =
                    cartItemRepository.deleteAllByCustomerId(user.getId());

            System.out.println(
                    "Cart cleared for customer "
                    + user.getId()
                    + ". Deleted items: "
                    + deletedItems
            );

        } else {

            System.out.println(
                    "Buy Now order placed for customer "
                    + user.getId()
                    + ". Existing database cart preserved."
            );

        }

        return ResponseEntity.ok(orderResponse(order));
    }

    // CUSTOMER: FETCH MY ORDERS
    @GetMapping({"", "/my-orders"})
    @Transactional(readOnly = true)
    public ResponseEntity<?> getMyOrders(
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not found");
        }

        List<Order> orders =
                orderRepository.findByUserOrderByCreatedAtDesc(user);

        List<Map<String, Object>> response = new ArrayList<>();

        for (Order order : orders) {
            response.add(orderResponse(order));
        }

        return ResponseEntity.ok(response);
    }

    // CUSTOMER: CANCEL ORDER AND RESTORE STOCK
    @PatchMapping("/{orderId}/cancel")
    @Transactional
    public ResponseEntity<?> cancelOrder(
            @PathVariable Long orderId,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not found");
        }

        Order order = orderRepository.findById(orderId)
                .orElse(null);

        if (order == null ||
                !order.getUser().getId().equals(user.getId())) {

            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Order not found");
        }

        if ("Delivered".equals(order.getOrderStatus()) ||
                "Cancelled".equals(order.getOrderStatus())) {

            return ResponseEntity.badRequest()
                    .body("This order cannot be cancelled");
        }

        restoreStock(order);

        order.setOrderStatus("Cancelled");

        orderRepository.save(order);

        return ResponseEntity.ok(orderResponse(order));
    }
}
