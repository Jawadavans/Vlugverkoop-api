package nl.vlugverkoop.database

import nl.vlugverkoop.model.Car
import nl.vlugverkoop.model.LicenseCategory
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.Motorcycle
import nl.vlugverkoop.model.MotorcycleStyle
import nl.vlugverkoop.model.Scooter
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertAndGetId

/**
 * Fills an empty database: districts, three made-up sellers, six vehicles of every type and
 * listings for number 3 to 6 of each type. Number 1 and 2 stay unlisted, so the vehicle
 * routes can still change and delete them.
 *
 * Must run inside a transaction.
 */
fun insertDemoData() {
    insertDistricts()

    val sellers = listOf("Sanne", "Daan", "Noor").map { name ->
        Users.insertAndGetId {
            it[email] = "${name.lowercase()}@example.com"
            it[displayName] = name
        }
    }

    // The id 0 is ignored: the database numbers every vehicle type from 1
    val cars = listOf(
        Car(0, "Volkswagen", "Golf", 2018, 14500.0, 85000, 5),
        Car(0, "Toyota", "Yaris", 2020, 16950.0, 42000, 5),
        Car(0, "BMW", "3 Series", 2016, 18750.0, 120000, 4),
        Car(0, "Volkswagen", "Polo", 2021, 17250.0, 31000, 5),
        Car(0, "Peugeot", "208", 2015, 6950.0, 135000, 3),
        Car(0, "Tesla", "Model 3", 2022, 34900.0, 48000, 4)
    ).map { car ->
        insertVehicle(car, VehicleType.CAR).also { vehicleId ->
            Cars.insert {
                it[Cars.vehicleId] = vehicleId
                it[doors] = car.doors
            }
        }
    }

    val scooters = listOf(
        Scooter(0, "Vespa", "Primavera", 2021, 2650.0, 4200, 45),
        Scooter(0, "Piaggio", "Zip", 2019, 1150.0, 9800, 25),
        Scooter(0, "Kymco", "Agility", 2020, 1395.0, 6100, 25),
        Scooter(0, "Peugeot", "Kisbee", 2022, 1750.0, 2500, 45),
        Scooter(0, "Yamaha", "Neo's", 2023, 2995.0, 900, 25),
        Scooter(0, "SYM", "Fiddle IV", 2021, 1895.0, 7400, 45)
    ).map { scooter ->
        insertVehicle(scooter, VehicleType.SCOOTER).also { vehicleId ->
            Scooters.insert {
                it[Scooters.vehicleId] = vehicleId
                it[maxSpeedKmh] = scooter.maxSpeedKmh
            }
        }
    }

    val motorcycles = listOf(
        Motorcycle(0, "Yamaha", "MT-07", 2019, 6450.0, 18200, 689, 35, MotorcycleStyle.NAKED, LicenseCategory.A2),
        Motorcycle(0, "Honda", "CB125R", 2021, 3950.0, 6400, 125, 11, MotorcycleStyle.NAKED, LicenseCategory.A1),
        Motorcycle(0, "BMW", "R 1250 GS", 2020, 15900.0, 32500, 1254, 100, MotorcycleStyle.TOURING, LicenseCategory.A),
        Motorcycle(0, "Kawasaki", "Ninja 650", 2018, 5250.0, 24100, 649, 35, MotorcycleStyle.SPORT, LicenseCategory.A2),
        Motorcycle(0, "KTM", "690 Enduro R", 2019, 8750.0, 15300, 693, 55, MotorcycleStyle.ENDURO, LicenseCategory.A),
        Motorcycle(
            0, "Harley-Davidson", "Street Bob", 2018, 12450.0, 21000, 1746, 64,
            MotorcycleStyle.CHOPPER, LicenseCategory.A
        )
    ).map { motorcycle ->
        insertVehicle(motorcycle, VehicleType.MOTORCYCLE).also { vehicleId ->
            Motorcycles.insert {
                it[Motorcycles.vehicleId] = vehicleId
                it[engineCc] = motorcycle.engineCc
                it[powerKw] = motorcycle.powerKw
                it[style] = motorcycle.style
                it[licenseCategory] = motorcycle.licenseCategory
            }
        }
    }

    // Numbers 3 to 6 of every type get a listing
    val listed: List<EntityID<Int>> = cars.drop(2) + scooters.drop(2) + motorcycles.drop(2)
    listed.forEachIndexed { index, vehicleId ->
        val spot = demoSpots[index % demoSpots.size]
        Listings.insert {
            it[sellerId] = sellers[index % sellers.size]
            it[Listings.vehicleId] = vehicleId
            it[districtCode] = spot.districtCode
            it[latitude] = spot.latitude
            it[longitude] = spot.longitude
            it[status] = ListingStatus.AVAILABLE
        }
    }
}

/** A made-up exact location inside a district, not a real address. */
private class Spot(val districtCode: String, val latitude: Double, val longitude: Double)

private val demoSpots = listOf(
    Spot("WK075800", 51.5901347, 4.7791238),
    Spot("WK075804", 51.5731862, 4.7619457),
    Spot("WK085510", 51.5571529, 5.0867716),
    Spot("WK079601", 51.6892284, 5.3036671)
)
