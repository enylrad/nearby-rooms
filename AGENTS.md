# Instructions for AI agents

The rules are in [CLAUDE.md](CLAUDE.md), about this library, and in `.claude/rules/general/`, about any project:
[working.md](.claude/rules/general/working.md), [code.md](.claude/rules/general/code.md),
[tests.md](.claude/rules/general/tests.md), [git.md](.claude/rules/general/git.md) and
[decisions.md](.claude/rules/general/decisions.md). Read them before changing anything, and
[kotlin.md](.claude/rules/kotlin.md) before writing Kotlin. With any assistant, these hold:

- Never skip the git hooks, push to `develop` or `master`, or approve or merge a pull request: the owner does.
- No co-author or AI attribution lines in commits or pull requests.
- No data of a real person anywhere in the repository or its issues.
- Never publish a version without asking the owner.
