
package reglog_backend.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;

import reglog_backend.config.RazorpayConfig;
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
@RequestMapping("/api/payments")
public class PaymentController {

    private final RazorpayConfig razorpayConfig;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CartItemRepository cartItemRepository;

    public PaymentController(
            RazorpayConfig razorpayConfig,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            CartItemRepository cartItemRepository) {

        this.razorpayConfig = razorpayConfig;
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

    private String getValue(Map<?, ?> map, String... keys) {

        for (String key : keys) {
            Object value = map.get(key);

            if (value != null) {
                return value.toString();
            }
        }

        return "";
    }

    private long toPaise(BigDecimal amount) {

        return amount.multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    // STEP 1: CREATE RAZORPAY PAYMENT ORDER

    @PostMapping("/create-order")
    @Transactional
    public ResponseEntity<?> createPaymentOrder(
            @RequestBody Map<String, Object> request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not found");
        }

        try {

            Object customerObject = request.get("customer");
            Object itemsObject = request.get("items");

            if (!(customerObject instanceof Map) ||
                    !(itemsObject instanceof List) ||
                    ((List<?>) itemsObject).isEmpty()) {

                return ResponseEntity.badRequest()
                        .body("Customer and order items are required");
            }

            Map<?, ?> customer = (Map<?, ?>) customerObject;
            List<?> requestedItems = (List<?>) itemsObject;

            String customerName = getValue(
                    customer, "customerName", "fullName", "name");

            String phone = getValue(customer, "phone", "mobile");
            String address = getValue(customer, "address");
            String city = getValue(customer, "city");
            String pincode = getValue(customer, "pincode", "pinCode");

            if (customerName.isBlank() ||
                    phone.isBlank() ||
                    address.isBlank() ||
                    city.isBlank() ||
                    pincode.isBlank()) {

                return ResponseEntity.badRequest()
                        .body("Complete delivery details are required");
            }

            Map<Long, Product> products = new LinkedHashMap<>();
            Map<Long, Integer> quantities = new LinkedHashMap<>();

            BigDecimal total = BigDecimal.ZERO;

            // VALIDATE PRODUCTS
            for (Object object : requestedItems) {

                if (!(object instanceof Map)) {
                    return ResponseEntity.badRequest()
                            .body("Invalid product details");
                }

                Map<?, ?> item = (Map<?, ?>) object;

                Long productId = Long.parseLong(
                        getValue(item, "id", "productId"));

                int quantity = Integer.parseInt(
                        getValue(item, "quantity"));

                if (quantity <= 0) {
                    return ResponseEntity.badRequest()
                            .body("Invalid product quantity");
                }

                Product product = products.get(productId);

                if (product == null) {

                    product = productRepository.findById(productId)
                            .orElse(null);

                    if (product == null) {
                        return ResponseEntity.badRequest()
                                .body("Product not found: " + productId);
                    }

                    products.put(productId, product);
                }

                int combinedQuantity = Math.addExact(
                        quantities.getOrDefault(productId, 0),
                        quantity);

                quantities.put(productId, combinedQuantity);
            }

            // CHECK STOCK AND CALCULATE SERVER-SIDE TOTAL
            for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {

                Product product = products.get(entry.getKey());
                int quantity = entry.getValue();

                if (product.getStock() < quantity) {
                    return ResponseEntity.badRequest()
                            .body("Insufficient stock for "
                                    + product.getName());
                }

                if (product.getPrice() < 0 ||
                        !Double.isFinite(product.getPrice())) {

                    return ResponseEntity.badRequest()
                            .body("Invalid product price");
                }

                BigDecimal itemTotal = BigDecimal.valueOf(
                        product.getPrice())
                        .multiply(BigDecimal.valueOf(quantity));

                total = total.add(itemTotal);
            }

            total = total.setScale(2, RoundingMode.HALF_UP);

            long amountInPaise = toPaise(total);

            // VALIDATE RAZORPAY CONFIGURATION
            if (razorpayConfig.getKeyId() == null ||
                    razorpayConfig.getKeyId().isBlank() ||
                    razorpayConfig.getKeySecret() == null ||
                    razorpayConfig.getKeySecret().isBlank()) {

                System.err.println(
                        "RAZORPAY ERROR: Key ID or Key Secret is missing");

                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("Razorpay configuration is missing");
            }

            // CREATE RAZORPAY ORDER
            RazorpayClient razorpay = new RazorpayClient(
                    razorpayConfig.getKeyId(),
                    razorpayConfig.getKeySecret());

            JSONObject options = new JSONObject();

            options.put("amount", amountInPaise);
            options.put("currency", "INR");
            options.put("receipt", "LW" + System.currentTimeMillis());

            System.out.println("Creating Razorpay order...");
            System.out.println("Amount in paise: " + amountInPaise);

            com.razorpay.Order razorpayOrder =
                    razorpay.orders.create(options);

            String razorpayOrderId =
                    razorpayOrder.get("id").toString();

            System.out.println(
                    "Razorpay order created: " + razorpayOrderId);

            // SAVE PENDING CUSTOMER ORDER
            Order order = new Order();

            order.setUser(user);
            order.setCustomerName(customerName);
            order.setPhone(phone);
            order.setAddress(address);
            order.setCity(city);
            order.setPincode(pincode);

            order.setTotalAmount(total);
            order.setPaymentMethod("Razorpay");
            order.setPaymentStatus("Pending");
            order.setOrderStatus("Pending");

            order.setRazorpayOrderId(razorpayOrderId);

            order = orderRepository.save(order);

            // SAVE ORDER ITEMS
            for (Object object : requestedItems) {

                Map<?, ?> requestedProduct = (Map<?, ?>) object;

                Long productId = Long.parseLong(
                        getValue(requestedProduct, "id", "productId"));

                int quantity = Integer.parseInt(
                        getValue(requestedProduct, "quantity"));

                Product product = products.get(productId);

                OrderItem orderItem = new OrderItem();

                orderItem.setProductId(product.getId().toString());
                orderItem.setProductName(product.getName());
                orderItem.setImage(product.getImage());

                orderItem.setPrice(
                        BigDecimal.valueOf(product.getPrice()));

                orderItem.setQuantity(quantity);
                orderItem.setOrder(order);

                orderItemRepository.save(orderItem);
            }

            // SEND PAYMENT DETAILS TO REACT
            Map<String, Object> response = new LinkedHashMap<>();

            response.put("orderId", order.getId());
            response.put("razorpayOrderId", razorpayOrderId);
            response.put("amount", amountInPaise);
            response.put("currency", "INR");
            response.put("key", razorpayConfig.getKeyId());

            return ResponseEntity.ok(response);

        } catch (NumberFormatException | ArithmeticException e) {

            e.printStackTrace();

            return ResponseEntity.badRequest()
                    .body("Invalid product ID, quantity or amount");

        } catch (RazorpayException e) {

            System.err.println("========== RAZORPAY CREATE ORDER ERROR ==========");
            System.err.println("Error message: " + e.getMessage());
            e.printStackTrace();
            System.err.println("=================================================");

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Unable to create Razorpay payment order: "
                            + e.getMessage());
        }
    }

    // STEP 2: VERIFY PAYMENT AND CONFIRM ORDER

    @PostMapping("/verify")
    @Transactional
    public ResponseEntity<?> verifyPayment(
            @RequestBody Map<String, Object> request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not found");
        }

        try {

            Long orderId = Long.parseLong(
                    getValue(request, "orderId"));

            String razorpayOrderId =
                    getValue(request, "razorpay_order_id");

            String razorpayPaymentId =
                    getValue(request, "razorpay_payment_id");

            String razorpaySignature =
                    getValue(request, "razorpay_signature");

            // BUY NOW FLAG
            boolean buyNow = Boolean.parseBoolean(
                    getValue(request, "buyNow"));

            if (razorpayOrderId.isBlank() ||
                    razorpayPaymentId.isBlank() ||
                    razorpaySignature.isBlank()) {

                return ResponseEntity.badRequest()
                        .body("Payment verification details are missing");
            }

            Order order = orderRepository.findById(orderId)
                    .orElse(null);

            if (order == null ||
                    !order.getUser().getId().equals(user.getId())) {

                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("Order not found");
            }

            // PREVENT DUPLICATE PAYMENT PROCESSING
            if ("Paid".equals(order.getPaymentStatus())) {

                Map<String, Object> response = new LinkedHashMap<>();

                response.put("message", "Payment already verified");
                response.put("orderId", order.getId());

                return ResponseEntity.ok(response);
            }

            if (!razorpayOrderId.equals(order.getRazorpayOrderId())) {

                return ResponseEntity.badRequest()
                        .body("Razorpay order ID mismatch");
            }

            // VERIFY RAZORPAY SIGNATURE
            JSONObject attributes = new JSONObject();

            attributes.put("razorpay_order_id", razorpayOrderId);
            attributes.put("razorpay_payment_id", razorpayPaymentId);
            attributes.put("razorpay_signature", razorpaySignature);

            boolean signatureValid =
                    Utils.verifyPaymentSignature(
                            attributes,
                            razorpayConfig.getKeySecret()
                    );

            if (!signatureValid) {

                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body("Invalid payment signature");
            }

            // FETCH PAYMENT DIRECTLY FROM RAZORPAY
            RazorpayClient razorpay = new RazorpayClient(
                    razorpayConfig.getKeyId(),
                    razorpayConfig.getKeySecret());

            Payment payment = razorpay.payments.fetch(
                    razorpayPaymentId);

            String paymentStatus = payment.get("status").toString();

            String paymentOrderId = payment.get("order_id").toString();

            if (!"captured".equals(paymentStatus)) {

                return ResponseEntity.badRequest()
                        .body("Payment has not been captured yet");
            }

            if (!razorpayOrderId.equals(paymentOrderId)) {

                return ResponseEntity.badRequest()
                        .body("Payment does not belong to this order");
            }

            long expectedAmount = toPaise(order.getTotalAmount());

            long paidAmount = Long.parseLong(
                    payment.get("amount").toString());

            if (paidAmount != expectedAmount ||
                    !"INR".equals(payment.get("currency").toString())) {

                return ResponseEntity.badRequest()
                        .body("Payment amount or currency mismatch");
            }

            // CHECK STOCK AGAIN BEFORE CONFIRMING
            List<OrderItem> items =
                    orderItemRepository.findByOrder(order);

            Map<Long, Product> products = new LinkedHashMap<>();
            Map<Long, Integer> quantities = new LinkedHashMap<>();

            for (OrderItem item : items) {

                Long productId = Long.parseLong(item.getProductId());

                Product product = productRepository.findById(productId)
                        .orElse(null);

                if (product == null) {
                    return ResponseEntity.badRequest()
                            .body("Product no longer exists");
                }

                products.put(productId, product);

                quantities.put(
                        productId,
                        quantities.getOrDefault(productId, 0)
                                + item.getQuantity());
            }

            for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {

                Product product = products.get(entry.getKey());

                if (product.getStock() < entry.getValue()) {

                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body("Insufficient stock after payment. "
                                    + "Please contact Little Wonders support.");
                }
            }

            // REDUCE STOCK ONLY AFTER PAYMENT SUCCESS
            for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {

                Product product = products.get(entry.getKey());

                product.setStock(
                        product.getStock() - entry.getValue());

                productRepository.save(product);
            }

            // CONFIRM ORDER
            order.setPaymentStatus("Paid");
            order.setOrderStatus("Confirmed");
            order.setRazorpayPaymentId(razorpayPaymentId);

            order = orderRepository.save(order);

            // CLEAR DATABASE CART ONLY FOR NORMAL CART CHECKOUT
            if (!buyNow) {

                int deletedItems =
                        cartItemRepository.deleteAllByCustomerId(user.getId());

                System.out.println(
                        "Razorpay payment successful. Customer cart cleared: "
                                + deletedItems);

            } else {

                System.out.println(
                        "Razorpay Buy Now payment successful. "
                                + "Existing customer cart preserved.");

            }

            Map<String, Object> response = new LinkedHashMap<>();

            response.put("message", "Payment successful");
            response.put("orderId", order.getId());
            response.put("orderStatus", order.getOrderStatus());
            response.put("paymentStatus", order.getPaymentStatus());
            response.put("total", order.getTotalAmount());
            response.put("buyNow", buyNow);

            return ResponseEntity.ok(response);

        } catch (NumberFormatException | ArithmeticException e) {

            e.printStackTrace();

            return ResponseEntity.badRequest()
                    .body("Invalid payment verification details");

        } catch (RazorpayException e) {

            System.err.println("========== RAZORPAY VERIFY ERROR ==========");
            System.err.println("Error message: " + e.getMessage());
            e.printStackTrace();
            System.err.println("============================================");

            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Unable to verify payment with Razorpay");
        }
    }
}
