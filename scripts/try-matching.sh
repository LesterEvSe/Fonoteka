#!/usr/bin/env bash
# Tries the matching on songs from a Spotify data file with the real YouTube Music.
# It prints only counts. Every song is one search, with a pause of 5 seconds.
#
# Usage: scripts/try-matching.sh FILE [COUNT] [LIST]
#   FILE   the ZIP or JSON file from Spotify
#   COUNT  how many songs, 50 if it is not given
#   LIST   writes titles and matches to this file, to check them by eye

set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/env.sh"

[ $# -ge 1 ] || fail "Name the Spotify data file"
[ -f "$1" ] || fail "There is no file $1"
require_setup

MATCH_FILE="$(realpath "$1")"
MATCH_COUNT="${2:-50}"
MATCH_LIST=""

if [ $# -ge 3 ]; then
    MATCH_LIST="$(realpath "$3")"
fi

for file in "$MATCH_FILE" "$MATCH_LIST"; do
    [[ "$file" != "$PROJECT_DIR"/* ]] || fail "Personal files must stay outside the project"
done

export MATCH_FILE MATCH_COUNT MATCH_LIST

# Gradle shows the output of tests only with --info, together with a lot of other text.
# OkHttp warns once about "isLoggable", because this is not a real phone.
run_gradle :app:testDebugUnitTest --tests '*RealSongsTest' --rerun --info |
    grep -E '^ *matching: |FAILED|Exception: |BUILD' |
    grep -v 'isLoggable'
