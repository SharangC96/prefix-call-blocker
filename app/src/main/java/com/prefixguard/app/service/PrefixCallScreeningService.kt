package com.prefixguard.app.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.prefixguard.app.PrefixGuardApp
import com.prefixguard.app.data.db.BlockAction
import com.prefixguard.app.domain.AndroidContactChecker
import com.prefixguard.app.domain.CallDecisionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Screens incoming calls before the phone rings.
 *
 * For REJECT rules, responds with:
 * - disallowCall = true
 * - rejectCall   = true
 * - skipCallLog  = false  -> Android logs the call in the system Call Log as BLOCKED_TYPE
 * - skipNotification = user preference (default true)
 */
class PrefixCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        // Never screen outgoing calls
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondAllow(callDetails)
            return
        }

        val app = application as PrefixGuardApp
        val rawNumber = callDetails.handle?.schemeSpecificPart
        val contactChecker = AndroidContactChecker(this)

        serviceScope.launch {
            // Stay safely within Android's 5-second CallScreeningService timeout.
            val response = withTimeoutOrNull(SCREENING_TIMEOUT_MS) {
                try {
                    val settings = app.repository.settings.getSnapshot()
                    val allowList = app.repository.getAllowList()
                    val rules = app.repository.getEnabledRules()

                    val decision = app.decisionEngine.evaluate(
                        rawNumber = rawNumber,
                        protectionEnabled = settings.protectionEnabled,
                        alwaysAllowContacts = settings.alwaysAllowContacts,
                        defaultCountryCode = settings.defaultCountryCode,
                        allowList = allowList,
                        rules = rules,
                        contactChecker = contactChecker
                    )

                    when (decision) {
                        is CallDecisionEngine.Decision.Allow -> allowResponse()
                        is CallDecisionEngine.Decision.Block -> {
                            // Persist snapshot before respondToCall so the service isn't torn down mid-write.
                            withTimeoutOrNull(LOG_WRITE_TIMEOUT_MS) {
                                runCatching {
                                    app.repository.recordBlockedCall(
                                        rawNumber = rawNumber.orEmpty(),
                                        normalizedNumber = decision.normalized.nationalDigits
                                            .ifEmpty { decision.normalized.allDigits },
                                        rule = decision.rule
                                    )
                                }
                            }

                            if (settings.postLocalNotification) {
                                BlockedNotificationHelper.showBlockedNotification(
                                    context = this@PrefixCallScreeningService,
                                    displayNumber = rawNumber?.takeIf { it.isNotBlank() }
                                        ?: decision.normalized.nationalDigits,
                                    rule = decision.rule
                                )
                            }

                            when (decision.rule.action) {
                                BlockAction.REJECT -> CallResponse.Builder()
                                    .setDisallowCall(true)
                                    .setRejectCall(true)
                                    .setSkipCallLog(false) // Keep in overall Call Log with "Blocked" status
                                    .setSkipNotification(settings.skipSystemNotification)
                                    .build()

                                BlockAction.SILENCE -> CallResponse.Builder()
                                    .setDisallowCall(false)
                                    .setSilenceCall(true)
                                    .build()
                            }
                        }
                    }
                } catch (_: Throwable) {
                    // Fail-open on any unexpected error so legitimate calls still ring.
                    allowResponse()
                }
            } ?: allowResponse()

            respondToCall(callDetails, response)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun respondAllow(callDetails: Call.Details) {
        respondToCall(callDetails, allowResponse())
    }

    private fun allowResponse(): CallResponse = CallResponse.Builder()
        .setDisallowCall(false)
        .setRejectCall(false)
        .setSkipCallLog(false)
        .setSkipNotification(false)
        .build()

    companion object {
        private const val SCREENING_TIMEOUT_MS = 4_000L
        private const val LOG_WRITE_TIMEOUT_MS = 800L
    }
}
