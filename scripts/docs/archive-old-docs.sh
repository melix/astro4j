#!/usr/bin/env bash
set -euo pipefail

usage() {
    cat <<EOF
Usage: $(basename "$0") [--keep N] [--remote NAME] [--apply]

Attaches the documentation of old JSol'Ex versions to their GitHub release, as
documentation-<version>.zip, then removes it from the gh-pages branch.

  --keep N       number of most recent versions which stay online (default: 5)
  --remote NAME  git remote which hosts the gh-pages branch (default: origin)
  --apply        upload the archives, commit and push (default: only print the plan)

The version the "latest" link points to always stays online. Versions without
a GitHub release are left untouched. The 404.html page next to this script is
published at the root of the site: it sends readers of a removed page to the
current documentation and to the archive.
EOF
}

keep=5
remote=origin
apply=false
while [[ $# -gt 0 ]]; do
    case "$1" in
        --keep)
            keep="${2:-}"
            shift 2
            ;;
        --remote)
            remote="${2:-}"
            shift 2
            ;;
        --apply)
            apply=true
            shift
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            usage >&2
            exit 1
            ;;
    esac
done

if [[ ! "$keep" =~ ^[1-9][0-9]*$ ]]; then
    echo "--keep expects a positive number" >&2
    exit 1
fi
for tool in git gh; do
    if ! command -v "$tool" >/dev/null; then
        echo "$tool is required" >&2
        exit 1
    fi
done

script_dir=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
cd "$(git -C "$script_dir" rev-parse --show-toplevel)"

contains() {
    grep -qxF -- "$2" <<<"$1"
}

count() {
    if [[ -z "$1" ]]; then
        echo 0
    else
        wc -l <<<"$1" | tr -d ' '
    fi
}

describe() {
    echo "$1 ($(count "$2")): $(tr '\n' ' ' <<<"$2")"
}

git fetch --quiet "$remote" gh-pages
head=$(git rev-parse FETCH_HEAD)

online=$(git ls-tree -d --name-only "$head" | grep -E '^[0-9]+(\.[0-9]+)+$' | sort -V || true)
zipped=$(git ls-tree --name-only "$head" archives/ | sed -n 's#^archives/documentation-\(.*\)\.zip$#\1#p' | sort -V)
latest=$(git cat-file -p "$head:latest" 2>/dev/null || true)
kept=$( { tail -n "$keep" <<<"$online"; echo "$latest"; } | grep . | sort -uV || true)

published=$(gh api --paginate 'repos/{owner}/{repo}/releases?per_page=100' \
    --jq '.[] | .tag_name as $tag | "\($tag)/", (.assets[] | "\($tag)/\(.name)")')

to_archive=""
to_move=""
skipped=""
while read -r version; do
    if [[ -z "$version" ]] || contains "$kept" "$version"; then
        continue
    fi
    if contains "$published" "$version/"; then
        to_archive+="$version"$'\n'
    else
        skipped+="$version"$'\n'
    fi
done <<<"$online"
while read -r version; do
    if [[ -z "$version" ]]; then
        continue
    fi
    if contains "$published" "$version/"; then
        to_move+="$version"$'\n'
    else
        skipped+="$version"$'\n'
    fi
done <<<"$zipped"
to_archive=${to_archive%$'\n'}
to_move=${to_move%$'\n'}
skipped=${skipped%$'\n'}

describe "Staying online" "$kept"
describe "Directories to archive" "$to_archive"
describe "Existing archives to move" "$to_move"
describe "Left untouched, no GitHub release" "$skipped"

if [[ "$apply" != true ]]; then
    echo "Nothing was changed. Run again with --apply to proceed."
    exit 0
fi

work=$(mktemp -d)
pages="$work/gh-pages"
cleanup() {
    git worktree remove --force "$pages" 2>/dev/null || true
    rm -rf "$work"
}
trap cleanup EXIT
git worktree add --quiet --detach "$pages" "$head"

upload() {
    local version="$1"
    local archive="$2"
    if contains "$published" "$version/documentation-$version.zip"; then
        echo "$version: archive already attached to the release"
    else
        echo "$version: uploading $(basename "$archive")"
        gh release upload "$version" "$archive" </dev/null
    fi
}

while read -r version; do
    if [[ -z "$version" ]]; then
        continue
    fi
    archive="$work/documentation-$version.zip"
    git -C "$pages" archive --format=zip -9 -o "$archive" HEAD "$version"
    upload "$version" "$archive"
    rm -f "$archive"
    git -C "$pages" rm -r --quiet "$version"
done <<<"$to_archive"
while read -r version; do
    if [[ -z "$version" ]]; then
        continue
    fi
    upload "$version" "$pages/archives/documentation-$version.zip"
    git -C "$pages" rm --quiet "archives/documentation-$version.zip"
done <<<"$to_move"

cp "$script_dir/404.html" "$pages/404.html"
git -C "$pages" add 404.html

if git -C "$pages" diff --cached --quiet; then
    echo "The gh-pages branch is already up to date."
    exit 0
fi
git -C "$pages" commit --quiet -m "Archive documentation of older versions"
git -C "$pages" push "$remote" HEAD:gh-pages
echo "Done."
