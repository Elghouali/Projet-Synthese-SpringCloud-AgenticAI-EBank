# Remédiation de l'audit V1 — lot 1
- M01 : refus DELETE physique (409 existant, 404 absent) pour prévenir orphelins et identités périmées. Décision de périmètre V1, à confirmer avec le sujet avant release. Tests service + REST.
- M02 : effacement historique et génération de requête; test navigateur d'ordre inversé.
- M03 : montants JSON chaînes, BigInt centimes Angular; test REST précision maximale et rendu navigateur. Le backend conserve NUMERIC(19,2).
- M04 : génération réelle du lockfile via job temporaire et artifact. Reste à intégrer le fichier généré et à passer npm ci; le registre npm n'est pas joignable depuis l'environnement d'édition.
- M05 : scans Gitleaks historique (redacted) et Trivy manifests; résultats à examiner. Le scan ne prouve pas l'absence de vulnérabilités; le lockfile est nécessaire à l'analyse npm complète. Pas de clé réelle ajoutée; révocation d'une clé historique à vérifier avec son propriétaire.
- M06 : reconnexion sur échec refresh; scénario d'expiration spécifique encore non testé.
- M08 : runtime Java non-root; autres durcissements à arbitrer.
- M11 : README contrat monétaire et diagramme mis à jour; rapport/postman encore à compléter.
Tous les changements nécessitent CI verte. Ne pas fusionner ni publier avant validation.
