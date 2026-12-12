package ma.enset.synthese.credit.service;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.CreditStatus;
import org.springframework.data.jpa.domain.Specification;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public record CreditFilter(Long customerId, CreditStatus status, DepositPeriod period) {

    Specification<CreditRequest> toSpecification() {
        return (root, query, builder) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(builder.greaterThanOrEqualTo(root.get("createdAt"), period.start()));
            conditions.add(builder.lessThan(root.get("createdAt"), period.end()));
            if (customerId != null) {
                conditions.add(builder.equal(root.get("customerId"), customerId));
            }
            if (status != null) {
                conditions.add(builder.equal(root.get("status"), status));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
    }
}
