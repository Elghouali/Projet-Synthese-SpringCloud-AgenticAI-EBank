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

## Remédiation lot 3 — sécurité
CI 48324124592 : 4/5 jobs réussis, intégration complète verte. Le signal Gitleaks est confirmé comme faux positif par lecture de la ligne 54 au commit 996e5e0 : valeur synthétique de l'en-tête Idempotency-Key dans un test MockMvc, sans rôle d'authentification. Exception limitée à l'empreinte exacte dans .gitleaksignore; le test utilise désormais un UUID aléatoire. Le scan historique reste bloquant pour toute autre détection.
Trivy ne signale plus le driver PostgreSQL mais détecte six alertes HIGH dans Angular 19. Choix : migration séquentielle 19 → 20 → 21 LTS (voir https://angular.dev/reference/releases et https://angular.dev/update-guide). Le job temporaire angular-upgrade-candidate applique les migrations officielles, construit avec npm ci et produit les fichiers à revoir. Il ne modifie pas automatiquement Git; les scans et tests du socle actuel restent actifs. Les alertes Angular ne sont pas considérées résolues avant intégration du candidat et nouvelle CI complète.

## Remédiation lot 4 — migration Angular
CI 48328693445 : Gitleaks sans fuite détectée, migration officielle 19→20→21 et build npm ci réussis; Trivy sur l'ancien arbre Angular 19 encore en échec. Les six fichiers du candidat généré par le job 148390816239 ont été récupérés (374 fragments, longueur et ordre vérifiés; concordance package.json/lockfile). Angular core/common/compiler 21.2.27, CLI 21.2.32, TypeScript 5.9.3. Job temporaire retiré. Le code migré doit passer la CI complète, notamment le navigateur et Trivy; pas de nouvelle exception de sécurité.

## Lot 5 — clôture des constats secondaires
CI de référence 48331311541 : 5/5, Angular 21, Gitleaks sans fuite non exemptée et Trivy HIGH/CRITICAL vert. M01–M05 validés dans le périmètre des tests. M06 : garde de reconnexion unique sur échec de refresh, E2E mutations et 409 ajouté (expiration réelle reste non vérifiée). M07 : migration V3 additive, FK locales différables et CHECK sur type, destination, montant; test direct PostgreSQL. M08 : Java non-root déjà validé, headers Nginx et DNS Docker renouvelé; pas de hardening production exhaustif ni de test spécifique de recréation Gateway. M09 : tests unitaires update et concurrence email REST; last-write-wins explicite pour les autres champs. M10 : rétention et pagination documentées comme limites. M11 : README, rapport, Postman harmonisés. M12/M13 : limitations externes et laboratoire maintenues. Les nouvelles corrections doivent repasser la CI; aucune fusion ni release effectuée.
