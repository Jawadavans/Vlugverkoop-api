package nl.vlugverkoop.app.ui.form

import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.location.GeoPoint
import nl.vlugverkoop.app.data.model.Car
import nl.vlugverkoop.app.data.model.CarInput
import nl.vlugverkoop.app.data.model.LicenseCategory
import nl.vlugverkoop.app.data.model.Listing
import nl.vlugverkoop.app.data.model.Motorcycle
import nl.vlugverkoop.app.data.model.MotorcycleInput
import nl.vlugverkoop.app.data.model.MotorcycleStyle
import nl.vlugverkoop.app.data.model.PlateCheck
import nl.vlugverkoop.app.data.model.Scooter
import nl.vlugverkoop.app.data.model.ScooterInput
import nl.vlugverkoop.app.data.model.VehicleInput
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.data.model.type
import nl.vlugverkoop.app.ui.common.asInput
import nl.vlugverkoop.app.ui.common.parseDecimal

/** The fields that can have something wrong with them. */
enum class Field { BRAND, MODEL, YEAR, PRICE, MILEAGE, DOORS, ENGINE_CC, POWER_KW, LOCATION }

private const val MIN_YEAR = 1950
private const val MAX_NAME = 50
private const val MAX_SCOOTER_PRICE = 25_000.0

/** What is typed in the form. Numbers stay text until they are checked. Plain Kotlin, so easy to test. */
data class ListingForm(
    val type: VehicleType = VehicleType.CAR,
    val brand: String = "",
    val model: String = "",
    val year: String = "",
    val price: String = "",
    val mileage: String = "",
    val doors: String = "",
    val engineCc: String = "",
    val powerKw: String = "",
    val style: MotorcycleStyle = MotorcycleStyle.NAKED,
    val maxSpeedKmh: Int = 25,
    /** The district picked by hand, or null. */
    val districtCode: String? = null,
    /** Where the phone is, when the seller chose to use that instead of picking a district. */
    val location: GeoPoint? = null
) {
    /** The lowest licence for this engine, as the server computes it; null while not filled in. */
    val license: LicenseCategory?
        get() {
            val cc = engineCc.toIntOrNull() ?: return null
            val kw = powerKw.toIntOrNull() ?: return null
            return licenseFor(cc, kw)
        }

    /**
     * What is wrong, per field. The same limits as the server, which checks again.
     *
     * @param locationRequired false when changing a listing: then the current place can stay.
     */
    fun errors(currentYear: Int, locationRequired: Boolean): Map<Field, Int> = buildMap {
        fun check(field: Field, ok: Boolean, message: Int) {
            if (!ok) put(field, message)
        }
        check(Field.BRAND, brand.isNotBlank() && brand.trim().length <= MAX_NAME, R.string.validation_name_field)
        check(Field.MODEL, model.isNotBlank() && model.trim().length <= MAX_NAME, R.string.validation_name_field)
        check(Field.YEAR, year.toIntOrNull() in MIN_YEAR..currentYear, R.string.validation_year)
        val amount = parseDecimal(price)
        check(Field.PRICE, amount != null && amount > 0, R.string.validation_price)
        if (type == VehicleType.SCOOTER && amount != null) {
            check(Field.PRICE, amount > 0 && amount <= MAX_SCOOTER_PRICE, R.string.validation_scooter_price)
        }
        check(Field.MILEAGE, (mileage.toIntOrNull() ?: -1) >= 0, R.string.validation_mileage)
        if (type == VehicleType.CAR) {
            check(Field.DOORS, doors.toIntOrNull() in 2..7, R.string.validation_doors)
        }
        if (type == VehicleType.MOTORCYCLE) {
            check(Field.ENGINE_CC, engineCc.toIntOrNull() in 50..2500, R.string.validation_engine)
            check(Field.POWER_KW, powerKw.toIntOrNull() in 1..300, R.string.validation_power)
        }
        check(
            Field.LOCATION,
            !locationRequired || districtCode != null || location != null,
            R.string.validation_district
        )
    }

    /** The vehicle to send. Only call this when [errors] is empty. */
    fun toVehicle(): VehicleInput {
        val year = year.toInt()
        val price = checkNotNull(parseDecimal(price))
        val mileage = mileage.toInt()
        return when (type) {
            VehicleType.CAR -> CarInput(brand.trim(), model.trim(), year, price, mileage, doors.toInt())
            VehicleType.MOTORCYCLE -> MotorcycleInput(
                brand.trim(), model.trim(), year, price, mileage,
                engineCc.toInt(), powerKw.toInt(), style, checkNotNull(license)
            )
            VehicleType.SCOOTER -> ScooterInput(brand.trim(), model.trim(), year, price, mileage, maxSpeedKmh)
        }
    }
}

/** A1 up to 125 cc and 11 kW, A2 up to 35 kW, above that A. */
fun licenseFor(engineCc: Int, powerKw: Int): LicenseCategory = when {
    engineCc <= 125 && powerKw <= 11 -> LicenseCategory.A1
    powerKw <= 35 -> LicenseCategory.A2
    else -> LicenseCategory.A
}

/** The form filled with an existing listing. */
fun Listing.toForm(): ListingForm {
    val base = ListingForm(
        type = vehicle.type,
        brand = vehicle.brand,
        model = vehicle.model,
        year = vehicle.year.toString(),
        price = price.asInput(),
        mileage = vehicle.mileage.toString()
    )
    return when (val vehicle = vehicle) {
        is Car -> base.copy(doors = vehicle.doors.toString())
        is Motorcycle -> base.copy(
            engineCc = vehicle.engineCc.toString(),
            powerKw = vehicle.powerKw.toString(),
            style = vehicle.style
        )
        is Scooter -> base.copy(maxSpeedKmh = vehicle.maxSpeedKmh)
    }
}

/** The form with what RDW knows filled in. What RDW does not know stays as it was typed. */
fun ListingForm.filledWith(found: PlateCheck): ListingForm {
    fun ListingForm.shared(brand: String, model: String, year: Int?) = copy(
        type = found.vehicleType,
        brand = brand.ifBlank { this.brand },
        model = model.ifBlank { this.model },
        year = year?.toString() ?: this.year
    )
    found.carForm?.let {
        return shared(it.brand, it.model, it.year).copy(doors = it.doors?.toString() ?: doors)
    }
    found.motorcycleForm?.let {
        return shared(it.brand, it.model, it.year).copy(
            engineCc = it.engineCc?.toString() ?: engineCc,
            powerKw = it.powerKw?.toString() ?: powerKw
        )
    }
    found.scooterForm?.let {
        return shared(it.brand, it.model, it.year).copy(maxSpeedKmh = it.maxSpeedKmh ?: maxSpeedKmh)
    }
    return copy(type = found.vehicleType)
}
