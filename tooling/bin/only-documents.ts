// Entry of the pre-push hook. It reads the paths of `git diff --name-only -z`, and ends well only if all are documents.
import { readFileSync } from 'node:fs'
import { areOnlyDocuments } from '../guards/only-documents.ts'

const STANDARD_INPUT = 0

const paths = readFileSync(STANDARD_INPUT, 'utf8').split('\0').filter(Boolean)
process.exitCode = areOnlyDocuments(paths) ? 0 : 1
