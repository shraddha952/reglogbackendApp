
package reglog_backend.controller;

import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import reglog_backend.entity.CartItem;
import reglog_backend.service.CartService;

@RestController
@RequestMapping("/api/cart")
@CrossOrigin(origins = "http://localhost:5173")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    // ADD PRODUCT
    @PostMapping("/add")
    public CartItem addToCart(@RequestBody CartRequest request) {
        return cartService.addToCart(
                request.getProductId(),
                request.getProductName(),
                request.getPrice(),
                request.getImage()
        );
    }

    // GET CUSTOMER CART
    @GetMapping
    public List<CartItem> getCart() {
        return cartService.getCart();
    }

    // UPDATE QUANTITY
    @PutMapping("/update/{id}")
    public CartItem updateQuantity(
            @PathVariable Long id,
            @RequestBody QuantityRequest request) {

        return cartService.updateQuantity(id, request.getQuantity());
    }

    // REMOVE PRODUCT
    @DeleteMapping("/remove/{id}")
    public String removeItem(@PathVariable Long id) {
        cartService.removeItem(id);
        return "Product removed from cart";
    }

    // CLEAR CART
    @DeleteMapping("/clear")
    public String clearCart() {
        cartService.clearCart();
        return "Cart cleared successfully";
    }

    // CART REQUEST
    public static class CartRequest {

        private Long productId;
        private String productName;
        private double price;
        private String image;

        public Long getProductId() {
            return productId;
        }

        public void setProductId(Long productId) {
            this.productId = productId;
        }

        public String getProductName() {
            return productName;
        }

        public void setProductName(String productName) {
            this.productName = productName;
        }

        public double getPrice() {
            return price;
        }

        public void setPrice(double price) {
            this.price = price;
        }

        public String getImage() {
            return image;
        }

        public void setImage(String image) {
            this.image = image;
        }
    }

    // QUANTITY REQUEST
    public static class QuantityRequest {

        private int quantity;

        public int getQuantity() {
            return quantity;
        }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }
    }
}
