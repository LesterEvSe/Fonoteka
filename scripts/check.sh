#!/usr/bin/env bash
# Runs the unit tests and Android lint.

set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/env.sh"

require_setup
run_gradle test lint

echo "All checks passed."
