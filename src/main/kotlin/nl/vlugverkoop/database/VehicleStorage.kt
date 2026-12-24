package nl.vlugverkoop.database

import nl.vlugverkoop.model.Car
import nl.vlugverkoop.model.ListedVehicleException
import nl.vlugverkoop.model.Motorcycle
import nl.vlugverkoop.model.Scooter
import nl.vlugverkoop.model.Vehicle
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/*
 * What the three repositories share. Every function here must run inside a transaction.
 */

/** Builds a car from a row that holds the columns of both [Vehicles] and [Cars]. */
fun ResultRow.toCar() = Car(
    id = this[Cars.id].value,
    brand = this[Vehicles.brand],
    model = this[Vehicles.model],
    year = this[Vehicles.year],
    price = this[Vehicles.price],
    mileage = this[Vehicles.mileage],
    doors = this[Cars.doors]
)

/** Builds a motorcycle from a row that holds the columns of both [Vehicles] and [Motorcycles]. */
fun ResultRow.toMotorcycle() = Motorcycle(
    id = this[Motorcycles.id].value,
    brand = this[Vehicles.brand],
    model = this[Vehicles.model],
    year = this[Vehicles.year],
    price = this[Vehicles.price],
    mileage = this[Vehicles.mileage],
    engineCc = this[Motorcycles.engineCc],
    powerKw = this[Motorcycles.powerKw],
    style = this[Motorcycles.style],
    licenseCategory = this[Motorcycles.licenseCategory]
)

/** Builds a scooter from a row that holds the columns of both [Vehicles] and [Scooters]. */
fun ResultRow.toScooter() = Scooter(
    id = this[Scooters.id].value,
    brand = this[Vehicles.brand],
    model = this[Vehicles.model],
    year = this[Vehicles.year],
    price = this[Vehicles.price],
    mileage = this[Vehicles.mileage],
    maxSpeedKmh = this[Scooters.maxSpeedKmh]
)

/**
 * Stores a vehicle in both of its tables: the shared part in [Vehicles], the rest in the table
 * of its own type. Returns the id in [Vehicles].
 */
fun insertVehicle(vehicle: Vehicle): EntityID<Int> {
    val vehicleId = Vehicles.insertAndGetId {
        it[type] = typeOf(vehicle)
        it[brand] = vehicle.brand
        it[model] = vehicle.model
        it[year] = vehicle.year
        it[price] = vehicle.price
        it[mileage] = vehicle.mileage
    }
    when (vehicle) {
        is Car -> Cars.insert {
            it[Cars.vehicleId] = vehicleId
            it[doors] = vehicle.doors
        }
        is Motorcycle -> Motorcycles.insert {
            it[Motorcycles.vehicleId] = vehicleId
            it[engineCc] = vehicle.engineCc
            it[powerKw] = vehicle.powerKw
            it[style] = vehicle.style
            it[licenseCategory] = vehicle.licenseCategory
        }
        is Scooter -> Scooters.insert {
            it[Scooters.vehicleId] = vehicleId
            it[maxSpeedKmh] = vehicle.maxSpeedKmh
        }
    }
    return vehicleId
}

/** Replaces both parts of a stored vehicle. The type of [vehicle] must be the stored type. */
fun updateVehicle(vehicleId: EntityID<Int>, vehicle: Vehicle) {
    Vehicles.update({ Vehicles.id eq vehicleId }) {
        it[brand] = vehicle.brand
        it[model] = vehicle.model
        it[year] = vehicle.year
        it[price] = vehicle.price
        it[mileage] = vehicle.mileage
    }
    when (vehicle) {
        is Car -> Cars.update({ Cars.vehicleId eq vehicleId }) {
            it[doors] = vehicle.doors
        }
        is Motorcycle -> Motorcycles.update({ Motorcycles.vehicleId eq vehicleId }) {
            it[engineCc] = vehicle.engineCc
            it[powerKw] = vehicle.powerKw
            it[style] = vehicle.style
            it[licenseCategory] = vehicle.licenseCategory
        }
        is Scooter -> Scooters.update({ Scooters.vehicleId eq vehicleId }) {
            it[maxSpeedKmh] = vehicle.maxSpeedKmh
        }
    }
}

private fun typeOf(vehicle: Vehicle): VehicleType = when (vehicle) {
    is Car -> VehicleType.CAR
    is Motorcycle -> VehicleType.MOTORCYCLE
    is Scooter -> VehicleType.SCOOTER
    else -> error("Unknown vehicle type ${vehicle::class.simpleName}")
}

/** Deletes a vehicle. The database deletes its car, motorcycle or scooter row with it. */
fun deleteVehicle(vehicleId: EntityID<Int>) {
    Vehicles.deleteWhere { Vehicles.id eq vehicleId }
}

/**
 * Stops a change through the old vehicle routes when the vehicle belongs to a listing:
 * only the seller may change it, through /listings.
 *
 * @throws ListedVehicleException which ends up as 409 Conflict.
 */
fun requireNotListed(vehicleId: EntityID<Int>) {
    if (!Listings.selectAll().where { Listings.vehicleId eq vehicleId }.empty()) {
        throw ListedVehicleException()
    }
}
