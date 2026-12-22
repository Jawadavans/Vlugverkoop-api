package nl.vlugverkoop.app.ui.common

import androidx.annotation.StringRes
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.ListingStatus
import nl.vlugverkoop.app.data.model.MotorcycleStyle
import nl.vlugverkoop.app.data.model.PlateColor
import nl.vlugverkoop.app.data.model.VehicleType

/* The translated name of every value the server sends. A new value does not compile until it is here. */

@get:StringRes
val VehicleType.label: Int
    get() = when (this) {
        VehicleType.CAR -> R.string.type_car
        VehicleType.MOTORCYCLE -> R.string.type_motorcycle
        VehicleType.SCOOTER -> R.string.type_scooter
    }

@get:StringRes
val ListingStatus.label: Int
    get() = when (this) {
        ListingStatus.AVAILABLE -> R.string.status_available
        ListingStatus.RESERVED -> R.string.status_reserved
        ListingStatus.SOLD -> R.string.status_sold
        ListingStatus.WITHDRAWN -> R.string.status_withdrawn
    }

@get:StringRes
val MotorcycleStyle.label: Int
    get() = when (this) {
        MotorcycleStyle.NAKED -> R.string.style_naked
        MotorcycleStyle.TOURING -> R.string.style_touring
        MotorcycleStyle.SPORT -> R.string.style_sport
        MotorcycleStyle.ENDURO -> R.string.style_enduro
        MotorcycleStyle.CHOPPER -> R.string.style_chopper
    }

@get:StringRes
val PlateColor.label: Int
    get() = when (this) {
        PlateColor.BLUE -> R.string.plate_blue
        PlateColor.YELLOW -> R.string.plate_yellow
    }
