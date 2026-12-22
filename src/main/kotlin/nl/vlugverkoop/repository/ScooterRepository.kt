package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Scooters
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.database.deleteVehicle
import nl.vlugverkoop.database.insertVehicle
import nl.vlugverkoop.database.query
import nl.vlugverkoop.database.requireNotListed
import nl.vlugverkoop.database.toScooter
import nl.vlugverkoop.database.updateVehicle
import nl.vlugverkoop.model.PlateColor
import nl.vlugverkoop.model.Scooter
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Stores scooters in the database: the shared part in [Vehicles], the rest in [Scooters].
 */
class ScooterRepository(private val database: Database) {

    /** Returns all scooters, ordered by id. */
    suspend fun getAll(): List<Scooter> = database.query {
        (Scooters innerJoin Vehicles).selectAll().orderBy(Scooters.id).map { it.toScooter() }
    }

    /**
     * Returns the scooters that pass every filter. A filter that is null is skipped.
     *
     * @param search text that must appear in the brand or model, e.g. "vespa".
     * @param plateColor only scooters with this licence plate colour.
     * @param maxPrice highest price the buyer wants to pay.
     * @param maxMileage highest mileage the buyer accepts.
     */
    suspend fun find(
        search: String? = null,
        plateColor: PlateColor? = null,
        maxPrice: Double? = null,
        maxMileage: Int? = null
    ): List<Scooter> = getAll().filter {
        (search.isNullOrBlank() || "${it.brand} ${it.model}".contains(search.trim(), ignoreCase = true)) &&
            (plateColor == null || it.plateColor == plateColor) &&
            (maxPrice == null || it.price <= maxPrice) &&
            (maxMileage == null || it.mileage <= maxMileage)
    }

    /** Returns the scooter with this [id], or null when it does not exist. */
    suspend fun getById(id: Int): Scooter? = database.query { findById(id) }

    /** Stores a new scooter and returns it with the id the database gave it. The id of [scooter] is ignored. */
    suspend fun add(scooter: Scooter): Scooter = database.query {
        val vehicleId = insertVehicle(scooter, VehicleType.SCOOTER)
        val id = Scooters.insertAndGetId {
            it[Scooters.vehicleId] = vehicleId
            it[maxSpeedKmh] = scooter.maxSpeedKmh
        }
        checkNotNull(findById(id.value))
    }

    /**
     * Replaces the stored scooter that has the same id as [scooter].
     *
     * @return false when no scooter with that id exists.
     * @throws nl.vlugverkoop.model.ListedVehicleException when the scooter belongs to a listing.
     */
    suspend fun update(scooter: Scooter): Boolean = database.query {
        val vehicleId = findVehicleId(scooter.id) ?: return@query false
        requireNotListed(vehicleId)
        updateVehicle(vehicleId, scooter)
        Scooters.update({ Scooters.id eq scooter.id }) {
            it[maxSpeedKmh] = scooter.maxSpeedKmh
        }
        true
    }

    /**
     * Removes the scooter with this [id]. Returns false when it did not exist.
     *
     * @throws nl.vlugverkoop.model.ListedVehicleException when the scooter belongs to a listing.
     */
    suspend fun delete(id: Int): Boolean = database.query {
        val vehicleId = findVehicleId(id) ?: return@query false
        requireNotListed(vehicleId)
        deleteVehicle(vehicleId)
        true
    }

    private fun findById(id: Int): Scooter? =
        (Scooters innerJoin Vehicles).selectAll().where { Scooters.id eq id }.singleOrNull()?.toScooter()

    private fun findVehicleId(id: Int) =
        Scooters.selectAll().where { Scooters.id eq id }.singleOrNull()?.get(Scooters.vehicleId)
}
