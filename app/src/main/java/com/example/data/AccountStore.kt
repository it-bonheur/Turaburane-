package com.example.data

import android.content.Context
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class SavedAccount(
    val uid: String,
    val email: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarData: String = "",
    val lastUsedEpochMs: Long = System.currentTimeMillis(),
    val appSlot: String = FirebaseApp.DEFAULT_APP_NAME
)

/**
 * Device-local registry of Google/Firebase accounts the user has signed into on Turaburane,
 * storing each account's display metadata and named FirebaseApp slot for instant switching
 * without ever storing passwords or raw OAuth secrets.
 */
class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("turaburane_accounts", Context.MODE_PRIVATE)

    private val _accounts = MutableStateFlow(load())
    val accounts: StateFlow<List<SavedAccount>> = _accounts.asStateFlow()

    private val _activeUid = MutableStateFlow(prefs.getString(KEY_ACTIVE_UID, "").orEmpty())
    val activeUid: StateFlow<String> = _activeUid.asStateFlow()

    private fun load(): List<SavedAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uid = obj.optString("uid").orEmpty()
                    if (uid.isBlank()) continue
                    add(
                        SavedAccount(
                            uid = uid,
                            email = obj.optString("email"),
                            username = obj.optString("username"),
                            displayName = obj.optString("displayName"),
                            avatarData = obj.optString("avatarData"),
                            lastUsedEpochMs = obj.optLong("lastUsedEpochMs", 0L),
                            appSlot = obj.optString("appSlot")
                                .ifBlank { FirebaseApp.DEFAULT_APP_NAME }
                        )
                    )
                }
            }.sortedByDescending { it.lastUsedEpochMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(list: List<SavedAccount>) {
        val sorted = list.sortedByDescending { it.lastUsedEpochMs }.take(MAX_ACCOUNTS)
        val arr = JSONArray()
        sorted.forEach { acc ->
            arr.put(
                JSONObject().apply {
                    put("uid", acc.uid)
                    put("email", acc.email)
                    put("username", acc.username)
                    put("displayName", acc.displayName)
                    put("avatarData", acc.avatarData)
                    put("lastUsedEpochMs", acc.lastUsedEpochMs)
                    put("appSlot", acc.appSlot.ifBlank { FirebaseApp.DEFAULT_APP_NAME })
                }
            )
        }
        prefs.edit().putString(KEY_ACCOUNTS, arr.toString()).apply()
        _accounts.value = sorted
    }

    fun upsert(account: SavedAccount, explicitSlot: String? = null) {
        if (account.uid.isBlank()) return
        val existing = _accounts.value.firstOrNull { it.uid == account.uid }
        val resolvedSlot = explicitSlot?.takeIf { it.isNotBlank() }
            ?: existing?.appSlot?.takeIf { it.isNotBlank() }
            ?: account.appSlot.ifBlank { FirebaseApp.DEFAULT_APP_NAME }
        val merged = SavedAccount(
            uid = account.uid,
            email = account.email.ifBlank { existing?.email.orEmpty() },
            username = account.username.ifBlank { existing?.username.orEmpty() },
            displayName = account.displayName.ifBlank { existing?.displayName.orEmpty() },
            avatarData = account.avatarData.ifBlank { existing?.avatarData.orEmpty() },
            lastUsedEpochMs = System.currentTimeMillis(),
            appSlot = resolvedSlot
        )
        val next = _accounts.value.filterNot { it.uid == account.uid } + merged
        persist(next)
    }

    fun setActiveUid(uid: String) {
        prefs.edit().putString(KEY_ACTIVE_UID, uid).apply()
        _activeUid.value = uid
    }

    fun remove(uid: String) {
        persist(_accounts.value.filterNot { it.uid == uid })
        if (_activeUid.value == uid) {
            setActiveUid("")
        }
    }

    companion object {
        private const val KEY_ACCOUNTS = "saved_accounts_json"
        private const val KEY_ACTIVE_UID = "active_account_uid"
        private const val MAX_ACCOUNTS = 8
    }
}
