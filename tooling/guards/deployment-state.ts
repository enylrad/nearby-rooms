/** What the Central Portal answers about a deployment: https://central.sonatype.com/api-doc */
export type DeploymentStatus = {
  deploymentState: string
  /** What it found wrong, by the file it found it in. */
  errors?: Record<string, string[]>
}

export type Verdict = { kind: 'wait' } | { kind: 'valid' } | { kind: 'invalid'; reason: string }

/** The states of a deployment the portal is still working on. */
const UNDECIDED = ['PENDING', 'VALIDATING']

/** The states of one that passed its checks: it waits for Publish, or somebody already pressed it. */
const VALID = ['VALIDATED', 'PUBLISHING', 'PUBLISHED']

/** The id the publishing plugin prints of the deployment it has just uploaded, and null when it uploaded none. */
export const deploymentIdIn = (uploadLog: string): string | null =>
  /deployment id: ([0-9a-f-]{36})\b/i.exec(uploadLog)?.[1] ?? null

/** Whether the portal has decided about a deployment. A state it has never told of counts as a refusal. */
export const verdictOf = ({ deploymentState, errors }: DeploymentStatus): Verdict => {
  if (UNDECIDED.includes(deploymentState)) return { kind: 'wait' }
  if (VALID.includes(deploymentState)) return { kind: 'valid' }
  const problemsOf = ([file, problems]: [string, string[]]) => problems.map((problem) => `${file}: ${problem}`)
  const found = Object.entries(errors ?? {}).flatMap(problemsOf)
  return { kind: 'invalid', reason: [`The deployment is ${deploymentState}`, ...found].join('\n') }
}
