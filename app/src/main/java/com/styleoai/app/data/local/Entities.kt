package com.styleoai.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val uid: String,
    val email: String = "",
    val photoUrl: String? = null,
    val displayName: String,
    val role: String,
    val notificationsEnabled: Boolean,
    val trialEligible: Boolean,
    val active: Boolean,
    val createdAt: Long,
    val lastActiveAt: Long
)

@Entity(tableName = "user_wallets")
data class WalletEntity(
    @PrimaryKey val userId: String,
    val paidCredits: Int,
    val bonusCredits: Int,
    val trialCredits: Int,
    val reservedCredits: Int,
    val updatedAt: Long
)

@Entity(tableName = "credit_transactions")
data class CreditTransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: String,
    val amount: Int,
    val previousBalance: Int,
    val newBalance: Int,
    val referenceId: String,
    val note: String,
    val status: String,
    val timestamp: Long
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val category: String,
    val previewImageUri: String,
    val referenceImageUri: String?,
    val generationType: String,
    val prompt: String,
    val negativePrompt: String,
    val modelId: String,
    val creditCost: Int,
    val aspectRatio: String,
    val resolution: String,
    val trending: Boolean,
    val status: String,
    val sortOrder: Int,
    val version: Int,
    val usageCount: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val slug: String,
    val description: String,
    val sortOrder: Int,
    val active: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "template_versions")
data class TemplateVersionEntity(
    @PrimaryKey val id: String,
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

@Entity(tableName = "favorites")
data class FavoriteTemplateEntity(
    @PrimaryKey val key: String,
    val userId: String,
    val templateId: String,
    val savedAt: Long
)

@Entity(tableName = "ai_models")
data class AiModelEntity(
    @PrimaryKey val id: String,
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

@Entity(tableName = "generation_jobs")
data class GenerationJobEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val templateId: String?,
    val templateName: String,
    val templateVersion: Int,
    val generationType: String,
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
    val status: String,
    val errorMessage: String?,
    val createdAt: Long,
    val completedAt: Long?
)

@Entity(tableName = "subscription_plans")
data class SubscriptionPlanEntity(
    @PrimaryKey val id: String,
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

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val planId: String,
    val planName: String,
    val priceInr: Double,
    val billingFrequency: String,
    val status: String,
    val autoPayStatus: String,
    val mandateReference: String,
    val trialEndsAt: Long?,
    val nextBillingAt: Long?,
    val startedAt: Long,
    val cancelledAt: Long?
)

@Entity(tableName = "payments")
data class PaymentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val kind: String,
    val referenceId: String,
    val description: String,
    val amountInr: Double,
    val feeInr: Double,
    val status: String,
    val providerRef: String,
    val idempotencyKey: String,
    val timestamp: Long
)

@Entity(tableName = "refunds")
data class RefundEntity(
    @PrimaryKey val id: String,
    val paymentId: String,
    val userId: String,
    val amountInr: Double,
    val reason: String,
    val status: String,
    val processedBy: String,
    val timestamp: Long
)

@Entity(tableName = "credit_packages")
data class CreditPackageEntity(
    @PrimaryKey val id: String,
    val name: String,
    val credits: Int,
    val bonusCredits: Int,
    val priceInr: Double,
    val popular: Boolean,
    val available: Boolean
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String?,
    val title: String,
    val body: String,
    val category: String,
    val read: Boolean,
    val timestamp: Long
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: String,
    val maintenanceMode: Boolean,
    val allowUserModelSelection: Boolean,
    val freeTrialEnabled: Boolean,
    val defaultTrialPlanId: String,
    val rateLimitPerMinute: Int,
    val announcementBanner: String,
    val supportEmail: String,
    val minimumAppVersion: String
)

@Entity(tableName = "admin_activity_logs")
data class AdminAuditLogEntity(
    @PrimaryKey val id: String,
    val adminUid: String,
    val action: String,
    val targetCollection: String,
    val targetId: String,
    val previousValue: String,
    val newValue: String,
    val timestamp: Long
)
