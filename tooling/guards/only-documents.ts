/** The documents, with the pictures and the prototypes that `docs/` has beside them. */
const DOCUMENT = /^docs\/|\.md$/

/** What is among the sources can travel in the app, whatever its name is. */
const SOURCE = /(^|\/)src\//

/**
 * Whether the files that a push changes are only documents. The app is not built from them, so only the rules of the
 * repository have something to say about it. When nothing is known to change, the answer is no.
 */
export function areOnlyDocuments(paths: string[]): boolean {
  return paths.length > 0 && paths.every((path) => DOCUMENT.test(path) && !SOURCE.test(path))
}
