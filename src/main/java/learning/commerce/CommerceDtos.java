package learning.commerce;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/** Public JSON contracts; clients may submit quantities but never prices or totals. */
public final class CommerceDtos {
    private CommerceDtos() {}
    public record CreateProduct(@NotBlank @Pattern(regexp="[A-Za-z0-9][A-Za-z0-9-]{1,31}") String sku,
            @NotBlank @Size(max=120) String name,
            @NotNull @DecimalMin("0.01") @Digits(integer=10,fraction=2) BigDecimal price,
            @NotNull @Min(0) Integer stock) {}
    public record Product(UUID id, String sku, String name, BigDecimal price, int stock) {}

    public record OrderItem(@NotNull UUID productId, @NotNull @Min(1) @Max(1000) Integer quantity) {}
    // @Valid cascades validation into every list element. Limit size to bound work per transaction.
    public record CreateOrder(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{1,80}") String customerRef,
            @NotEmpty @Size(max=20) List<@NotNull @Valid OrderItem> items) {}

    /** Store the historical price paid; a future catalog price change must not change an order. */
    public record Line(UUID productId, int quantity, BigDecimal unitPrice) {}
    public record Order(UUID id, String customerRef, BigDecimal total, List<Line> lines) {}
    public record Placement(Order order, boolean replayed) {}
}
