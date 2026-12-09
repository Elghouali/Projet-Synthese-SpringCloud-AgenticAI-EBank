package ma.enset.synthese.customer.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ma.enset.synthese.customer.domain.Customer;
import ma.enset.synthese.customer.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {
    private final CustomerService service;
    public CustomerController(CustomerService service) { this.service = service; }

    public record CustomerInput(@NotBlank @Size(max=255) String name,
                                @NotBlank @Email @Size(max=255) String email) {}
    public record CustomerView(Long id, String name, String email) {
        static CustomerView from(Customer c) { return new CustomerView(c.getId(), c.getName(), c.getEmail()); }
    }

    @GetMapping public List<CustomerView> list() {
        return service.list().stream().map(CustomerView::from).toList();
    }
    @GetMapping("/{id}") public CustomerView get(@PathVariable Long id) {
        return CustomerView.from(service.get(id));
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public CustomerView create(@Valid @RequestBody CustomerInput input) {
        return CustomerView.from(service.create(input.name(), input.email()));
    }
    @PutMapping("/{id}") public CustomerView update(@PathVariable Long id, @Valid @RequestBody CustomerInput input) {
        return CustomerView.from(service.update(id, input.name(), input.email()));
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }
}
