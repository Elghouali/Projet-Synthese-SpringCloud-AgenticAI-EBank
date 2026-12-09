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

## Remédiation lot 2
CI 48321787533 : compilation Java/Angular et tests REST, transferts, résilience, persistance et MCP réussis. Le test navigateur a échoué sur les séparateurs de milliers, alors que le montant affiché était exact. Assertion normalisée uniquement pour les séparateurs, contrôle strict de la valeur et de la devise conservé.
- M04 : lockfile npm authentique récupéré depuis le job lockfile-candidate 148365986024 (994 entrées packages, reconstruction contrôlée par taille et séquence). npm ci en Docker/CI/README. Validation en attente.
- M05 : Trivy a signalé PostgreSQL JDBC 42.7.11, CVE-2026-54291, corrigé selon le rapport en 42.7.12. Propriété Maven mise à jour; scanner à rejouer avec le lockfile. Gitleaks a détecté un secret historique; emplacement non fourni par les logs initiaux. Le scan reste bloquant, les diagnostics ne publient que règle, fichier, ligne et commit. La révocation/rotation éventuelle doit être confirmée par le propriétaire. Aucun ignore global ni désactivation du scan.
