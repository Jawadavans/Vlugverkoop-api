package nl.vlugverkoop.location

import nl.vlugverkoop.model.DistrictNotFoundException
import nl.vlugverkoop.model.Location
import nl.vlugverkoop.model.UnknownDistrictException
import nl.vlugverkoop.pdok.PdokClient
import nl.vlugverkoop.repository.DistrictRepository

/**
 * Turns what the seller sends (a district code, or coordinates) into the location of a listing.
 *
 * Call this before the database transaction: PDOK can take a few seconds, and a transaction
 * that waits for the internet keeps rows locked all that time.
 */
class LocationResolver(private val districts: DistrictRepository, private val pdok: PdokClient) {

    /**
     * @return null when nothing about the location was sent.
     * @throws UnknownDistrictException when the district code does not exist.
     * @throws DistrictNotFoundException when PDOK has no answer for the coordinates.
     */
    suspend fun resolve(districtCode: String?, latitude: Double?, longitude: Double?): Location? {
        // A place picked by hand: no coordinates, and PDOK is not needed
        if (districtCode != null) {
            val district = districts.find(districtCode) ?: throw UnknownDistrictException()
            return Location(district, latitude = null, longitude = null)
        }
        if (latitude == null || longitude == null) {
            return null
        }

        val code = pdok.findDistrictCode(latitude, longitude) ?: throw DistrictNotFoundException()
        // Only ask PDOK for the details of a district we do not have yet
        val district = districts.find(code) ?: pdok.findDistrict(code) ?: throw DistrictNotFoundException()
        return Location(district, latitude, longitude)
    }
}
