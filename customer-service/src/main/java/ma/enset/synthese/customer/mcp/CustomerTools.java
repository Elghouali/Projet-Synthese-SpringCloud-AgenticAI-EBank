package ma.enset.synthese.customer.mcp;
import ma.enset.synthese.customer.domain.Customer;
import ma.enset.synthese.customer.service.CustomerService;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.*;
import org.springframework.stereotype.Component;
import java.util.List;
@Component
public class CustomerTools {
 private final CustomerService service;
 public CustomerTools(CustomerService service){this.service=service;}
 @Tool(description="List all bank customers (id, name, email), read-only")
 public List<Customer> listCustomers(){return service.list();}
 @Tool(description="Find one bank customer by numeric ID, read-only")
 public Customer getCustomer(@ToolParam(description="Numeric customer ID") Long customerId){try { return service.get(customerId); } catch (ResponseStatusException ex) { if (ex.getStatusCode().value()==404) return null; throw ex; }}
 @Configuration static class Registration {
  @Bean ToolCallbackProvider customerToolCallbacks(CustomerTools tools){return MethodToolCallbackProvider.builder().toolObjects(tools).build();}
 }
}
