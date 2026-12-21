package learning.commerce;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import learning.commerce.CommerceDtos.*;

/** HTTP adapter: translates request/response details, delegates atomic work to service. */
@RestController
@RequestMapping("/api")
public class CommerceController {
    private final CheckoutService service;
    public CommerceController(CheckoutService service){this.service=service;}

    @PostMapping("/products")
    public ResponseEntity<Product> create(@Valid @RequestBody CreateProduct input) {
        Product product=service.createProduct(input);
        return ResponseEntity.created(URI.create("/api/products/"+product.id())).body(product);
    }

    @GetMapping("/products")
    public List<Product> list(){return service.products();}

    @GetMapping("/products/{id}")
    public Product product(@PathVariable UUID id){return service.product(id);}

    /** 201 for fresh checkout, 200 for exact replay; both return the same order ID. */
    @PostMapping("/orders")
    public ResponseEntity<Order> order(@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody CreateOrder request){
        Placement placed=service.place(key,request);
        return ResponseEntity.status(placed.replayed()?200:201)
                .location(URI.create("/api/orders/"+placed.order().id())).body(placed.order());
    }

    @GetMapping("/orders/{id}")
    public Order get(@PathVariable UUID id){return service.order(id);}
}
