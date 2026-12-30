#!/usr/bin/env bash
# Loads every member page (v1, then v2) and then the claims file from a folder.
# Usage: API_KEY=... samples/load.sh [base URL] [folder]
set -euo pipefail
url="${1:-http://localhost:8080}"
folder="${2:-$(dirname "$0")}"
: "${API_KEY:?Set API_KEY first}"

send() {
	echo "$(basename "$2"):"
	# The key goes in through stdin, so it does not show up in the process list.
	printf 'header = "X-API-Key: %s"\n' "$API_KEY" |
		curl --config - --silent --show-error --fail-with-body --max-time 120 --header 'Content-Type: application/json' \
			--data-binary "@$2" "$url/v1/ingestions/$1"
	echo
}

for page in "$folder"/members_page_*.json "$folder"/members_v2_page_*.json; do
	[ -e "$page" ] || continue # a folder may hold only one of the two formats
	send members "$page"
done
send claims "$folder/recent_claims.json"
