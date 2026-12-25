import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { releaseOf, releaseProblem, snapshotProblem } from './published-version.ts'

describe('a snapshot', () => {
  test('of a version to come is published', () => {
    assert.equal(snapshotProblem('0.2.0-SNAPSHOT', ['0.1.0']), undefined)
  })
  test('is published before there is any release', () => {
    assert.equal(snapshotProblem('0.1.0-SNAPSHOT', []), undefined)
  })
  test('of a version that is already released is refused', () => {
    assert.match(snapshotProblem('0.1.0-SNAPSHOT', ['0.1.0', '0.2.0']) ?? '', /0\.1\.0 is already released/)
  })
  test('is told from a version that only starts the same', () => {
    assert.equal(snapshotProblem('0.1.0-SNAPSHOT', ['0.1.0-alpha', '0.1.01']), undefined)
  })
  for (const version of ['0.1.0', '', '0.1.0-snapshot', '0.1.0-SNAPSHOT.1']) {
    test(`is not "${version}"`, () => assert.match(snapshotProblem(version, []) ?? '', /is not a snapshot/))
  }
})

describe('a release', () => {
  const changelog = '# Changelog\n\n## 0.2.0\n\nWhat changes.\n\n## 0.1.0\n'

  test('is the version of the snapshot before it', () => assert.equal(releaseOf('0.2.0-SNAPSHOT'), '0.2.0'))
  test('is published when the changelog tells it', () => {
    assert.equal(releaseProblem('0.2.0-SNAPSHOT', ['0.1.0'], changelog), undefined)
  })
  test('is published with a changelog written on Windows', () => {
    assert.equal(releaseProblem('0.2.0-SNAPSHOT', [], changelog.replaceAll('\n', '\r\n')), undefined)
  })
  test('is refused when it is already out', () => {
    assert.match(releaseProblem('0.1.0-SNAPSHOT', ['0.1.0'], changelog) ?? '', /already released/)
  })
  test('is refused when the changelog does not tell it', () => {
    assert.match(releaseProblem('0.3.0-SNAPSHOT', [], changelog) ?? '', /no section "## 0\.3\.0"/)
  })
  test('is refused when the changelog says it is not finished', () => {
    assert.match(releaseProblem('0.2.0-SNAPSHOT', [], '## 0.2.0 (not released yet)') ?? '', /no section/)
  })
  test('is refused when the repository has no snapshot', () => {
    assert.match(releaseProblem('0.2.0', [], changelog) ?? '', /is not a snapshot/)
  })
})
