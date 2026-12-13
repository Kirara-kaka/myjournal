#!/usr/bin/env bash
set -euo pipefail
stable='^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$'
if [[ "$GITHUB_EVENT_NAME" == workflow_run ]]; then
  [[ "$SIGNAL_SHA" =~ ^[a-f0-9]{40}$ && "$SIGNAL_WORKFLOW" =~ ^[0-9]+$ ]]
  expected="$(gh api "repos/$GITHUB_REPOSITORY/actions/workflows/release-tag.yml" --jq .id)"
  [[ "$SIGNAL_WORKFLOW" == "$expected" ]]
  if [[ "$SIGNAL_REF" =~ $stable ]]; then
    tag="$SIGNAL_REF"
  else
    # GitHub may omit the tag name from workflow_run. Never guess between tags.
    mapfile -t candidates < <(git tag --points-at "$SIGNAL_SHA" | grep -E "$stable" || true)
    if [[ "${#candidates[@]}" != 1 ]]; then
      echo "Cannot identify exactly one stable tag; use Run workflow with the tag." >&2
      exit 1
    fi
    tag="${candidates[0]}"
  fi
else
  tag="$REQUESTED_TAG"
fi
[[ "$tag" =~ $stable ]]
if [[ "$GITHUB_EVENT_NAME" == workflow_dispatch && "${CREATE_TAG:-false}" == true ]]; then
  [[ "$GITHUB_REF" == refs/heads/main ]]
  sha="$GITHUB_SHA"
  [[ "$sha" == "$(git rev-parse HEAD)" ]]
  if git show-ref --verify --quiet "refs/tags/$tag"; then
    [[ "$(git rev-parse --verify "refs/tags/${tag}^{commit}")" == "$sha" ]] || {
      echo "This tag already points to another commit. It will not be moved." >&2
      exit 1
    }
  fi
else
  sha="$(git rev-parse --verify "refs/tags/${tag}^{commit}")"
fi
[[ "$sha" =~ ^[a-f0-9]{40}$ ]]
if [[ "$GITHUB_EVENT_NAME" == workflow_run ]]; then [[ "$sha" == "$SIGNAL_SHA" ]]; fi
git merge-base --is-ancestor "$sha" refs/remotes/origin/main
passed="$(gh api --method GET "repos/$GITHUB_REPOSITORY/actions/workflows/ci.yml/runs" \
  -f branch=main -f event=push -f head_sha="$sha" -f status=success --jq '.workflow_runs[0].head_sha // empty')"
[[ "$passed" == "$sha" ]] || {
  echo "This exact main commit has not passed Android CI. Wait for CI, then run manually." >&2
  exit 1
}
printf 'tag=%s\nsha=%s\n' "$tag" "$sha" >> "$GITHUB_OUTPUT"
printf 'Candidate: %s at %s\n' "$tag" "$sha" >> "$GITHUB_STEP_SUMMARY"
