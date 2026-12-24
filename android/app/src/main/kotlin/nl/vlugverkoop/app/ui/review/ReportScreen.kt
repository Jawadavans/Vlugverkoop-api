package nl.vlugverkoop.app.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.data.model.ReportReason
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.MessageWithButton
import nl.vlugverkoop.app.ui.common.ScreenScaffold

/** Report a listing or a user: pick a reason, say more if you want. */
@Composable
fun ReportScreen(
    state: ReportUiState,
    isListing: Boolean,
    onBack: () -> Unit,
    onReason: (ReportReason) -> Unit,
    onDetails: (String) -> Unit,
    onSend: () -> Unit
) {
    ScreenScaffold(
        title = stringResource(if (isListing) R.string.action_report_listing else R.string.action_report_user),
        onBack = onBack
    ) { modifier ->
        if (state.sent) {
            MessageWithButton(
                message = stringResource(R.string.report_thanks),
                button = stringResource(R.string.action_back),
                onClick = onBack,
                modifier = modifier
            )
            return@ScreenScaffold
        }
        Column(
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReportReason.entries.forEach { reason ->
                // The whole row can be tapped, not only the small circle
                Row(
                    Modifier.fillMaxWidth().selectable(
                        selected = state.reason == reason,
                        onClick = { onReason(reason) },
                        role = Role.RadioButton
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(selected = state.reason == reason, onClick = null)
                    Text(stringResource(reason.label), Modifier.padding(vertical = 12.dp))
                }
            }
            OutlinedTextField(
                value = state.details,
                onValueChange = onDetails,
                label = { Text(stringResource(R.string.report_details)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            state.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            BusyButton(stringResource(R.string.action_send_report), state.busy, onSend)
        }
    }
}

private val ReportReason.label: Int
    get() = when (this) {
        ReportReason.SPAM -> R.string.reason_spam
        ReportReason.FRAUD -> R.string.reason_fraud
        ReportReason.OFFENSIVE -> R.string.reason_offensive
        ReportReason.OTHER -> R.string.reason_other
    }
