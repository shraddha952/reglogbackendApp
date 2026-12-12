
package reglog_backend.service;

import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import reglog_backend.entity.CartItem;
import reglog_backend.entity.User;
import reglog_backend.repository.CartItemRepository;
import reglog_backend.repository.UserRepository;

@Service
public class CartService {

    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;

    public CartService(
            CartItemRepository cartItemRepository,
            UserRepository userRepository) {
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
    }

    private User getLoggedInUser() {
        String email = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        return userRepository.findByEmail(email);
    }

    // ADD PRODUCT
    public CartItem addToCart(
            Long productId,
            String productName,
            double price,
            String image) {

        User user = getLoggedInUser();

        List<CartItem> items = cartItemRepository.findByUser(user);

        for (CartItem item : items) {
            if (item.getProductId().equals(productId)) {
                item.setQuantity(item.getQuantity() + 1);
                return cartItemRepository.save(item);
            }
        }

        CartItem newItem = new CartItem();
        newItem.setProductId(productId);
        newItem.setProductName(productName);
        newItem.setPrice(price);
        newItem.setImage(image);
        newItem.setQuantity(1);
        newItem.setUser(user);

        return cartItemRepository.save(newItem);
    }

    // GET CUSTOMER CART
    public List<CartItem> getCart() {
        User user = getLoggedInUser();
        return cartItemRepository.findByUser(user);
    }

    // UPDATE QUANTITY
    public CartItem updateQuantity(Long id, int quantity) {

        User user = getLoggedInUser();

        CartItem item = cartItemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cart item not found"));

        if (!item.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized cart item");
        }

        if (quantity <= 0) {
            cartItemRepository.delete(item);
            return null;
        }

        item.setQuantity(quantity);

        return cartItemRepository.save(item);
    }

    // REMOVE PRODUCT
    public void removeItem(Long id) {

        User user = getLoggedInUser();

        CartItem item = cartItemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cart item not found"));

        if (!item.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized cart item");
        }

        cartItemRepository.delete(item);
    }

    // CLEAR CUSTOMER CART
    public void clearCart() {
        User user = getLoggedInUser();

        List<CartItem> items = cartItemRepository.findByUser(user);

        cartItemRepository.deleteAll(items);
    }
}
