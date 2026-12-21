package learning.commerce;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import learning.commerce.CommerceDtos.*;

/**
 * The application service owns the transaction boundary. Each successful
 * checkout writes the order header, line price snapshots and stock decreases
 * together. A thrown unchecked exception rolls all effects back.
 */
@Service
public class CheckoutService {
    private final CommerceRepository repo;
    public CheckoutService(CommerceRepository repo) { this.repo=repo; }

    @Transactional
    public Product createProduct(CreateProduct input) {
        // TODO milestone 1: normalize SKU, price and name; insert and return product.
        throw new UnsupportedOperationException("TODO create product");
    }

    @Transactional(readOnly=true)
    public List<Product> products() { return repo.products(); }

    @Transactional(readOnly=true)
    public Product product(UUID id) {
        return repo.findProduct(id).orElseThrow(()->ApiException.missing("Product not found."));
    }

    /**
     * A canonical fingerprint makes reordering identical items an equivalent
     * request. A different payload with the same key is a conflict, not a new order.
     */
    @Transactional
    public Placement place(String key,CreateOrder request) {
        // TODO milestones 2–3: validate, canonicalize, claim, handle replay; lock sorted products,
        // reserve stock, snapshot price, compute total. Keep every write in this transaction.
        throw new UnsupportedOperationException("TODO transactional checkout");
    }

    @Transactional(readOnly=true)
    public Order order(UUID id) { return requireOrder(id); }

    // Check uniqueness before touching the database; sort deterministically.
    private List<OrderItem> canonicalItems(List<OrderItem> items) {
        var seen=new HashSet<UUID>();
        for(OrderItem i:items) if(!seen.add(i.productId())) throw ApiException.bad("A product may appear only once.");
        return items.stream().sorted(Comparator.comparing(OrderItem::productId)).toList();
    }

    private String fingerprint(String customer,List<OrderItem> items) {
        // customerRef and UUID have restricted characters, so separators are unambiguous.
        StringBuilder value=new StringBuilder(customer);
        for(OrderItem item:items) value.append('|').append(item.productId()).append(':').append(item.quantity());
        return value.toString();
    }

    private void validateKey(String key) {
        if(key==null || !key.matches("[A-Za-z0-9_-]{1,80}")) throw ApiException.bad("Invalid Idempotency-Key.");
    }

    private Order requireOrder(UUID id) {
        return repo.findOrder(id).orElseThrow(()->ApiException.missing("Order not found."));
    }
}
