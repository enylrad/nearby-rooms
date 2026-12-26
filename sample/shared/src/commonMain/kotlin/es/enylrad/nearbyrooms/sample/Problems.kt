package es.enylrad.nearbyrooms.sample

import kotlin.coroutines.cancellation.CancellationException

/**
 * What [action] returns, or null when the library refuses to do it. [tell] hears first that nothing is wrong, and then
 * what the library said if it refuses. A cancelled call is no refusal, though it comes as the same exception.
 */
internal inline fun <T> orProblem(
    tell: (String?) -> Unit,
    action: () -> T,
): T? {
    tell(null)
    return try {
        action()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalStateException) {
        tell(e.message)
        null
    } catch (e: IllegalArgumentException) {
        tell(e.message)
        null
    }
}
