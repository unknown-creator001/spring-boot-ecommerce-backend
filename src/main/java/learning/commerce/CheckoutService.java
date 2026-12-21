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
        return repo.insertProduct(new Product(UUID.randomUUID(),input.sku().toUpperCase(Locale.ROOT),
                input.name().strip(),input.price().setScale(2,RoundingMode.UNNECESSARY),input.stock()));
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
        validateKey(key);
        List<OrderItem> items=canonicalItems(request.items());
        String fingerprint=fingerprint(request.customerRef(),items);
        UUID orderId=UUID.randomUUID();

        // Claim FIRST. PostgreSQL's unique constraint serializes same-key contenders.
        // Under READ COMMITTED a losing insert sees the winning row in the next SELECT.
        if(!repo.claim(orderId,key,fingerprint,request.customerRef())) {
            var previous=repo.existing(key);
            if(!previous.fingerprint().equals(fingerprint)) throw ApiException.conflict("Idempotency key has a different payload.");
            return new Placement(requireOrder(previous.id()),true);
        }

        BigDecimal total=BigDecimal.ZERO.setScale(2);
        // Sorting by ID gives all concurrent checkouts a consistent lock order.
        // If a later item fails, the transaction also rolls back earlier reservations.
        for(OrderItem item:items) {
            Product product=repo.lockProduct(item.productId())
                    .orElseThrow(()->ApiException.missing("Product not found."));
            if(item.quantity()>product.stock()) throw ApiException.conflict("Insufficient stock for "+product.sku());
            repo.reserve(product.id(),item.quantity());
            repo.insertLine(orderId,new Line(product.id(),item.quantity(),product.price()));
            total=total.add(product.price().multiply(BigDecimal.valueOf(item.quantity())));
        }
        repo.updateTotal(orderId,total);
        return new Placement(requireOrder(orderId),false);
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
