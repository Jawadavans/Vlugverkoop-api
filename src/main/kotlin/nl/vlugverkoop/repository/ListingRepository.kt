package nl.vlugverkoop.repository

import java.time.Clock
import nl.vlugverkoop.database.Cars
import nl.vlugverkoop.database.Districts
import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.database.Motorcycles
import nl.vlugverkoop.database.Scooters
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.database.changeListingStatus
import nl.vlugverkoop.database.deleteVehicle
import nl.vlugverkoop.database.expireDueReservations
import nl.vlugverkoop.database.findReservationsOfListing
import nl.vlugverkoop.database.insertVehicle
import nl.vlugverkoop.database.lockListing
import nl.vlugverkoop.database.query
import nl.vlugverkoop.database.rejectOpenRequests
import nl.vlugverkoop.database.toCar
import nl.vlugverkoop.database.toMotorcycle
import nl.vlugverkoop.database.toScooter
import nl.vlugverkoop.database.updateVehicle
import nl.vlugverkoop.model.District
import nl.vlugverkoop.model.DistrictDetails
import nl.vlugverkoop.model.Listing
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.Location
import nl.vlugverkoop.model.Seller
import nl.vlugverkoop.model.Vehicle
import nl.vlugverkoop.model.VehicleType
import nl.vlugverkoop.reservation.TRANSACTION_ATTEMPTS
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.LikePattern
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** What [ListingRepository.remove] did. */
enum class RemoveResult { REMOVED, NOT_AVAILABLE, NOT_FOUND }

/** Stores listings, and reads them together with their vehicle, seller and district. */
class ListingRepository(private val database: Database, private val clock: Clock) {

    /**
     * Returns the available listings that pass every filter. A filter that is null is skipped.
     * The database does the filtering.
     *
     * @param search every word must appear in the brand or the model, capitals do not matter.
     */
    suspend fun findAvailable(
        type: VehicleType?,
        minPrice: Double?,
        maxPrice: Double?,
        search: String? = null
    ): List<Listing> =
        database.query {
            val query = publicListings().andWhere { Listings.status eq ListingStatus.AVAILABLE }
            type?.let { query.andWhere { Vehicles.type eq type } }
            minPrice?.let { query.andWhere { Vehicles.price greaterEq minPrice } }
            maxPrice?.let { query.andWhere { Vehicles.price lessEq maxPrice } }
            search.orEmpty().split(" ").filter { it.isNotBlank() }.forEach { word ->
                val pattern = containing(word.lowercase())
                query.andWhere { (Vehicles.brand.lowerCase() like pattern) or (Vehicles.model.lowerCase() like pattern) }
            }
            query.orderBy(Listings.id).map { it.toListing() }
        }

    /** Returns the listing with this [id], or null when it does not exist. */
    suspend fun getById(id: Int): Listing? = database.query {
        publicListings().andWhere { Listings.id eq id }.singleOrNull()?.toListing()
    }

    /** The listings with these ids, by id. */
    suspend fun findByIds(ids: List<Int>): Map<Int, Listing> = database.query {
        publicListings().andWhere { Listings.id inList ids.distinct() }.map { it.toListing() }.associateBy { it.id }
    }

    /** Every listing of this seller, whatever its status. */
    suspend fun findBySeller(sellerId: Int): List<Listing> = database.query {
        publicListings().andWhere { Listings.sellerId eq sellerId }.orderBy(Listings.id).map { it.toListing() }
    }

    /**
     * Stores the vehicle and its listing in one transaction: when one fails, neither is stored.
     *
     * @return the id of the new listing.
     */
    suspend fun add(sellerId: Int, vehicle: Vehicle, location: Location): Int = database.query {
        saveDistrict(location.district)
        val vehicleId = insertVehicle(vehicle)
        Listings.insertAndGetId {
            it[Listings.sellerId] = sellerId
            it[Listings.vehicleId] = vehicleId
            it[districtCode] = location.district.code
            it[latitude] = location.latitude
            it[longitude] = location.longitude
            it[status] = ListingStatus.AVAILABLE
        }.value
    }

    /**
     * Changes a listing, but only when nobody changed it since the seller read it.
     *
     * The check and the change are one UPDATE statement, so nothing can happen in between.
     * The database locks the row: a second request waits, then sees the new version and
     * changes nothing.
     *
     * @param expectedVersion the version the seller was looking at.
     * @param location null keeps the current location.
     * @return false when the version or status no longer matched; then nothing is changed.
     */
    suspend fun update(id: Int, expectedVersion: Int, vehicle: Vehicle, location: Location?): Boolean =
        database.query {
            location?.let { saveDistrict(it.district) }

            val changedRows = Listings.update({
                (Listings.id eq id) and
                    (Listings.version eq expectedVersion) and
                    (Listings.status eq ListingStatus.AVAILABLE)
            }) {
                it[version] = expectedVersion + 1
                if (location != null) {
                    it[districtCode] = location.district.code
                    it[latitude] = location.latitude
                    it[longitude] = location.longitude
                }
            }
            if (changedRows == 0) {
                return@query false
            }

            updateVehicle(checkNotNull(findVehicleId(id)), vehicle)
            true
        }

    /**
     * Takes a listing away. Without reservations the listing and its vehicle are deleted. With
     * reservations it is only withdrawn, so buyers keep their history; open requests are
     * rejected. A reserved or sold listing stays as it is.
     */
    suspend fun remove(id: Int): RemoveResult = database.query {
        maxAttempts = TRANSACTION_ATTEMPTS
        // The same lock as for reservations: no request can come in between
        val locked = lockListing(id) ?: return@query RemoveResult.NOT_FOUND
        // One moment, read after the lock, for every reservation of this listing
        val listing = expireDueReservations(locked, Clock.fixed(clock.instant(), clock.zone))
        if (listing.status != ListingStatus.AVAILABLE) {
            return@query RemoveResult.NOT_AVAILABLE
        }

        if (findReservationsOfListing(id).isEmpty()) {
            val vehicleId = checkNotNull(findVehicleId(id))
            // The listing first: the database refuses to delete a vehicle that is still listed
            Listings.deleteWhere { Listings.id eq id }
            deleteVehicle(vehicleId)
        } else {
            checkNotNull(changeListingStatus(listing, ListingStatus.WITHDRAWN))
            rejectOpenRequests(id)
        }
        RemoveResult.REMOVED
    }

    /** A LIKE pattern for "contains this text", in which % and _ are ordinary characters. */
    private fun containing(text: String): LikePattern {
        val escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return LikePattern("%$escaped%", escapeChar = '\\')
    }

    private fun findVehicleId(listingId: Int) =
        Listings.select(Listings.vehicleId).where { Listings.id eq listingId }.singleOrNull()?.get(Listings.vehicleId)

    /** A district that PDOK knows and we did not have yet is added. */
    private fun saveDistrict(district: DistrictDetails) {
        if (Districts.selectAll().where { Districts.code eq district.code }.empty()) {
            Districts.insert {
                it[code] = district.code
                it[name] = district.name
                it[city] = district.city
                it[centerLatitude] = district.centerLatitude
                it[centerLongitude] = district.centerLongitude
            }
        }
    }

    /**
     * One query for everything a listing needs. A vehicle has a row in only one of the three
     * subclass tables, so those are left joins. The columns are named one by one: the exact
     * location and the seller's email address are never read.
     */
    private fun publicListings(): Query = Listings
        .join(Vehicles, JoinType.INNER, Listings.vehicleId, Vehicles.id)
        .join(Users, JoinType.INNER, Listings.sellerId, Users.id)
        .join(Districts, JoinType.INNER, Listings.districtCode, Districts.code)
        .join(Cars, JoinType.LEFT, Vehicles.id, Cars.vehicleId)
        .join(Motorcycles, JoinType.LEFT, Vehicles.id, Motorcycles.vehicleId)
        .join(Scooters, JoinType.LEFT, Vehicles.id, Scooters.vehicleId)
        .select(
            listOf(Listings.id, Listings.status, Listings.version, Users.id, Users.displayName) +
                listOf(Districts.name, Districts.city) +
                Vehicles.columns + Cars.columns + Motorcycles.columns + Scooters.columns
        )

    private fun ResultRow.toListing() = Listing(
        id = this[Listings.id].value,
        status = this[Listings.status],
        version = this[Listings.version],
        seller = Seller(this[Users.id].value, this[Users.displayName]),
        district = District(this[Districts.name], this[Districts.city]),
        vehicle = when (this[Vehicles.type]) {
            VehicleType.CAR -> toCar()
            VehicleType.MOTORCYCLE -> toMotorcycle()
            VehicleType.SCOOTER -> toScooter()
        }
    )
}
