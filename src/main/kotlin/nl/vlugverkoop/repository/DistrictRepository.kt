package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Districts
import nl.vlugverkoop.database.query
import nl.vlugverkoop.model.DistrictDetails
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Reads the districts that are known. A new one is stored together with the first listing in it. */
class DistrictRepository(private val database: Database) {

    /** All known districts, ordered by city and name, to pick a place from. */
    suspend fun getAll(): List<DistrictDetails> = database.query {
        Districts.selectAll()
            .orderBy(Districts.city to SortOrder.ASC, Districts.name to SortOrder.ASC)
            .map { it.toDistrict() }
    }

    suspend fun find(code: String): DistrictDetails? = database.query {
        Districts.selectAll().where { Districts.code eq code }.singleOrNull()?.toDistrict()
    }

    private fun ResultRow.toDistrict() = DistrictDetails(
        code = this[Districts.code],
        name = this[Districts.name],
        city = this[Districts.city],
        centerLatitude = this[Districts.centerLatitude],
        centerLongitude = this[Districts.centerLongitude]
    )
}
