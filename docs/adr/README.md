# Decisions

One file per decision that is expensive to undo and that someone could reasonably have taken differently. Numbers are
never reused. An accepted decision is not rewritten: a new one supersedes it, and the old one says by which.

| # | Decision | Status |
| --- | --- | --- |
| [0001](0001-phones-meet-only-with-the-same-version.md) | Phones meet only with the same version | Accepted |
| [0002](0002-ios-radio-over-googles-objective-c.md) | The radio of iOS calls Google's Objective-C layer | Accepted |
| [0003](0003-the-radio-of-ios-is-a-module-of-its-own.md) | The radio of iOS is a module of its own | Accepted |
| [0004](0004-one-version-for-one-commit-of-googles.md) | A version is for one commit of Google's | Accepted |
| [0005](0005-a-room-is-given-its-rules-and-its-host-keeps-them.md) | A room is given its rules by its host | Accepted |

## Template

```markdown
# NNNN. Title that states the decision

Date: YYYY-MM-DD · Status: accepted | superseded by NNNN

## Context
## Decision
## Discarded alternatives
## Consequences
```
