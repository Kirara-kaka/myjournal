#!/usr/bin/env bash
set -euo pipefail

stable='^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$'
[[ "$TAG" =~ $stable && "$SOURCE" =~ ^[a-f0-9]{40}$ ]]
git merge-base --is-ancestor "$SOURCE" refs/remotes/origin/main

read_tag_refs() {
  git ls-remote --exit-code origin "refs/tags/$TAG" "refs/tags/$TAG^{}"
}

if refs="$(read_tag_refs)"; then
  :
else
  status=$?
  [[ "$status" == 2 ]] || exit "$status"
  [[ "${CREATE_TAG:-false}" == true && "$GITHUB_EVENT_NAME" == workflow_dispatch && \
     "$GITHUB_REF" == refs/heads/main && "$SOURCE" == "$GITHUB_SHA" ]] || {
    echo "Release tag is missing; this run is not allowed to create it." >&2
    exit 1
  }
  # POST creates only; it cannot move a tag that appeared after our lookup.
  gh api --method POST "repos/$GITHUB_REPOSITORY/git/refs" \
    -f "ref=refs/tags/$TAG" -f "sha=$SOURCE" --silent
  refs="$(read_tag_refs)"
fi

current="$(awk -v ref="refs/tags/$TAG" '
  $2 == ref { tag = $1 }
  $2 == ref "^{}" { peeled = $1 }
  END { print peeled ? peeled : tag }
' <<< "$refs")"
[[ "$current" == "$SOURCE" ]] || {
  echo "Release tag does not point to the verified source. It was not moved." >&2
  exit 1
}
