# Distribution des images Docker — GHCR

## Pipeline
Les dix images applicatives sont construites en linux/amd64, annotées avec le dépôt et le commit OCI, puis scannées par Trivy (HIGH/CRITICAL, y compris les vulnérabilités sans correctif). Les tests REST, crédit, Kafka, Telegram simulé, concurrence, intégrité, reprise, persistance, navigateur et MCP/AI fixture utilisent ces mêmes images avec --no-build. Les PR ne publient rien. Après réussite des cinq jobs de CI sur main, la publication reçoit packages: write et utilise le GITHUB_TOKEN éphémère, sans PAT ni secret OpenAI.

Chaque exécution reçoit un tag unique sha-COMMIT-run-RUN_ID-ATTEMPT. Aucun latest ni v1.0.0 automatique. Le pipeline pousse chaque image, récupère son digest et vérifie que l'image récupérée par digest a le même ID local que l'image testée. L'artifact package-digests.tsv identifie les dix digests. Un échec de publication peut laisser des images partielles : ne distribuer qu'un ensemble associé à une exécution réussie et un inventaire complet. Aucune modification automatique de visibilité des packages.

## Utiliser une version validée (PowerShell, Windows)
Récupérer le commit correspondant à l'inventaire (configuration Keycloak et Compose).
```powershell
git checkout <commit-de-la-version>
$env:EBANK_IMAGE_PREFIX = "ghcr.io/elghouali/projet-synthese-springcloud-agenticai-ebank"
$env:EBANK_IMAGE_TAG = "<tag-exact-de-l-inventaire>"
docker compose -f docker-compose.yml -f docker-compose.images.yml pull
docker compose -f docker-compose.yml -f docker-compose.images.yml up -d --no-build --wait
```
Ouvrir http://localhost:4200. Si les packages sont privés, utiliser docker login ghcr.io avec un PAT classic read:packages autorisé sur ces packages, fourni via --password-stdin (jamais committé). Pour une utilisation strictement reproductible, remplacer les références tag par les références image@sha256 de l'inventaire dans un override Compose local.

Pour activer le chatbot avec une vraie clé locale dans .env :
```powershell
docker compose -f docker-compose.yml -f docker-compose.images.yml -f docker-compose.ai.yml -f docker-compose.ai.images.yml pull
docker compose -f docker-compose.yml -f docker-compose.images.yml -f docker-compose.ai.yml -f docker-compose.ai.images.yml up -d --no-build --wait
```
Ne pas utiliser docker-compose.test-ai.yml en démonstration réelle. Aucun secret réel dans les images.
Arrêt du socle : docker compose -f docker-compose.yml -f docker-compose.images.yml down (sans -v pour conserver les données).

## Limites
Candidat de distribution locale académique, pas une certification de production. Les dix images applicatives sont scannées; les images tierces PostgreSQL, Keycloak, Kafka et fixture ne font pas partie de ce gate image. L'AI réelle et les plateformes de bots externes restent non vérifiées. Les scans sont ponctuels, pas une garantie d'absence de vulnérabilité. Les actions et images de base ne sont pas toutes épinglées par digest. La vérification du pull par digest sur le runner de build n'est pas un test d'installation sur un poste neuf. Avant v1.0.0 : valider le démarrage depuis le registre sur un environnement propre, confirmer le périmètre fonctionnel et publier uniquement les digests validés.

Références : https://docs.github.com/en/actions/tutorials/publish-packages/publish-docker-images et https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry.
