// Refuses to publish a snapshot of a version that is not one, or that is already released. Run by
// .github/workflows/snapshot.yml, from the root of the repository.
import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import { snapshotProblem } from '../guards/published-version.ts'

const version = /^VERSION_NAME=(.*)$/m.exec(readFileSync('gradle.properties', 'utf8'))?.[1].trim() ?? ''
// Asked of GitHub, because a workflow downloads a single commit and no tag.
const tags = execFileSync('git', ['ls-remote', '--tags', '--refs', 'origin', 'v*'], { encoding: 'utf8' })
const releasedVersions = [...tags.matchAll(/refs\/tags\/v(.+)$/gm)].map(([, released]) => released)

const problem = snapshotProblem(version, releasedVersions)
if (problem) {
  console.error(problem)
  process.exitCode = 1
} else {
  console.log(`Publishing ${version}`)
}
