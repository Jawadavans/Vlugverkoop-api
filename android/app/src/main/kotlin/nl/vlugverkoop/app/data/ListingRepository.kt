package nl.vlugverkoop.app.data

import io.ktor.client.plugins.timeout
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import nl.vlugverkoop.app.data.api.ApiClient
import nl.vlugverkoop.app.data.cache.ListingCache
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.DistrictChoice
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.ListingChange
import nl.vlugverkoop.app.data.model.ListingFilter
import nl.vlugverkoop.app.data.model.Motorcycle
import nl.vlugverkoop.app.data.model.NewListing
import nl.vlugverkoop.app.data.model.PlateCheck
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.data.model.Scooter
import nl.vlugverkoop.app.data.model.Vehicle

private const val UPLOAD_TIMEOUT_MILLIS = 60_000L

/** Listings: what the screens need. An interface, so tests can use their own. */
interface ListingRepository {
    suspend fun search(filter: ListingFilter): List<Listing>
    suspend fun get(id: Int): Listing
    suspend fun mine(): List<Listing>
    suspend fun districts(): List<DistrictChoice>
    suspend fun create(listing: NewListing): Listing
    suspend fun update(id: Int, change: ListingChange): Listing
    suspend fun delete(id: Int)
    suspend fun addPhoto(id: Int, jpeg: ByteArray): Listing
    suspend fun deletePhoto(id: Int, photoId: Int)

    /** What the server thinks of the asking price of a stored vehicle. */
    suspend fun priceIndication(vehicle: Vehicle): PriceIndication

    /** What RDW knows about this plate. */
    suspend fun checkPlate(plate: String): PlateCheck

    /** The public list as last seen, for when there is no connection. */
    suspend fun cached(): List<Listing> = emptyList()
}

class ApiListingRepository(private val api: ApiClient, private val cache: ListingCache) : ListingRepository {

    override suspend fun search(filter: ListingFilter): List<Listing> {
        val found = fetch(filter)
        // Only the whole list is kept: a filtered one would look like everything when offline
        if (filter == ListingFilter()) cache.save(found)
        return found
    }

    override suspend fun cached(): List<Listing> = cache.load()

    private suspend fun fetch(filter: ListingFilter): List<Listing> = api.call(HttpMethod.Get, "listings") {
        filter.search.trim().takeIf { it.isNotEmpty() }?.let { parameter("search", it) }
        filter.type?.let { parameter("type", it.name) }
        filter.minPrice?.let { parameter("minPrice", it) }
        filter.maxPrice?.let { parameter("maxPrice", it) }
        filter.origin?.let {
            parameter("latitude", it.latitude)
            parameter("longitude", it.longitude)
            filter.maxDistanceKm?.let { km -> parameter("maxDistanceKm", km) }
        }
    }

    override suspend fun get(id: Int): Listing = api.call(HttpMethod.Get, "listings/$id")

    override suspend fun mine(): List<Listing> = api.call(HttpMethod.Get, "me/listings")

    override suspend fun districts(): List<DistrictChoice> = api.call(HttpMethod.Get, "districts")

    override suspend fun create(listing: NewListing): Listing =
        api.call(HttpMethod.Post, "listings", listing)

    override suspend fun update(id: Int, change: ListingChange): Listing =
        api.call(HttpMethod.Put, "listings/$id", change)

    override suspend fun delete(id: Int) {
        api.send(HttpMethod.Delete, "listings/$id")
    }

    override suspend fun addPhoto(id: Int, jpeg: ByteArray): Listing =
        api.call(HttpMethod.Post, "listings/$id/photos") {
            contentType(ContentType.Image.JPEG)
            setBody(jpeg)
            // A photo takes longer than a few lines of text, also on a slow network
            timeout { requestTimeoutMillis = UPLOAD_TIMEOUT_MILLIS }
        }

    override suspend fun deletePhoto(id: Int, photoId: Int) {
        api.send(HttpMethod.Delete, "listings/$id/photos/$photoId")
    }

    // The server has one address per kind of vehicle, with the number of the vehicle
    override suspend fun priceIndication(vehicle: Vehicle): PriceIndication {
        val kind = when (vehicle) {
            is Car -> "cars"
            is Motorcycle -> "motorcycles"
            is Scooter -> "scooters"
        }
        return api.call(HttpMethod.Get, "$kind/${vehicle.id}/price-indication")
    }

    // The caller sends letters and digits only, so the plate is safe inside the address
    override suspend fun checkPlate(plate: String): PlateCheck = api.call(HttpMethod.Get, "plates/$plate")
}
