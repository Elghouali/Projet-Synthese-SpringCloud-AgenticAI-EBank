package ma.enset.synthese.credit.domain;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
@Component
public class ReferenceGenerator {

    private static final char[] ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final int LENGTH = 12;

    private final SecureRandom random = new SecureRandom();

    public String next(int year) {
        StringBuilder reference = new StringBuilder("CR-").append(year).append('-');
        for (int i = 0; i < LENGTH; i++) {
            reference.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return reference.toString();
    }
}
