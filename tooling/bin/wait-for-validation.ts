// Waits until the Central Portal says whether what was uploaded is valid, and fails if it isn't. The publishing plugin
// only waits for that when it also publishes, and here the owner does. Run by .github/workflows/release.yml with the
// output of the upload, which names the deployment. It needs the user token of the portal in MAVEN_CENTRAL_USERNAME
// and MAVEN_CENTRAL_PASSWORD.
import { readFileSync } from 'node:fs'
import { setTimeout } from 'node:timers/promises'
import { type DeploymentStatus, deploymentIdIn, verdictOf } from '../guards/deployment-state.ts'

const STATUS_URL = 'https://central.sonatype.com/api/v1/publisher/status'
const MILLISECONDS_BETWEEN_LOOKS = 15_000

/** Twenty minutes. The portal takes a few for a deployment of this size. */
const MOST_LOOKS = 80

const [, , uploadLog] = process.argv
if (!uploadLog) throw new Error('Usage: wait-for-validation.ts <file with the output of the upload>')
const { MAVEN_CENTRAL_USERNAME: username, MAVEN_CENTRAL_PASSWORD: password } = process.env
if (!username || !password) throw new Error('MAVEN_CENTRAL_USERNAME and MAVEN_CENTRAL_PASSWORD have to be set')

const deploymentId = deploymentIdIn(readFileSync(uploadLog, 'utf8'))
if (!deploymentId) throw new Error(`${uploadLog} names no deployment: was anything uploaded?`)

const token = Buffer.from(`${username}:${password}`).toString('base64')
const readStatus = async (): Promise<DeploymentStatus> => {
  const response = await fetch(`${STATUS_URL}?id=${deploymentId}`, {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}` },
  })
  if (!response.ok) throw new Error(`The portal answered ${response.status} about deployment ${deploymentId}`)
  return (await response.json()) as DeploymentStatus
}

for (let look = 1; look <= MOST_LOOKS; look++) {
  const status = await readStatus()
  const verdict = verdictOf(status)
  if (verdict.kind === 'valid') {
    console.log(`Deployment ${deploymentId} is ${status.deploymentState}`)
    process.exit(0)
  }
  if (verdict.kind === 'invalid') {
    console.error(`${verdict.reason}\nDrop deployment ${deploymentId} in the portal: docs/RELEASING.md says what next.`)
    process.exit(1)
  }
  console.log(`Deployment ${deploymentId} is ${status.deploymentState}`)
  await setTimeout(MILLISECONDS_BETWEEN_LOOKS)
}
console.error(`The portal has not decided about deployment ${deploymentId} in time. Look at it there before going on.`)
process.exit(1)
