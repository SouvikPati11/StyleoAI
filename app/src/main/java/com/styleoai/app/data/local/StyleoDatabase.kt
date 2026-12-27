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
        CategoryEntity::class,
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
    version = 3,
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS categories (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        slug TEXT NOT NULL,
                        description TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        active INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // Remove obsolete Styleo Pro Editorial model cleanly without losing user data
                db.execSQL("UPDATE templates SET modelId = 'model_studio_fast' WHERE modelId = 'model_studio_pro'")
                db.execSQL("UPDATE template_versions SET modelId = 'model_studio_fast' WHERE modelId = 'model_studio_pro'")
                db.execSQL("UPDATE generation_jobs SET modelId = 'model_studio_fast' WHERE modelId = 'model_studio_pro'")
                db.execSQL("DELETE FROM ai_models WHERE id = 'model_studio_pro'")
                db.execSQL("UPDATE ai_models SET supportedResolutions = '1K,2K,4K' WHERE id = 'model_studio_fast'")
                // Apply Cyberpunk, Both, 3:4, and 2K defaults to relevant templates
                db.execSQL(
                    "UPDATE templates SET category = 'Cyberpunk', generationType = 'BOTH', aspectRatio = '3:4', resolution = '2K' WHERE id IN ('tpl_cyberpunk_neon', 'tpl_prism_studio')"
                )
                db.execSQL(
                    "UPDATE templates SET generationType = 'BOTH', aspectRatio = '3:4', resolution = '2K' WHERE id IN ('tpl_velvet_editorial', 'tpl_ethereal_twilight')"
                )
                // Update plan copy away from removed Pro Editorial label
                db.execSQL(
                    "UPDATE subscription_plans SET features = REPLACE(features, 'Pro Editorial', 'Studio') WHERE features LIKE '%Pro Editorial%'"
                )
            }
        }

        fun getInstance(context: Context): StyleoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StyleoDatabase::class.java,
                    "styleoai_local_studio.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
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
                    "Debug sandbox active — connect your Firebase project & backend URL for live Gemini generation."
                } else {
                    ""
                },
                supportEmail = "support@styleoai.app",
                minimumAppVersion = "1.0.0"
            )
        )
    }

    // Ensure removed Styleo Pro Editorial model is never retained in existing installs
    if (dao.getModel("model_studio_pro") != null) {
        dao.reassignTemplateModels("model_studio_pro", "model_studio_fast")
        dao.deleteModelById("model_studio_pro")
    }

    if (dao.countModels() == 0) {
        dao.upsertModels(
            listOf(
                AiModelEntity(
                    id = "model_studio_fast",
                    providerName = "Gemini (via Backend)",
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
                    supportedResolutions = "1K,2K,4K",
                    healthStatus = "REQUIRES_FIREBASE",
                    totalCalls = 0,
                    failedCalls = 0
                ),
                AiModelEntity(
                    id = "model_studio_lite",
                    providerName = "Gemini (via Backend)",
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
                    supportedResolutions = "1K,2K",
                    healthStatus = "REQUIRES_FIREBASE",
                    totalCalls = 0,
                    failedCalls = 0
                )
            )
        )
    }

    if (dao.countCategories() == 0) {
        dao.upsertCategories(
            listOf(
                CategoryEntity(
                    id = "cat_cyberpunk",
                    name = "Cyberpunk",
                    slug = "cyberpunk",
                    description = "Neon-lit futuristic portraits, wet city reflections, and holographic studio aesthetics.",
                    sortOrder = 1,
                    active = true,
                    createdAt = now,
                    updatedAt = now
                ),
                CategoryEntity(
                    id = "cat_editorial",
                    name = "Editorial",
                    slug = "editorial",
                    description = "Luxury magazine fashion lighting and high-fashion studio composition.",
                    sortOrder = 2,
                    active = true,
                    createdAt = now,
                    updatedAt = now
                ),
                CategoryEntity(
                    id = "cat_fantasy",
                    name = "Fantasy",
                    slug = "fantasy",
                    description = "Dreamy golden-hour glow, luminous particles, and cinematic atmosphere.",
                    sortOrder = 3,
                    active = true,
                    createdAt = now,
                    updatedAt = now
                ),
                CategoryEntity(
                    id = "cat_studio",
                    name = "Studio",
                    slug = "studio",
                    description = "Clean portrait studio backdrops with sculpted rim lighting.",
                    sortOrder = 4,
                    active = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
        )
    }

    if (dao.countTemplates() == 0) {
        val templates = listOf(
            TemplateEntity(
                id = "tpl_cyberpunk_neon",
                name = "Neon Tokyo Rain",
                description = "Futuristic wet-street Cyberpunk portrait with electric violet and cyan rim lighting.",
                category = "Cyberpunk",
                previewImageUri = "res://img_tpl_cyberpunk",
                referenceImageUri = null,
                generationType = "BOTH",
                prompt = "High-fashion Cyberpunk portrait in Tokyo rain at night, glowing neon violet and electric cyan rim lighting reflecting off sleek jacket and wet streets, shallow depth of field, photorealistic photography",
                negativePrompt = "blurry, watermark, distorted hands, extra limbs, low quality",
                modelId = "model_studio_fast",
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
                id = "tpl_prism_studio",
                name = "Prism Holo Cyberpunk",
                description = "Futuristic Cyberpunk studio scene with holographic violet beams and floating glass lenses.",
                category = "Cyberpunk",
                previewImageUri = "res://img_hero_studio",
                referenceImageUri = null,
                generationType = "BOTH",
                prompt = "Ultra-sleek futuristic Cyberpunk creative studio portrait, deep obsidian-purple atmospheric background with glowing neon violet and electric blue holographic light beams, floating glassmorphic prism lenses, bokeh orbs",
                negativePrompt = "cluttered background, low resolution, text",
                modelId = "model_studio_fast",
                creditCost = 3,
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
                id = "tpl_velvet_editorial",
                name = "Velvet Neon Cover",
                description = "Luxury Cyberpunk-accented studio portrait with soft violet and warm champagne key lighting.",
                category = "Editorial",
                previewImageUri = "res://img_tpl_editorial",
                referenceImageUri = null,
                generationType = "BOTH",
                prompt = "Luxury magazine studio fashion portrait with subtle Cyberpunk neon violet and warm champagne key lighting against dark obsidian velvet backdrop, ultra crisp 2K high-resolution photography, minimalist styling",
                negativePrompt = "oversaturated, harsh flash, cartoon, text overlay",
                modelId = "model_studio_fast",
                creditCost = 4,
                aspectRatio = "3:4",
                resolution = "2K",
                trending = true,
                status = "PUBLISHED",
                sortOrder = 3,
                version = 1,
                usageCount = 0,
                createdAt = now - 86_400_000L * 3,
                updatedAt = now - 86_400_000L * 1
            ),
            TemplateEntity(
                id = "tpl_ethereal_twilight",
                name = "Golden Twilight Glow",
                description = "Dreamy golden-hour fantasy portrait immersed in luminous particles and indigo mist.",
                category = "Fantasy",
                previewImageUri = "res://img_tpl_fantasy",
                referenceImageUri = null,
                generationType = "BOTH",
                prompt = "Ethereal artistic golden-hour portrait surrounded by delicate floating luminous light particles and twilight purple-indigo mist, painterly cinematic lighting, dreamy luxury fantasy photography",
                negativePrompt = "flat lighting, grainy, cropped face, watermark",
                modelId = "model_studio_fast",
                creditCost = 3,
                aspectRatio = "3:4",
                resolution = "2K",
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
                    features = "120 monthly credits|All Cyberpunk & trending templates|Standard & Flash AI models|Watermark-free exports"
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
                    features = "350 monthly credits|2K & 4K Studio models|Priority generation queue|Image-to-Image photo uploads"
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
                    features = "500 credits every month|Early access to new Cyberpunk styles|2K & 4K outputs included|Dedicated support"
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
