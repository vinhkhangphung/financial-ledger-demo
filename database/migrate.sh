#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

docker run --rm \
  --add-host host.docker.internal:host-gateway \
  -v "${SCRIPT_DIR}/flyway.conf:/flyway/conf/flyway.conf" \
  -v "${SCRIPT_DIR}/sql:/flyway/sql" \
  -e FLYWAY_URL='jdbc:postgresql://host.docker.internal:5432/financial_ledger' \
  -e FLYWAY_LOCATIONS='filesystem:/flyway/sql' \
  flyway/flyway:11 \
  "$@"
