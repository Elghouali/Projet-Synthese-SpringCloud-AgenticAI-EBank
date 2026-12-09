# Telegram / Discord — local academic demo
Start the authenticated AI overlay (see root README). Set BOT_CLIENT_SECRET to the matching local Keycloak client secret, default local_bot_demo_only for disposable fixtures only. Set TELEGRAM_BOT_TOKEN + TELEGRAM_ALLOWED_CHAT_IDS or DISCORD_BOT_TOKEN + DISCORD_ALLOWED_USER_IDS as environment variables. Do not commit secrets.
- Telegram: python bot-adapters/telegram_bot.py
- Discord: pip install -r bot-adapters/requirements.txt then python bot-adapters/discord_bot.py; enable Message Content Intent.
Private messages only. The allowlist grants trusted demo operators access to read-only synthetic data. This is NOT individual customer identity linking (reserved for V2). The separate BOT_ADAPTER role cannot access banking REST or MCP directly. Both adapters call the gateway by default. Actual platform delivery needs real bot credentials and manual validation.
