package nl.vlugverkoop.reservation

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** Starts the background task that expires reservations; see [startPeriodicTask]. */
fun Application.startExpiryTask(reservations: ReservationService, interval: Duration): Job =
    startPeriodicTask(interval) { reservations.expireAllDue() }

/**
 * Starts a background task that runs [cleanUp]. It runs right away, so what ran out while the
 * server was off is handled at the start, and then every [interval]. It stops with the server.
 */
fun Application.startPeriodicTask(interval: Duration, cleanUp: suspend () -> Unit): Job {
    val task = launch {
        while (true) {
            try {
                cleanUp()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                environment.log.warn("The expiry task failed: ${e.javaClass.simpleName}")
            }
            // Stops here when the task is cancelled
            delay(interval)
        }
    }
    monitor.subscribe(ApplicationStopping) { task.cancel() }
    return task
}
