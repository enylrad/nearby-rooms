import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { type Job, type Run, nextStep } from './retry-without-machine.ts'

const passed: Job = { conclusion: 'success', annotations: [] }
const withoutMachine: Job = {
  conclusion: 'cancelled',
  annotations: [
    'The job was not acquired by Runner of type hosted even after multiple attempts',
    'Due to capacity constraints, jobs targeting macOS arm64 runners may experience longer queue times.',
  ],
}
const replaced: Job = {
  conclusion: 'cancelled',
  annotations: [
    'Canceling since a higher priority waiting request for ci-21 exists',
    'Due to capacity constraints, jobs targeting macOS arm64 runners may experience longer queue times.',
  ],
}
const broken: Job = { conclusion: 'failure', annotations: ['Process completed with exit code 1.'] }

const run = (change: Partial<Run>): Run => ({
  status: 'completed',
  attempt: 1,
  isLatest: true,
  jobs: [passed, withoutMachine],
  ...change,
})

describe('a run of CI that found no machine', () => {
  const cases: [name: string, run: Run, expected: string][] = [
    ['is started again', run({}), 'retry'],
    ['is started again up to the fourth attempt', run({ attempt: 3 }), 'retry'],
    ['is left after the fourth attempt', run({ attempt: 4 }), 'stop'],
    ['is waited for while it goes on', run({ status: 'queued', jobs: [] }), 'wait'],
    ['is left when a newer one took its place', run({ isLatest: false }), 'stop'],
    ['is left when another job failed by itself', run({ jobs: [broken, withoutMachine] }), 'stop'],
  ]
  for (const [name, given, expected] of cases) test(name, () => assert.equal(nextStep(given), expected))
})

describe('any other run of CI is left as it is', () => {
  const cases: [name: string, jobs: Job[]][] = [
    ['one that passed', [passed, passed]],
    ['one whose tests failed', [passed, broken]],
    ['one that a newer run cancelled', [passed, replaced]],
    ['one with a job that was skipped', [passed, { conclusion: 'skipped', annotations: [] }]],
    ['one with no jobs', []],
  ]
  for (const [name, jobs] of cases) test(name, () => assert.equal(nextStep(run({ jobs })), 'stop'))
})
