
package reglog_backend.controller;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import reglog_backend.entity.WishlistItem;
import reglog_backend.service.WishlistService;

@RestController
@RequestMapping("/api/wishlist")
@CrossOrigin(origins = "http://localhost:5173")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    // ADD TO WISHLIST
    @PostMapping("/add")
    public WishlistItem addToWishlist(@RequestBody WishlistRequest request) {

        return wishlistService.addToWishlist(
                request.getProductId(),
                request.getProductName(),
                request.getPrice(),
                request.getImage()
        );
    }

    // GET WISHLIST
    @GetMapping
    public List<WishlistItem> getWishlist() {
        return wishlistService.getWishlist();
    }

    // REMOVE FROM WISHLIST
    @DeleteMapping("/{id}")
    public String removeFromWishlist(@PathVariable Long id) {
        wishlistService.removeFromWishlist(id);
        return "Wishlist item removed successfully";
    }

    // REQUEST BODY
    public static class WishlistRequest {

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
}
