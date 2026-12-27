package com.styleoai.app.data.local

import com.styleoai.app.model.*

fun UserEntity.toDomain() = UserProfile(
    uid = uid,
    email = email,
    photoUrl = photoUrl,
    displayName = displayName,
    role = if (role == "ADMIN") UserRole.ADMIN else UserRole.USER,
    notificationsEnabled = notificationsEnabled,
    trialEligible = trialEligible,
    active = active,
    createdAt = createdAt,
    lastActiveAt = lastActiveAt
)

fun WalletEntity.toDomain() = WalletSummary(
    userId = userId,
    paidCredits = paidCredits,
    bonusCredits = bonusCredits,
    trialCredits = trialCredits,
    reservedCredits = reservedCredits,
    updatedAt = updatedAt
)

fun CreditTransactionEntity.toDomain() = CreditTransaction(
    id = id,
    userId = userId,
    type = CreditTxType.entries.firstOrNull { it.name == type } ?: CreditTxType.BONUS,
    amount = amount,
    previousBalance = previousBalance,
    newBalance = newBalance,
    referenceId = referenceId,
    note = note,
    status = status,
    timestamp = timestamp
)

fun TemplateEntity.toDomain() = StyleTemplate(
    id = id,
    name = name,
    description = description,
    category = category,
    previewImageUri = previewImageUri,
    referenceImageUri = referenceImageUri,
    generationType = GenerationType.entries.firstOrNull { it.name == generationType } ?: GenerationType.BOTH,
    prompt = prompt,
    negativePrompt = negativePrompt,
    modelId = modelId,
    creditCost = creditCost,
    aspectRatio = aspectRatio,
    resolution = resolution,
    trending = trending,
    status = TemplateStatus.entries.firstOrNull { it.name == status } ?: TemplateStatus.DRAFT,
    sortOrder = sortOrder,
    version = version,
    usageCount = usageCount,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun CategoryEntity.toDomain(templateCount: Int = 0) = TemplateCategory(
    id = id,
    name = name,
    slug = slug,
    description = description,
    sortOrder = sortOrder,
    active = active,
    templateCount = templateCount,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun TemplateVersionEntity.toDomain() = TemplateVersionRecord(
    id = id,
    templateId = templateId,
    version = version,
    prompt = prompt,
    negativePrompt = negativePrompt,
    modelId = modelId,
    creditCost = creditCost,
    aspectRatio = aspectRatio,
    resolution = resolution,
    savedAt = savedAt,
    savedBy = savedBy
)

fun AiModelEntity.toDomain() = AiModelConfig(
    id = id,
    providerName = providerName,
    adapterKey = adapterKey,
    displayName = displayName,
    tier = tier,
    enabled = enabled,
    supportsT2i = supportsT2i,
    supportsI2i = supportsI2i,
    defaultForT2i = defaultForT2i,
    defaultForI2i = defaultForI2i,
    fallbackModelId = fallbackModelId,
    creditCost = creditCost,
    estimatedCostPerGenInr = estimatedCostPerGenInr,
    supportedRatios = supportedRatios,
    supportedResolutions = supportedResolutions,
    healthStatus = healthStatus,
    totalCalls = totalCalls,
    failedCalls = failedCalls
)

fun GenerationJobEntity.toDomain() = GenerationJob(
    id = id,
    userId = userId,
    templateId = templateId,
    templateName = templateName,
    templateVersion = templateVersion,
    generationType = GenerationType.entries.firstOrNull { it.name == generationType } ?: GenerationType.TEXT_TO_IMAGE,
    prompt = prompt,
    userInstruction = userInstruction,
    inputImageUri = inputImageUri,
    outputImageUri = outputImageUri,
    modelId = modelId,
    aspectRatio = aspectRatio,
    resolution = resolution,
    creditCost = creditCost,
    estimatedApiCostInr = estimatedApiCostInr,
    isEstimatedCost = isEstimatedCost,
    isPreviewPlaceholder = isPreviewPlaceholder,
    status = JobStatus.entries.firstOrNull { it.name == status } ?: JobStatus.QUEUED,
    errorMessage = errorMessage,
    createdAt = createdAt,
    completedAt = completedAt
)

fun SubscriptionPlanEntity.toDomain() = SubscriptionPlan(
    id = id,
    name = name,
    priceInr = priceInr,
    billingFrequency = billingFrequency,
    trialDurationDays = trialDurationDays,
    trialCredits = trialCredits,
    monthlyCredits = monthlyCredits,
    authAmountInr = authAmountInr,
    autoPayEnabled = autoPayEnabled,
    available = available,
    features = features
)

fun SubscriptionEntity.toDomain() = UserSubscription(
    id = id,
    userId = userId,
    planId = planId,
    planName = planName,
    priceInr = priceInr,
    billingFrequency = billingFrequency,
    status = SubscriptionStatus.entries.firstOrNull { it.name == status } ?: SubscriptionStatus.NONE,
    autoPayStatus = autoPayStatus,
    mandateReference = mandateReference,
    trialEndsAt = trialEndsAt,
    nextBillingAt = nextBillingAt,
    startedAt = startedAt,
    cancelledAt = cancelledAt
)

fun PaymentEntity.toDomain() = PaymentRecord(
    id = id,
    userId = userId,
    kind = PaymentKind.entries.firstOrNull { it.name == kind } ?: PaymentKind.CREDIT_PACKAGE,
    referenceId = referenceId,
    description = description,
    amountInr = amountInr,
    feeInr = feeInr,
    status = PaymentStatus.entries.firstOrNull { it.name == status } ?: PaymentStatus.PENDING,
    providerRef = providerRef,
    idempotencyKey = idempotencyKey,
    timestamp = timestamp
)

fun RefundEntity.toDomain() = RefundRecord(
    id = id,
    paymentId = paymentId,
    userId = userId,
    amountInr = amountInr,
    reason = reason,
    status = status,
    processedBy = processedBy,
    timestamp = timestamp
)

fun CreditPackageEntity.toDomain() = CreditPackage(
    id = id,
    name = name,
    credits = credits,
    bonusCredits = bonusCredits,
    priceInr = priceInr,
    popular = popular,
    available = available
)

fun NotificationEntity.toDomain() = AppNotification(
    id = id,
    userId = userId,
    title = title,
    body = body,
    category = category,
    read = read,
    timestamp = timestamp
)

fun AppSettingsEntity.toDomain() = AppSettings(
    maintenanceMode = maintenanceMode,
    allowUserModelSelection = allowUserModelSelection,
    freeTrialEnabled = freeTrialEnabled,
    defaultTrialPlanId = defaultTrialPlanId,
    rateLimitPerMinute = rateLimitPerMinute,
    announcementBanner = announcementBanner,
    supportEmail = supportEmail,
    minimumAppVersion = minimumAppVersion
)

fun AdminAuditLogEntity.toDomain() = AdminAuditLog(
    id = id,
    adminUid = adminUid,
    action = action,
    targetCollection = targetCollection,
    targetId = targetId,
    previousValue = previousValue,
    newValue = newValue,
    timestamp = timestamp
)
