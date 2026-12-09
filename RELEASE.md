# Release Guide

Follow this guide when releasing xrpl4j packages.

Releases are built, signed and published to [Maven Central](https://central.sonatype.com/) by the
**Release Pipeline** GitHub Actions workflow (`.github/workflows/release.yml`). You do not deploy from your own
machine. A [manual fallback](#manual-release-fallback) is kept at the end of this guide.

## How the pipeline works

You commit the release version on a release branch, then start the workflow against that branch.

1. **Validate**: reads the version from the root `pom.xml` of the release branch and stops the run if it is wrong
   (see [Version rules](#version-rules)).
2. **CI tests**: runs the full CI suite on the release branch. For pre-releases (any version that is not `X.Y.Z`) the live-network jobs
   (Devnet, Testnet, Clio) and the macOS/Windows jobs are skipped.
3. **Build, SBOM and scan**: builds the jars once, attests their build provenance, generates a CycloneDX SBOM and scans
   it for CRITICAL/HIGH vulnerabilities. A GitHub issue labelled `security` is opened if any are found.
4. **Reviews**: a dev-team approval (`first-review` environment). A stable release then also asks the security team
   (`#ripplex-security`) to review and waits for the approval in `official-release`. A pre-release (`X.Y.Z-<suffix>`,
   for example `-rc.1`, `-beta.2` or `-smartescrow.0`) skips the security review: it publishes right after the dev-team approval, in the `beta-release`
   environment, which must have no required reviewers.
5. **Publish**: verifies the provenance of the built files and that the bundle holds only the validated version, signs
   the files with the release GPG key and with Sigstore, uploads one bundle to Maven Central and waits for Central to
   report it as published (it is published automatically after Central's validation; no click in the Central Portal is
   needed). If Central still says `PUBLISHING` after 25 minutes the release continues, and the Slack message says that
   publication is pending.
6. **GitHub release**: creates the tag `v[version]` on the release branch with generated release notes, the jars and the
   SBOM attached. Pre-releases are marked as pre-release; stable releases are marked as latest.

### If the publish job fails after the upload

If Central accepted the bundle but the job then failed (for example every status request failed), the version may
already be published, and a published version is permanent. **Do not start a new run for the same version.**

1. Check the deployment on [central.sonatype.com](https://central.sonatype.com/) (Deployments) or look for the version
   on `https://repo1.maven.org/maven2/` under the group path.
2. If it is published or still publishing, create the missing tag and GitHub release by hand from the commit the run
   validated. The commit is in the "Validate release inputs" job log ("Detected version: ... at <sha>"). Download
   the `maven-distributions` and `sbom` artifacts of the run and attach them:
   ```
   gh release create v[version] --target <sha> --generate-notes dist/* sbom.json
   ```
   Add `--prerelease` for a pre-release, or `--latest` for a stable release.
3. If Central rejected the bundle (state `FAILED`), nothing was published: fix the cause and start a new run.

Published versions on Maven Central are immutable. If a run fails before step 5 nothing has been published and you can
start a new run. **Runs cannot be re-run** (the publish job refuses a second attempt); always start a new run from the
Actions tab instead.

## Version rules

- The release version is set **on the release branch** and **committed** there, because the workflow reads it from the
  pom. Do not release a `-SNAPSHOT` version.
- The version on `main` always stays `HEAD-SNAPSHOT`. Release branches are not merged back into `main`, and the
  workflow reads the version from the release branch, never from `main`.
- **Branch name**: every release, stable or pre-release, must come from a branch whose name starts with `release-`,
  `release/`, `releases-` or `releases/` (for example `releases/v6.1`).
- **Stable releases**: the version must be exactly `[major].[minor].[patch]` (for example `6.1.0`).
- **Pre-releases**: any version that is not exactly `X.Y.Z`, written as `[major].[minor].[patch]-<suffix>` with a
  suffix of letters, digits, `.` and `-` (for example `7.0.0-rc.6`, `7.0.0-beta1` or the feature release
  `6.0.0-smartescrow.0`). A pre-release skips the security team review: it
  publishes right after the dev-team approval. Because of this, any suffix skips the security review. Suffixes that
  Maven treats as a final release or newer (`-ga`, `-final`, `-release`, `-sp`) are rejected.
- The tag `v[version]` must not already exist, and the branch must not contain the internal Artifactory host name.

## Starting the workflow

1. In GitHub, open **Actions** → **Release Pipeline** → **Run workflow**.
2. Choose the `main` branch in "Use workflow from". The workflow refuses to start from any other branch.
3. Enter the `release_branch` (for example `releases/v6.1`).
4. Approve the review steps when asked. The run name shows the version and whether it is a `beta` or `official`
   release.

## Major/Minor Releases

Follow these steps to create a new major or minor release.

1. Checkout `main` and pull the latest changes.
   ```
   git checkout main
   git pull
   ```
2. Create a new release branch `releases/v[major].[minor]` from `main`.
   ```
   git checkout -b releases/v[major].[minor]
   ```
   > Example: `git checkout -b releases/v6.1`

3. Set the release version, then **commit and push it**.
   ```
   mvn versions:set -DnewVersion=[major].[minor].0 -DgenerateBackupPoms=false
   git commit -am "Set version to [major].[minor].0"
   git push -u origin releases/v[major].[minor]
   ```
   > Example:
   > ```
   > mvn versions:set -DnewVersion=6.1.0 -DgenerateBackupPoms=false
   > git commit -am "Set version to 6.1.0"
   > git push -u origin releases/v6.1
   > ```

4. Verify that integration tests executing on `Devnet` pass in GitHub Actions. Integration tests on `Testnet`
   might fail as the amendment may not yet be available there.
5. Run the Release Pipeline workflow for `releases/v[major].[minor]` as described in
   [Starting the workflow](#starting-the-workflow), and approve the review steps.
6. When the run has finished, bump the release branch to the next snapshot, then commit and push.
   ```
   mvn versions:set -DnewVersion=[major].[minor].[patch+1]-SNAPSHOT -DgenerateBackupPoms=false
   git commit -am "Bump version to [major].[minor].[patch+1]-SNAPSHOT"
   git push
   ```
   > Example: Bump from `6.1.0` to `6.1.1-SNAPSHOT`.
   > ```
   > mvn versions:set -DnewVersion=6.1.1-SNAPSHOT -DgenerateBackupPoms=false
   > git commit -am "Bump version to 6.1.1-SNAPSHOT"
   > git push
   > ```

7. Review the generated release notes on the GitHub release `v[major].[minor].0` and edit them if needed.

## Patch Releases

Follow these steps to release a patch from an existing `releases/v[major].[minor]` branch. Bug fixes should
already be merged or cherry-picked into this branch.

1. Checkout the existing `releases/v[major].[minor]` branch and pull the latest changes. The branch should
   already be at the next `[major].[minor].[patch]-SNAPSHOT` version from the previous release.
   ```
   git checkout releases/v[major].[minor]
   git pull
   ```
   > Example: `git checkout releases/v6.1 && git pull`

2. Merge or cherry-pick the necessary bug fixes into the release branch.
3. Verify that integration tests executing on `Devnet` pass in GitHub Actions.
4. Set the release version, then **commit and push it**.
   ```
   mvn versions:set -DnewVersion=[major].[minor].[patch] -DgenerateBackupPoms=false
   git commit -am "Set version to [major].[minor].[patch]"
   git push
   ```
   > Example:
   > ```
   > mvn versions:set -DnewVersion=6.1.1 -DgenerateBackupPoms=false
   > git commit -am "Set version to 6.1.1"
   > git push
   > ```

5. Run the Release Pipeline workflow for `releases/v[major].[minor]` as described in
   [Starting the workflow](#starting-the-workflow), and approve the review steps.
6. When the run has finished, bump the version from `[major].[minor].[patch]` to
   `[major].[minor].[patch+1]-SNAPSHOT`, then commit and push.
   ```
   mvn versions:set -DnewVersion=[major].[minor].[patch+1]-SNAPSHOT -DgenerateBackupPoms=false
   git commit -am "Bump version to [major].[minor].[patch+1]-SNAPSHOT"
   git push
   ```
   > Example: Bump from `6.1.1` to `6.1.2-SNAPSHOT`.
   > ```
   > mvn versions:set -DnewVersion=6.1.2-SNAPSHOT -DgenerateBackupPoms=false
   > git commit -am "Bump version to 6.1.2-SNAPSHOT"
   > git push
   > ```

7. Review the generated release notes on the GitHub release `v[major].[minor].[patch]`.

## Release Candidates

The steps for a release candidate are the same as a major/minor or patch release above. The only difference
is that the version uses an `-rc.N` suffix instead of a final version number (e.g., `6.1.0-rc.1` instead
of `6.1.0`). The pipeline treats it as a pre-release (see [Version rules](#version-rules)).

If the changes have not yet been merged into `main`, create a release branch from the feature branch (for example
`release/6.1.0-rc.1`), set the `-rc.N` version on it, commit and push it, and enter that branch as the
`release_branch`. The workflow itself is still started from `main`.

## Verifying a published release

Every file on Maven Central has a GPG signature (`.asc`) and a Sigstore bundle (`.sigstore.json`). The Sigstore bundle
records which GitHub Actions run signed the file.

```
pip install sigstore
sigstore verify github \
  --cert-identity "https://github.com/XRPLF/xrpl4j/.github/workflows/release.yml@refs/heads/main" \
  --repository XRPLF/xrpl4j \
  xrpl4j-core-[version].jar
```

Download the jar and its `.sigstore.json` from Maven Central into the same folder first. Build provenance for the same
files can also be checked with `gh attestation verify xrpl4j-core-[version].jar --repo XRPLF/xrpl4j`.

## Repository settings used by the pipeline

Maintainers configure these in the GitHub repository settings.

| Environment | Purpose |
| --- | --- |
| `first-review` | Required reviewers for the dev-team approval before publishing |
| `beta-release` | Secrets for pre-releases. Must have **no** required reviewers: pre-releases skip the security review and need only the dev-team approval |
| `official-release` | Required reviewers (security team) and secrets for stable releases |

**Restrict the deployment branches of all three environments to `main`** (Environment settings → Deployment branches
and tags → Selected branches → `main`). The "dispatch from main" check is part of `release.yml` itself, so without this
restriction anyone who can push a branch could run a modified copy of the workflow from it. This matters most for
`beta-release`, which has no required reviewers and holds the publishing secrets.

Secrets in `beta-release` and `official-release`: `MAVEN_GPG_PRIVATE_KEY`, `MAVEN_GPG_PASSPHRASE`,
`MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD` (a Central Portal user token for the `org.xrpl` namespace).
Required repository secret: `SLACK_TOKEN`. The review requests and the success and failure messages go through Slack,
and a release run fails at the review request without it. Optional repository secret: `OWASP_TOKEN` (uploads the SBOM
to Dependency-Track). The repository needs a `security` label for the vulnerability issues.

## Manual Release (fallback)

Use this only if the pipeline cannot be used, for example when GitHub Actions is unavailable. A manual release has none
of the pipeline's checks: no provenance, no Sigstore bundle and no approval steps. **Never run a manual release and the
pipeline for the same version.**

You need a Central Portal user token for `org.xrpl` in `~/.m2/settings.xml` (server id `central`) and the release GPG
key.

1. Create the release branch as described above (the first steps of the release type). The check of the GitHub Actions
   test results in that section cannot be done when Actions is unavailable, so run the tests locally instead:
   `mvn clean install` runs the unit tests and the integration tests (the integration tests need Docker; see the build
   instructions in the README). If the integration tests cannot run, say so in the release notes.
2. Create a tag `v[version]` and push it to the remote.
   ```
   git tag v[version]
   git push origin v[version]
   ```
3. Set the non-SNAPSHOT version to deploy and publish artifacts to
   [Maven Central](https://central.sonatype.com/). This will prompt you to sign the artifacts with your
   private key. **Do not commit this version change.**
   ```
   mvn versions:set -DnewVersion=[version] -DgenerateBackupPoms=false
   mvn clean deploy -DskipTests -P release
   ```

   > **Note:** `maven-gpg-plugin` was upgraded from 1.6 to 3.2.8. The 3.x line no longer accepts an
   > interactive passphrase prompt the same way — it expects `gpg-agent` (with pinentry) to be primed,
   > or a `MAVEN_GPG_PASSPHRASE` environment variable. If signing fails or doesn't prompt as expected,
   > prime `gpg-agent` first with a test signature, or set `MAVEN_GPG_PASSPHRASE` before running this step.
4. Approve the deployment on [Maven Central](https://central.sonatype.com/).
5. Discard the local version change, bump the release branch to the next `-SNAPSHOT` version, then commit and push.
6. Generate release notes on GitHub using the `v[version]` tag.
