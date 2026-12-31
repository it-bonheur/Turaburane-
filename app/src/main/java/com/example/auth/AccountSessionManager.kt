package com.example.auth

import android.content.Context
import android.util.Log
import com.example.data.SavedAccount
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Manages named FirebaseApp instances so multiple accounts can stay genuinely signed in
 * on the same device with real Firebase Auth sessions (zero stored passwords or custom tokens).
 * Switching between saved accounts is instant with no Google Sign-In prompt when the slot's
 * FirebaseAuth session is still active.
 */
object AccountSessionManager {
    private val ALL_SLOTS: List<String> = listOf(FirebaseApp.DEFAULT_APP_NAME) +
        (1..7).map { "acct_$it" }

    fun getOrInitApp(context: Context, slotName: String): FirebaseApp {
        val safeSlot = slotName.ifBlank { FirebaseApp.DEFAULT_APP_NAME }
        if (safeSlot == FirebaseApp.DEFAULT_APP_NAME) {
            return FirebaseApp.getInstance()
        }
        return try {
            FirebaseApp.getInstance(safeSlot)
        } catch (_: IllegalStateException) {
            val defaultOptions = FirebaseApp.getInstance().options
            FirebaseApp.initializeApp(context.applicationContext, defaultOptions, safeSlot)
        }
    }

    fun authForSlot(context: Context, slotName: String): FirebaseAuth {
        return FirebaseAuth.getInstance(getOrInitApp(context, slotName))
    }

    fun firestoreForSlot(context: Context, slotName: String, databaseId: String): FirebaseFirestore {
        return FirebaseFirestore.getInstance(getOrInitApp(context, slotName), databaseId)
    }

    fun currentUserForSlot(context: Context, slotName: String): FirebaseUser? {
        return try {
            authForSlot(context, slotName).currentUser
        } catch (e: Exception) {
            Log.w("AccountSession", "Failed to read slot $slotName: ${e.message}")
            null
        }
    }

    /**
     * Finds a live, already-authenticated FirebaseAuth session on this device matching [account].
     * Checks the account's recorded slot first, then scans all known slots so accounts stay
     * seamlessly switchable without prompting for Google Sign-In again.
     */
    fun findLiveSlotAndUser(
        context: Context,
        account: SavedAccount
    ): Pair<String, FirebaseUser>? {
        val preferredSlot = account.appSlot.ifBlank { FirebaseApp.DEFAULT_APP_NAME }
        val preferredUser = currentUserForSlot(context, preferredSlot)
        if (preferredUser != null && preferredUser.uid == account.uid) {
            return preferredSlot to preferredUser
        }
        for (slot in ALL_SLOTS) {
            if (slot == preferredSlot) continue
            val u = currentUserForSlot(context, slot)
            if (u != null && u.uid == account.uid) {
                return slot to u
            }
        }
        return null
    }

    /**
     * Resolves the best active session on app startup, preferring [preferredActiveUid] when its
     * saved slot still has a live Firebase session.
     */
    fun resolveStartupSession(
        context: Context,
        savedAccounts: List<SavedAccount>,
        preferredActiveUid: String
    ): Pair<String, FirebaseUser>? {
        if (preferredActiveUid.isNotBlank()) {
            val saved = savedAccounts.firstOrNull { it.uid == preferredActiveUid }
            if (saved != null) {
                val match = findLiveSlotAndUser(context, saved)
                if (match != null) return match
            } else {
                for (slot in ALL_SLOTS) {
                    val u = currentUserForSlot(context, slot)
                    if (u != null && u.uid == preferredActiveUid) {
                        return slot to u
                    }
                }
            }
        }
        val defaultUser = currentUserForSlot(context, FirebaseApp.DEFAULT_APP_NAME)
        if (defaultUser != null) return FirebaseApp.DEFAULT_APP_NAME to defaultUser
        for (slot in ALL_SLOTS) {
            if (slot == FirebaseApp.DEFAULT_APP_NAME) continue
            val u = currentUserForSlot(context, slot)
            if (u != null) return slot to u
        }
        return null
    }

    /**
     * Picks an unused slot for adding a new account without signing out any existing account.
     */
    fun allocateSlotForNewAccount(
        context: Context,
        savedAccounts: List<SavedAccount>
    ): String {
        val usedByLive = mutableSetOf<String>()
        for (slot in ALL_SLOTS) {
            if (currentUserForSlot(context, slot) != null) {
                usedByLive.add(slot)
            }
        }
        val freeSlot = ALL_SLOTS.firstOrNull { it !in usedByLive }
        if (freeSlot != null) return freeSlot

        // Fallback if all 8 slots are occupied: reuse the least-recently-used saved account's slot.
        val oldest = savedAccounts.minByOrNull { it.lastUsedEpochMs }
        return oldest?.appSlot?.ifBlank { "acct_7" } ?: "acct_7"
    }

    /**
     * Signs out only the given slot if it currently holds [expectedUid].
     */
    fun signOutSlotIfMatches(context: Context, slotName: String, expectedUid: String) {
        try {
            val auth = authForSlot(context, slotName)
            if (auth.currentUser?.uid == expectedUid) {
                auth.signOut()
            }
        } catch (e: Exception) {
            Log.w("AccountSession", "Failed to sign out slot $slotName: ${e.message}")
        }
    }
}
