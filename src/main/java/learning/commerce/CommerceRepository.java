package learning.commerce;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import learning.commerce.CommerceDtos.*;

/**
 * Explicit JDBC lets you see exactly when SQL runs. JdbcTemplate binds parameters,
 * manages statements/results and participates in the caller's Spring transaction.
 * Never concatenate client input into SQL.
 */
@Repository
public class CommerceRepository {
    private final JdbcTemplate jdbc;

    public CommerceRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private Product product(ResultSet rs, int row) throws SQLException {
        return new Product(rs.getObject("id", UUID.class), rs.getString("sku"), rs.getString("name"),
                rs.getBigDecimal("price"), rs.getInt("stock"));
    }

    public Product insertProduct(Product value) {
        jdbc.update("insert into products(id,sku,name,price,stock) values (?,?,?,?,?)",
                value.id(),value.sku(),value.name(),value.price(),value.stock());
        return value;
    }

    public List<Product> products() {
        return jdbc.query("select * from products order by sku", this::product);
    }

    public Optional<Product> findProduct(UUID id) {
        return jdbc.query("select * from products where id=?", this::product,id).stream().findFirst();
    }

    /** Lock until transaction commits. All checkouts acquire product locks in the same order. */
    public Optional<Product> lockProduct(UUID id) {
        return jdbc.query("select * from products where id=? for update", this::product,id).stream().findFirst();
    }

    public void reserve(UUID id, int quantity) {
        // DB CHECK is a second line of defense if service validation is ever bypassed.
        jdbc.update("update products set stock=stock-? where id=?",quantity,id);
    }

    /** Atomic unique-key claim. 0 means another committed order owns this key. */
    public boolean claim(UUID id,String key,String fingerprint,String customerRef) {
        return jdbc.update("insert into orders(id,request_key,fingerprint,customer_ref,total) values (?,?,?,?,0) on conflict(request_key) do nothing",
                id,key,fingerprint,customerRef)==1;
    }

    record Existing(UUID id,String fingerprint) {}

    public Existing existing(String key) {
        return jdbc.queryForObject("select id,fingerprint from orders where request_key=?",
                (rs,row)->new Existing(rs.getObject("id",UUID.class),rs.getString("fingerprint")),key);
    }

    public void insertLine(UUID orderId, Line line) {
        jdbc.update("insert into order_lines(order_id,product_id,quantity,unit_price) values (?,?,?,?)",
                orderId,line.productId(),line.quantity(),line.unitPrice());
    }

    public void updateTotal(UUID id,BigDecimal total) {
        jdbc.update("update orders set total=? where id=?",total,id);
    }

    /** Map header and lines separately to avoid repeated header data and mutable entities. */
    public Optional<Order> findOrder(UUID id) {
        record Header(UUID id,String customer,BigDecimal total) {}
        var header=jdbc.query("select id,customer_ref,total from orders where id=?",
                (rs,row)->new Header(rs.getObject("id",UUID.class),rs.getString("customer_ref"),rs.getBigDecimal("total")),id)
                .stream().findFirst();
        if(header.isEmpty()) return Optional.empty();
        var lines=jdbc.query("select product_id,quantity,unit_price from order_lines where order_id=? order by product_id",
                (rs,row)->new Line(rs.getObject("product_id",UUID.class),rs.getInt("quantity"),rs.getBigDecimal("unit_price")),id);
        var h=header.get();
        return Optional.of(new Order(h.id(),h.customer(),h.total(),List.copyOf(lines)));
    }
}
