#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

go vet ./...

unformatted=$(gofmt -l .)
if [ -n "$unformatted" ]; then
  echo "gofmt needed on:"
  echo "$unformatted"
  exit 1
fi

echo "lint ok"