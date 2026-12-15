#!/bin/bash
# Opens one pull request per fix from the descriptions in pr/ (title, base and body from
# pr/prs.json). Uses the GitHub REST API through `gh api`; needs gh signed in with access to the repo.
# fix/reminder-lost-updates is stacked on fix/card-reminder-transaction (its base); after merging
# the first, retarget it to main. Nothing is merged.
set -euo pipefail
cd "$(dirname "$0")"
REPO=92hell/library-management-dashboard
python3 -c 'import json;[print(p["head"],p["base"],p["body_file"],p["title"],sep="\t") for p in json.load(open("pr/prs.json"))]' |
while IFS=$'\t' read -r head base body title; do
  url=$(gh api -X POST "repos/$REPO/pulls" -f head="$head" -f base="$base" -f title="$title" -F body=@"pr/$body" --jq .html_url)
  echo "$head -> $url"
done
