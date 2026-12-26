package ma.enset.synthese.credit.api;

import ma.enset.synthese.credit.repo.CreditRequestRepository.StatsRow;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public record CreditStats(long pending, long accepted, long rejected, Long averageDecisionSeconds) {

    static CreditStats from(StatsRow row) {
        Double average = row.getAverageSeconds();
        return new CreditStats(row.getPending(), row.getAccepted(), row.getRejected(),
            average == null ? null : Math.round(average));
    }
}
