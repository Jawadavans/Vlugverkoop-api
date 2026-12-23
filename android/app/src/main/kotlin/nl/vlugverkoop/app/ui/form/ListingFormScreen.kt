package nl.vlugverkoop.app.ui.form

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.MotorcycleStyle
import nl.vlugverkoop.app.data.model.PriceIndication
import nl.vlugverkoop.app.data.model.VehicleType
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.ChoiceField
import nl.vlugverkoop.app.ui.common.FormField
import nl.vlugverkoop.app.ui.common.Loadable
import nl.vlugverkoop.app.ui.common.LoadableContent
import nl.vlugverkoop.app.ui.common.PriceIndicationCard
import nl.vlugverkoop.app.ui.common.ScreenScaffold
import nl.vlugverkoop.app.ui.common.label

@Composable
fun ListingFormScreen(
    state: ListingFormUiState,
    isNew: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onChange: (ListingForm) -> Unit,
    onSave: () -> Unit,
    onMessageShown: () -> Unit,
    onUseLocation: () -> Unit = {},
    onDone: (changePrice: Boolean) -> Unit = {},
    onRetryPrice: () -> Unit = {},
    onPlate: (String) -> Unit = {},
    onLookUpPlate: () -> Unit = {}
) {
    val placed = state.placed != null
    // Back after placing goes on to the listing, never to a form that could be saved again
    BackHandler(enabled = placed) { onDone(false) }
    ScreenScaffold(
        title = stringResource(if (isNew) R.string.form_new_title else R.string.form_edit_title),
        onBack = if (placed) ({ onDone(false) }) else onBack,
        message = state.message,
        onMessageShown = onMessageShown
    ) { modifier ->
        if (placed) {
            Placed(state.price, onRetryPrice, onDone, modifier)
            return@ScreenScaffold
        }
        LoadableContent(state.data, onRetry, modifier) { data ->
            val form = state.form
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // The type of an existing listing cannot change
                if (isNew) {
                    PlateLookup(state, onPlate, onLookUpPlate)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VehicleType.entries.forEach { type ->
                            FilterChip(
                                selected = form.type == type,
                                onClick = { onChange(form.copy(type = type)) },
                                label = { Text(stringResource(type.label)) }
                            )
                        }
                    }
                }

                FormField(form.brand, { onChange(form.copy(brand = it)) }, R.string.field_brand,
                    error = state.errors[Field.BRAND])
                FormField(form.model, { onChange(form.copy(model = it)) }, R.string.field_model,
                    error = state.errors[Field.MODEL])
                FormField(form.year, { onChange(form.copy(year = it)) }, R.string.field_year,
                    error = state.errors[Field.YEAR], keyboardType = KeyboardType.Number)
                FormField(form.price, { onChange(form.copy(price = it)) }, R.string.field_price,
                    error = state.errors[Field.PRICE], keyboardType = KeyboardType.Decimal)
                FormField(form.mileage, { onChange(form.copy(mileage = it)) }, R.string.field_mileage,
                    error = state.errors[Field.MILEAGE], keyboardType = KeyboardType.Number)

                TypeFields(form, state.errors, onChange)

                val chosen = data.districts.find { it.code == form.districtCode }
                val current = data.current?.district
                ChoiceField(
                    selectedText = when {
                        form.location != null -> stringResource(R.string.form_current_location)
                        chosen != null -> stringResource(R.string.listing_district, chosen.name, chosen.city)
                        current != null -> stringResource(R.string.form_keep_district, current.name, current.city)
                        else -> ""
                    },
                    options = data.districts,
                    optionText = { stringResource(R.string.listing_district, it.name, it.city) },
                    onSelect = { onChange(form.copy(districtCode = it.code, location = null)) },
                    label = R.string.field_district,
                    error = state.errors[Field.LOCATION]
                )
                OutlinedButton(onClick = onUseLocation, enabled = !state.locating) {
                    Text(
                        stringResource(
                            if (state.locating) R.string.distance_locating else R.string.action_my_location
                        )
                    )
                }
                Text(stringResource(R.string.form_privacy), style = MaterialTheme.typography.bodySmall)

                BusyButton(stringResource(R.string.action_save), state.busy, onSave)
            }
        }
    }
}

/** Optional: type a licence plate and let the server fill in what RDW knows. */
@Composable
private fun PlateLookup(state: ListingFormUiState, onPlate: (String) -> Unit, onLookUp: () -> Unit) {
    val keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Search)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FormField(
            state.plate, onPlate, R.string.field_plate, Modifier.weight(1f),
            keyboardOptions = keyboard,
            keyboardActions = KeyboardActions(onSearch = { onLookUp() })
        )
        OutlinedButton(onClick = onLookUp, enabled = !state.checkingPlate) {
            Text(stringResource(if (state.checkingPlate) R.string.plate_checking else R.string.action_look_up_plate))
        }
    }
    Text(
        stringResource(state.plateMessage ?: R.string.plate_hint),
        style = MaterialTheme.typography.bodySmall
    )
}

/** Shown right after placing a listing: what the server thinks of the price. */
@Composable
private fun Placed(
    price: Loadable<PriceIndication>,
    onRetryPrice: () -> Unit,
    onDone: (changePrice: Boolean) -> Unit,
    modifier: Modifier
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.form_placed), style = MaterialTheme.typography.headlineSmall)
        PriceIndicationCard(price, onRetryPrice)
        Button(onClick = { onDone(false) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.action_open_listing))
        }
        OutlinedButton(onClick = { onDone(true) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.action_change_price))
        }
    }
}

/** The fields that only one kind of vehicle has. */
@Composable
private fun TypeFields(form: ListingForm, errors: Map<Field, Int>, onChange: (ListingForm) -> Unit) {
    when (form.type) {
        VehicleType.CAR -> FormField(
            form.doors, { onChange(form.copy(doors = it)) }, R.string.field_doors,
            error = errors[Field.DOORS], keyboardType = KeyboardType.Number
        )

        VehicleType.MOTORCYCLE -> {
            FormField(form.engineCc, { onChange(form.copy(engineCc = it)) }, R.string.field_engine_cc,
                error = errors[Field.ENGINE_CC], keyboardType = KeyboardType.Number)
            FormField(form.powerKw, { onChange(form.copy(powerKw = it)) }, R.string.field_power_kw,
                error = errors[Field.POWER_KW], keyboardType = KeyboardType.Number)
            ChoiceField(
                selectedText = stringResource(form.style.label),
                options = MotorcycleStyle.entries,
                optionText = { stringResource(it.label) },
                onSelect = { onChange(form.copy(style = it)) },
                label = R.string.field_style
            )
            form.license?.let { Text(stringResource(R.string.license_required, it.name)) }
        }

        VehicleType.SCOOTER -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(25, 45).forEach { speed ->
                FilterChip(
                    selected = form.maxSpeedKmh == speed,
                    onClick = { onChange(form.copy(maxSpeedKmh = speed)) },
                    label = { Text(stringResource(R.string.speed_value, speed)) }
                )
            }
        }
    }
}
