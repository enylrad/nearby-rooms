import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { areOnlyDocuments } from './only-documents.ts'

describe('a push that only changes documents', () => {
  const documents = [
    ['README.md'],
    ['docs/WORKFLOW.md', '.claude/rules/general/git.md', '.github/pull_request_template.md'],
    ['docs/design/home.html', 'docs/design/home.png'],
    ['docs/diseño.md'],
  ]
  for (const paths of documents) {
    test(`is ${paths.join(', ')}`, () => assert.equal(areOnlyDocuments(paths), true))
  }

  const others = [
    [],
    ['README.md', 'gradle.properties'],
    ['docs/ROADMAP.md', 'feature/home/src/commonMain/kotlin/Home.kt'],
    ['shared/src/commonMain/composeResources/files/licenses.md'],
    ['.githooks/pre-push'],
    ['.github/workflows/ci.yml'],
    ['tooling/docs/notes.txt'],
    ['README.md.kts'],
  ]
  for (const paths of others) {
    test(`is not ${paths.join(', ') || 'one that changes nothing'}`, () => assert.equal(areOnlyDocuments(paths), false))
  }
})
