package com.shaulakelo.mazemob.ads

import android.app.Activity
import android.content.Context
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Requests GDPR/EEA and US-state consent via Google's User Messaging Platform (UMP).
 * Message content is configured in AdMob → Privacy & messaging.
 */
object ConsentManager {

    fun isPrivacyOptionsRequired(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context)
            .privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun gatherConsent(activity: Activity, onComplete: () -> Unit) {
        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                if (consentInformation.isConsentFormAvailable) {
                    loadAndShowForm(activity, onComplete)
                } else {
                    onComplete()
                }
            },
            { onComplete() }
        )
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismiss: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { onDismiss() }
    }

    private fun loadAndShowForm(activity: Activity, onComplete: () -> Unit) {
        UserMessagingPlatform.loadConsentForm(
            activity,
            { form ->
                if (UserMessagingPlatform.getConsentInformation(activity).consentStatus
                    == ConsentInformation.ConsentStatus.REQUIRED
                ) {
                    form.show(activity) { onComplete() }
                } else {
                    onComplete()
                }
            },
            { onComplete() }
        )
    }
}
