package ma.enset.synthese.credit.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.CreditDecision;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.CreditStatus;
import ma.enset.synthese.credit.security.AccessScope;
import ma.enset.synthese.credit.service.CreditFilter;
import ma.enset.synthese.credit.service.CreditService;
import ma.enset.synthese.credit.service.DepositPeriod;
import ma.enset.synthese.credit.service.SubmitCredit;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
@RestController
@RequestMapping("/api/credits")
public class CreditController {

    private final CreditService credits;

    public CreditController(CreditService credits) {
        this.credits = credits;
    }

    public record NewCredit(@NotNull @Digits(integer = 17, fraction = 2) BigDecimal amount,
                            @NotNull Integer durationMonths) {
    }

    public record NewDecision(@NotNull CreditDecision decision,
                              @NotBlank @Size(max = CreditRequest.MAX_REASON_LENGTH) String reason) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreditView submit(@Valid @RequestBody NewCredit body, @RequestHeader("Idempotency-Key") String key,
                             Authentication authentication) {
        return CreditView.from(credits.submit(new SubmitCredit(AccessScope.customer(authentication), body.amount(),
            body.durationMonths(), CreditChannel.ANGULAR, key)));
    }

    @GetMapping
    public CreditPage search(@RequestParam(required = false) CreditStatus status,
                             @RequestParam(required = false) LocalDate from,
                             @RequestParam(required = false) LocalDate to,
                             @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
                             Authentication authentication) {
        Long customerId = AccessScope.visibleCustomer(authentication);
        CreditFilter filter = new CreditFilter(customerId, status, DepositPeriod.of(from, to));
        return CreditPage.from(credits.search(filter, page, size));
    }

    @GetMapping("/{reference}")
    public CreditView one(@PathVariable String reference, Authentication authentication) {
        return CreditView.from(credits.get(reference, AccessScope.visibleCustomer(authentication)));
    }

    @PostMapping("/{reference}/decision")
    public CreditView decide(@PathVariable String reference, @Valid @RequestBody NewDecision body) {
        return CreditView.from(credits.decide(reference, body.decision(), body.reason()));
    }

    @GetMapping("/stats")
    public CreditStats stats(@RequestParam(required = false) LocalDate from,
                             @RequestParam(required = false) LocalDate to) {
        return CreditStats.from(credits.stats(DepositPeriod.of(from, to)));
    }
}
