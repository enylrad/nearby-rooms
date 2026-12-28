// Prints the notes of the release of a version, as the changelog tells it, and gives them to the workflow that asks.
// Run from the root of the repository: `node tooling/bin/release-notes.ts <version>`. GITHUB_REPOSITORY says where
// its links lead, as in a workflow.
import { randomUUID } from 'node:crypto'
import { appendFileSync, readFileSync } from 'node:fs'
import { releaseNotes } from '../guards/release-notes.ts'

const [, , version] = process.argv
const repository = process.env.GITHUB_REPOSITORY
if (!version || !repository) throw new Error('Usage: GITHUB_REPOSITORY=<owner>/<name> release-notes.ts <version>')

const notes = releaseNotes(readFileSync('CHANGELOG.md', 'utf8'), version, repository)
if (notes === undefined) {
  console.error(`CHANGELOG.md has no section "## ${version}".`)
  process.exitCode = 1
} else {
  console.log(notes)
  // A value of several lines ends at a line that the value itself can't have: one made up for this run.
  const end = randomUUID()
  if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, `notes<<${end}\n${notes}\n${end}\n`)
}
