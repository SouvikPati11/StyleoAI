package com.styleoai.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StyleoDao {
    // Users
    @Query("SELECT * FROM users WHERE uid = :uid LIMIT 1")
    fun observeUser(uid: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE uid = :uid LIMIT 1")
    suspend fun getUser(uid: String): UserEntity?

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("DELETE FROM users WHERE uid = :uid")
    suspend fun deleteUser(uid: String)

    // Wallets
    @Query("SELECT * FROM user_wallets WHERE userId = :userId LIMIT 1")
    fun observeWallet(userId: String): Flow<WalletEntity?>

    @Query("SELECT * FROM user_wallets WHERE userId = :userId LIMIT 1")
    suspend fun getWallet(userId: String): WalletEntity?

    @Query("SELECT * FROM user_wallets")
    fun observeAllWallets(): Flow<List<WalletEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletEntity)

    @Query("DELETE FROM user_wallets WHERE userId = :userId")
    suspend fun deleteWallet(userId: String)

    // Credit ledger
    @Query("SELECT * FROM credit_transactions WHERE userId = :userId ORDER BY timestamp DESC")
    fun observeTransactions(userId: String): Flow<List<CreditTransactionEntity>>

    @Query("SELECT * FROM credit_transactions ORDER BY timestamp DESC")
    fun observeAllTransactions(): Flow<List<CreditTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(tx: CreditTransactionEntity)

    @Query("DELETE FROM credit_transactions WHERE userId = :userId")
    suspend fun deleteUserTransactions(userId: String)

    // Templates
    @Query("SELECT * FROM templates WHERE status = 'PUBLISHED' ORDER BY sortOrder ASC, updatedAt DESC")
    fun observePublishedTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates ORDER BY sortOrder ASC, updatedAt DESC")
    fun observeAllTemplates(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates WHERE id = :id LIMIT 1")
    suspend fun getTemplate(id: String): TemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: TemplateEntity)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteTemplate(id: String)

    @Query("SELECT COUNT(*) FROM templates WHERE LOWER(category) = LOWER(:categoryName)")
    suspend fun countTemplatesInCategory(categoryName: String): Int

    @Query("UPDATE templates SET category = :newCategory, updatedAt = :updatedAt WHERE LOWER(category) = LOWER(:oldCategory)")
    suspend fun renameTemplateCategory(oldCategory: String, newCategory: String, updatedAt: Long)

    @Query("UPDATE templates SET category = :newCategory, updatedAt = :updatedAt WHERE id = :templateId")
    suspend fun updateTemplateCategory(templateId: String, newCategory: String, updatedAt: Long)

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE active = 1 ORDER BY sortOrder ASC, name ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategory(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE LOWER(slug) = LOWER(:slug) LIMIT 1")
    suspend fun getCategoryBySlug(slug: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countCategories(): Int

    @Query("SELECT * FROM template_versions WHERE templateId = :templateId ORDER BY version DESC")
    fun observeTemplateVersions(templateId: String): Flow<List<TemplateVersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplateVersion(version: TemplateVersionEntity)

    // Favorites
    @Query("SELECT templateId FROM favorites WHERE userId = :userId")
    fun observeFavoriteIds(userId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(fav: FavoriteTemplateEntity)

    @Query("DELETE FROM favorites WHERE `key` = :key")
    suspend fun removeFavorite(key: String)

    // AI Models
    @Query("SELECT * FROM ai_models ORDER BY creditCost ASC")
    fun observeAllModels(): Flow<List<AiModelEntity>>

    @Query("SELECT * FROM ai_models WHERE id = :id LIMIT 1")
    suspend fun getModel(id: String): AiModelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModel(model: AiModelEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModels(models: List<AiModelEntity>)

    @Query("DELETE FROM ai_models WHERE id = :id")
    suspend fun deleteModelById(id: String)

    @Query("UPDATE templates SET modelId = :newModelId WHERE modelId = :oldModelId")
    suspend fun reassignTemplateModels(oldModelId: String, newModelId: String)

    // Generations
    @Query("SELECT * FROM generation_jobs WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeUserJobs(userId: String): Flow<List<GenerationJobEntity>>

    @Query("SELECT * FROM generation_jobs ORDER BY createdAt DESC")
    fun observeAllJobs(): Flow<List<GenerationJobEntity>>

    @Query("SELECT * FROM generation_jobs WHERE id = :id LIMIT 1")
    suspend fun getJob(id: String): GenerationJobEntity?

    @Query("SELECT * FROM generation_jobs WHERE id = :id LIMIT 1")
    fun observeJob(id: String): Flow<GenerationJobEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(job: GenerationJobEntity)

    @Query("DELETE FROM generation_jobs WHERE id = :id")
    suspend fun deleteJob(id: String)

    @Query("DELETE FROM generation_jobs WHERE userId = :userId")
    suspend fun deleteUserJobs(userId: String)

    // Subscriptions
    @Query("SELECT * FROM subscription_plans ORDER BY priceInr ASC")
    fun observePlans(): Flow<List<SubscriptionPlanEntity>>

    @Query("SELECT * FROM subscription_plans WHERE id = :id LIMIT 1")
    suspend fun getPlan(id: String): SubscriptionPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: SubscriptionPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(plans: List<SubscriptionPlanEntity>)

    @Query("SELECT * FROM subscriptions WHERE userId = :userId ORDER BY startedAt DESC LIMIT 1")
    fun observeUserSubscription(userId: String): Flow<SubscriptionEntity?>

    @Query("SELECT * FROM subscriptions WHERE userId = :userId ORDER BY startedAt DESC LIMIT 1")
    suspend fun getUserSubscription(userId: String): SubscriptionEntity?

    @Query("SELECT * FROM subscriptions ORDER BY startedAt DESC")
    fun observeAllSubscriptions(): Flow<List<SubscriptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscription(sub: SubscriptionEntity)

    // Payments & Refunds
    @Query("SELECT * FROM payments WHERE userId = :userId ORDER BY timestamp DESC")
    fun observeUserPayments(userId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY timestamp DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getPaymentByIdempotencyKey(key: String): PaymentEntity?

    @Query("SELECT * FROM payments WHERE id = :id LIMIT 1")
    suspend fun getPayment(id: String): PaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: PaymentEntity)

    @Query("SELECT * FROM refunds ORDER BY timestamp DESC")
    fun observeAllRefunds(): Flow<List<RefundEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRefund(refund: RefundEntity)

    // Credit Packages
    @Query("SELECT * FROM credit_packages ORDER BY priceInr ASC")
    fun observePackages(): Flow<List<CreditPackageEntity>>

    @Query("SELECT * FROM credit_packages WHERE id = :id LIMIT 1")
    suspend fun getPackage(id: String): CreditPackageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackage(pkg: CreditPackageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPackages(pkgs: List<CreditPackageEntity>)

    // Notifications
    @Query("SELECT * FROM notifications WHERE userId IS NULL OR userId = :userId ORDER BY timestamp DESC")
    fun observeUserNotifications(userId: String): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun observeAllNotifications(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET read = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: String)

    // App Settings
    @Query("SELECT * FROM app_settings WHERE id = 'global' LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 'global' LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    // Audit Logs
    @Query("SELECT * FROM admin_activity_logs ORDER BY timestamp DESC")
    fun observeAuditLogs(): Flow<List<AdminAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AdminAuditLogEntity)

    // Counts for seed check
    @Query("SELECT COUNT(*) FROM templates")
    suspend fun countTemplates(): Int

    @Query("SELECT COUNT(*) FROM ai_models")
    suspend fun countModels(): Int

    @Query("SELECT COUNT(*) FROM subscription_plans")
    suspend fun countPlans(): Int

    @Query("SELECT COUNT(*) FROM credit_packages")
    suspend fun countPackages(): Int

    @Query("SELECT COUNT(*) FROM notifications")
    suspend fun countNotifications(): Int
}
