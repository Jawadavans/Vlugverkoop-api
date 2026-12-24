package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Districts
import nl.vlugverkoop.database.SavedSearches
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.query
import nl.vlugverkoop.dto.SavedSearchRequest
import nl.vlugverkoop.model.SavedSearch
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll

const val MAX_SAVED_SEARCHES = 20

/** The saved searches of users. Every query includes the user, so no one reaches another's. */
class SavedSearchRepository(private val database: Database) {

    suspend fun findByUser(userId: Int): List<SavedSearch> = database.query {
        SavedSearches
            .join(Districts, JoinType.LEFT, SavedSearches.districtCode, Districts.code)
            .selectAll()
            .where { SavedSearches.userId eq userId }
            .orderBy(SavedSearches.id, SortOrder.DESC)
            .map { it.toSavedSearch() }
    }

    /** @return the new id, or null when the user already has the maximum. */
    suspend fun add(userId: Int, search: SavedSearchRequest): Int? = database.query {
        // Lock the user, so two saves at once cannot pass the maximum together
        Users.selectAll().where { Users.id eq userId }.forUpdate(ForUpdateOption.ForUpdate).toList()
        val count = SavedSearches.selectAll().where { SavedSearches.userId eq userId }.count()
        if (count >= MAX_SAVED_SEARCHES) return@query null

        SavedSearches.insertAndGetId {
            it[SavedSearches.userId] = userId
            it[type] = search.type
            it[minPrice] = search.minPrice
            it[maxPrice] = search.maxPrice
            it[searchText] = search.search?.trim()?.ifEmpty { null }
            it[maxDistanceKm] = search.maxDistanceKm
            it[districtCode] = search.districtCode
        }.value
    }

    /** @return false when this user has no saved search with this id. */
    suspend fun remove(userId: Int, searchId: Int): Boolean = database.query {
        SavedSearches.deleteWhere { (SavedSearches.id eq searchId) and (SavedSearches.userId eq userId) } > 0
    }

    private fun ResultRow.toSavedSearch() = SavedSearch(
        id = this[SavedSearches.id].value,
        type = this[SavedSearches.type],
        minPrice = this[SavedSearches.minPrice],
        maxPrice = this[SavedSearches.maxPrice],
        search = this[SavedSearches.searchText],
        maxDistanceKm = this[SavedSearches.maxDistanceKm],
        districtCode = this[SavedSearches.districtCode],
        districtName = this.getOrNull(Districts.name)
    )
}
