package nl.vlugverkoop.database

import org.jetbrains.exposed.v1.jdbc.batchInsert

/*
 * Districts of Breda, Tilburg (a selection) and 's-Hertogenbosch with their centres.
 * Source: CBS and Kadaster, retrieved through the PDOK Locatieserver in December 2026.
 */

private class District(val code: String, val name: String, val city: String, val latitude: Double, val longitude: Double)

private val districts = listOf(
    District("WK075800", "Breda centrum", "Breda", 51.58857633, 4.77687551),
    District("WK075801", "Breda noord", "Breda", 51.60964005, 4.78189196),
    District("WK075802", "Breda oost", "Breda", 51.58668407, 4.81180817),
    District("WK075803", "Breda zuid-oost", "Breda", 51.55125468, 4.77102531),
    District("WK075804", "Breda zuid", "Breda", 51.57106875, 4.76436478),
    District("WK075805", "Breda west", "Breda", 51.56305086, 4.72713465),
    District("WK075806", "Breda noord-west", "Breda", 51.6210034, 4.73785535),
    District("WK075807", "Bavel", "Breda", 51.56639101, 4.83847024),
    District("WK075808", "Ulvenhout", "Breda", 51.54584788, 4.79964462),
    District("WK075809", "Prinsenbeek", "Breda", 51.61166426, 4.69313308),
    District("WK075810", "Teteringen", "Breda", 51.616624, 4.8126585),
    District("WK085510", "Binnenstad", "Tilburg", 51.55586309, 5.0844339),
    District("WK085515", "Broekhoven", "Tilburg", 51.54682982, 5.09051869),
    District("WK085537", "De Reit", "Tilburg", 51.5609095, 5.05193143),
    District("WK085543", "Heikant", "Tilburg", 51.5850879, 5.08590743),
    District("WK085566", "Berkel-Enschot", "Tilburg", 51.57683695, 5.1388669),
    District("WK079601", "Binnenstad", "'s-Hertogenbosch", 51.68776491, 5.30142932),
    District("WK079602", "Zuidoost", "'s-Hertogenbosch", 51.68109814, 5.33268448),
    District("WK079603", "Graafsepoort", "'s-Hertogenbosch", 51.69864591, 5.33596387),
    District("WK079604", "Muntel / Vliert", "'s-Hertogenbosch", 51.6972199, 5.31017662),
    District("WK079605", "Rosmalen-Zuid", "'s-Hertogenbosch", 51.70920578, 5.38916421),
    District("WK079606", "Rosmalen-Noord", "'s-Hertogenbosch", 51.73665953, 5.38570824),
    District("WK079607", "De Groote Wielen", "'s-Hertogenbosch", 51.73276206, 5.35414629),
    District("WK079608", "Empel", "'s-Hertogenbosch", 51.73982256, 5.33268018),
    District("WK079609", "Noord", "'s-Hertogenbosch", 51.71131312, 5.31753964),
    District("WK079610", "Maaspoort", "'s-Hertogenbosch", 51.72876687, 5.29575764),
    District("WK079611", "West", "'s-Hertogenbosch", 51.69689847, 5.27127498),
    District("WK079612", "Engelen", "'s-Hertogenbosch", 51.7237975, 5.24845765),
    District("WK079613", "Nuland", "'s-Hertogenbosch", 51.73796864, 5.4313),
    District("WK079614", "Vinkel", "'s-Hertogenbosch", 51.70839356, 5.45827842)
)

/** Must run inside a transaction. */
fun insertDistricts() {
    Districts.batchInsert(districts) { district ->
        this[Districts.code] = district.code
        this[Districts.name] = district.name
        this[Districts.city] = district.city
        this[Districts.centerLatitude] = district.latitude
        this[Districts.centerLongitude] = district.longitude
    }
}
