package ma.enset.synthese.credit.mcp;

import java.math.BigDecimal;
import java.util.Optional;
import ma.enset.synthese.credit.domain.CreditChannel;
import ma.enset.synthese.credit.domain.CreditRequest;
import ma.enset.synthese.credit.domain.CreditStatus;
import ma.enset.synthese.credit.domain.LinkOutcome;
import ma.enset.synthese.credit.service.CreditService;
import ma.enset.synthese.credit.service.SubmitCredit;
import ma.enset.synthese.credit.service.TelegramLinkService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 *
 * @author Yousef ELHAID
 */
@Component
public class TelegramCreditTools {

    private static final String AMOUNT_FORMAT = "\\d{1,17}(\\.\\d{1,2})?";

    private final TelegramLinkService links;
    private final CreditService credits;

    public TelegramCreditTools(TelegramLinkService links, CreditService credits) {
        this.links = links;
        this.credits = credits;
    }

    public record LinkResult(LinkOutcome outcome) {
    }

    public record LinkStatus(boolean linked) {
    }

    public record Submission(boolean accepted, String reference, CreditStatus status, String refusal) {

        static Submission of(CreditRequest credit) {
            return new Submission(true, credit.getReference(), credit.getStatus(), null);
        }

        static Submission refused(String refusal) {
            return new Submission(false, null, null, refusal);
        }
    }

    @Tool(description = "Link a Telegram account to the customer who created this one-time code in E-Bank.")
    public LinkResult linkTelegramAccount(
        @ToolParam(description = "One-time code shown in the authenticated web session") String code,
        @ToolParam(description = "Telegram user id provided by the bot, never by the user") Long telegramUserId) {
        return new LinkResult(links.link(code, telegramUserId));
    }

    @Tool(description = "Tell whether a Telegram account is linked. Returns nothing about the customer.")
    public LinkStatus telegramLinkStatus(
        @ToolParam(description = "Telegram user id provided by the bot") Long telegramUserId) {
        return new LinkStatus(links.customerOf(telegramUserId).isPresent());
    }

    @Tool(description = "Submit a credit request already confirmed by the linked customer.")
    public Submission submitCreditRequest(
        @ToolParam(description = "Telegram user id provided by the bot") Long telegramUserId,
        @ToolParam(description = "Amount in MAD as a decimal string, for example 50000.00") String amount,
        @ToolParam(description = "Duration in months") Integer durationMonths,
        @ToolParam(description = "Unique key of the confirmed draft") String idempotencyKey) {
        Optional<Long> customerId = links.customerOf(telegramUserId);
        if (customerId.isEmpty()) {
            return Submission.refused("Ce compte Telegram n'est pas lié à un client E-Bank");
        }
        if (amount == null || !amount.matches(AMOUNT_FORMAT) || durationMonths == null) {
            return Submission.refused("Montant ou durée invalide");
        }
        try {
            return Submission.of(credits.submit(new SubmitCredit(customerId.get(), new BigDecimal(amount),
                durationMonths, CreditChannel.TELEGRAM, idempotencyKey)));
        } catch (IllegalArgumentException invalid) {
            return Submission.refused(invalid.getMessage());
        } catch (ResponseStatusException refused) {
            return Submission.refused(refused.getReason());
        }
    }
}
