package ma.enset.synthese.chatbot.telegram;

import java.math.BigDecimal;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 *
 * @author Yousef ELHAID
 */
class DraftTool {

    static final String TELEGRAM_USER = "telegramUserId";

    private final Drafts drafts;

    DraftTool(Drafts drafts) {
        this.drafts = drafts;
    }

    @Tool(name = "prepareDraft", returnDirect = true,
        description = "Fill the credit draft with what the client said. It never submits anything.")
    String prepareDraft(
        @ToolParam(required = false, description = "Amount in MAD, digits only, for example 50000") String amount,
        @ToolParam(required = false, description = "Duration converted to months") Integer durationMonths,
        ToolContext context) {
        BigDecimal value = amount == null ? null : CreditInput.amount(amount).orElse(null);
        Integer months = durationMonths == null || durationMonths < 1 ? null : durationMonths;
        if (value != null || months != null) {
            drafts.complete((Long) context.getContext().get(TELEGRAM_USER), value, months);
        }
        return "Draft updated";
    }
}
