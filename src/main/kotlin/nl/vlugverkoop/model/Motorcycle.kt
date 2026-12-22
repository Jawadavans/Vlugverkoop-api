package nl.vlugverkoop.model

import java.time.Year

/**
 * A motorcycle listed for sale on VlugVerkoop.
 *
 * @property engineCc engine displacement in cubic centimetres.
 * @property powerKw engine power in kilowatts.
 * @property style the riding style, used for filtering.
 * @property licenseCategory the lowest licence needed to ride this motorcycle.
 */
class Motorcycle(
    id: Int,
    brand: String,
    model: String,
    year: Int,
    price: Double,
    mileage: Int,
    val engineCc: Int,
    val powerKw: Int,
    val style: MotorcycleStyle,
    val licenseCategory: LicenseCategory
) : Vehicle(id, brand, model, year, price, mileage), Validatable {

    override fun calculateListingFee(): Double = LISTING_FEE

    /** Motorcycles below 35 kW (the A2 limit) are worth a bit less. */
    override fun valueFactor(): Double = if (powerKw >= MIN_POWER_KW_FULL_VALUE) 1.0 else 0.9

    /**
     * Checks whether this motorcycle may be listed.
     * Returns a list of error messages; an empty list means the motorcycle is valid.
     */
    override fun validate(): List<String> {
        val errors = mutableListOf<String>()
        val currentYear = Year.now().value

        if (brand.isBlank()) {
            errors.add("brand is required")
        }
        if (model.isBlank()) {
            errors.add("model is required")
        }
        if (brand.length > MAX_NAME_LENGTH || model.length > MAX_NAME_LENGTH) {
            errors.add("brand and model must be at most $MAX_NAME_LENGTH characters")
        }
        if (price <= 0) {
            errors.add("price must be greater than 0")
        }
        if (mileage < 0) {
            errors.add("mileage cannot be negative")
        }
        if (year !in MIN_YEAR..currentYear) {
            errors.add("year must be between $MIN_YEAR and $currentYear")
        }
        if (engineCc !in MIN_ENGINE_CC..MAX_ENGINE_CC) {
            errors.add("engineCc must be between $MIN_ENGINE_CC and $MAX_ENGINE_CC")
        }
        if (powerKw !in MIN_POWER_KW..MAX_POWER_KW) {
            errors.add("powerKw must be between $MIN_POWER_KW and $MAX_POWER_KW")
        }
        if (licenseCategory != LicenseCategory.minimumFor(engineCc, powerKw)) {
            errors.add("licenseCategory $licenseCategory is not allowed for $engineCc cc and $powerKw kW")
        }
        return errors
    }

    companion object {
        private const val LISTING_FEE = 4.95
        private const val MIN_YEAR = 1950
        private const val MIN_ENGINE_CC = 50
        private const val MAX_ENGINE_CC = 2500
        private const val MIN_POWER_KW = 1
        private const val MAX_POWER_KW = 300
        private const val MIN_POWER_KW_FULL_VALUE = 35
    }
}