#!/usr/bin/env bash
# verify-areas.sh: fails if any tracked file matches no area in .github/labeler.yml (spec 008, AC-4).
# Then every PR gets at least one area:* label, and a new module or top-level folder can't slip through.
#
# Globs are matched the way actions/labeler (minimatch, dot: true) matches them: `**` matches anything,
# including `/`, and `*` matches anything except `/`. So `*.gradle.kts` covers only root files. Only that
# subset of glob syntax is allowed. `{}`, `[]`, `!` and `?` are rejected, so this script and the labeler
# can't quietly disagree.
#
# Runs on macOS bash 3.2 and on Linux, with no Docker:   scripts/verify-areas.sh
set -uo pipefail
cd "$(dirname "$0")/.." || exit 2

CONFIG=.github/labeler.yml

# One single-quoted glob per line, for example:          - 'app/**'
globs=$(sed -nE "s/^[[:space:]]*- '([^']+)'[[:space:]]*$/\1/p" "$CONFIG")
if [[ -z "$globs" ]]; then
  echo "verify-areas: no globs found in $CONFIG" >&2
  exit 2
fi
unsupported=$(printf '%s\n' "$globs" | grep -E '[][{}!?]' || true)
if [[ -n "$unsupported" ]]; then
  echo "verify-areas: unsupported glob syntax in $CONFIG (no {}, [], ! or ?):" >&2
  printf '  %s\n' "$unsupported" >&2
  exit 2
fi

# Glob to anchored ERE: escape regex characters, then ** -> .* and * -> [^/]*
# shellcheck disable=SC2016 # the $ in the sed pattern is a literal regex character, not an expansion
regexes=$(printf '%s\n' "$globs" | sed -e 's/[.+^$()|]/\\&/g' -e 's/\*\*/@@/g' -e 's/\*/[^\/]*/g' -e 's/@@/.*/g')

files=0
unmapped=""
while IFS= read -r path; do
  files=$((files + 1))
  matched=0
  while IFS= read -r re; do
    if [[ "$path" =~ ^${re}$ ]]; then
      matched=1
      break
    fi
  done <<< "$regexes"
  [[ $matched -eq 1 ]] || unmapped="$unmapped$path"$'\n'
done < <(git ls-files)

if [[ -n "$unmapped" ]]; then
  echo "verify-areas: these tracked files match no area in $CONFIG:"
  printf '%s' "$unmapped" | sed 's/^/  /'
  echo "Add the folder to an existing area, or add a new area to $CONFIG and .github/labels.yml."
  exit 1
fi
echo "verify-areas: all $files tracked files have an area ($(printf '%s\n' "$globs" | wc -l | tr -d ' ') globs)."
