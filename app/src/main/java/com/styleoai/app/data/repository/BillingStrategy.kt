package com.styleoai.app.data.repository

/**
 * Google Play Store Billing compliance abstraction.
 *
 * Digital credits and subscriptions inside Google Play builds MUST comply with Google Play
 * Payments Policy:
 * - Global default: GOOGLE_PLAY_BILLING
 * - India User Choice Billing: permitted ONLY after Play Console enrollment, integrating
 *   Google's Alternative Billing APIs, displaying the required user-choice screen, and
 *   reporting Razorpay transactions within 24 hours.
 */
enum class BillingMode {
    GOOGLE_PLAY_BILLING,
    INDIA_USER_CHOICE_RAZORPAY,
    DEBUG_LOCAL_SANDBOX
}

data class BillingAvailability(
    val mode: BillingMode,
    val isLiveCheckoutEnabled: Boolean,
    val disclosureMessage: String
)

object BillingPolicyGuard {
    fun resolve(enableSandbox: Boolean, backendConfigured: Boolean): BillingAvailability {
        return when {
            enableSandbox && !backendConfigured -> BillingAvailability(
                mode = BillingMode.DEBUG_LOCAL_SANDBOX,
                isLiveCheckoutEnabled = true,
                disclosureMessage = "Debug sandbox checkout active — no real money is charged."
            )
            backendConfigured -> BillingAvailability(
                mode = BillingMode.INDIA_USER_CHOICE_RAZORPAY,
                isLiveCheckoutEnabled = false,
                disclosureMessage = "Live Razorpay billing requires Google Play Console enrollment (India User Choice Billing) or Google Play Billing Library integration before release."
            )
            else -> BillingAvailability(
                mode = BillingMode.GOOGLE_PLAY_BILLING,
                isLiveCheckoutEnabled = false,
                disclosureMessage = "Payments are disabled until the production backend and Play Billing / approved India User Choice Billing are configured."
            )
        }
    }
}
