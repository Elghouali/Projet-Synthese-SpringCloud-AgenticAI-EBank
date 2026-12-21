package ma.enset.synthese.chatbot.telegram;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 *
 * @author Yousef ELHAID
 */
final class CreditInput {

    private static final Pattern AMOUNT = Pattern.compile("(\\d{1,17}(?:\\.\\d{1,2})?)(?:mad|dhs?)?");
    private static final Pattern DURATION = Pattern.compile("(\\d{1,3})(mois|ans?)?");

    private CreditInput() {
    }

    static Optional<BigDecimal> amount(String text) {
        Matcher matcher = AMOUNT.matcher(compact(text).replace(',', '.'));
        return matcher.matches() ? Optional.of(new BigDecimal(matcher.group(1))) : Optional.empty();
    }

    static Optional<Integer> months(String text) {
        Matcher matcher = DURATION.matcher(compact(text));
        if (!matcher.matches()) {
            return Optional.empty();
        }
        int value = Integer.parseInt(matcher.group(1));
        boolean years = matcher.group(2) != null && matcher.group(2).startsWith("an");
        return Optional.of(years ? value * 12 : value);
    }

    static String display(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRENCH);
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0.00", symbols).format(amount) + " MAD";
    }

    private static String compact(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[\\s\\u00a0\\u202f]", "");
    }
}
