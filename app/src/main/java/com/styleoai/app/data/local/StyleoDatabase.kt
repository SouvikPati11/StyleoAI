package com.styleoai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.styleoai.app.BuildConfig

@Database(
    entities = [
        UserEntity::class,
        WalletEntity::class,
        CreditTransactionEntity::class,
        TemplateEntity::class,
        TemplateVersionEntity::class,
        FavoriteTemplateEntity::class,
        AiModelEntity::class,
        GenerationJobEntity::class,
        SubscriptionPlanEntity::class,
        SubscriptionEntity::class,
        PaymentEntity::class,
        RefundEntity::class,
        CreditPackageEntity::class,
        NotificationEntity::class,
        AppSettingsEntity::class,
        AdminAuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class StyleoDatabase : RoomDatabase() {
    abstract fun dao(): StyleoDao

    companion object {
        @Volatile
        private var INSTANCE: StyleoDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS users_new (
                        uid TEXT NOT NULL PRIMARY KEY,
                        email TEXT NOT NULL DEFAULT '',
                        photoUrl TEXT,
                        displayName TEXT NOT NULL,
                        role TEXT NOT NULL,
                        notificationsEnabled INTEGER NOT NULL,
                        trialEligible INTEGER NOT NULL,
                        active INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        lastActiveAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO users_new (uid, email, photoUrl, displayName, role, notificationsEnabled, trialEligible, active, createdAt, lastActiveAt)
                    SELECT uid, '', NULL, displayName, role, notificationsEnabled, trialEligible, active, createdAt, lastActiveAt FROM users
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE users")
                db.execSQL("ALTER TABLE users_new RENAME TO users")
            }
        }

        fun getInstance(context: Context): StyleoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StyleoDatabase::class.java,
                    "styleoai_local_studio.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

suspend fun seedInitialCatalogIfNeeded(dao: StyleoDao) {
    val now = System.currentTimeMillis()
    if (dao.getSettings() == null) {
        dao.upsertSettings(
            AppSettingsEntity(
                id = "global",
                maintenanceMode = false,
                allowUserModelSelection = true,
                freeTrialEnabled = true,
                defaultTrialPlanId = "plan_pro_monthly",
                rateLimitPerMinute = 10,
                announcementBanner = if (BuildConfig.ENABLE_SANDBOX_MODE) {
                    "Debug sandbox active — connect your new Firebase project & backend URL for live Gemini generation."
                } else {
                    ""
                },
                supportEmail = "support@styleoai.app",
                minimumAppVersion = "1.0.0"
            )
        )
    }

    if (dao.countModels() == 0) {
        dao.upsertModels(
            listOf(
                AiModelEntity(
                    id = "model_studio_fast",
                    providerName = "Gemini (via Firebase AI Logic)",
                    adapterKey = "gemini_image_standard",
                    displayName = "Styleo Flash Image",
                    tier = "STANDARD",
                    enabled = true,
                    supportsT2i = true,
                    supportsI2i = true,
                    defaultForT2i = true,
                    defaultForI2i = true,
                    fallbackModelId = "model_studio_lite",
                    creditCost = 2,
                    estimatedCostPerGenInr = 2.80,
                    supportedRatios = "1:1,3:4,16:9,9:16",
                    supportedResolutions = "1K,2K",
                    healthStatus = "REQUIRES_FIREBASE",
                    totalCalls = 0,
                    failedCalls = 0
                ),
                AiModelEntity(
                    id = "model_studio_pro",
                    providerName = "Gemini (via Firebase AI Logic)",
                    adapterKey = "gemini_image_pro",
                    displayName = "Styleo Pro Editorial",
                    tier = "PREMIUM",
                    enabled = true,
                    supportsT2i = true,
                    supportsI2i = true,
                    defaultForT2i = false,
                    defaultForI2i = false,
                    fallbackModelId = "model_studio_fast",
                    creditCost = 5,
                    estimatedCostPerGenInr = 6.50,
                    supportedRatios = "1:1,3:4,16:9,9:16",
                    supportedResolutions = "1K,2K,4K",
                    healthStatus = "REQUIRES_FIREBASE",
                    totalCalls = 0,
                    failedCalls = 0
                ),
                AiModelEntity(
                    id = "model_studio_lite",
                    providerName = "Gemini (via Firebase AI Logic)",
                    adapterKey = "gemini_image_lite",
                    displayName = "Styleo Lite Instant",
                    tier = "ECONOMY",
                    enabled = true,
                    supportsT2i = true,
                    supportsI2i = true,
                    defaultForT2i = false,
                    defaultForI2i = false,
                    fallbackModelId = null,
                    creditCost = 1,
                    estimatedCostPerGenInr = 1.40,
                    supportedRatios = "1:1,3:4",
                    supportedResolutions = "1K",
                    healthStatus = "REQUIRES_FIREBASE",
                    totalCalls = 0,
                    failedCalls = 0
                )
            )
        )
    }

    if (dao.countTemplates() == 0) {
        val templates = listOf(
            TemplateEntity(
                id = "tpl_cyberpunk_neon",
                name = "Neon Tokyo Rain",
                description = "Futuristic wet-street cyberpunk portrait with electric violet and cyan rim lighting.",
                category = "Cyberpunk",
                previewImageUri = "res://img_tpl_cyberpunk",
                referenceImageUri = null,
                generationType = "BOTH",
                prompt = "High-fashion futuristic portrait in Tokyo rain at night, glowing neon violet and electric cyan rim lighting reflecting off sleek jacket and wet streets, shallow depth of field, photorealistic editorial photography",
                negativePrompt = "blurry, watermark, distorted hands, extra limbs, low quality",
                modelId = "model_studio_pro",
                creditCost = 4,
                aspectRatio = "3:4",
                resolution = "2K",
                trending = true,
                status = "PUBLISHED",
                sortOrder = 1,
                version = 1,
                usageCount = 0,
                createdAt = now - 86_400_000L * 5,
                updatedAt = now - 86_400_000L * 2
            ),
            TemplateEntity(
                id = "tpl_velvet_editorial",
                name = "Velvet Magazine Cover",
                description = "Timeless luxury studio portrait with champagne key lighting on deep obsidian velvet.",
                category = "Editorial",
                previewImageUri = "res://img_tpl_editorial",
                referenceImageUri = null,
                generationType = "BOTH",
                prompt = "Luxury magazine studio fashion portrait, dramatic soft violet and warm champagne key lighting against dark obsidian velvet backdrop, ultra crisp high-resolution editorial photography, minimalist styling",
                negativePrompt = "oversaturated, harsh flash, cartoon, text overlay",
                modelId = "model_studio_pro",
                creditCost = 5,
                aspectRatio = "3:4",
                resolution = "2K",
                trending = true,
                status = "PUBLISHED",
                sortOrder = 2,
                version = 1,
                usageCount = 0,
                createdAt = now - 86_400_000L * 4,
                updatedAt = now - 86_400_000L * 1
            ),
            TemplateEntity(
                id = "tpl_ethereal_twilight",
                name = "Golden Twilight Glow",
                description = "Dreamy golden-hour fantasy portrait immersed in luminous particles and indigo mist.",
                category = "Fantasy",
                previewImageUri = "res://img_tpl_fantasy",
                referenceImageUri = null,
                generationType = "IMAGE_TO_IMAGE",
                prompt = "Ethereal artistic golden-hour portrait surrounded by delicate floating luminous light particles and twilight purple-indigo mist, painterly cinematic lighting, dreamy luxury fantasy photography",
                negativePrompt = "flat lighting, grainy, cropped face, watermark",
                modelId = "model_studio_fast",
                creditCost = 3,
                aspectRatio = "3:4",
                resolution = "1K",
                trending = true,
                status = "PUBLISHED",
                sortOrder = 3,
                version = 1,
                usageCount = 0,
                createdAt = now - 86_400_000L * 3,
                updatedAt = now - 86_400_000L * 1
            ),
            TemplateEntity(
                id = "tpl_prism_studio",
                name = "Prism Holo Studio",
                description = "Atmospheric creative tech backdrop with holographic violet beams and floating glass lenses.",
                category = "Studio",
                previewImageUri = "res://img_hero_studio",
                referenceImageUri = null,
                generationType = "TEXT_TO_IMAGE",
                prompt = "Ultra-sleek futuristic creative studio scene, deep obsidian-purple atmospheric background with glowing violet and electric blue holographic light beams, floating glassmorphic prism lenses, bokeh orbs",
                negativePrompt = "cluttered background, low resolution, text",
                modelId = "model_studio_fast",
                creditCost = 2,
                aspectRatio = "16:9",
                resolution = "1K",
                trending = false,
                status = "PUBLISHED",
                sortOrder = 4,
                version = 1,
                usageCount = 0,
                createdAt = now - 86_400_000L * 2,
                updatedAt = now
            )
        )
        templates.forEach { tpl ->
            dao.upsertTemplate(tpl)
            dao.insertTemplateVersion(
                TemplateVersionEntity(
                    id = "${tpl.id}_v1",
                    templateId = tpl.id,
                    version = 1,
                    prompt = tpl.prompt,
                    negativePrompt = tpl.negativePrompt,
                    modelId = tpl.modelId,
                    creditCost = tpl.creditCost,
                    aspectRatio = tpl.aspectRatio,
                    resolution = tpl.resolution,
                    savedAt = tpl.createdAt,
                    savedBy = "system_seed"
                )
            )
        }
    }

    // Seed subscription plans (catalog configuration) once
    if (dao.countPlans() == 0) {
        dao.upsertPlans(
            listOf(
                SubscriptionPlanEntity(
                    id = "plan_starter_monthly",
                    name = "Creator Starter",
                    priceInr = 299.0,
                    billingFrequency = "Monthly",
                    trialDurationDays = 3,
                    trialCredits = 15,
                    monthlyCredits = 120,
                    authAmountInr = 2.0,
                    autoPayEnabled = true,
                    available = true,
                    features = "120 monthly credits|All trending templates|Standard & Fast AI models|Watermark-free exports"
                ),
                SubscriptionPlanEntity(
                    id = "plan_pro_monthly",
                    name = "Styleo Pro Studio",
                    priceInr = 699.0,
                    billingFrequency = "Monthly",
                    trialDurationDays = 7,
                    trialCredits = 30,
                    monthlyCredits = 350,
                    authAmountInr = 2.0,
                    autoPayEnabled = true,
                    available = true,
                    features = "350 monthly credits|2K & 4K Pro Editorial models|Priority generation queue|Image-to-Image studio edits"
                ),
                SubscriptionPlanEntity(
                    id = "plan_elite_yearly",
                    name = "Studio Elite Annual",
                    priceInr = 5999.0,
                    billingFrequency = "Yearly",
                    trialDurationDays = 7,
                    trialCredits = 50,
                    monthlyCredits = 500,
                    authAmountInr = 5.0,
                    autoPayEnabled = true,
                    available = true,
                    features = "500 credits every month|Early access to new styles|4K outputs included|Dedicated support"
                )
            )
        )
    }

    // Seed credit packages once
    if (dao.countPackages() == 0) {
        dao.upsertPackages(
            listOf(
                CreditPackageEntity("pkg_50", "Starter Pack", 50, 5, 99.0, false, true),
                CreditPackageEntity("pkg_150", "Creator Pack", 150, 25, 249.0, true, true),
                CreditPackageEntity("pkg_400", "Studio Pack", 400, 80, 599.0, false, true),
                CreditPackageEntity("pkg_1000", "Agency Vault", 1000, 250, 1299.0, false, true)
            )
        )
    }

    // Seed local test admin ONLY in debug sandbox builds — NEVER in release builds!
    if (BuildConfig.ENABLE_SANDBOX_MODE) {
        val adminUid = "admin_styleo_root"
        if (dao.getUser(adminUid) == null) {
            dao.upsertUser(
                UserEntity(
                    uid = adminUid,
                    email = "admin-sandbox@local.invalid",
                    photoUrl = null,
                    displayName = "Styleo Admin",
                    role = "ADMIN",
                    notificationsEnabled = true,
                    trialEligible = false,
                    active = true,
                    createdAt = now - 86_400_000L * 10,
                    lastActiveAt = now
                )
            )
            dao.upsertWallet(
                WalletEntity(
                    userId = adminUid,
                    paidCredits = 500,
                    bonusCredits = 100,
                    trialCredits = 0,
                    reservedCredits = 0,
                    updatedAt = now
                )
            )
        }
    }

    // Welcome announcement once
    if (dao.countNotifications() == 0) {
        dao.upsertNotification(
            NotificationEntity(
                id = "notif_welcome",
                userId = null,
                title = "Welcome to StyleoAI Studio",
                body = "Explore dynamic portrait templates, test Text-to-Image and Image-to-Image workflows, and manage models from the Admin Console.",
                category = "ANNOUNCEMENT",
                read = false,
                timestamp = now - 3_600_000L
            )
        )
    }
}
