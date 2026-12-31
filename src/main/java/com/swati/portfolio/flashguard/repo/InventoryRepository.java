package com.swati.portfolio.flashguard.repo;
import com.swati.portfolio.flashguard.domain.InventoryItem;
import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
@Repository public interface InventoryRepository extends JpaRepository<InventoryItem,Long> {
 java.util.Optional<InventoryItem> findBySku(String sku);
 @Modifying @Query("update InventoryItem i set i.available=i.available-:q, i.reserved=i.reserved+:q where i.sku=:sku and i.available>=:q")
 int reserve(@Param("sku") String sku,@Param("q") int quantity);
 @Modifying @Query("update InventoryItem i set i.available=i.available+:q, i.reserved=i.reserved-:q where i.sku=:sku and i.reserved>=:q")
 int release(@Param("sku") String sku,@Param("q") int quantity);
}
