---
paths:
  - "**/*.kt"
  - "**/*.kts"
---

# Kotlin code

What [code.md](general/code.md) says, in Kotlin.

- **Formatting is ktlint's call** (`intellij_idea` style, rules in `.editorconfig`): run `./gradlew ktlintFormat` and
  don't format by hand against it.
- **A call stays on one line while it fits** in 120 characters; otherwise one argument per line, never half wrapped.
  Before breaking a line, pull a computed value into a named `val`: it usually reads better than the break.
- **A signature** takes one line if it fits; otherwise one parameter per line, with the body opening beside the closing
  `)`, as in `): Flow<Day> = flow {`. ktlint leaves signatures as they are written.
- **A lambda's parameters** stay on the line of its brace. A `when` branch that does not fit opens its call on the line
  of the arrow.
- **Sibling definitions** (the styles of a type scale, the colors of a palette) all take the same shape, so they compare
  at a glance.
- **A number's name** is a private constant, or an API that already means it (`minusWeeks(1)`,
  `DEFAULT_BUFFER_SIZE`). A constant gets a doc comment when its name cannot say why it has that value. detekt does not
  see a number inside the value of a property, as in `WhileSubscribed(5_000)`: name it too. Data stays data: the
  coordinates of a drawing, a table of defaults, the default value of a parameter.
- **A constant's name** is in `UPPER_CASE`, `const` or not, as Kotlin's and Android's conventions say: a `val` at the
  top of a file or in an `object` that holds immutable data, such as `val SYNC_INTERVAL = 15.minutes`, a `Regex` or a
  list of texts.
- **What is not a constant** is in `camelCase`: what can change, has a getter or is `by lazy`, and an object with
  behavior, such as a logger or a decorator.
- **Modern, typed APIs:** `kotlin.time.Duration` instead of milliseconds in a `Long`, KTX helpers instead of raw
  constructors.
- **Unused imports.** ktlint only compares names, so an import whose name also appears as a named argument slips past
  it. Read the imports of each changed file before committing. Android Studio's Optimize Imports has the last word: ask
  the owner to run it when they have the project open.
- **An error only the IDE shows**, because its Kotlin is older than the one of the project, is explained and not hidden.
