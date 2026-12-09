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
    @Test void updateNormalizesAndAllowsOwnEmail() {
        Customer customer = existingCustomer();
        when(repository.findById(1L)).thenReturn(Optional.of(customer));
        when(repository.findByEmailIgnoreCase("test@example.test")).thenReturn(Optional.of(customer));
        when(repository.saveAndFlush(customer)).thenReturn(customer);
        assertSame(customer,service.update(1L," Updated "," TEST@example.test "));
        verify(customer).setName("Updated");
        verify(customer).setEmail("test@example.test");
    }
    @Test void updateRejectsEmailOwnedByAnotherCustomer() {
        Customer customer = existingCustomer();
        Customer other = mock(Customer.class);
        when(other.getId()).thenReturn(2L);
        when(repository.findById(1L)).thenReturn(Optional.of(customer));
        when(repository.findByEmailIgnoreCase("other@example.test")).thenReturn(Optional.of(other));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            () -> service.update(1L,"Updated","other@example.test")).getStatusCode());
        verify(customer,never()).setEmail(anyString());
        verify(repository,never()).saveAndFlush(any(Customer.class));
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
