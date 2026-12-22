#!/usr/bin/env bash
# CI-only packaging. Never run test/cleanup against a shared banking stack.
set -euo pipefail
: "${EBANK_IMAGE_PREFIX:?missing prefix}"
: "${EBANK_IMAGE_TAG:?missing tag}"
services=(discovery-service config-service gateway-service customer-service ebank-service credit-service notification-service audit-service chatbot-service web-client)
core=(docker compose -f docker-compose.yml -f docker-compose.images.yml)
ai=("${core[@]}" -f docker-compose.ai.yml -f docker-compose.ai.images.yml -f docker-compose.test-ai.yml)
image() { printf '%s/%s:%s' "$EBANK_IMAGE_PREFIX" "$1" "$EBANK_IMAGE_TAG"; }

case "${1:-}" in
  build)
    for service in "${services[@]}"; do
      labels=(--label "org.opencontainers.image.source=https://github.com/$GITHUB_REPOSITORY"
              --label "org.opencontainers.image.revision=$GITHUB_SHA"
              --label "org.opencontainers.image.version=$EBANK_IMAGE_TAG")
      if [[ "$service" == web-client ]]; then
        docker build --pull --platform linux/amd64 "${labels[@]}" -t "$(image "$service")" web-client
      else
        docker build --pull --platform linux/amd64 "${labels[@]}" --build-arg "MODULE=$service" -t "$(image "$service")" .
      fi
    done
    ;;
  scan)
    failed=0
    for service in "${services[@]}"; do
      echo "Scanning $(image "$service")"
      docker run --rm -v /var/run/docker.sock:/var/run/docker.sock \
        -v ebank-trivy-cache:/root/.cache/ aquasec/trivy:0.67.2 image \
        --image-src docker --timeout 10m --scanners vuln --severity HIGH,CRITICAL \
        --exit-code 1 "$(image "$service")" || failed=1
    done
    exit "$failed"
    ;;
  test)
    "${core[@]}" pull keycloak kafka customer-db ebank-db credit-db notification-db audit-db
    "${core[@]}" up --no-build --pull never -d --wait --wait-timeout 300
    python3 scripts/smoke_test.py /tmp/ebank-package-account-id
    python3 scripts/test_transfers.py
    python3 scripts/test_data_integrity.py
    python3 scripts/test_credits.py
    COMPOSE_FILE=docker-compose.yml:docker-compose.images.yml python3 scripts/test_credit_events.py
    COMPOSE_FILE=docker-compose.yml:docker-compose.images.yml python3 scripts/test_resilience.py
    "${core[@]}" restart ebank-service
    python3 scripts/check_persistence.py /tmp/ebank-package-account-id
    python3 scripts/test_mcp.py
    (cd web-client && npm run test:browser && npm run test:browser:credits)
    "${ai[@]}" pull openai-fixture telegram-fixture
    "${ai[@]}" up --no-build --pull never -d --wait --wait-timeout 300
    python3 scripts/test_chatbot.py
    export COMPOSE_FILE=docker-compose.yml:docker-compose.images.yml:docker-compose.ai.yml:docker-compose.ai.images.yml:docker-compose.test-ai.yml
    python3 scripts/test_telegram.py
    python3 scripts/demo_v2.py
    ;;
  diagnostics)
    "${ai[@]}" ps || true
    "${ai[@]}" logs --no-color --tail=100 || true
    ;;
  cleanup)
    "${ai[@]}" down -v --remove-orphans
    ;;
  publish)
    : "${GHCR_TOKEN:?missing GHCR_TOKEN}"
    [[ "$GITHUB_EVENT_NAME" == push && "$GITHUB_REF" == refs/heads/main ]]
    printf '%s' "$GHCR_TOKEN" | docker login ghcr.io -u "$GITHUB_ACTOR" --password-stdin
    trap 'docker logout ghcr.io >/dev/null 2>&1 || true' EXIT
    printf 'service\timage_tag\timage_digest\tlocal_image_id\n' > package-digests.tsv
    for service in "${services[@]}"; do
      ref="$(image "$service")"
      id="$(docker image inspect --format '{{.Id}}' "$ref")"
      output="$(docker push "$ref")"
      printf '%s\n' "$output"
      digest="$(printf '%s\n' "$output" | awk '$2 == "digest:" {print $3}' | tail -n 1)"
      [[ "$digest" =~ ^sha256:[0-9a-f]{64}$ ]]
      immutable="$EBANK_IMAGE_PREFIX/$service@$digest"
      docker pull "$immutable"
      [[ "$(docker image inspect --format '{{.Id}}' "$immutable")" == "$id" ]]
      printf '%s\t%s\t%s\t%s\n' "$service" "$ref" "$immutable" "$id" >> package-digests.tsv
    done
    ;;
  *) echo "Usage: $0 build|scan|test|diagnostics|cleanup|publish" >&2; exit 2 ;;
esac
