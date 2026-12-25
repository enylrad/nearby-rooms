const SNAPSHOT = '-SNAPSHOT'

/** Why the version of `develop` can't be published as a snapshot, or undefined. */
export const snapshotProblem = (version: string, releasedVersions: string[]): string | undefined => {
  if (!version.endsWith(SNAPSHOT)) return `"${version}" is not a snapshot: VERSION_NAME has to end in ${SNAPSHOT}.`
  const release = version.slice(0, -SNAPSHOT.length)
  if (releasedVersions.includes(release)) return `${release} is already released: raise VERSION_NAME to the next one.`
  return undefined
}
