// Refuses to publish a version that can't be, and tells the workflow which one it is publishing. Run from the root of
// the repository: with `snapshot` by .github/workflows/snapshot.yml, and with `release` by release.yml, beside it.
import { execFileSync } from 'node:child_process'
import { appendFileSync, readFileSync } from 'node:fs'
import { releaseOf, releaseProblem, snapshotProblem } from '../guards/published-version.ts'

const [, , kind] = process.argv
if (kind !== 'snapshot' && kind !== 'release') throw new Error('Usage: check-version.ts snapshot|release')

const version = /^VERSION_NAME=(.*)$/m.exec(readFileSync('gradle.properties', 'utf8'))?.[1].trim() ?? ''
// Asked of GitHub, because a workflow downloads a single commit and no tag.
const tags = execFileSync('git', ['ls-remote', '--tags', '--refs', 'origin', 'v*'], { encoding: 'utf8' })
const releasedVersions = [...tags.matchAll(/refs\/tags\/v(.+)$/gm)].map(([, released]) => released)

const problem =
  kind === 'release'
    ? releaseProblem(version, releasedVersions, readFileSync('CHANGELOG.md', 'utf8'))
    : snapshotProblem(version, releasedVersions)
if (problem) {
  console.error(problem)
  process.exitCode = 1
} else {
  const published = kind === 'release' ? releaseOf(version) : version
  console.log(`Publishing ${published}`)
  if (process.env.GITHUB_OUTPUT) appendFileSync(process.env.GITHUB_OUTPUT, `version=${published}\n`)
}
