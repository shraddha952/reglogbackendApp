
package reglog_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import reglog_backend.entity.Order;
import reglog_backend.entity.User;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUserOrderByCreatedAtDesc(User user);

    boolean existsByUser_Id(Long userId);
}
