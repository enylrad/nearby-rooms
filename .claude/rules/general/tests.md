# Writing tests

**A test is useful if it fails when the behavior breaks.** Coverage only says that the code ran.

| What | How it is tested | Figure |
| --- | --- | --- |
| Logic | Through the interface of its module | 80% coverage in each package |
| Reusable components | What they do: pressing them, the keyboard, what they announce | None |
| Screens | The journeys that matter, in the running program | None |
| How things look, and texts | Previews and the owner's review; a check finds missing texts | None |

- Test what a person or another module would notice, not how it is done inside: rewriting the code without changing what
  it does breaks no test.
- Write the expected value by hand. Calculating it with the same code proves nothing.
- Include what is awkward: empty, one, the limit, twice the same, out of order, without permission, without connection.
- Replace only what is outside: the server, the clock, the network.
- A fixed fault starts with the test that shows it.
- 80% is the floor. Say in the pull request what stays uncovered and why. Moving logic to a screen to avoid a test, or a
  test that checks nothing, is cheating.
