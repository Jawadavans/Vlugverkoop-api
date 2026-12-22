package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Cars
import nl.vlugverkoop.database.Districts
import nl.vlugverkoop.database.Listings
import nl.vlugverkoop.database.Motorcycles
import nl.vlugverkoop.database.Scooters
import nl.vlugverkoop.database.Users
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.database.query
import nl.vlugverkoop.database.toCar
import nl.vlugverkoop.database.toMotorcycle
import nl.vlugverkoop.database.toScooter
import nl.vlugverkoop.model.District
import nl.vlugverkoop.model.Listing
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.Seller
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.select

/** Reads listings together with their vehicle, seller and district. */
class ListingRepository(private val database: Database) {

    /**
     * Returns the available listings that pass every filter. A filter that is null is skipped.
     * The database does the filtering.
     */
    suspend fun findAvailable(type: VehicleType?, minPrice: Double?, maxPrice: Double?): List<Listing> =
        database.query {
            val query = publicListings().andWhere { Listings.status eq ListingStatus.AVAILABLE }
            type?.let { query.andWhere { Vehicles.type eq type } }
            minPrice?.let { query.andWhere { Vehicles.price greaterEq minPrice } }
            maxPrice?.let { query.andWhere { Vehicles.price lessEq maxPrice } }
            query.orderBy(Listings.id).map { it.toListing() }
        }

    /** Returns the listing with this [id], or null when it does not exist. */
    suspend fun getById(id: Int): Listing? = database.query {
        publicListings().andWhere { Listings.id eq id }.singleOrNull()?.toListing()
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
