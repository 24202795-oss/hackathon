#!/usr/bin/env bash
# Run from any directory. Uses a private runtime directory, NOT tracked team fixtures.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
if [[ "${1:-}" != "--no-build" ]]; then
  mvn -q -DskipTests compile dependency:copy-dependencies -DoutputDirectory=build/dependency
fi
export SMARTSPEND_ROOT="$ROOT"
DATA="${SMARTSPEND_DATA_DIR:-$ROOT/.runtime}"
mkdir -p "$DATA"
cd "$DATA"
exec java -cp "$ROOT/build/classes:$ROOT/build/dependency/*" hackathon.web.WebServer
