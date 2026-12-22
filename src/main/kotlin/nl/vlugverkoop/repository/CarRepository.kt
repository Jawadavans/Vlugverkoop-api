package nl.vlugverkoop.repository

import nl.vlugverkoop.database.Cars
import nl.vlugverkoop.database.Vehicles
import nl.vlugverkoop.database.deleteVehicle
import nl.vlugverkoop.database.insertVehicle
import nl.vlugverkoop.database.query
import nl.vlugverkoop.database.requireNotListed
import nl.vlugverkoop.database.toCar
import nl.vlugverkoop.database.updateVehicle
import nl.vlugverkoop.model.Car
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.innerJoin
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Stores cars in the database: the shared part in [Vehicles], the rest in [Cars].
 */
class CarRepository(private val database: Database) {

    /** Returns all cars, ordered by id. */
    suspend fun getAll(): List<Car> = database.query {
        (Cars innerJoin Vehicles).selectAll().orderBy(Cars.id).map { it.toCar() }
    }

    /**
     * Returns the cars that pass every filter. A filter that is null is skipped.
     *
     * @param search text that must appear in the brand or model, e.g. "volkswagen".
     * @param maxPrice highest price the buyer wants to pay.
     * @param maxMileage highest mileage the buyer accepts.
     * @param doors exact number of doors.
     */
    suspend fun find(
        search: String? = null,
        maxPrice: Double? = null,
        maxMileage: Int? = null,
        doors: Int? = null
    ): List<Car> = getAll().filter {
        (search.isNullOrBlank() || "${it.brand} ${it.model}".contains(search.trim(), ignoreCase = true)) &&
            (maxPrice == null || it.price <= maxPrice) &&
            (maxMileage == null || it.mileage <= maxMileage) &&
            (doors == null || it.doors == doors)
    }

    /** Returns the car with this [id], or null when it does not exist. */
    suspend fun getById(id: Int): Car? = database.query { findById(id) }

    /** Stores a new car and returns it with the id the database gave it. The id of [car] is ignored. */
    suspend fun add(car: Car): Car = database.query {
        val vehicleId = insertVehicle(car, VehicleType.CAR)
        val id = Cars.insertAndGetId {
            it[Cars.vehicleId] = vehicleId
            it[doors] = car.doors
        }
        checkNotNull(findById(id.value))
    }

    /**
     * Replaces the stored car that has the same id as [car].
     *
     * @return false when no car with that id exists.
     * @throws nl.vlugverkoop.model.ListedVehicleException when the car belongs to a listing.
     */
    suspend fun update(car: Car): Boolean = database.query {
        val vehicleId = findVehicleId(car.id) ?: return@query false
        requireNotListed(vehicleId)
        updateVehicle(vehicleId, car)
        Cars.update({ Cars.id eq car.id }) {
            it[doors] = car.doors
        }
        true
    }

    /**
     * Removes the car with this [id]. Returns false when it did not exist.
     *
     * @throws nl.vlugverkoop.model.ListedVehicleException when the car belongs to a listing.
     */
    suspend fun delete(id: Int): Boolean = database.query {
        val vehicleId = findVehicleId(id) ?: return@query false
        requireNotListed(vehicleId)
        deleteVehicle(vehicleId)
        true
    }

    private fun findById(id: Int): Car? =
        (Cars innerJoin Vehicles).selectAll().where { Cars.id eq id }.singleOrNull()?.toCar()

    private fun findVehicleId(id: Int) =
        Cars.selectAll().where { Cars.id eq id }.singleOrNull()?.get(Cars.vehicleId)
}
