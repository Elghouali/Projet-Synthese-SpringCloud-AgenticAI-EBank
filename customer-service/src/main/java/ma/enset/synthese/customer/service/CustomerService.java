package ma.enset.synthese.customer.service;

import ma.enset.synthese.customer.domain.Customer;
import ma.enset.synthese.customer.repo.CustomerRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Locale;

@Service
public class CustomerService {
    private final CustomerRepository repository;
    public CustomerService(CustomerRepository repository) { this.repository = repository; }
    @Transactional(readOnly=true)
    public List<Customer> list() { return repository.findAll(); }
    @Transactional(readOnly=true)
    public Customer get(Long id) {
        return repository.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
    }
    @Transactional
    public Customer create(String name, String email) {
        String normalized = normalize(email);
        checkEmail(normalized, null);
        return save(new Customer(name.trim(), normalized));
    }
    @Transactional
    public Customer update(Long id, String name, String email) {
        Customer customer = get(id);
        String normalized = normalize(email);
        checkEmail(normalized, id);
        customer.setName(name.trim());
        customer.setEmail(normalized);
        return save(customer);
    }
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found");
        // V1 keeps customer identities stable across Keycloak and independent banking DBs.
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Physical customer deletion is disabled in V1");
    }
    private static String normalize(String email) { return email.trim().toLowerCase(Locale.ROOT); }
    private void checkEmail(String email, Long currentId) {
        repository.findByEmailIgnoreCase(email)
            .filter(c -> !c.getId().equals(currentId))
            .ifPresent(c -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "Email exists"); });
    }
    private Customer save(Customer customer) {
        try { return repository.saveAndFlush(customer); }
        catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Customer conflicts with existing data", ex);
        }
    }
}
