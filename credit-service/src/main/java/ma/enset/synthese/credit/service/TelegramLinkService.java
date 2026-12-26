package ma.enset.synthese.credit.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import ma.enset.synthese.credit.domain.LinkOutcome;
import ma.enset.synthese.credit.domain.TelegramLink;
import ma.enset.synthese.credit.domain.TelegramLinkAttempts;
import ma.enset.synthese.credit.domain.TelegramLinkCode;
import ma.enset.synthese.credit.repo.TelegramLinkAttemptsRepository;
import ma.enset.synthese.credit.repo.TelegramLinkCodeRepository;
import ma.enset.synthese.credit.repo.TelegramLinkRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Yousef ELHAID
 */
@Service
public class TelegramLinkService {

    public static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private static final char[] ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final int CODE_LENGTH = 10;

    private final TelegramLinkRepository links;
    private final TelegramLinkCodeRepository codes;
    private final TelegramLinkAttemptsRepository attempts;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public TelegramLinkService(TelegramLinkRepository links, TelegramLinkCodeRepository codes,
                               TelegramLinkAttemptsRepository attempts, Clock clock) {
        this.links = links;
        this.codes = codes;
        this.attempts = attempts;
        this.clock = clock;
    }

    public record NewCode(String value, Instant expiresAt) {
    }

    @Transactional
    public NewCode createCode(Long customerId) {
        if (links.findByCustomerId(customerId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un compte Telegram est déjà lié : déliez-le d'abord");
        }
        String code = randomCode();
        Instant expiresAt = clock.instant().plus(CODE_LIFETIME);
        codes.save(new TelegramLinkCode(customerId, hash(code), expiresAt));
        return new NewCode(code, expiresAt);
    }

    @Transactional
    public LinkOutcome link(String code, Long telegramUserId) {
        Instant now = clock.instant();
        TelegramLinkAttempts history = attempts.lockById(telegramUserId)
            .orElseGet(() -> new TelegramLinkAttempts(telegramUserId, now));
        if (history.isBlocked(now)) {
            return LinkOutcome.TOO_MANY_ATTEMPTS;
        }
        Optional<TelegramLink> current = links.findById(telegramUserId);
        TelegramLinkCode found = codes.lockByCodeHash(hash(normalize(code))).orElse(null);
        if (found != null && current.isPresent() && telegramUserId.equals(found.getUsedBy())
            && current.get().getCustomerId().equals(found.getCustomerId())) {
            return LinkOutcome.LINKED;
        }
        if (found == null || !found.isUsable(now)) {
            history.recordFailure(now);
            attempts.save(history);
            return LinkOutcome.INVALID_CODE;
        }
        if (current.isPresent() || links.findByCustomerId(found.getCustomerId()).isPresent()) {
            return LinkOutcome.ALREADY_LINKED;
        }
        found.use(telegramUserId);
        links.saveAndFlush(new TelegramLink(telegramUserId, found.getCustomerId(), now));
        attempts.deleteById(telegramUserId);
        return LinkOutcome.LINKED;
    }

    public Optional<TelegramLink> linkOf(Long customerId) {
        return links.findByCustomerId(customerId);
    }

    public Optional<Long> customerOf(Long telegramUserId) {
        return links.findById(telegramUserId).map(TelegramLink::getCustomerId);
    }

    @Transactional
    public void unlink(Long customerId) {
        links.deleteByCustomerId(customerId);
        codes.deleteById(customerId);
    }

    private String randomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return code.toString();
    }

    private static String normalize(String code) {
        return code == null ? "" : code.strip().toUpperCase(Locale.ROOT);
    }

    private static String hash(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }
}
