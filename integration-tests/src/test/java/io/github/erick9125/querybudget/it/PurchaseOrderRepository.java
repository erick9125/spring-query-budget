package io.github.erick9125.querybudget.it;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

  @Query("select o from PurchaseOrder o join fetch o.customer")
  List<PurchaseOrder> findAllWithCustomer();
}
