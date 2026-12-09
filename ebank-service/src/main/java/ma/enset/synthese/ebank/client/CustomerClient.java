package ma.enset.synthese.ebank.client;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
@FeignClient(name="customer-service")
public interface CustomerClient {
 @GetMapping("/api/customers/{id}") CustomerView find(@PathVariable("id") Long id, @RequestHeader(value="Authorization",required=false) String authorization);
 record CustomerView(Long id,String name,String email){}
}
