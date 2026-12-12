
package reglog_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import reglog_backend.entity.WishlistItem;
import reglog_backend.entity.User;

public interface WishlistRepository
        extends JpaRepository<WishlistItem, Long> {

    List<WishlistItem> findByUser(User user);

    Optional<WishlistItem> findByUserAndProductId(
        User user, Long productId
    );

    void deleteByUser_Id(Long userId);
}
