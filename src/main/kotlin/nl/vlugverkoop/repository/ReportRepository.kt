package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Reports
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.ReportReason
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Clock

/**
 * Stores reports. There is no screen for them: whoever looks after the system reads the table.
 *
 * One report per reporter and target; reporting again changes nothing, so one account cannot
 * fill the table.
 */
class ReportRepository(private val database: Database, private val clock: Clock) {

    /** Give either [listingId] or [reportedUserId]. */
    suspend fun add(
        reporterId: Int,
        listingId: Int?,
        reportedUserId: Int?,
        reason: ReportReason,
        details: String
    ): Unit = database.query {
        // Lock the reporter, so two taps at once cannot both insert
        Users.selectAll().where { Users.id eq reporterId }.forUpdate(ForUpdateOption.ForUpdate).toList()
        val exists = !Reports.selectAll().where {
            (Reports.reporterId eq reporterId) and
                if (listingId != null) Reports.listingId eq listingId else Reports.reportedUserId eq reportedUserId
        }.empty()
        if (!exists) {
            Reports.insert {
                it[Reports.reporterId] = reporterId
                it[Reports.listingId] = listingId
                it[Reports.reportedUserId] = reportedUserId
                it[Reports.reason] = reason
                it[Reports.details] = details.trim()
                it[createdAt] = clock.millis()
            }
        }
    }
}
