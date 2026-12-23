package nl.vlugverkoop.database

import nl.vlugverkoop.model.LicenseCategory
import nl.vlugverkoop.model.ListingStatus
import nl.vlugverkoop.model.MotorcycleStyle
import nl.vlugverkoop.model.ReportReason
import nl.vlugverkoop.model.ReservationStatus
import nl.vlugverkoop.model.Vehicle
import nl.vlugverkoop.model.VehicleType
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.dao.id.IntIdTable

private const val ENUM_LENGTH = 20
private const val NAME_LENGTH = 100
private const val REVIEW_LENGTH = 1000
private const val DETAILS_LENGTH = 500
private const val MESSAGE_LENGTH = 1000
private const val EMAIL_LENGTH = 254
private const val DISTRICT_CODE_LENGTH = 8
private const val BCRYPT_HASH_LENGTH = 60
private const val FILE_NAME_LENGTH = 60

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

/**
 * A buyer's claim on a listing. Rows are never removed: they are the history.
 *
 * The last two columns let the database itself guard two rules. A unique index accepts any
 * number of NULLs, so these columns only hold a value while their rule applies.
 */
object Reservations : IntIdTable("reservations") {
    val listingId = reference("listing_id", Listings)
    val buyerId = reference("buyer_id", Users)
    val status = enumerationByName("status", ENUM_LENGTH, ReservationStatus::class)

    /** The price when the buyer asked. The seller may change the listing later. */
    val price = double("price")

    // Milliseconds since 1970 (UTC): no time zone or summer time can move a deadline
    val createdAt = long("created_at")
    val expiresAt = long("expires_at")

    /** Goes up with every change, for optimistic locking. */
    val version = integer("version").default(0)

    /** The listing id while ACCEPTED, otherwise NULL: at most one ACCEPTED per listing. */
    val acceptedListingId = integer("accepted_listing_id").nullable().uniqueIndex()

    /** The buyer id while REQUESTED, otherwise NULL: one open request per buyer per listing. */
    val openBuyerId = integer("open_buyer_id").nullable()

    init {
        uniqueIndex(listingId, openBuyerId)
    }
}

/** The photos of a listing. The picture itself is a file; see PhotoStorage. */
object ListingPhotos : IntIdTable("listing_photos") {
    val listingId = reference("listing_id", Listings).index()
    val fileName = varchar("file_name", FILE_NAME_LENGTH).uniqueIndex()
    val createdAt = long("created_at")
}

/** A listing a user marked. One row per user and listing. */
object Favorites : IntIdTable("favorites") {
    val userId = reference("user_id", Users)
    val listingId = reference("listing_id", Listings).index()

    init {
        uniqueIndex(userId, listingId)
    }
}

/** The filters of a search a user keeps. Empty columns mean "no filter". */
object SavedSearches : IntIdTable("saved_searches") {
    val userId = reference("user_id", Users).index()
    val type = enumerationByName("type", ENUM_LENGTH, VehicleType::class).nullable()
    val minPrice = double("min_price").nullable()
    val maxPrice = double("max_price").nullable()

    // Not called "search", because that could become a reserved word
    val searchText = varchar("search_text", NAME_LENGTH).nullable()
    val maxDistanceKm = integer("max_distance_km").nullable()
    val districtCode = reference("district_code", Districts.code).nullable()
}

/** One review per completed reservation; who wrote it follows from the reservation. */
object Reviews : IntIdTable("reviews") {
    val reservationId = reference("reservation_id", Reservations).uniqueIndex()
    val rating = integer("rating")

    // Not called "text" or "comment": those are words of SQL
    val reviewText = varchar("review_text", REVIEW_LENGTH)
    val createdAt = long("created_at")
}

/** A report of a listing or of a user: exactly one of the two columns is filled. */
object Reports : IntIdTable("reports") {
    val reporterId = reference("reporter_id", Users)
    val listingId = reference("listing_id", Listings).nullable().index()
    val reportedUserId = reference("reported_user_id", Users).nullable()
    val reason = enumerationByName("reason", ENUM_LENGTH, ReportReason::class)
    val details = varchar("details", DETAILS_LENGTH)
    val createdAt = long("created_at")

    init {
        uniqueIndex(reporterId, listingId)
        uniqueIndex(reporterId, reportedUserId)
    }
}

/**
 * The chat of one buyer about one listing. The seller is not stored: it follows from the listing.
 */
object Conversations : IntIdTable("conversations") {
    val listingId = reference("listing_id", Listings)
    val buyerId = reference("buyer_id", Users).index()
    val createdAt = long("created_at")

    init {
        uniqueIndex(listingId, buyerId)
    }
}

/** A chat message. The id goes up with every message, so it also gives the order. */
object Messages : IntIdTable("messages") {
    val conversationId = reference("conversation_id", Conversations).index()
    val senderId = reference("sender_id", Users)

    // Not called "text": that is a word of SQL
    val messageText = varchar("message_text", MESSAGE_LENGTH)
    val sentAt = long("sent_at")
}

/**
 * Where someone is, while they share it in a chat. Only the last position: every update
 * overwrites it, and the row is removed when the sharing ends.
 */
object LiveLocations : IntIdTable("live_locations") {
    val conversationId = reference("conversation_id", Conversations)
    val userId = reference("user_id", Users)
    val latitude = double("latitude")
    val longitude = double("longitude")
    val updatedAt = long("updated_at")

    /** Set when the sharing starts and never moved. */
    val expiresAt = long("expires_at")

    init {
        uniqueIndex(conversationId, userId)
    }
}

/** Every table, for creating and dropping the schema. */
val allTables = arrayOf(Users, Districts, Vehicles, Cars, Motorcycles, Scooters, Listings, Reservations, ListingPhotos, Favorites,
    SavedSearches, Reviews, Reports,
    Conversations, Messages, LiveLocations)
