"""Replays the demonstration of the subject (section 3) on the Compose stack with the AI test overlay."""
import json
import re
import time

from auth import user_token
from telegram_client import Phone, button
from test_credit_events import (TOPIC, audit, compose, notifications, produce, records, start, until,
                                wait_consumers_caught_up)
from test_credits import decide, expect, http, submit, wait_for

REFERENCE = re.compile(r'CR-\d{4}-[A-Z0-9]{12}')


def step(number, text):
    print(f'PASS {number}: {text}', flush=True)


def main():
    amina, youssef, advisor = user_token('amina'), user_token('youssef'), user_token('conseiller')
    for path, token in (('/api/telegram/link', amina), ('/api/notifications', amina),
                        ('/api/audit/credits/CR-NONE', advisor)):
        wait_for(path, token)

    def mine():
        return expect(200, http('/api/credits?size=100', amina))

    def stats():
        return expect(200, http('/api/credits/stats', advisor))

    initial, before = mine()['totalItems'], stats()
    web = expect(201, submit(amina, '30000.00', 24))
    assert web['status'] == 'PENDING' and web['channel'] == 'ANGULAR'
    step(1, f"dépôt Angular, référence {web['reference']}, statut En attente")

    expect(204, http('/api/telegram/link', amina, 'DELETE'))
    phone = Phone(int(time.time()))
    code = expect(201, http('/api/telegram/link-codes', amina, 'POST'))['code']
    assert phone.say('/start ' + code)['text'].startswith('Compte lié')
    step(2, 'compte Telegram associé avec un code créé dans la session Angular')

    phone.say('/credit')
    phone.say('50 000')
    recap = phone.say('48 mois')
    assert mine()['totalItems'] == initial + 1
    phone.tap(button(recap, 'Annuler'))
    assert mine()['totalItems'] == initial + 1
    step(3, 'dépôt Telegram interrompu avant confirmation : aucune demande créée')

    phone.say('/credit')
    phone.say('50 000')
    recap = phone.say('48 mois')
    telegram = REFERENCE.search(phone.tap(button(recap, 'Confirmer'))['text'])[0]
    step(4, f'dépôt Telegram confirmé via MCP, référence {telegram}')

    seen = {item['reference']: item for item in expect(200, http('/api/credits?size=100', advisor))['items']}
    assert seen[web['reference']]['channel'] == 'ANGULAR' and seen[telegram]['channel'] == 'TELEGRAM'
    assert seen[web['reference']]['customerId'] == seen[telegram]['customerId']
    assert stats()['pending'] == before['pending'] + 2
    step(5, 'les deux demandes du même client sont dans l’interface conseiller')

    expect(404, http('/api/credits/' + telegram, youssef))
    expect(403, http('/api/credits/stats', amina))
    expect(403, decide(amina, telegram, 'ACCEPTED', 'Par le client'))
    expect(401, http('/api/credits/' + telegram))
    step(6, 'autre client 404, tableau de bord et décision interdits au client 403, sans jeton 401')

    compose('stop', 'notification-service')
    try:
        expect(200, decide(advisor, telegram, 'ACCEPTED', 'Dossier complet'))
        after = stats()
        assert after['accepted'] == before['accepted'] + 1 and after['pending'] == before['pending'] + 1
        assert after['averageDecisionSeconds'] is not None
        assert expect(200, http('/api/credits/' + telegram, amina))['status'] == 'ACCEPTED'
        expect(409, decide(advisor, telegram, 'REJECTED', 'Trop tard'))
        step(7, 'notifications arrêtées, décision prise : tableau de bord et espace client à jour')
    finally:
        start('notification-service')
    until(lambda: http('/api/notifications', amina)[0] == 200 and len(notifications(amina, telegram)) == 1,
          'Notification missing after the restart', 90)
    step(8, 'consommateur redémarré : le client reçoit la notification')

    decision = next(value for key, value in records(TOPIC)
                    if key == telegram and json.loads(value)['eventType'] == 'CREDIT_DECIDED')
    produce(telegram, decision)
    wait_consumers_caught_up()
    assert len(notifications(amina, telegram)) == 1
    step(9, 'même événement rejoué : aucun doublon')

    history = audit(advisor, telegram)
    assert [entry['eventType'] for entry in history] == ['CREDIT_REQUESTED', 'CREDIT_DECIDED'], history
    assert {entry['channel'] for entry in history} == {'TELEGRAM'}
    expect(403, http('/api/audit/credits/' + telegram, amina))
    step(10, 'extension journal d’audit : dépôt puis décision, réservé au conseiller')


if __name__ == '__main__':
    main()
