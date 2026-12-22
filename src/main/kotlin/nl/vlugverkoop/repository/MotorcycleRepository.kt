package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Motorcycles
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.database.deleteVehicle
import nl.vlugverkoop.database.insertVehicle
import nl.vlugverkoop.database.query
import nl.vlugverkoop.database.requireNotListed
import nl.vlugverkoop.database.toMotorcycle
import nl.vlugverkoop.database.updateVehicle
import nl.vlugverkoop.model.LicenseCategory
import nl.vlugverkoop.model.Motorcycle
import nl.vlugverkoop.model.MotorcycleStyle
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Stores motorcycles in the database: the shared part in [Vehicles], the rest in [Motorcycles].
 */
class MotorcycleRepository(private val database: Database) {

    /** Returns all motorcycles, ordered by id. */
    suspend fun getAll(): List<Motorcycle> = database.query {
        (Motorcycles innerJoin Vehicles).selectAll().orderBy(Motorcycles.id).map { it.toMotorcycle() }
    }

    /**
     * Returns the motorcycles that pass every filter. A filter that is null is skipped.
     *
     * @param search text that must appear in the brand or model, e.g. "yamaha".
     * @param style only motorcycles with this riding style.
     * @param license the buyer's licence; returns every motorcycle the buyer is allowed to ride.
     * @param minCc smallest engine size the buyer wants.
     * @param maxCc largest engine size the buyer wants.
     * @param maxPrice highest price the buyer wants to pay.
     * @param maxMileage highest mileage the buyer accepts.
     */
    suspend fun find(
        search: String? = null,
        style: MotorcycleStyle? = null,
        license: LicenseCategory? = null,
        minCc: Int? = null,
        maxCc: Int? = null,
        maxPrice: Double? = null,
        maxMileage: Int? = null
    ): List<Motorcycle> = getAll().filter {
        (search.isNullOrBlank() || "${it.brand} ${it.model}".contains(search.trim(), ignoreCase = true)) &&
            (style == null || it.style == style) &&
            (license == null || it.licenseCategory <= license) &&
            (minCc == null || it.engineCc >= minCc) &&
            (maxCc == null || it.engineCc <= maxCc) &&
            (maxPrice == null || it.price <= maxPrice) &&
            (maxMileage == null || it.mileage <= maxMileage)
    }

    /** Returns the motorcycle with this [id], or null when it does not exist. */
    suspend fun getById(id: Int): Motorcycle? = database.query { findById(id) }

    /** Stores a new motorcycle and returns it with the id the database gave it. The id of [motorcycle] is ignored. */
    suspend fun add(motorcycle: Motorcycle): Motorcycle = database.query {
        val vehicleId = insertVehicle(motorcycle, VehicleType.MOTORCYCLE)
        val id = Motorcycles.insertAndGetId {
            it[Motorcycles.vehicleId] = vehicleId
            it[engineCc] = motorcycle.engineCc
            it[powerKw] = motorcycle.powerKw
            it[style] = motorcycle.style
            it[licenseCategory] = motorcycle.licenseCategory
        }
        checkNotNull(findById(id.value))
    }

    /**
     * Replaces the stored motorcycle that has the same id as [motorcycle].
     *
     * @return false when no motorcycle with that id exists.
     * @throws nl.vlugverkoop.model.ListedVehicleException when the motorcycle belongs to a listing.
     */
    suspend fun update(motorcycle: Motorcycle): Boolean = database.query {
        val vehicleId = findVehicleId(motorcycle.id) ?: return@query false
        requireNotListed(vehicleId)
        updateVehicle(vehicleId, motorcycle)
        Motorcycles.update({ Motorcycles.id eq motorcycle.id }) {
            it[engineCc] = motorcycle.engineCc
            it[powerKw] = motorcycle.powerKw
            it[style] = motorcycle.style
            it[licenseCategory] = motorcycle.licenseCategory
        }
        true
    }

    /**
     * Removes the motorcycle with this [id]. Returns false when it did not exist.
     *
     * @throws nl.vlugverkoop.model.ListedVehicleException when the motorcycle belongs to a listing.
     */
    suspend fun delete(id: Int): Boolean = database.query {
        val vehicleId = findVehicleId(id) ?: return@query false
        requireNotListed(vehicleId)
        deleteVehicle(vehicleId)
        true
    }

    private fun findById(id: Int): Motorcycle? =
        (Motorcycles innerJoin Vehicles).selectAll().where { Motorcycles.id eq id }.singleOrNull()?.toMotorcycle()

    private fun findVehicleId(id: Int) =
        Motorcycles.selectAll().where { Motorcycles.id eq id }.singleOrNull()?.get(Motorcycles.vehicleId)
}
