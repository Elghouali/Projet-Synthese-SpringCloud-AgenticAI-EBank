package ma.enset.synthese.ebank.api;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import ma.enset.synthese.ebank.domain.*;
import ma.enset.synthese.ebank.service.AccountService;
import ma.enset.synthese.ebank.service.BankIdempotencyService;
import ma.enset.synthese.ebank.service.BankIdempotencyService.AccountResult;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.core.Authentication;
import ma.enset.synthese.ebank.security.AccessScope;
@RestController @RequestMapping("/api/accounts")
public class BankController {
 private final AccountService service;
 private final BankIdempotencyService idempotency;
 public BankController(AccountService service,BankIdempotencyService idempotency){this.service=service;this.idempotency=idempotency;}
 public record NewAccount(@NotNull Long customerId,@NotNull AccountType type,@NotNull @Digits(integer=17,fraction=2) @DecimalMin("0") BigDecimal initialBalance){}
 public record Amount(@NotNull @Digits(integer=17,fraction=2) @DecimalMin(value="0",inclusive=false) BigDecimal amount){}
 public record Transfer(@NotBlank String destinationAccountId,@NotNull @Digits(integer=17,fraction=2) @DecimalMin(value="0",inclusive=false) BigDecimal amount){}
 @GetMapping public List<BankAccount> all(@RequestParam(required=false) Long customerId,Authentication authentication){Long own=AccessScope.ownCustomer(authentication);if(own!=null){if(customerId!=null)AccessScope.requireOwn(own,customerId);return service.forCustomer(own);}return customerId==null?service.list():service.forCustomer(customerId);}
 @GetMapping("/{id}") public BankAccount one(@PathVariable String id,Authentication authentication){BankAccount account=service.get(id);AccessScope.requireOwn(AccessScope.ownCustomer(authentication),account.getCustomerId());return account;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public AccountResult create(@Valid @RequestBody NewAccount body,@RequestHeader("Idempotency-Key") String key,Authentication actor){
  return idempotency.execute(actor.getName(),key,List.of("CREATE",body.customerId().toString(),body.type().name(),money(body.initialBalance())),()->service.create(body.customerId(),body.type(),body.initialBalance()));
 }
 @PostMapping("/{id}/deposit")
 public AccountResult deposit(@PathVariable String id,@Valid @RequestBody Amount body,@RequestHeader("Idempotency-Key") String key,Authentication actor){
  return idempotency.execute(actor.getName(),key,List.of("DEPOSIT",id,money(body.amount())),()->service.deposit(id,body.amount()));
 }
 @PostMapping("/{id}/withdraw")
 public AccountResult withdraw(@PathVariable String id,@Valid @RequestBody Amount body,@RequestHeader("Idempotency-Key") String key,Authentication actor){
  return idempotency.execute(actor.getName(),key,List.of("WITHDRAW",id,money(body.amount())),()->service.withdraw(id,body.amount()));
 }
 @PostMapping("/{id}/transfer")
 public AccountResult transfer(@PathVariable String id,@Valid @RequestBody Transfer body,@RequestHeader("Idempotency-Key") String key,Authentication actor){
  return idempotency.execute(actor.getName(),key,List.of("TRANSFER",id,body.destinationAccountId(),money(body.amount())),()->service.transfer(id,body.destinationAccountId(),body.amount()));
 }
 private String money(BigDecimal amount){return amount.stripTrailingZeros().toPlainString();}
 @GetMapping("/{id}/operations") public List<AccountOperation> operations(@PathVariable String id,Authentication authentication){one(id,authentication);return service.history(id);}
}
