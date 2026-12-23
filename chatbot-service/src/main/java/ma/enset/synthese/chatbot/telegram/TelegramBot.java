package ma.enset.synthese.chatbot.telegram;

import java.util.Locale;
import java.util.Optional;
import ma.enset.synthese.chatbot.mcp.CreditMcpClient;
import ma.enset.synthese.chatbot.mcp.CreditMcpClient.Submission;
import ma.enset.synthese.chatbot.mcp.CreditUnavailableException;
import ma.enset.synthese.chatbot.telegram.TelegramApi.Button;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.ButtonTap;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.Chat;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.Message;
import ma.enset.synthese.chatbot.telegram.TelegramUpdate.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 *
 * @author Yousef ELHAID
 */
@Component
public class TelegramBot {

    private static final Logger LOG = LoggerFactory.getLogger(TelegramBot.class);
    private static final String CONFIRM = "ok:";
    private static final String CANCEL = "no:";
    private static final String HELP = """
        /credit : préparer une demande de crédit
        /lier CODE : lier votre compte E-Bank
        /annuler : abandonner la demande en cours""";
    private static final String NOT_LINKED = """
        Votre compte Telegram n'est pas lié à E-Bank.
        Connectez-vous à E-Bank, ouvrez « Lier mon Telegram », puis envoyez ici : /lier CODE""";
    private static final String ASK_AMOUNT = "Quel montant souhaitez-vous, en MAD ? Exemple : 50000";
    private static final String ASK_DURATION = "Sur quelle durée ? Exemple : 48 mois ou 4 ans";
    private static final String UNCERTAIN = """
        Votre demande est peut-être déposée, mais la réponse n'est pas arrivée.
        Appuyez sur « Réessayer » : elle ne sera pas créée deux fois.""";
    private static final String UNAVAILABLE =
        "Le service de crédit est momentanément indisponible. Réessayez dans un instant.";

    private final TelegramApi api;
    private final CreditMcpClient credit;
    private final Drafts drafts;
    private final DraftAssistant assistant;

    public TelegramBot(TelegramApi api, CreditMcpClient credit, Drafts drafts, DraftAssistant assistant) {
        this.api = api;
        this.credit = credit;
        this.drafts = drafts;
        this.assistant = assistant;
    }

    public void handle(TelegramUpdate update) {
        Message message = update.message();
        ButtonTap tap = update.buttonTap();
        if (message != null && message.text() != null && isPrivate(message.from(), message.chat())) {
            answer(message.from().id(), () -> onText(message.from().id(), message.text().strip()));
        } else if (tap != null && tap.data() != null && tap.message() != null
            && isPrivate(tap.from(), tap.message().chat())) {
            answer(tap.from().id(), () -> onButton(tap.from().id(), tap.data()));
            api.acknowledge(tap.id());
        }
    }

    private static boolean isPrivate(User from, Chat chat) {
        return from != null && chat != null && "private".equals(chat.type()) && from.id() == chat.id();
    }

    private void answer(long user, Runnable action) {
        try {
            action.run();
        } catch (CreditUnavailableException unavailable) {
            LOG.warn("Credit channel unavailable: {}", unavailable.getMessage());
            api.send(user, UNAVAILABLE);
        }
    }

    private void onText(long user, String text) {
        String[] words = text.split("\\s+", 2);
        String command = words[0].toLowerCase(Locale.ROOT);
        String argument = words.length > 1 ? words[1] : "";
        switch (command) {
            case "/start" -> start(user, argument);
            case "/lier" -> link(user, argument);
            case "/credit" -> startCredit(user);
            case "/annuler" -> cancel(user);
            default -> {
                if (command.startsWith("/")) {
                    api.send(user, "Commande inconnue.\n" + HELP);
                } else {
                    onFreeText(user, text);
                }
            }
        }
    }

    private void start(long user, String code) {
        if (code.isBlank()) {
            api.send(user, "Bienvenue chez E-Bank.\n" + HELP);
        } else {
            link(user, code);
        }
    }

    private void link(long user, String code) {
        if (code.isBlank()) {
            api.send(user, "Envoyez /lier suivi du code affiché dans E-Bank, page « Lier mon Telegram ».");
            return;
        }
        String reply = switch (credit.link(code, user)) {
            case LINKED -> {
                forget(user);
                yield """
                    Compte lié. Envoyez /credit pour préparer une demande.
                    Si vous n'avez pas créé ce code vous-même, ne déposez rien et prévenez votre conseiller.""";
            }
            case INVALID_CODE -> "Code incorrect, expiré ou déjà utilisé. Créez un nouveau code dans E-Bank.";
            case ALREADY_LINKED -> "Un lien existe déjà. Déliez-le d'abord dans E-Bank, page « Lier mon Telegram ».";
            case TOO_MANY_ATTEMPTS -> "Trop d'essais. Attendez 15 minutes avant de recommencer.";
        };
        api.send(user, reply);
    }

    private boolean askToRetry(long user) {
        Optional<Draft> uncertain = drafts.find(user).filter(Draft::isUncertain);
        uncertain.ifPresent(draft -> api.send(user, UNCERTAIN, new Button("Réessayer", CONFIRM + draft.id())));
        return uncertain.isPresent();
    }

    private void startCredit(long user) {
        if (askToRetry(user)) {
            return;
        }
        if (!credit.isLinked(user)) {
            api.send(user, NOT_LINKED);
            return;
        }
        assistant.forget(user);
        askNext(user, drafts.start(user));
    }

    private void cancel(long user) {
        if (askToRetry(user)) {
            return;
        }
        boolean open = drafts.find(user).filter(draft -> !draft.isSubmitted()).isPresent();
        forget(user);
        api.send(user, open ? "Demande abandonnée. Rien n'a été envoyé." : "Aucune demande en cours.");
    }

    private void onFreeText(long user, String text) {
        if (askToRetry(user)) {
            return;
        }
        if (!credit.isLinked(user)) {
            api.send(user, NOT_LINKED);
            return;
        }
        Optional<Draft> open = drafts.find(user).filter(draft -> !draft.isSubmitted() && !draft.isComplete());
        if (open.isPresent() && open.get().amount() == null) {
            CreditInput.amount(text).ifPresentOrElse(
                amount -> askNext(user, drafts.complete(user, amount, null)),
                () -> api.send(user, "Montant non compris. " + ASK_AMOUNT));
        } else if (open.isPresent()) {
            CreditInput.months(text).ifPresentOrElse(
                months -> askNext(user, drafts.complete(user, null, months)),
                () -> api.send(user, "Durée non comprise. " + ASK_DURATION));
        } else {
            readWithAssistant(user, text);
        }
    }

    private void readWithAssistant(long user, String text) {
        switch (assistant.read(user, text)) {
            case DRAFT_UPDATED -> drafts.find(user).ifPresent(draft -> askNext(user, draft));
            case NOT_UNDERSTOOD -> api.send(user, "Je peux seulement préparer une demande de crédit. Envoyez /credit.");
            case UNAVAILABLE -> api.send(user, "L'assistant n'est pas disponible. Envoyez /credit pour continuer sans lui.");
        }
    }

    private void askNext(long user, Draft draft) {
        if (draft.amount() == null) {
            api.send(user, ASK_AMOUNT);
        } else if (draft.durationMonths() == null) {
            api.send(user, ASK_DURATION);
        } else {
            api.send(user, """
                Vérifiez votre demande :
                Montant : %s
                Durée : %d mois
                Rien n'est envoyé avant votre confirmation.""".formatted(
                    CreditInput.display(draft.amount()), draft.durationMonths()),
                new Button("Confirmer", CONFIRM + draft.id()), new Button("Annuler", CANCEL + draft.id()));
        }
    }

    private void onButton(long user, String data) {
        Draft draft = drafts.find(user)
            .filter(Draft::isComplete)
            .filter(found -> data.equals(CONFIRM + found.id()) || data.equals(CANCEL + found.id()))
            .orElse(null);
        if (draft == null) {
            api.send(user, "Ce récapitulatif n'est plus valable. Envoyez /credit pour recommencer.");
        } else if (draft.isSubmitted()) {
            api.send(user, "Demande déjà déposée. Référence : " + draft.reference());
        } else if (data.startsWith(CONFIRM)) {
            submit(user, draft);
        } else {
            cancel(user);
        }
    }

    private void submit(long user, Draft draft) {
        drafts.markSent(user, draft);
        Submission submission;
        try {
            submission = credit.submit(user, draft.amount(), draft.durationMonths(), draft.id());
        } catch (CreditUnavailableException noAnswer) {
            LOG.warn("Credit submission without answer: {}", noAnswer.getMessage());
            askToRetry(user);
            return;
        }
        if (submission.accepted()) {
            drafts.markSubmitted(user, draft, submission.reference());
            assistant.forget(user);
            api.send(user, "Demande déposée. Référence : " + submission.reference()
                + "\nStatut : En attente. Suivez-la dans E-Bank, page « Mes demandes ».");
        } else {
            forget(user);
            api.send(user, "Demande refusée : " + submission.refusal() + "\nEnvoyez /credit pour recommencer.");
        }
    }

    private void forget(long user) {
        drafts.remove(user);
        assistant.forget(user);
    }
}
