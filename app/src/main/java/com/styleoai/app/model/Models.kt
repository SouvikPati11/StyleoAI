package com.styleoai.app.model

enum class UserRole { USER, ADMIN }

enum class GenerationType(val label: String) {
    TEXT_TO_IMAGE("Text-to-Image"),
    IMAGE_TO_IMAGE("Image-to-Image"),
    BOTH("Both")
}

enum class JobStatus(val label: String) {
    QUEUED("Queued"),
    PROCESSING("Processing"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class TemplateStatus(val label: String) {
    DRAFT("Draft"),
    PUBLISHED("Published"),
    UNPUBLISHED("Unpublished")
}

enum class CreditTxType(val label: String) {
    RESERVE("Reserved"),
    DEDUCT("Used"),
    RELEASE("Released"),
    REFUND("Refund"),
    TRIAL_GRANT("Trial Grant"),
    SUBSCRIPTION_GRANT("Plan Grant"),
    PACKAGE_PURCHASE("Pack Purchase"),
    ADMIN_ADJUST("Admin Adjust"),
    BONUS("Bonus")
}

enum class SubscriptionStatus(val label: String) {
    NONE("No Plan"),
    PENDING_AUTH("Pending Auth"),
    TRIALING("Free Trial"),
    ACTIVE("Active"),
    CANCELLED("Cancelled"),
    EXPIRED("Expired")
}

enum class PaymentStatus(val label: String) {
    SUCCESS("Success"),
    PENDING("Pending"),
    FAILED("Failed"),
    REFUNDED("Refunded")
}

enum class PaymentKind(val label: String) {
    SUBSCRIPTION("Subscription"),
    TRIAL_AUTH("Trial AutoPay Auth"),
    CREDIT_PACKAGE("Credit Package")
}

enum class AspectRatioOption(val code: String, val label: String) {
    PORTRAIT_3_4("3:4", "Portrait 3:4"),
    SQUARE_1_1("1:1", "Square 1:1"),
    LANDSCAPE_16_9("16:9", "Wide 16:9"),
    STORY_9_16("9:16", "Story 9:16")
}

enum class OutputResolution(val code: String, val label: String, val multiplier: Int) {
    HD_1K("1K", "1K Standard", 1),
    UHD_2K("2K", "2K Crisp", 2),
    PRO_4K("4K", "4K Studio", 3)
}

enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

enum class DateRangeFilter(val label: String, val days: Int?) {
    TODAY("Today", 1),
    YESTERDAY("Yesterday", 2),
    LAST_7("7 Days", 7),
    LAST_30("30 Days", 30),
    LAST_90("90 Days", 90),
    CUSTOM("Custom", null),
    ALL("All Time", null)
}

data class UserProfile(
    val uid: String,
    val email: String,
    val photoUrl: String?,
    val displayName: String,
    val role: UserRole,
    val notificationsEnabled: Boolean,
    val trialEligible: Boolean,
    val active: Boolean,
    val createdAt: Long,
    val lastActiveAt: Long
) {
    val accountLabel: String
        get() = email.ifBlank { displayName }
}

data class WalletSummary(
    val userId: String,
    val paidCredits: Int,
    val bonusCredits: Int,
    val trialCredits: Int,
    val reservedCredits: Int,
    val updatedAt: Long
) {
    val availableCredits: Int get() = (paidCredits + bonusCredits + trialCredits).coerceAtLeast(0)
    val totalBalance: Int get() = availableCredits + reservedCredits
}

data class CreditTransaction(
    val id: String,
    val userId: String,
    val type: CreditTxType,
    val amount: Int,
    val previousBalance: Int,
    val newBalance: Int,
    val referenceId: String,
    val note: String,
    val status: String,
    val timestamp: Long
)

data class StyleTemplate(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val previewImageUri: String,
    val referenceImageUri: String?,
    val generationType: GenerationType,
    val prompt: String,
    val negativePrompt: String,
    val modelId: String,
    val creditCost: Int,
    val aspectRatio: String,
    val resolution: String,
    val trending: Boolean,
    val status: TemplateStatus,
    val sortOrder: Int,
    val version: Int,
    val usageCount: Int,
    val createdAt: Long,
    val updatedAt: Long
)

data class TemplateCategory(
    val id: String,
    val name: String,
    val slug: String,
    val description: String = "",
    val sortOrder: Int = 10,
    val active: Boolean = true,
    val templateCount: Int = 0,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

enum class TestPaymentOutcome(val label: String) {
    SUCCESS("Simulate Success"),
    FAILURE("Simulate Failure"),
    CANCELLED("Cancel Payment")
}

data class TestPaymentOrder(
    val orderId: String,
    val packageId: String,
    val packageName: String,
    val amountInr: Double,
    val amountPaise: Long,
    val currency: String,
    val keyId: String,
    val credits: Int,
    val bonusCredits: Int,
    val isBackendBacked: Boolean
)

data class TestPaymentResult(
    val orderId: String,
    val paymentId: String?,
    val outcome: TestPaymentOutcome,
    val statusMessage: String,
    val serverVerified: Boolean,
    val creditsAdded: Int = 0
)

data class TemplateVersionRecord(
    val id: String,
    val templateId: String,
    val version: Int,
    val prompt: String,
    val negativePrompt: String,
    val modelId: String,
    val creditCost: Int,
    val aspectRatio: String,
    val resolution: String,
    val savedAt: Long,
    val savedBy: String
)

data class AiModelConfig(
    val id: String,
    val providerName: String,
    val adapterKey: String,
    val displayName: String,
    val tier: String,
    val enabled: Boolean,
    val supportsT2i: Boolean,
    val supportsI2i: Boolean,
    val defaultForT2i: Boolean,
    val defaultForI2i: Boolean,
    val fallbackModelId: String?,
    val creditCost: Int,
    val estimatedCostPerGenInr: Double,
    val supportedRatios: String,
    val supportedResolutions: String,
    val healthStatus: String,
    val totalCalls: Int,
    val failedCalls: Int
)

data class GenerationJob(
    val id: String,
    val userId: String,
    val templateId: String?,
    val templateName: String,
    val templateVersion: Int,
    val generationType: GenerationType,
    val prompt: String,
    val userInstruction: String,
    val inputImageUri: String?,
    val outputImageUri: String?,
    val modelId: String,
    val aspectRatio: String,
    val resolution: String,
    val creditCost: Int,
    val estimatedApiCostInr: Double,
    val isEstimatedCost: Boolean,
    val isPreviewPlaceholder: Boolean,
    val status: JobStatus,
    val errorMessage: String?,
    val createdAt: Long,
    val completedAt: Long?
)

data class SubscriptionPlan(
    val id: String,
    val name: String,
    val priceInr: Double,
    val billingFrequency: String,
    val trialDurationDays: Int,
    val trialCredits: Int,
    val monthlyCredits: Int,
    val authAmountInr: Double,
    val autoPayEnabled: Boolean,
    val available: Boolean,
    val features: String
)

data class UserSubscription(
    val id: String,
    val userId: String,
    val planId: String,
    val planName: String,
    val priceInr: Double,
    val billingFrequency: String,
    val status: SubscriptionStatus,
    val autoPayStatus: String,
    val mandateReference: String,
    val trialEndsAt: Long?,
    val nextBillingAt: Long?,
    val startedAt: Long,
    val cancelledAt: Long?
)

data class PaymentRecord(
    val id: String,
    val userId: String,
    val kind: PaymentKind,
    val referenceId: String,
    val description: String,
    val amountInr: Double,
    val feeInr: Double,
    val status: PaymentStatus,
    val providerRef: String,
    val idempotencyKey: String,
    val timestamp: Long
)

data class RefundRecord(
    val id: String,
    val paymentId: String,
    val userId: String,
    val amountInr: Double,
    val reason: String,
    val status: String,
    val processedBy: String,
    val timestamp: Long
)

data class CreditPackage(
    val id: String,
    val name: String,
    val credits: Int,
    val bonusCredits: Int,
    val priceInr: Double,
    val popular: Boolean,
    val available: Boolean
)

data class AppNotification(
    val id: String,
    val userId: String?,
    val title: String,
    val body: String,
    val category: String,
    val read: Boolean,
    val timestamp: Long
)

data class AppSettings(
    val maintenanceMode: Boolean,
    val allowUserModelSelection: Boolean,
    val freeTrialEnabled: Boolean,
    val defaultTrialPlanId: String,
    val rateLimitPerMinute: Int,
    val announcementBanner: String,
    val supportEmail: String,
    val minimumAppVersion: String
)

data class AdminAuditLog(
    val id: String,
    val adminUid: String,
    val action: String,
    val targetCollection: String,
    val targetId: String,
    val previousValue: String,
    val newValue: String,
    val timestamp: Long
)

data class AnalyticsSnapshot(
    val totalUsers: Int,
    val newUsersInRange: Int,
    val activeUsers: Int,
    val trialUsers: Int,
    val paidSubscribers: Int,
    val autoPayAuthorizations: Int,
    val upcomingRenewals: Int,
    val cancelledSubscriptions: Int,
    val expiredSubscriptions: Int,
    val trialToPaidRate: Double,
    val totalGenerations: Int,
    val successfulGenerations: Int,
    val failedGenerations: Int,
    val pendingJobs: Int,
    val t2iCount: Int,
    val i2iCount: Int,
    val grossRevenueInr: Double,
    val refundTotalInr: Double,
    val providerFeesInr: Double,
    val netRevenueInr: Double,
    val subscriptionRevenueInr: Double,
    val packageRevenueInr: Double,
    val successfulPayments: Int,
    val failedPayments: Int,
    val totalAiExpenseInr: Double,
    val avgCostPerGenInr: Double,
    val costPerSuccessInr: Double,
    val failedGenCostInr: Double,
    val estimatedGrossProfitInr: Double,
    val totalCreditsIssued: Int,
    val totalCreditsUsed: Int,
    val remainingPaidCredits: Int,
    val remainingBonusCredits: Int,
    val remainingTrialCredits: Int,
    val templateUsage: List<Pair<String, Int>>,
    val modelUsage: List<Triple<String, Int, Double>>,
    val dailyTrend: List<DailyTrendPoint>
)

data class DailyTrendPoint(
    val label: String,
    val generations: Int,
    val revenueInr: Double,
    val aiCostInr: Double,
    val newUsers: Int
)
