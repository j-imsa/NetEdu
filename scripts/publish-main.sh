#!/usr/bin/env bash
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

message=${1:-"Update the book and website"}

git remote get-url origin >/dev/null

if [[ -n $(git status --porcelain) ]]; then
  echo "There are uncommitted changes. Commit them on dev first." >&2
  exit 1
fi

parent=()
if git fetch --quiet origin main 2>/dev/null; then
  parent=(-p FETCH_HEAD)
  published=$(git rev-parse "FETCH_HEAD^{tree}")
else
  published=
fi

if [[ $(git rev-parse "dev^{tree}") == "$published" ]]; then
  echo "main is already up to date with dev."
  exit 0
fi

commit=$(git commit-tree "dev^{tree}" "${parent[@]}" -m "$message" -m "Squashed from the dev branch, where the detailed history lives.")
git push origin "$commit:refs/heads/main"
git branch --force main "$commit"
git log --oneline main
