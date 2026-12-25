import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { deploymentIdIn, verdictOf } from './deployment-state.ts'

describe('the deployment an upload made', () => {
  test('is the one the plugin names at the end', () => {
    const log = [
      '> Task :nearby-rooms:publishToMavenCentral',
      'Uploaded bundle to Central Portal as USER_MANAGED, deployment id: 0f3c1a52-9b7e-4d61-8a20-5c4e7d9b1f36',
      'Skipping deployment validation!',
    ].join('\n')

    assert.equal(deploymentIdIn(log), '0f3c1a52-9b7e-4d61-8a20-5c4e7d9b1f36')
  })

  test('is none when nothing was uploaded', () => {
    assert.equal(deploymentIdIn('BUILD SUCCESSFUL in 1m 37s'), null)
    assert.equal(deploymentIdIn('deployment id: not-an-id'), null)
  })
})

describe('what the portal says of a deployment', () => {
  test('is waited for while it is still looking', () => {
    assert.deepEqual(verdictOf({ deploymentState: 'PENDING' }), { kind: 'wait' })
    assert.deepEqual(verdictOf({ deploymentState: 'VALIDATING' }), { kind: 'wait' })
  })

  test('is a yes once it is valid, also when somebody already published it', () => {
    for (const deploymentState of ['VALIDATED', 'PUBLISHING', 'PUBLISHED']) {
      assert.deepEqual(verdictOf({ deploymentState }), { kind: 'valid' })
    }
  })

  test('is a no with everything it found wrong', () => {
    const errors = {
      'pkg:maven/io.github.example/rooms@1.0.0': [
        'Missing signature for file: rooms-1.0.0.pom',
        'Javadocs must be provided',
      ],
      'pkg:maven/io.github.example/rooms-android@1.0.0': ['Missing signature for file: rooms-android-1.0.0.aar'],
    }

    assert.deepEqual(verdictOf({ deploymentState: 'FAILED', errors }), {
      kind: 'invalid',
      reason: [
        'The deployment is FAILED',
        'pkg:maven/io.github.example/rooms@1.0.0: Missing signature for file: rooms-1.0.0.pom',
        'pkg:maven/io.github.example/rooms@1.0.0: Javadocs must be provided',
        'pkg:maven/io.github.example/rooms-android@1.0.0: Missing signature for file: rooms-android-1.0.0.aar',
      ].join('\n'),
    })
  })

  test('is a no for a state it never told of, so that nothing is tagged by mistake', () => {
    assert.deepEqual(verdictOf({ deploymentState: 'SOMETHING_NEW' }), {
      kind: 'invalid',
      reason: 'The deployment is SOMETHING_NEW',
    })
  })
})
