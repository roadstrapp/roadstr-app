package app.roadstr.feature.home

import android.os.SystemClock
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.roadstr.R
import app.roadstr.feature.map.NativeMapPoint
import kotlinx.coroutines.delay

private const val FIRST_CHECK_MILLIS = 100L
private const val CHECK_INTERVAL_MILLIS = 500L

/**
 * A pending tap on “My location”. While [requestKey] is non-null this waits for a
 * live position, saying what is in the way: GPS off, no permission, or a fix
 * still being acquired. [onFixed] is called once, with the first position that
 * can be trusted; nothing but that or the cancel button ends the wait.
 */
@Composable
fun NativeMyLocationFlow(
    requestKey: Long?,
    gpsSnapshot: NativeShellGpsSnapshot,
    onRecheck: () -> Unit,
    onResolve: () -> Unit,
    onFixed: (requestKey: Long, point: NativeMapPoint) -> Unit,
    onCancel: () -> Unit,
) {
    val latestSnapshot by rememberUpdatedState(gpsSnapshot)
    val latestRecheck by rememberUpdatedState(onRecheck)
    val latestFixed by rememberUpdatedState(onFixed)
    var waitingFor by remember(requestKey) { mutableStateOf<NativeMyLocationReadiness?>(null) }
    LaunchedEffect(requestKey) {
        val key = requestKey ?: return@LaunchedEffect
        var pause = FIRST_CHECK_MILLIS
        while (true) {
            // The GPS switch can be flipped from the quick settings without
            // anything telling the feed, so it is asked on every round.
            latestRecheck()
            delay(pause)
            pause = CHECK_INTERVAL_MILLIS
            val snapshot = latestSnapshot
            val readiness = NativeMyLocationPolicy.readiness(snapshot, SystemClock.elapsedRealtime())
            if (readiness == NativeMyLocationReadiness.Ready) {
                waitingFor = null
                latestFixed(key, requireNotNull(snapshot.fix).point)
                return@LaunchedEffect
            }
            waitingFor = readiness
        }
    }
    if (requestKey == null) return
    when (waitingFor) {
        null, NativeMyLocationReadiness.Ready -> Unit
        NativeMyLocationReadiness.Fixing -> FixingDialog(onCancel)
        NativeMyLocationReadiness.GpsOff -> ActionDialog(
            title = stringResource(R.string.native_my_location_gps_off_title),
            message = stringResource(R.string.native_my_location_gps_off_message),
            action = stringResource(R.string.native_my_location_open_settings),
            onAction = onResolve,
            onCancel = onCancel,
        )
        NativeMyLocationReadiness.PermissionMissing -> ActionDialog(
            title = stringResource(R.string.native_my_location_permission_title),
            message = stringResource(R.string.native_my_location_permission_message),
            action = stringResource(R.string.native_my_location_allow),
            onAction = onResolve,
            onCancel = onCancel,
        )
    }
}

/**
 * Stays until the fix arrives: a tap outside or the back gesture does not close
 * it. The cancel button is the one way out where no fix will ever come, such as
 * indoors.
 */
@Composable
private fun FixingDialog(onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.native_route_my_location)) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.width(16.dp))
                Text(stringResource(R.string.native_my_location_fixing))
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.native_route_cancel)) }
        },
    )
}

@Composable
private fun ActionDialog(
    title: String,
    message: String,
    action: String,
    onAction: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onAction) { Text(action) } },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.native_route_cancel)) }
        },
    )
}
