#!/usr/bin/env bash
# sync-labels.sh: creates or updates the PR labels on GitHub (spec 001, AC-16).
#
# Labels come from .github/labels.yml, plus one spec:NNN label for every specs/NNN-* folder.
# Runs inside the dev container, which has gh and your GitHub sign-in:
#
#   docker compose run --rm dev scripts/sync-labels.sh
#
# Safe to run any number of times: `gh label create --force` updates a label that already exists.
# It never deletes labels, including GitHub's defaults.
set -euo pipefail

cd "$(dirname "$0")/.."

REPO=${REPO:-$(gh repo view --json nameWithOwner --jq .nameWithOwner)}
SPEC_COLOR=C5DEF5

sync() { # name color description
  echo "  $1"
  gh label create "$1" --repo "$REPO" --color "$2" --description "$3" --force > /dev/null
}

echo "Syncing labels to $REPO"

# name|color|description lines from the simple YAML file.
labels=$(awk '
  /^- name:/        { if (name != "") print name "|" color "|" desc; name = $3; color = ""; desc = "" }
  /^  color:/       { color = $2 }
  /^  description:/ { sub(/^  description: */, ""); desc = $0 }
  END               { if (name != "") print name "|" color "|" desc }
' .github/labels.yml)

while IFS='|' read -r name color desc; do
  if [[ ! "$color" =~ ^[0-9A-Fa-f]{6}$ ]]; then
    echo "sync-labels: bad colour '$color' for $name in .github/labels.yml" >&2
    exit 1
  fi
  sync "$name" "$color" "$desc"
done <<< "$labels"

for dir in specs/[0-9][0-9][0-9]-*/; do
  slug=${dir#specs/}
  slug=${slug%/}
  sync "spec:${slug%%-*}" "$SPEC_COLOR" "Spec ${slug%%-*}: ${slug#*-}"
done

echo "Done."
