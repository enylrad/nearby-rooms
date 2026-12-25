// Starts a run of a workflow again while what fails in it is that GitHub had no machine for a job, and stops at any
// other end. Run by .github/workflows/retry.yml with the number of the run. It needs `gh`, allowed to read checks and
// to write actions. With `--dry-run` it says what it would do and starts nothing.
import { execFileSync } from 'node:child_process'
import { setTimeout } from 'node:timers/promises'
import { type Job, type Run, nextStep } from '../guards/retry-without-machine.ts'

const MILLISECONDS_BETWEEN_LOOKS = 60_000

const [, , runId, option] = process.argv
if (!runId) throw new Error('Usage: retry-without-machine.ts <run id> [--dry-run]')

const gh = (...args: string[]) => execFileSync('gh', args, { encoding: 'utf8' })
const read = (path: string) => JSON.parse(gh('api', `repos/{owner}/{repo}/${path}`))

const readRun = (): Run => {
  const { status, run_attempt: attempt, head_branch: branch, workflow_id: workflow } = read(`actions/runs/${runId}`)
  if (status !== 'completed') return { status, attempt, isLatest: true, jobs: [] }
  const latest = read(`actions/workflows/${workflow}/runs?per_page=1&branch=${encodeURIComponent(branch)}`)
  const jobs: Job[] = read(`actions/runs/${runId}/attempts/${attempt}/jobs`).jobs.map(
    ({ id, conclusion }: { id: number; conclusion: string | null }) => ({
      conclusion,
      annotations: read(`check-runs/${id}/annotations`).map(({ message }: { message: string }) => message),
    }),
  )
  return { status, attempt, isLatest: String(latest.workflow_runs[0]?.id) === runId, jobs }
}

while (true) {
  const run = readRun()
  const step = nextStep(run)
  console.log(`Attempt ${run.attempt} is ${run.status}: ${step}`)
  if (step === 'stop' || option === '--dry-run') break
  if (step === 'retry') gh('run', 'rerun', runId, '--failed')
  await setTimeout(MILLISECONDS_BETWEEN_LOOKS)
}
