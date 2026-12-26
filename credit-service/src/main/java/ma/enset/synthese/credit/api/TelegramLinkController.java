package ma.enset.synthese.credit.api;

import java.time.Instant;
import ma.enset.synthese.credit.security.AccessScope;
import ma.enset.synthese.credit.service.TelegramLinkService;
import ma.enset.synthese.credit.service.TelegramLinkService.NewCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 *
 * @author Yousef ELHAID
 */
@RestController
@RequestMapping("/api/telegram")
public class TelegramLinkController {

    private final TelegramLinkService links;
    private final String botUsername;

    public TelegramLinkController(TelegramLinkService links,
                                  @Value("${app.telegram.bot-username:}") String botUsername) {
        this.links = links;
        this.botUsername = botUsername.strip();
    }

    public record LinkCodeView(String code, Instant expiresAt, String deepLink) {
    }

    public record LinkView(boolean linked, String telegramAccount, Instant linkedAt) {
    }

    @PostMapping("/link-codes")
    @ResponseStatus(HttpStatus.CREATED)
    public LinkCodeView createCode(Authentication authentication) {
        NewCode code = links.createCode(AccessScope.customer(authentication));
        return new LinkCodeView(code.value(), code.expiresAt(), deepLink(code.value()));
    }

    @GetMapping("/link")
    public LinkView status(Authentication authentication) {
        return links.linkOf(AccessScope.customer(authentication))
            .map(link -> new LinkView(true, link.maskedTelegramId(), link.getLinkedAt()))
            .orElseGet(() -> new LinkView(false, null, null));
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(Authentication authentication) {
        links.unlink(AccessScope.customer(authentication));
    }

    private String deepLink(String code) {
        return botUsername.matches("[A-Za-z0-9_]{5,32}") ? "https://t.me/" + botUsername + "?start=" + code : null;
    }
}
