# Adaptateur Discord (démonstration locale)

Le bot Telegram n'est plus ici : il fait partie de `chatbot-service` (voir le [guide technique](../docs/GUIDE_TECHNIQUE.md#bot-telegram)). Deux programmes ne peuvent pas lire le même bot Telegram en même temps.

L'adaptateur Discord donne à des opérateurs autorisés un accès en lecture à l'assistant bancaire, sur des données fictives. Il ne relie pas un utilisateur Discord à un client et ne dépose aucun crédit.

1. Démarrer la pile avec l'assistant.
2. Définir `BOT_CLIENT_SECRET`, `DISCORD_BOT_TOKEN` et `DISCORD_ALLOWED_USER_IDS` comme variables d'environnement. Ne jamais les committer.
3. `pip install -r bot-adapters/requirements.txt`, puis `python bot-adapters/discord_bot.py`. Activer « Message Content Intent » dans le portail Discord.

Messages privés seulement. L'essai avec un vrai bot Discord reste manuel et n'a pas été vérifié.
