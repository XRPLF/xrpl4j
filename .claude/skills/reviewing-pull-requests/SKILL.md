---
name: reviewing-pull-requests
description: Use when reviewing a pull request, branch or diff in the xrpl4j repository, or when asked whether an xrpl4j change is ready to merge, before reporting or posting any findings
---

# Reviewing xrpl4j pull requests

## Overview

A review of an xrpl4j change reports two kinds of finding: bugs, and breaches of the project rules below. The
project rules are findings in their own right. A green build does not clear them, because Checkstyle does not
enforce them.

These rules add to whatever general review workflow is in use. When that workflow says to skip style issues or
anything a linter would catch, the project rules below still apply. Give this file's path to every subagent that
reviews the change.

## Project rules

Report each breach as a finding, with the file and line.

| Rule | What to check |
|---|---|
| Interface Javadoc | Every method that the change adds to, or modifies in, a Java `interface` has a Javadoc comment. |
| Server name | New Javadoc, comments and commit messages say `xrpld`, not `rippled`. |
| Ledger fields | Each new or changed JSON property name and Java type matches the xrpld source. |
| `AGENTS.md` | The rules in the root `AGENTS.md` that a change can break. |

### Interface Javadoc

The rule covers every kind of interface method: abstract accessors on Immutables value types, `default` methods,
`static` factories such as `builder()`, and methods of nested interfaces. A method annotated `@Override` is the one
exemption.

Checkstyle's `MissingJavadocMethod` skips one-line declarations (`minLineCount` is 2 in `checkstyle.xml`), and most
interface methods are one line. The build therefore passes with the Javadoc missing, and the review is the only
place this is caught.

Complete Javadoc for an interface method has:

1. A description of what the value or operation means on the XRP Ledger. A restatement of the method name is not a
   description. For a method that maps a ledger field, base it on the field's description at xrpl.org.
2. A `@param` line for each parameter.
3. A `@return` line, in the form the neighbouring methods use, for example
   `@return An optionally-present {@link Hash256} denoting the offer ID.`

For each undocumented method, write the Javadoc yourself and offer it as a suggestion the author can commit:

````markdown
Please add Javadoc here, like the other accessors in this interface. Something like:

```suggestion
  /**
   * The ID of the offer created by {@link NfTokenCreateOffer} transactions. Only present in metadata for
   * {@link NfTokenCreateOffer} transactions.
   *
   * @return An optionally-present {@link Hash256} denoting the offer ID.
   */
  @JsonProperty("offer_id")
```
````

A suggestion replaces the line it is attached to, so attach it to the first line of the declaration (the first
annotation, if there is one) and repeat that line at the end. Lines are at most 120 characters.

Methods the change does not touch are out of scope, even when they lack Javadoc.

### Ledger fields

When an xrpld checkout is available (often an `xrpld` directory beside the main xrpl4j checkout, on branch
`develop`; from a worktree that is not `../xrpld`), confirm field names and types in
`include/xrpl/protocol/detail/sfields.macro` and compare with xrpl4j's `definitions.json`. Check the XLS
specification and the xrpld source before calling a Java-side validation a bug.

## Reporting

- Print the findings in the terminal. Post to GitHub only when the user asks for it.
- When posting, submit one review with event `COMMENT`, one inline comment per finding. Approve or request changes
  only when the user says so.
- Name no partner, customer or reporter in any review text.
- When nothing is wrong, say so and list what was checked.

## Common mistakes

| Mistake | Correction |
|---|---|
| "Checkstyle passed, so Javadoc is fine." | Checkstyle skips one-line methods. Read the interface. |
| Filing missing Javadoc as a nit or an aside. | It is a finding. List it with the bugs. |
| Asking for Javadoc without offering text. | Write the Javadoc and attach it as a suggestion. |
| Flagging undocumented methods the change left alone. | Out of scope. |
