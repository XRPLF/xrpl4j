# xrpl4j: guidance for AI coding agents

## Git workflow

- Always use merge commits when possible. To bring a branch up to date with `main`, run
  `git merge origin/main` on the branch and push normally. Do not rebase a branch that has already
  been pushed, and never force-push (`--force` or `--force-with-lease`) to a shared branch.
- Rebasing is acceptable only for commits that have never left the local machine.
- Do all file-changing work in a git worktree under `.claude/worktrees/`. Remove the worktree only
  after the user says the work is done.
- Use the name `xrpld` (not `rippled`) for the server in new Javadoc, comments, and commit messages.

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
