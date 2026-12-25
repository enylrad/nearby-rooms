const SNAPSHOT = '-SNAPSHOT'

/** The version that a snapshot comes before: `develop` only has snapshots, and `master` releases them without it. */
export const releaseOf = (snapshot: string): string => snapshot.replace(/-SNAPSHOT$/, '')

/** Why the version in the repository can't be published as a snapshot, or undefined. */
export const snapshotProblem = (version: string, releasedVersions: string[]): string | undefined => {
  if (!version.endsWith(SNAPSHOT)) return `"${version}" is not a snapshot: VERSION_NAME has to end in ${SNAPSHOT}.`
  const release = releaseOf(version)
  if (releasedVersions.includes(release)) return `${release} is already released: raise VERSION_NAME to the next one.`
  return undefined
}

/** Why the version in the repository can't be released, or undefined. */
export const releaseProblem = (
  version: string,
  releasedVersions: string[],
  changelog: string,
): string | undefined => {
  const release = releaseOf(version)
  const isInChangelog = changelog.split(/\r?\n/).includes(`## ${release}`)
  return (
    snapshotProblem(version, releasedVersions) ??
    (isInChangelog ? undefined : `CHANGELOG.md has no section "## ${release}".`)
  )
}
