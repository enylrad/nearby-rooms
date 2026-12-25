import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { snapshotProblem } from './published-version.ts'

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
