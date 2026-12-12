
package reglog_backend.service;

import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import reglog_backend.entity.User;
import reglog_backend.entity.WishlistItem;
import reglog_backend.repository.UserRepository;
import reglog_backend.repository.WishlistRepository;

@Service
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final UserRepository userRepository;

    public WishlistService(
            WishlistRepository wishlistRepository,
            UserRepository userRepository) {
        this.wishlistRepository = wishlistRepository;
        this.userRepository = userRepository;
    }

    // GET LOGGED-IN USER
    private User getLoggedInUser() {
        String email = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        return userRepository.findByEmail(email);
    }

    // ADD TO WISHLIST
    public WishlistItem addToWishlist(
            Long productId,
            String productName,
            double price,
            String image) {

        User user = getLoggedInUser();

        return wishlistRepository
                .findByUserAndProductId(user, productId)
                .orElseGet(() -> {
                    WishlistItem item = new WishlistItem();

                    item.setProductId(productId);
                    item.setProductName(productName);
                    item.setPrice(price);
                    item.setImage(image);
                    item.setUser(user);

                    return wishlistRepository.save(item);
                });
    }

    // GET CUSTOMER WISHLIST
    public List<WishlistItem> getWishlist() {
        User user = getLoggedInUser();
        return wishlistRepository.findByUser(user);
    }

    // REMOVE FROM WISHLIST
    public void removeFromWishlist(Long id) {

        User user = getLoggedInUser();

        WishlistItem item = wishlistRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Wishlist item not found"));

        if (!item.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized wishlist item");
        }

        wishlistRepository.delete(item);
    }
}
