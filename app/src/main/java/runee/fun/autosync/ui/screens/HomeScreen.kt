package runee.`fun`.autosync.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import runee.`fun`.autosync.R
import runee.`fun`.autosync.data.db.DriveAccountEntity
import runee.`fun`.autosync.ui.HomeState
import runee.`fun`.autosync.ui.DeviceBrowse
import runee.`fun`.autosync.ui.DeviceTarget
import runee.`fun`.autosync.ui.RemoteViewModel
import runee.`fun`.autosync.ui.components.ProviderMarks
import java.io.File

@Composable
internal fun HomeScreen(
    modifier: Modifier,
    state: HomeState,
    driveAccounts: List<DriveAccountEntity>,
    weeklyFolderPaths: Set<String>,
    viewModel: RemoteViewModel,
    onConnectDrive: () -> Unit
) {
    var allFiles by remember { mutableStateOf(hasAllFilesAccess()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allFiles = hasAllFilesAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var disconnect by remember { mutableStateOf<Disconnect?>(null) }
    val driveAccount = driveAccounts.firstOrNull()

    LaunchedEffect(driveAccount?.email, allFiles) {
        if (driveAccount != null && (state.device == null || allFiles)) {
            viewModel.openDevice(DeviceTarget(driveAccount.email, driveAccount.email))
        }
    }

    Column(modifier.fillMaxSize()) {
        GuideWebCard()
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        if (!state.isOnline) {
            Text(
                stringResource(R.string.offline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        if (driveAccount == null) {
            DriveEmptyState(
                connecting = state.isConnectingDrive,
                error = state.driveAuthError,
                onConnectDrive = onConnectDrive,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                item(key = "drive_account") {
                    SourceRow(
                        title = driveAccount.email,
                        subtitle = driveAccount.displayName.takeIf { it.isNotBlank() && it != driveAccount.email },
                        leading = {
                            Icon(
                                imageVector = ProviderMarks.GoogleDrive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                    ) {
                        IconButton(onClick = {
                            disconnect = Disconnect(driveAccount.email) {
                                viewModel.removeDriveAccount(driveAccount.email)
                            }
                        }) {
                            Icon(
                                painterResource(R.drawable.ic_ph_link_break),
                                contentDescription = stringResource(R.string.disconnect_named, driveAccount.email)
                            )
                        }
                    }
                }
                state.driveAuthError?.let { message ->
                    item(key = "drive_error") { Text(message, color = MaterialTheme.colorScheme.error) }
                }
                state.device?.let { device ->
                    deviceSection(
                        device = device,
                        hasAccess = allFiles,
                        syncProgress = state.syncProgress,
                        weeklyFolderPaths = weeklyFolderPaths,
                        onSyncNow = viewModel::syncDeviceFolderNow,
                        onToggleWeekly = viewModel::toggleDeviceWeekly
                    )
                }
            }
        }
    }

    disconnect?.let { target ->
        AlertDialog(
            shape = RoundedCornerShape(24.dp),
            onDismissRequest = { disconnect = null },
            title = { Text(stringResource(R.string.disconnect_title)) },
            text = { Text(stringResource(R.string.disconnect_body, target.label)) },
            confirmButton = {
                TextButton(onClick = { disconnect = null; target.action() }) {
                    Text(stringResource(R.string.disconnect_action), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { disconnect = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

private data class Disconnect(val label: String, val action: () -> Unit)

@Composable
private fun DriveEmptyState(
    connecting: Boolean,
    error: String?,
    onConnectDrive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = ProviderMarks.GoogleDrive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.drive_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.drive_empty_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onConnectDrive,
            enabled = !connecting,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("connect_drive")
        ) {
            Text(
                if (connecting) stringResource(R.string.connecting)
                else stringResource(R.string.connect_drive)
            )
        }
    }
}

@Composable
private fun SourceRow(
    title: String,
    subtitle: String?,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

private fun LazyListScope.deviceSection(
    device: DeviceBrowse,
    hasAccess: Boolean,
    syncProgress: Map<String, Int>,
    weeklyFolderPaths: Set<String>,
    onSyncNow: (File) -> Unit,
    onToggleWeekly: (File) -> Unit
) {
    item(key = "device_path") {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 8.dp))
            Text(
                stringResource(R.string.location_fmt, device.dir.path),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    if (!hasAccess) {
        item(key = "device_access") {
            val context = LocalContext.current
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.need_all_files), color = MaterialTheme.colorScheme.error)
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("grant_all_files")
                ) {
                    Text(stringResource(R.string.grant_all_files))
                }
            }
        }
    }
    if (device.loading && device.error == null) {
        item(key = "device_loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
    }
    device.error?.let { message ->
        item(key = "device_error") { Text(message, color = MaterialTheme.colorScheme.error) }
    }
    val folders = device.entries.filter { it.isDirectory }
    if (!device.loading && device.error == null && folders.isEmpty()) {
        item(key = "device_empty") {
            Text(
                stringResource(R.string.device_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
    }
    items(folders, key = { it.path }) { folder ->
        val percent = syncProgress[folder.path]
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_ph_folder),
                    contentDescription = stringResource(R.string.kind_folder),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(folder.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (percent != null) stringResource(R.string.sync_progress_percent, percent)
                        else stringResource(R.string.mirror_to_drive),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (percent != null) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (percent != null) {
                Box(
                    Modifier.size(48.dp).testTag("folder_sync_progress"),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        stringResource(R.string.sync_percent_value, percent),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            val weekly = folder.path in weeklyFolderPaths
            IconButton(
                onClick = { onToggleWeekly(folder) },
                enabled = percent == null,
                modifier = Modifier.testTag("folder_weekly_schedule")
            ) {
                Icon(
                    painterResource(R.drawable.ic_calendar_weekly),
                    contentDescription = stringResource(
                        if (weekly) R.string.weekly_schedule_disable_named
                        else R.string.weekly_schedule_enable_named,
                        folder.name
                    ),
                    tint = if (weekly) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onSyncNow(folder) },
                enabled = percent == null,
                modifier = Modifier.testTag("folder_sync_now")
            ) {
                Icon(
                    painterResource(R.drawable.ic_ph_arrows_clockwise),
                    contentDescription = stringResource(R.string.sync_now_named, folder.name)
                )
            }
        }
    }
}

private fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
