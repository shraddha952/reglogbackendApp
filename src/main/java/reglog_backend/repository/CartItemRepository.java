
package reglog_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import reglog_backend.entity.CartItem;
import reglog_backend.entity.User;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    // Find cart items belonging to a customer
    List<CartItem> findByUser(User user);

    // Delete ONLY the selected customer's cart items
    @Modifying
    @Transactional
    @Query("DELETE FROM CartItem c WHERE c.user.id = :customerId")
    int deleteAllByCustomerId(
            @Param("customerId") Long customerId
    );

}
