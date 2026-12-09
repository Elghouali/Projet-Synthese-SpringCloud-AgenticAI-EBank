package ma.enset.synthese.customer;

import ma.enset.synthese.customer.domain.Customer;
import ma.enset.synthese.customer.repo.CustomerRepository;
import ma.enset.synthese.customer.service.CustomerService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomerServiceTest {
    private final CustomerRepository repository = mock(CustomerRepository.class);
    private final CustomerService service = new CustomerService(repository);
    @Test void normalizesEmailBeforeSaving() {
        when(repository.saveAndFlush(any(Customer.class))).thenAnswer(i -> i.getArgument(0));
        Customer result = service.create("  Test User ", "TEST@EXAMPLE.TEST");
        assertEquals("test@example.test", result.getEmail());
        assertEquals("Test User", result.getName());
    }
    @Test void missingCustomerReturns404() {
        when(repository.findById(12L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> service.get(12L)).getStatusCode());
    }
    @Test void physicalDeletionCannotOrphanAccounts() {
        when(repository.existsById(1L)).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> service.delete(1L)).getStatusCode());
        verify(repository, never()).deleteById(anyLong());
    }
    @Test void missingDeletionReturns404() {
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> service.delete(99L)).getStatusCode());
        verify(repository, never()).deleteById(anyLong());
    }
    private Customer existingCustomer() { Customer c = mock(Customer.class); when(c.getId()).thenReturn(1L); return c; }
    @Test void duplicateEmailReturnsConflict() {
        Customer existing = existingCustomer();
        when(repository.findByEmailIgnoreCase("test@example.test")).thenReturn(Optional.of(existing));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
            () -> service.create("Test","TEST@example.test")).getStatusCode());
        verify(repository, never()).saveAndFlush(any(Customer.class));
    }
}
