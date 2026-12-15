#!/usr/bin/env bash
#
# pack-release.sh - builds everything to attach to a GitHub Release of the Bugle Planet backend:
#   0. git tag v<version> (created on the current commit if it does not exist yet)
#   1. source archive (.tar.gz, tracked files only: no .env, no build output)
#   2. Docker image archive (.tar.gz, loadable with `docker load`)
#   3. SHA-256 checksums for both
#   4. (optional) the GitHub Release itself, with these files attached
#
# Run from the repository root (next to the Dockerfile):
#   ./pack-release.sh <version>
#
# Optional environment variables:
#   PLATFORM=linux/amd64   build for a specific CPU architecture (e.g. on an Apple Silicon Mac
#                          when the target is a regular Linux server)
#   PUSH_TAG=1             also push the tag to GitHub:  git push origin v<version>
#   GH_RELEASE=1           also publish a GitHub Release for the tag with the built files attached
#                          (needs the GitHub CLI `gh`, logged in: gh auth login).
#                          Publishing a release triggers the "Publish Docker image" workflow
#                          (.github/workflows/publish-image.yml), which pushes the image to ghcr.io.
#
# Examples (<version> is the release number you pass in, e.g. 2.3.1; a leading "v" is accepted and stripped):
#   ./pack-release.sh <version>                           # tag locally + build files
#   PUSH_TAG=1 ./pack-release.sh <version>                # + push the tag
#   PUSH_TAG=1 GH_RELEASE=1 ./pack-release.sh <version>   # + publish the release

set -euo pipefail

VERSION="${1:-}"
[ -n "$VERSION" ] || { echo "Usage: ./pack-release.sh <version>   (e.g. ./pack-release.sh 2.3.1)" >&2; exit 1; }
VERSION="${VERSION#v}"                       # accept both "<version>" and "v<version>"
TAG="v${VERSION}"
IMAGE="bugle-planet-api:${VERSION}"
OUT_DIR="release-assets"
SRC_ARCHIVE="bugle-planet-backend-v${VERSION}-source.tar.gz"
IMG_ARCHIVE="bugle-planet-backend-${VERSION}-docker-image.tar.gz"
MAX_BYTES=$((2 * 1024 * 1024 * 1024 - 1))   # GitHub release asset limit: 2 GiB

# -- Preconditions ------------------------------------------------------------
for tool in git docker gzip; do
  command -v "$tool" >/dev/null 2>&1 || { echo "ERROR: '$tool' is not installed." >&2; exit 1; }
done
[ -f Dockerfile ] || { echo "ERROR: run this from the repository root (Dockerfile not found)." >&2; exit 1; }
git rev-parse --git-dir >/dev/null 2>&1 || { echo "ERROR: this is not a git repository." >&2; exit 1; }
docker info >/dev/null 2>&1 || { echo "ERROR: the Docker daemon is not running." >&2; exit 1; }

# ghcr.io/<owner>/<repo> from the origin address (https or ssh form), lower case as ghcr requires
REMOTE="$(git remote get-url origin 2>/dev/null || true)"
SLUG="$(printf '%s' "$REMOTE" | sed -E 's#^.*github\.com[:/]##; s#\.git$##' | tr '[:upper:]' '[:lower:]')"
if [ -n "$SLUG" ] && [ "$SLUG" != "$(printf '%s' "$REMOTE" | tr '[:upper:]' '[:lower:]')" ]; then
  GHCR_IMAGE="ghcr.io/${SLUG}:${TAG}"
else
  GHCR_IMAGE=""
fi

sha256() {
  if command -v sha256sum >/dev/null 2>&1; then sha256sum "$@"; else shasum -a 256 "$@"; fi
}
size_of() { wc -c < "$1" | tr -d ' '; }

if [ -n "$(git status --porcelain)" ]; then
  echo "WARNING: you have uncommitted changes. The source archive contains only committed files," >&2
  echo "         but the Docker image is built from your working directory." >&2
fi

mkdir -p "$OUT_DIR"

# -- 0. Git tag ---------------------------------------------------------------
# Created BEFORE the source archive, so the archive is built from the tag.
if git rev-parse --verify --quiet "refs/tags/${TAG}" >/dev/null; then
  echo "==> [0/4] Tag ${TAG} already exists, reusing it"
  if [ "$(git rev-parse "${TAG}^{commit}")" != "$(git rev-parse HEAD)" ]; then
    echo "WARNING: ${TAG} does not point at the current commit (HEAD)." >&2
  fi
else
  if [ -n "$(git status --porcelain)" ]; then
    echo "ERROR: cannot create tag ${TAG} with uncommitted changes: the tag would not include them." >&2
    echo "       Commit (and push) your changes first, then run this script again." >&2
    exit 1
  fi
  echo "==> [0/4] Creating tag ${TAG} on $(git rev-parse --short HEAD)"
  git tag -a "$TAG" -m "Bugle Planet backend ${TAG}"
fi

if [ "${PUSH_TAG:-0}" = "1" ]; then
  echo "==> Pushing tag ${TAG} to origin"
  git push origin "$TAG"
else
  echo "    (tag is local only: run  git push origin ${TAG}  or use PUSH_TAG=1)"
fi

# -- 1. Source archive --------------------------------------------------------
echo "==> [1/4] Source archive from ${TAG}"
git archive --format=tar.gz --prefix="bugle-planet-backend-${VERSION}/" \
  -o "${OUT_DIR}/${SRC_ARCHIVE}" "$TAG"

# -- 2. Docker image ----------------------------------------------------------
TAGS=(-t "$IMAGE")
[ -n "$GHCR_IMAGE" ] && TAGS+=(-t "$GHCR_IMAGE")
echo "==> [2/4] Building Docker image ${IMAGE}${GHCR_IMAGE:+ (also tagged ${GHCR_IMAGE})}"
if [ -n "${PLATFORM:-}" ]; then
  docker buildx build --platform "$PLATFORM" "${TAGS[@]}" --load .
else
  docker build "${TAGS[@]}" .
fi

# Safety check: a real .env must never be baked into the image.
if docker run --rm --entrypoint sh "$IMAGE" -c 'test -f /app/.env -o -f /app/JWT.env'; then
  echo "ERROR: a .env file exists inside the image: it would leak your secrets." >&2
  echo "       Add it to .dockerignore and run again." >&2
  exit 1
fi

echo "==> Saving image to ${IMG_ARCHIVE} (this can take a minute)"
docker save "$IMAGE" | gzip -9 > "${OUT_DIR}/${IMG_ARCHIVE}"

if [ "$(size_of "${OUT_DIR}/${IMG_ARCHIVE}")" -gt "$MAX_BYTES" ]; then
  echo "WARNING: the image archive is larger than GitHub's 2 GiB limit per release asset." >&2
  echo "         Publish the image to ghcr.io instead of attaching it." >&2
fi

# -- 3. Checksums -------------------------------------------------------------
echo "==> [3/4] Checksums"
( cd "$OUT_DIR" && sha256 "$SRC_ARCHIVE" "$IMG_ARCHIVE" > SHA256SUMS.txt )

# -- 4. GitHub Release (optional) ---------------------------------------------
if [ "${GH_RELEASE:-0}" = "1" ]; then
  command -v gh >/dev/null 2>&1 || { echo "ERROR: GH_RELEASE=1 needs the GitHub CLI ('gh'), which is not installed." >&2; exit 1; }
  echo "==> [4/4] Publishing GitHub Release ${TAG}"
  # The tag must exist on GitHub before the release can use it.
  git push origin "$TAG" 2>/dev/null || true
  gh release create "$TAG" \
    "${OUT_DIR}/${SRC_ARCHIVE}" "${OUT_DIR}/${IMG_ARCHIVE}" "${OUT_DIR}/SHA256SUMS.txt" \
    --title "Bugle Planet backend ${TAG}" --generate-notes
  echo "    Release published: the 'Publish Docker image' workflow now builds ${GHCR_IMAGE:-the ghcr.io image}."
fi

echo
echo "Done. Files for the release:"
ls -lh "$OUT_DIR"
echo
echo "Verify later with:   cd ${OUT_DIR} && sha256sum -c SHA256SUMS.txt"
echo "Load the image with: docker load -i ${IMG_ARCHIVE}"
