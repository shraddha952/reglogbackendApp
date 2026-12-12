
package reglog_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import reglog_backend.entity.Order;
import reglog_backend.entity.OrderItem;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrder(Order order);

}

