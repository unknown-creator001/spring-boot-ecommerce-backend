package learning.commerce;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import learning.commerce.CommerceDtos.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Tests use actual PostgreSQL and independently committed service transactions. */
@SpringBootTest
@AutoConfigureMockMvc
class CheckoutTest {
    @Autowired CheckoutService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;

    @BeforeEach void reset(){jdbc.execute("truncate order_lines, orders, products");}

    private Product product(String sku,int stock){
        return service.createProduct(new CreateProduct(sku,"Example",new BigDecimal("12.50"),stock));
    }
    private CreateOrder order(Product p,int qty){
        return new CreateOrder("test-customer",List.of(new OrderItem(p.id(),qty)));
    }

    @Test void placesOrderAndSnapshotsPrice(){
        Product p=product("A1",5);
        Placement placed=service.place("key1",order(p,2));
        assertThat(placed.order().total()).isEqualByComparingTo("25.00");
        assertThat(placed.order().lines().get(0).unitPrice()).isEqualByComparingTo("12.50");
        assertThat(service.product(p.id()).stock()).isEqualTo(3);
    }

    @Test void replaysWithoutReservingTwiceAndRejectsDifferentPayload(){
        Product p=product("A2",5);
        Placement first=service.place("key2",order(p,2));
        Placement replay=service.place("key2",order(p,2));
        assertThat(replay.replayed()).isTrue();
        assertThat(replay.order().id()).isEqualTo(first.order().id());
        assertThatThrownBy(()->service.place("key2",order(p,1))).isInstanceOf(ApiException.class);
        assertThat(service.product(p.id()).stock()).isEqualTo(3);
    }

    @Test void failedMultiItemCheckoutRollsBackAllWrites(){
        Product one=product("A3",5), two=product("B3",5);
        // Force the insufficient item to sort second, guaranteeing a prior reservation is rolled back.
        Product a=one.id().compareTo(two.id())<0?one:two;
        Product b=a.id().equals(one.id())?two:one;
        jdbc.update("update products set stock=0 where id=?",b.id());
        assertThatThrownBy(()->service.place("key3",new CreateOrder("test",List.of(
                new OrderItem(a.id(),2),new OrderItem(b.id(),1))))).isInstanceOf(ApiException.class);
        assertThat(service.product(a.id()).stock()).isEqualTo(5);
        assertThat(jdbc.queryForObject("select count(*) from orders",Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from order_lines",Long.class)).isZero();
    }

    @Test void concurrentOrdersCannotOversell() throws Exception {
        Product p=product("A4",5);
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch start=new CountDownLatch(1);
        try{
            Callable<Boolean> task=()->{start.await();try{
                service.place(UUID.randomUUID().toString(),order(p,4));return true;
            }catch(ApiException conflict){return false;}};
            var a=pool.submit(task);var b=pool.submit(task);start.countDown();
            assertThat(List.of(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
            assertThat(service.product(p.id()).stock()).isEqualTo(1);
        }finally{pool.shutdownNow();}
    }

    @Test void concurrentSameKeyReturnsOneOrder() throws Exception {
        Product p=product("A5",5);
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch start=new CountDownLatch(1);
        try{
            Callable<Placement> task=()->{start.await();return service.place("same-key",order(p,2));};
            var a=pool.submit(task);var b=pool.submit(task);start.countDown();
            var one=a.get(10,TimeUnit.SECONDS);var two=b.get(10,TimeUnit.SECONDS);
            assertThat(one.order().id()).isEqualTo(two.order().id());
            assertThat(List.of(one.replayed(),two.replayed())).containsExactlyInAnyOrder(true,false);
            assertThat(service.product(p.id()).stock()).isEqualTo(3);
        }finally{pool.shutdownNow();}
    }

    @Test void apiReturnsCreatedThenReplayAndValidatesNestedFields() throws Exception {
        Product p=product("A6",5);
        String body="{\"customerRef\":\"test\",\"items\":[{\"productId\":\""+p.id()+"\",\"quantity\":2}]}";
        mvc.perform(post("/api/orders").header("Idempotency-Key","http-key").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.total").value(25.0));
        mvc.perform(post("/api/orders").header("Idempotency-Key","http-key").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/api/orders").header("Idempotency-Key","bad").contentType(MediaType.APPLICATION_JSON).content(body.replace("2}","0}")))
                .andExpect(status().isBadRequest());
    }
}
