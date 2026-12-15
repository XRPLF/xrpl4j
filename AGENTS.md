# xrpl4j: guidance for AI coding agents

## Git workflow

- Always use merge commits when possible. To bring a branch up to date with `main`, run
  `git merge origin/main` on the branch and push normally. Do not rebase a branch that has already
  been pushed, and never force-push (`--force` or `--force-with-lease`) to a shared branch.
- Rebasing is acceptable only for commits that have never left the local machine.
- After merging `origin/main` into a branch, resolve conflicts and run the unit tests for the touched
  modules before pushing.
- Do all file-changing work in a git worktree under `.claude/worktrees/`. Reuse the worktree for the
  branch if one exists; otherwise create one with
  `git worktree add .claude/worktrees/<name> <branch>`. Remove the worktree only after the user says
  the work is done.
- Agents working in parallel must not touch each other's branches or worktrees.

## Writing

- Use the name `xrpld` (not `rippled`) for the server in new Javadoc, comments, commit messages, PR
  descriptions, and review replies.
- Do not name partners, customers, or the people who reported an issue in code, commits, PRs, or
  docs.

## Pull requests

- Do not merge or approve a pull request. Leave it in a state where a maintainer can merge it, and
  say what is left for them to do (approve, resolve a thread, merge).
- Do not resolve review threads written by humans; reply and leave them open. Threads opened by a
  review bot may be resolved after replying with what was done or why no change is needed.
- Branch protection on `main` requires one approval given after the last push, every review thread
  resolved, the branch up to date with `main`, and these jobs green: `build_jdk_*` (8, 11, 17, 21,
  non_us, semeru, zulu), `build_android`, `build_devnet_its`, `build_testnet_clio_its`, and
  `build_testnet_reporting_its`. `codecov/patch` is not a required check.
- Every push dismisses the current approval. Do not push cosmetic changes to a pull request that is
  already approved.
- Integration test jobs run against live networks and can fail for reasons unrelated to a change. If
  one fails after a push, read the log first. If the failure is unrelated, rerun that job once with
  `gh run rerun --job <id>` and say so when reporting. If the change touches integration test
  infrastructure, assume the failure is real until the log shows otherwise.
- Finish each task with a short status report: what changed, which checks are green, and what is
  left for the maintainer.

## Squash-merge commit messages

When squash-merging a pull request, replace GitHub's default message (the list of every commit on the
branch) with a rewritten one:

- Subject: the PR title followed by the PR number, e.g. `Fix IT Environment logging (#606)`.
- Body: short plain-English paragraphs describing the net change, not the commit-by-commit history.
  Aim for a single paragraph; do not use bullets.
- Exactly one `Signed-off-by` line, for the person doing the merge. It is always a human.
- `Co-authored-by` lines only for real GitHub users who contributed. Never list an AI as a co-author.

Example:

```
Fix IT Environment logging (#606)

Integration tests now log through the abstract IT instead of manual log
statements, no longer hard-code the testnet environment, and log submit
results by engine result so tec/ter results no longer appear as successful.

Signed-off-by: Jane Doe <jane@example.com>
```
