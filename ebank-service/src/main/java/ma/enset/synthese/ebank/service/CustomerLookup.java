package ma.enset.synthese.ebank.service;
import ma.enset.synthese.ebank.client.CustomerClient;
import feign.FeignException;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
@Service
public class CustomerLookup {
 private final CustomerClient client;
 private final CircuitBreakerFactory<?,?> breakers;
 public CustomerLookup(CustomerClient client,CircuitBreakerFactory<?,?> breakers){this.client=client;this.breakers=breakers;}
 public CustomerClient.CustomerView find(Long customerId){
  return breakers.create("customerLookup").run(
    ()->client.find(customerId),
    ex->{
      for(Throwable cause=ex;cause!=null;cause=cause.getCause()){
       if(cause instanceof FeignException f && f.status()==404)
        throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Customer not found",ex);
       if(cause==cause.getCause())break;
      }
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Customer service unavailable",ex);
    }
  );
 }
}
