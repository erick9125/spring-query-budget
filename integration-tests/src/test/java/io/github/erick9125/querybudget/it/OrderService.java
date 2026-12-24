package io.github.erick9125.querybudget.it;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrderService {

  private final PurchaseOrderRepository orders;
  private final CustomerRepository customers;

  OrderService(PurchaseOrderRepository orders, CustomerRepository customers) {
    this.orders = orders;
    this.customers = customers;
  }

  /** Loads one customer per order: the N+1 problem. */
  @Transactional(readOnly = true)
  public List<String> customerNamesLazily() {
    return namesOf(orders.findAll());
  }

  @Transactional(readOnly = true)
  public List<String> customerNamesWithJoinFetch() {
    return namesOf(orders.findAllWithCustomer());
  }

  @Transactional
  public void placeOrders(int count) {
    for (int i = 0; i < count; i++) {
      orders.save(new PurchaseOrder(customers.save(new Customer("customer-" + i))));
    }
  }

  @Transactional
  public void deleteAll() {
    orders.deleteAllInBatch();
    customers.deleteAllInBatch();
  }

  private static List<String> namesOf(List<PurchaseOrder> orders) {
    return orders.stream().map(order -> order.getCustomer().getName()).toList();
  }
}
