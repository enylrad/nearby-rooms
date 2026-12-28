import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { releaseNotes } from './release-notes.ts'

const REPOSITORY = 'someone/rooms'

describe('the notes of a release', () => {
  const changelog = '# Changelog\n\nWhat changes.\n\n## 0.2.0\n\nRooms have rules.\n\n## 0.1.0\n\nThe first version.\n'

  test('are what the changelog says of that version, without its heading', () => {
    assert.equal(releaseNotes(changelog, '0.2.0', REPOSITORY), 'Rooms have rules.')
  })
  test('of the oldest version end where the changelog does', () => {
    assert.equal(releaseNotes(changelog, '0.1.0', REPOSITORY), 'The first version.')
  })
  test('are read from a changelog written on Windows', () => {
    assert.equal(releaseNotes(changelog.replaceAll('\n', '\r\n'), '0.2.0', REPOSITORY), 'Rooms have rules.')
  })
  test('are none for a version the changelog does not tell', () => {
    assert.equal(releaseNotes(changelog, '0.3.0', REPOSITORY), undefined)
  })
  test('are none for a version that only starts the same', () => {
    assert.equal(releaseNotes('## 0.1.01\n\nAnother one.\n', '0.1.0', REPOSITORY), undefined)
  })
})

describe('a paragraph cut in lines', () => {
  test('becomes one line', () => {
    const changelog = '## 0.1.0\n\nRooms between phones\nclose to each other.\n\nWith no internet.\n'
    const expected = 'Rooms between phones close to each other.\n\nWith no internet.'
    assert.equal(releaseNotes(changelog, '0.1.0', REPOSITORY), expected)
  })
  test('in a list stays in its item', () => {
    const changelog = '## 0.1.0\n\n- **Rooms** between phones,\n  with no internet.\n- **The host** closes the door.\n'
    const expected = '- **Rooms** between phones, with no internet.\n- **The host** closes the door.'
    assert.equal(releaseNotes(changelog, '0.1.0', REPOSITORY), expected)
  })
  test('is not joined to the code below it, and the code stays as written', () => {
    const changelog = '## 0.1.0\n\nAdd it:\n```kotlin\nval rooms =\n    NearbyRooms(link)\n```\nThen use it.\n'
    const expected = 'Add it:\n```kotlin\nval rooms =\n    NearbyRooms(link)\n```\nThen use it.'
    assert.equal(releaseNotes(changelog, '0.1.0', REPOSITORY), expected)
  })
})

describe('a link in the notes', () => {
  test('to a file of the repository leads to that file at the tag of the version', () => {
    const changelog = '## 0.2.0\n\nThe guide is [rooms for each situation](docs/rooms.md).\n'
    const expected =
      'The guide is [rooms for each situation](https://github.com/someone/rooms/blob/v0.2.0/docs/rooms.md).'
    assert.equal(releaseNotes(changelog, '0.2.0', REPOSITORY), expected)
  })
  test('to a site, or to a place in the page, stays as it is', () => {
    const notes = 'See [the site](https://example.com/a.md) and [below](#more).'
    assert.equal(releaseNotes(`## 0.2.0\n\n${notes}\n`, '0.2.0', REPOSITORY), notes)
  })
})
