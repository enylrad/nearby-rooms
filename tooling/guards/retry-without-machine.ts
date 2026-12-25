/** What GitHub writes on a job that no machine took in time. A job that a newer run cancels says something else. */
const NO_MACHINE = 'not acquired by Runner'

/** The first attempt, and three more: about an hour of waiting for a machine. */
export const MOST_ATTEMPTS = 4

export type Job = { conclusion: string | null; annotations: string[] }

export type Run = {
  status: string
  attempt: number
  /** Whether no other run was started later for the same branch. Starting an old one again would cancel that one. */
  isLatest: boolean
  /** The jobs of its last attempt. */
  jobs: Job[]
}

export type NextStep = 'wait' | 'retry' | 'stop'

/** What to do with a run of CI. One that failed by itself is never started again: that would hide the failure. */
export const nextStep = ({ status, attempt, isLatest, jobs }: Run): NextStep => {
  if (status !== 'completed') return 'wait'
  const failed = jobs.filter(({ conclusion }) => conclusion !== 'success' && conclusion !== 'skipped')
  const lackedMachine = ({ annotations }: Job) => annotations.some((message) => message.includes(NO_MACHINE))
  const isWorthIt = failed.length > 0 && failed.every(lackedMachine)
  return isWorthIt && isLatest && attempt < MOST_ATTEMPTS ? 'retry' : 'stop'
}
