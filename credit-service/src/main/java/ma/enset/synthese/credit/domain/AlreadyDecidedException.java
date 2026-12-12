package ma.enset.synthese.credit.domain;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
public class AlreadyDecidedException extends RuntimeException {

    public AlreadyDecidedException(String reference) {
        super("La demande " + reference + " est déjà traitée");
    }
}
