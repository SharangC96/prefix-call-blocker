package com.prefixguard.app.domain

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/**
 * Result of checking whether an incoming number belongs to a saved contact.
 */
sealed interface ContactLookupResult {
    data object IsSavedContact : ContactLookupResult
    data object NotSaved : ContactLookupResult
    data object PermissionMissing : ContactLookupResult
    data class Error(val cause: Throwable) : ContactLookupResult
}

fun interface ContactChecker {
    fun check(normalized: PhoneNumberNormalizer.NormalizedNumber): ContactLookupResult
}

/**
 * Android implementation backed by [ContactsContract.PhoneLookup], which natively
 * handles country codes, trunk prefixes, spaces, and formatting variations.
 */
class AndroidContactChecker(private val context: Context) : ContactChecker {

    override fun check(normalized: PhoneNumberNormalizer.NormalizedNumber): ContactLookupResult {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            return ContactLookupResult.PermissionMissing
        }

        val candidates = buildList {
            if (normalized.raw.isNotBlank()) add(normalized.raw)
            normalized.matchCandidates().forEach { candidate ->
                if (candidate !in this) add(candidate)
            }
        }

        return try {
            for (candidate in candidates) {
                val uri = Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(candidate)
                )
                context.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.PhoneLookup._ID),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        return ContactLookupResult.IsSavedContact
                    }
                }
            }
            ContactLookupResult.NotSaved
        } catch (t: Throwable) {
            ContactLookupResult.Error(t)
        }
    }
}
