package com.ironset.app.data.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.ironset.app.data.backup.BackupManager
import com.ironset.app.data.preferences.CloudCredentials
import com.ironset.app.data.preferences.SessionManager
import com.ironset.app.widget.IronSetTodayWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.time.Instant
import java.util.concurrent.atomic.AtomicBoolean

sealed interface CloudSyncStatus {
  data object NotConfigured : CloudSyncStatus
  data object SignedOut : CloudSyncStatus
  data object Syncing : CloudSyncStatus
  data class Synced(val lastSyncedAtMs: Long) : CloudSyncStatus
  data class OfflinePending(val message: String = "Offline · Auto-syncs when online") : CloudSyncStatus
  data class Error(val message: String) : CloudSyncStatus
}

class CloudSyncManager(
  private val appContext: Context,
  private val sessionManager: SessionManager,
  private val backupManager: BackupManager,
  private val supabaseClient: SupabaseClient,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val syncMutex = Mutex()
  private val networkMonitorStarted = AtomicBoolean(false)

  private val _syncStatus = MutableStateFlow<CloudSyncStatus>(
    if (CloudSyncConfig.isBuildConfigured) CloudSyncStatus.SignedOut else CloudSyncStatus.NotConfigured,
  )
  val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

  private var autoPushJob: Job? = null

  init {
    scope.launch {
      val creds = sessionManager.cloudCredentials.first()
      _syncStatus.value = when {
        !creds.isProjectConfigured -> CloudSyncStatus.NotConfigured
        !creds.isSignedIn -> CloudSyncStatus.SignedOut
        creds.pendingSync -> CloudSyncStatus.OfflinePending()
        creds.lastSyncedAtMs > 0L -> CloudSyncStatus.Synced(creds.lastSyncedAtMs)
        else -> CloudSyncStatus.SignedOut
      }
    }
  }

  fun isNetworkOnline(): Boolean {
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
  }

  /**
   * Registers a system NetworkCallback so any workout logged offline is automatically
   * uploaded silently the moment internet connectivity returns.
   */
  fun startNetworkMonitor() {
    if (!networkMonitorStarted.compareAndSet(false, true)) return
    val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
    runCatching {
      cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          scope.launch { flushPendingSyncIfOnline() }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
          val validated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
          if (validated) {
            scope.launch { flushPendingSyncIfOnline() }
          }
        }

        override fun onLost(network: Network) {
          scope.launch {
            val creds = sessionManager.cloudCredentials.first()
            if (creds.isSignedIn && creds.pendingSync && !isNetworkOnline()) {
              _syncStatus.value = CloudSyncStatus.OfflinePending()
            }
          }
        }
      })
    }
  }

  /**
   * Unified Play Store authentication & automatic account hydration.
   * Authenticates with Supabase BEFORE touching local Room tables so failed
   * credentials never leave orphan local records, then automatically fetches
   * and restores the user's cloud data (splits, weights, progress, habits).
   */
  suspend fun authenticateAndHydrate(
    email: String,
    password: String,
    isSignUp: Boolean,
    ensureLocalUser: suspend (resolvedEmail: String) -> Long,
  ): Result<Long> {
    val cleanUrl = CloudSyncConfig.DEFAULT_SUPABASE_URL
    val cleanKey = CloudSyncConfig.DEFAULT_SUPABASE_ANON_KEY
    if (!CloudSyncConfig.isValidConfig(cleanUrl, cleanKey)) {
      return Result.failure(IllegalStateException("Cloud sync is not configured in this build."))
    }

    sessionManager.saveCloudConfig(cleanUrl, cleanKey)
    _syncStatus.value = CloudSyncStatus.Syncing

    val authResult = if (isSignUp) {
      supabaseClient.signUp(cleanUrl, cleanKey, email, password)
    } else {
      supabaseClient.signIn(cleanUrl, cleanKey, email, password)
    }

    val auth = authResult.getOrElse { err ->
      _syncStatus.value = CloudSyncStatus.SignedOut
      return Result.failure(err)
    }

    val cloudUid = auth.user?.id.orEmpty()
    if (cloudUid.isBlank()) {
      _syncStatus.value = CloudSyncStatus.SignedOut
      return Result.failure(IllegalStateException("Account authentication did not return a user ID."))
    }

    val resolvedEmail = (auth.user?.email ?: email).trim().lowercase()
    val localUserId = ensureLocalUser(resolvedEmail)

    sessionManager.saveCloudSession(
      accessToken = auth.accessToken,
      refreshToken = auth.refreshToken,
      cloudUserId = cloudUid,
      email = resolvedEmail,
    )

    if (isSignUp) {
      sessionManager.markLocalPendingSync()
      val pushed = pushSnapshotInternal(localUserId, quiet = true)
      if (pushed.isFailure) {
        // Account creation succeeded; keep dirty flag so NetworkCallback auto-uploads shortly.
        _syncStatus.value = CloudSyncStatus.OfflinePending()
      }
      return Result.success(localUserId)
    }

    // Sign in: fetch the user's saved account data from cloud and restore automatically!
    val remoteRes = supabaseClient.fetchSnapshot(cleanUrl, cleanKey, auth.accessToken, cloudUid)
    val remote = remoteRes.getOrNull()
    if (remote != null) {
      val imported = backupManager.importUserJson(localUserId, remote.payloadJson)
      if (imported.isSuccess) {
        val syncedAt = maxOf(remote.updatedAtEpochMs, System.currentTimeMillis())
        sessionManager.clearPendingSync(syncedAt)
        _syncStatus.value = CloudSyncStatus.Synced(syncedAt)
        IronSetTodayWidgetProvider.requestUpdate(appContext)
        return Result.success(localUserId)
      }
    }

    // No cloud snapshot yet (first device sync) — upload starter/local split.
    sessionManager.markLocalPendingSync()
    if (pushSnapshotInternal(localUserId, quiet = true).isFailure) {
      _syncStatus.value = CloudSyncStatus.OfflinePending()
    }
    return Result.success(localUserId)
  }

  /**
   * Called after every local Room write. Persists the offline dirty flag immediately so
   * edits survive process death, then silently pushes to cloud once online.
   */
  fun markDirtyAndSchedulePush(localUserId: Long) {
    autoPushJob?.cancel()
    autoPushJob = scope.launch {
      sessionManager.markLocalPendingSync()
      val creds = sessionManager.cloudCredentials.first()
      if (!creds.isProjectConfigured) {
        _syncStatus.value = CloudSyncStatus.NotConfigured
        return@launch
      }
      if (!creds.isSignedIn || !creds.autoSyncEnabled) return@launch
      if (!isNetworkOnline()) {
        _syncStatus.value = CloudSyncStatus.OfflinePending()
        return@launch
      }
      delay(2_500L)
      pushSnapshotInternal(localUserId, quiet = true)
    }
  }

  /** Backward-compatible alias for markDirtyAndSchedulePush. */
  fun scheduleAutoPush(localUserId: Long) = markDirtyAndSchedulePush(localUserId)

  suspend fun flushPendingSyncIfOnline() {
    if (!isNetworkOnline()) return
    val localUserId = sessionManager.loggedInUserId.first() ?: return
    val creds = sessionManager.cloudCredentials.first()
    if (!creds.isSignedIn || !creds.autoSyncEnabled) return
    if (!creds.pendingSync) return
    pushSnapshotInternal(localUserId, quiet = true)
  }

  suspend fun flushBeforeSignOut(localUserId: Long) {
    val creds = sessionManager.cloudCredentials.first()
    if (!creds.isSignedIn || !creds.pendingSync || !isNetworkOnline()) return
    withTimeoutOrNull(4_000L) {
      pushSnapshotInternal(localUserId, quiet = true)
    }
  }

  suspend fun syncNow(localUserId: Long): Result<String> {
    val creds = sessionManager.cloudCredentials.first()
    if (!creds.isProjectConfigured) {
      return Result.failure(IllegalStateException("Saved locally on this device."))
    }
    if (!creds.isSignedIn) {
      return Result.failure(IllegalStateException("Sign in online once to enable cloud sync."))
    }
    if (!isNetworkOnline()) {
      _syncStatus.value = CloudSyncStatus.OfflinePending()
      return Result.success("Offline — saved locally, will auto-sync when online")
    }
    if (creds.pendingSync) {
      return pushSnapshotInternal(localUserId, quiet = false)
    }
    // Check if another device uploaded newer data before pushing
    _syncStatus.value = CloudSyncStatus.Syncing
    val fetched = executeWithRefresh(creds) { token ->
      supabaseClient.fetchSnapshot(creds.projectUrl, creds.anonKey, token, creds.cloudUserId)
    }
    val remote = fetched.getOrNull()
    if (remote != null && remote.updatedAtEpochMs > creds.lastSyncedAtMs + 2_000L) {
      val imported = backupManager.importUserJson(localUserId, remote.payloadJson)
      if (imported.isSuccess) {
        sessionManager.clearPendingSync(remote.updatedAtEpochMs)
        _syncStatus.value = CloudSyncStatus.Synced(remote.updatedAtEpochMs)
        IronSetTodayWidgetProvider.requestUpdate(appContext)
        return Result.success("Updated from cloud")
      }
    }
    return pushSnapshotInternal(localUserId, quiet = false)
  }

  suspend fun syncOnAppStart(localUserId: Long) {
    val creds = sessionManager.cloudCredentials.first()
    if (!creds.isProjectConfigured) {
      _syncStatus.value = CloudSyncStatus.NotConfigured
      return
    }
    if (!creds.isSignedIn || !creds.autoSyncEnabled) return

    if (!isNetworkOnline()) {
      _syncStatus.value = if (creds.pendingSync) {
        CloudSyncStatus.OfflinePending()
      } else if (creds.lastSyncedAtMs > 0L) {
        CloudSyncStatus.Synced(creds.lastSyncedAtMs)
      } else {
        CloudSyncStatus.OfflinePending("Offline · Local data ready")
      }
      return
    }

    // Never overwrite pending offline edits with older remote state — push local first!
    if (creds.pendingSync) {
      pushSnapshotInternal(localUserId, quiet = true)
      return
    }

    val fetched = executeWithRefresh(creds) { token ->
      supabaseClient.fetchSnapshot(creds.projectUrl, creds.anonKey, token, creds.cloudUserId)
    }

    fetched.fold(
      onSuccess = { remote ->
        if (remote == null) {
          pushSnapshotInternal(localUserId, quiet = true)
        } else if (remote.updatedAtEpochMs > creds.lastSyncedAtMs + 2_000L) {
          backupManager.importUserJson(localUserId, remote.payloadJson).onSuccess {
            sessionManager.clearPendingSync(remote.updatedAtEpochMs)
            _syncStatus.value = CloudSyncStatus.Synced(remote.updatedAtEpochMs)
            IronSetTodayWidgetProvider.requestUpdate(appContext)
          }
        } else {
          _syncStatus.value = CloudSyncStatus.Synced(maxOf(creds.lastSyncedAtMs, remote.updatedAtEpochMs))
        }
      },
      onFailure = { err ->
        updateErrorOrOfflineStatus(err)
      },
    )
  }

  suspend fun disconnect() {
    autoPushJob?.cancel()
    sessionManager.clearCloudSession()
    val creds = sessionManager.cloudCredentials.first()
    _syncStatus.value = if (creds.isProjectConfigured) CloudSyncStatus.SignedOut else CloudSyncStatus.NotConfigured
  }

  private suspend fun pushSnapshotInternal(localUserId: Long, quiet: Boolean = false): Result<String> =
    syncMutex.withLock {
      val creds = sessionManager.cloudCredentials.first()
      if (!creds.isSignedIn) {
        return Result.failure(IllegalStateException("Account not signed in to cloud."))
      }
      if (!isNetworkOnline()) {
        _syncStatus.value = CloudSyncStatus.OfflinePending()
        return Result.failure(IOException("Device is offline"))
      }
      if (!quiet) _syncStatus.value = CloudSyncStatus.Syncing

      val snapshotStartedAtMs = System.currentTimeMillis()
      val payloadJson = backupManager.exportUserJson(localUserId)
      val updatedAtIso = Instant.ofEpochMilli(snapshotStartedAtMs).toString()

      val res = executeWithRefresh(creds) { token ->
        supabaseClient.upsertSnapshot(
          baseUrl = creds.projectUrl,
          anonKey = creds.anonKey,
          accessToken = token,
          cloudUserId = creds.cloudUserId,
          payloadJson = payloadJson,
          updatedAtIso = updatedAtIso,
        )
      }

      return res.fold(
        onSuccess = {
          val latestCreds = sessionManager.cloudCredentials.first()
          if (latestCreds.localModifiedAtMs <= snapshotStartedAtMs) {
            sessionManager.clearPendingSync(snapshotStartedAtMs)
            _syncStatus.value = CloudSyncStatus.Synced(snapshotStartedAtMs)
          } else {
            // A newer offline edit arrived mid-upload; keep dirty flag and push again shortly.
            sessionManager.setLastSyncedAt(snapshotStartedAtMs)
            markDirtyAndSchedulePush(localUserId)
          }
          Result.success("Synced to cloud")
        },
        onFailure = { err ->
          updateErrorOrOfflineStatus(err)
          Result.failure(err)
        },
      )
    }

  private suspend fun <T> executeWithRefresh(
    creds: CloudCredentials,
    block: suspend (accessToken: String) -> Result<T>,
  ): Result<T> {
    val first = block(creds.accessToken)
    val ex = first.exceptionOrNull()
    if (first.isFailure && ex is SupabaseHttpException && ex.statusCode == 401 && creds.refreshToken.isNotBlank()) {
      val refreshed = supabaseClient.refreshSession(creds.projectUrl, creds.anonKey, creds.refreshToken)
      val newAuth = refreshed.getOrNull() ?: return first
      sessionManager.saveCloudSession(
        accessToken = newAuth.accessToken,
        refreshToken = newAuth.refreshToken.ifBlank { creds.refreshToken },
        cloudUserId = newAuth.user?.id?.ifBlank { creds.cloudUserId } ?: creds.cloudUserId,
        email = newAuth.user?.email ?: creds.email,
      )
      return block(newAuth.accessToken)
    }
    return first
  }

  private fun updateErrorOrOfflineStatus(err: Throwable) {
    _syncStatus.value = if (err is IOException || !isNetworkOnline()) {
      CloudSyncStatus.OfflinePending()
    } else {
      CloudSyncStatus.Error(err.message ?: "Sync paused")
    }
  }
}
