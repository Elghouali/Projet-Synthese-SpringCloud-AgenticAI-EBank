package ma.enset.synthese.credit.api;

import java.util.List;
import ma.enset.synthese.credit.domain.CreditRequest;
import org.springframework.data.domain.Page;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public record CreditPage(List<CreditView> items, int page, int size, long totalItems, int totalPages) {

    static CreditPage from(Page<CreditRequest> credits) {
        return new CreditPage(credits.map(CreditView::from).getContent(), credits.getNumber(), credits.getSize(),
            credits.getTotalElements(), credits.getTotalPages());
    }
}
