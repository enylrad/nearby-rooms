const SECTION = '## '
const CODE_FENCE = '```'
/** A line that is not the rest of the one above: an item of a list, a heading, a row of a table. */
const STARTS_A_BLOCK = /^\s*([-*+] |\d+\. |#|\|)/
/** A link to a file of the repository: not to a site, to a place in the same page or to an address. */
const LINK_TO_A_FILE = /\]\((?!https?:|#|mailto:)([^)\s]+)\)/g

/**
 * What the changelog says of `version`, without its heading, as the notes of its release in GitHub. Undefined when the
 * changelog has no section for it.
 *
 * The notes are read outside the repository, so two things change. A link to one of its files is made whole, at the
 * tag of the version. And a paragraph cut in lines becomes one line, since GitHub shows each line of a release apart.
 */
export function releaseNotes(changelog: string, version: string, repository: string): string | undefined {
  const lines = changelog.split(/\r?\n/)
  const heading = lines.indexOf(`${SECTION}${version}`)
  if (heading < 0) return undefined
  const afterHeading = lines.slice(heading + 1)
  const nextSection = afterHeading.findIndex((line) => line.startsWith(SECTION))
  const section = nextSection < 0 ? afterHeading : afterHeading.slice(0, nextSection)
  const filesAtTheTag = `https://github.com/${repository}/blob/v${version}/`
  return inWholeLines(section).join('\n').trim().replace(LINK_TO_A_FILE, `](${filesAtTheTag}$1)`)
}

/** Joins each line to the one it goes on from. What is inside a block of code stays as it was written. */
function inWholeLines(lines: string[]): string[] {
  const whole: string[] = []
  let isInCode = false
  let canGoOn = false
  for (const line of lines) {
    const isFence = line.trimStart().startsWith(CODE_FENCE)
    if (isFence) isInCode = !isInCode
    const isProse = !isFence && !isInCode && line.trim() !== ''
    if (isProse && canGoOn && !STARTS_A_BLOCK.test(line)) whole[whole.length - 1] += ` ${line.trim()}`
    else whole.push(line)
    canGoOn = isProse
  }
  return whole
}
