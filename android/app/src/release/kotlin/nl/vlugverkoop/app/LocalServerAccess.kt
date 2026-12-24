package nl.vlugverkoop.app

import androidx.compose.runtime.Composable

/** Release build: the server is on the internet, so there is nothing to ask. */
@Composable
fun LocalServerAccess(content: @Composable () -> Unit) {
    content()
}
