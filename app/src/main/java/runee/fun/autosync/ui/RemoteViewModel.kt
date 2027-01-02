package runee.`fun`.autosync.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import runee.`fun`.autosync.R
import runee.`fun`.autosync.SyncBebasApp
import runee.`fun`.autosync.data.db.DriveAccountEntity
import runee.`fun`.autosync.remote.MirrorAutoSync
import runee.`fun`.autosync.remote.MirrorProgress
import runee.`fun`.autosync.remote.RemoteFiles
import runee.`fun`.autosync.remote.deviceRoot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

internal data class DeviceTarget(val title: String, val driveEmail: String?)

internal data class DeviceBrowse(
    val target: DeviceTarget,
    val dir: File,
    val entries: List<File> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

internal data class HomeState(
    val busy: Boolean = false,
    val isConnectingDrive: Boolean = false,
    val driveAuthError: String? = null,
    val isOnline: Boolean = true,
    val snackbarMessage: String? = null,
    val device: DeviceBrowse? = null,
    /** Persentase mirror per path folder perangkat yang sedang berjalan. */
    val syncProgress: Map<String, Int> = emptyMap()
)

internal class RemoteViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SyncBebasApp
    private val repository = app.repository
    private val driveApi = app.driveApiClient
    private val files = RemoteFiles(app)

    val driveAccounts: StateFlow<List<DriveAccountEntity>> = repository.driveAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Path folder perangkat yang penjadwalan mingguannya aktif. */
    val weeklyFolderPaths: StateFlow<Set<String>> = repository.mirrorJobs
        .map { list ->
            list.filter { it.enabled && it.intervalHours == MirrorAutoSync.WEEKLY_INTERVAL_HOURS }
                .mapNotNull { Uri.parse(it.treeUri).path }.toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _uiState = MutableStateFlow(HomeState(isOnline = checkOnline(app)))
    val uiState: StateFlow<HomeState> = _uiState.asStateFlow()

    fun openDevice(target: DeviceTarget) = loadDevice(deviceRoot(), target)
    fun closeDevice() = _uiState.update { it.copy(device = null) }

    private fun loadDevice(dir: File, target: DeviceTarget) {
        _uiState.update { it.copy(device = DeviceBrowse(target, dir, loading = true)) }
        viewModelScope.launch {
            try {
                val entries = files.listDevice(dir)
                _uiState.update { s ->
                    s.device?.takeIf { it.dir == dir && it.target == target }?.let {
                        s.copy(device = it.copy(entries = entries, loading = false, error = null))
                    } ?: s
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { s ->
                    s.device?.takeIf { it.dir == dir && it.target == target }?.let {
                        s.copy(device = it.copy(entries = emptyList(), loading = false,
                            error = e.message ?: app.getString(R.string.folder_cannot_load)))
                    } ?: s
                }
            }
        }
    }

    /** Mirror folder perangkat ke Drive sekarang (lokal menimpa Drive 100%). */
    fun syncDeviceFolderNow(folder: File) {
        val email = _uiState.value.device?.target?.driveEmail ?: return
        viewModelScope.launch {
            if (_uiState.value.busy) return@launch
            _uiState.update { it.copy(busy = true, syncProgress = it.syncProgress + (folder.path to 0)) }
            try {
                val job = files.ensureDeviceJob(email, folder)
                showMessage(files.autoMirror(job) { progress: MirrorProgress ->
                    _uiState.update { it.copy(syncProgress = it.syncProgress + (folder.path to progress.percent)) }
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showMessage(e.message ?: app.getString(R.string.remote_op_failed))
            } finally {
                _uiState.update { it.copy(busy = false, syncProgress = it.syncProgress - folder.path) }
            }
        }
    }

    /** Ikon kalender per folder perangkat: nyalakan/matikan penjadwalan mingguan. */
    fun toggleDeviceWeekly(folder: File) {
        val email = _uiState.value.device?.target?.driveEmail ?: return
        val enabled = folder.path !in weeklyFolderPaths.value
        viewModelScope.launch {
            try {
                files.setDeviceWeekly(email, folder, enabled)
                showMessage(
                    app.getString(
                        if (enabled) R.string.weekly_schedule_on else R.string.weekly_schedule_off,
                        folder.name
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showMessage(e.message ?: app.getString(R.string.remote_op_failed))
            }
        }
    }

    fun refreshNetworkStatus() {
        _uiState.update { it.copy(isOnline = checkOnline(app)) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun onDriveConnectingStarted() {
        _uiState.update { it.copy(isConnectingDrive = true, driveAuthError = null) }
    }

    fun onDriveConnectingCancelled() {
        _uiState.update { it.copy(isConnectingDrive = false) }
    }

    fun onDriveAuthError(message: String) {
        _uiState.update { it.copy(isConnectingDrive = false, driveAuthError = message) }
    }

    fun onDriveAccessTokenReceived(accessToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isConnectingDrive = true, driveAuthError = null) }
            try {
                val info = driveApi.fetchUserInfo(accessToken)
                repository.addOrUpdateDriveAccount(info.email, info.displayName, accessToken)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(driveAuthError = e.localizedMessage ?: app.getString(R.string.drive_account_read_failed))
                }
            } finally {
                _uiState.update { it.copy(isConnectingDrive = false) }
            }
        }
    }

    fun removeDriveAccount(email: String) {
        viewModelScope.launch {
            repository.removeDriveAccount(email)
            closeDevice()
            _uiState.update { it.copy(snackbarMessage = app.getString(R.string.account_disconnected, email)) }
        }
    }

    private fun checkOnline(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }
}
