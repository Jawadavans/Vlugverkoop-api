package nl.vlugverkoop.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import nl.vlugverkoop.app.ui.common.MessageWithButton

/**
 * Debug build: the server runs on your own computer. From Android 17 the app may only reach it
 * after the user says yes to "local network". Without the permission every request would just
 * time out, so this asks first and explains when it is refused.
 */
@Composable
fun LocalServerAccess(content: @Composable () -> Unit) {
    if (Build.VERSION.SDK_INT < 37) {
        content()
        return
    }
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var refused by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        refused = !it
    }
    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
    when {
        granted -> content()
        refused -> MessageWithButton(
            message = stringResource(R.string.local_network_needed),
            button = stringResource(R.string.action_allow),
            onClick = { launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }
        )
    }
}
