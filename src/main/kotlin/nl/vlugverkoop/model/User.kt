package nl.vlugverkoop.model

/** An account. There is deliberately no password hash here, so it cannot end up in a response. */
data class User(val id: Int, val email: String, val displayName: String)

/** What is needed to check a login. Not a data class: that would print the hash in `toString()`. */
class Credentials(val userId: Int, val passwordHash: String)
