package nl.vlugverkoop.database

import nl.vlugverkoop.model.LicenseCategory
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.MotorcycleStyle
import nl.vlugverkoop.model.Vehicle
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

private const val ENUM_LENGTH = 20
private const val NAME_LENGTH = 100
private const val EMAIL_LENGTH = 254
private const val DISTRICT_CODE_LENGTH = 8
private const val BCRYPT_HASH_LENGTH = 60

/** People with an account. Only the hash of a password is stored, never the password. */
object Users : IntIdTable("users") {
    val email = varchar("email", EMAIL_LENGTH).uniqueIndex()
    val displayName = varchar("display_name", NAME_LENGTH)
    val passwordHash = varchar("password_hash", BCRYPT_HASH_LENGTH)
}

/** A Dutch district ("wijk") with its centre. Other users only ever see the district. */
object Districts : Table("districts") {
    val code = varchar("code", DISTRICT_CODE_LENGTH)
    val name = varchar("name", NAME_LENGTH)
    val city = varchar("city", NAME_LENGTH)
    val centerLatitude = double("center_latitude")
    val centerLongitude = double("center_longitude")

    override val primaryKey = PrimaryKey(code)
}

/**
 * Everything the class [Vehicle] has: the columns that all vehicle types share.
 *
 * The inheritance is stored as one table for the base class plus one table per subclass
 * ([Cars], [Motorcycles], [Scooters]) that points to the row here.
 */
object Vehicles : IntIdTable("vehicles") {
    val type = enumerationByName("type", ENUM_LENGTH, VehicleType::class)
    val brand = varchar("brand", Vehicle.MAX_NAME_LENGTH)
    val model = varchar("model", Vehicle.MAX_NAME_LENGTH)

    // Not called "year", because YEAR is a reserved word in SQL
    val year = integer("build_year")
    val price = double("price")
    val mileage = integer("mileage")
}

/** What only a car has. Its own id is the number used in /cars/{id}. */
object Cars : IntIdTable("cars") {
    val vehicleId = reference("vehicle_id", Vehicles, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val doors = integer("doors")
}

/** What only a motorcycle has. Its own id is the number used in /motorcycles/{id}. */
object Motorcycles : IntIdTable("motorcycles") {
    val vehicleId = reference("vehicle_id", Vehicles, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val engineCc = integer("engine_cc")
    val powerKw = integer("power_kw")
    val style = enumerationByName("style", ENUM_LENGTH, MotorcycleStyle::class)
    val licenseCategory = enumerationByName("license_category", ENUM_LENGTH, LicenseCategory::class)
}

/**
 * What only a scooter has. Its own id is the number used in /scooters/{id}.
 * The plate colour is not stored: it follows from the top speed.
 */
object Scooters : IntIdTable("scooters") {
    val vehicleId = reference("vehicle_id", Vehicles, onDelete = ReferenceOption.CASCADE).uniqueIndex()
    val maxSpeedKmh = integer("max_speed_kmh")
}

/**
 * A vehicle offered for sale by a seller. A vehicle has at most one listing.
 * There is no cascade to [Vehicles]: the database refuses to delete a listed vehicle.
 */
object Listings : IntIdTable("listings") {
    val sellerId = reference("seller_id", Users)
    val vehicleId = reference("vehicle_id", Vehicles).uniqueIndex()
    val districtCode = reference("district_code", Districts.code)

    // The exact spot is private: no query for other users selects these two columns.
    // Empty when the seller picked a place by hand.
    val latitude = double("latitude").nullable()
    val longitude = double("longitude").nullable()

    val status = enumerationByName("status", ENUM_LENGTH, ListingStatus::class)

    /** Goes up with every change, for optimistic locking (used from phase 2 on). */
    val version = integer("version").default(0)
}

/** Every table, for creating and dropping the schema. */
val allTables = arrayOf(Users, Districts, Vehicles, Cars, Motorcycles, Scooters, Listings)
