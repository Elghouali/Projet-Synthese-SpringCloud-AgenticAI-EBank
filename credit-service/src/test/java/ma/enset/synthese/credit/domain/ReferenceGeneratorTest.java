package ma.enset.synthese.credit.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 *
 * @author Dyae Errahmane ZOUHARI
 */
class ReferenceGeneratorTest {

    private final ReferenceGenerator generator = new ReferenceGenerator();

    @Test
    void referencesFollowTheContractAndDoNotRepeat() {
        Set<String> references = IntStream.range(0, 5000)
            .mapToObj(i -> generator.next(2026))
            .collect(Collectors.toSet());

        assertThat(references).hasSize(5000).allMatch(reference -> reference.matches("CR-2026-[2-9A-HJ-NP-Z]{12}"));
    }
}
