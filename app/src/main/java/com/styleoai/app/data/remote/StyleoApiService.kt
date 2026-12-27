package com.styleoai.app.data.remote

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.styleoai.app.BuildConfig
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class SessionResponseDto(
    val user: RemoteUserDto?
)

data class RemoteUserDto(
    val uid: String,
    val email: String? = null,
    val photoUrl: String? = null,
    val displayName: String? = null,
    val role: String = "USER",
    val notificationsEnabled: Boolean = true,
    val trialEligible: Boolean = true,
    val active: Boolean = true
)

data class GenerationRequestDto(
    val idempotencyKey: String,
    val generationType: String,
    val templateId: String? = null,
    val templateCategory: String? = null,
    val userPrompt: String = "",
    val userInstruction: String = "",
    val requestedModelId: String? = null,
    val aspectRatio: String = "3:4",
    val resolution: String = "2K",
    val inputImageBase64: String? = null,
    val inputImageMimeType: String? = null,
    val inputImageStoragePath: String? = null
)

data class GenerationResponseDto(
    val jobId: String? = null,
    val status: String? = null,
    val outputImageUrl: String? = null,
    val outputStoragePath: String? = null,
    val resolvedModelId: String? = null,
    val creditCost: Int? = null,
    val error: String? = null
)

data class CreateOrderRequestDto(val packageId: String)

data class CreateOrderResponseDto(
    val orderId: String,
    val amountPaise: Long,
    val currency: String,
    val keyId: String
)

data class VerifyPaymentRequestDto(
    val packageId: String,
    val razorpayOrderId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String
)

data class StartTrialRequestDto(val planId: String)

data class StartTrialResponseDto(
    val subscriptionId: String,
    val shortUrl: String? = null,
    val keyId: String
)

data class VerifyMandateRequestDto(
    val subscriptionId: String,
    val razorpayPaymentId: String,
    val razorpaySignature: String
)

data class AdminCreditAdjustDto(
    val userId: String,
    val delta: Int,
    val reason: String
)

data class AdminRefundRequestDto(val reason: String)

data class TemplateDto(
    val id: String,
    val name: String,
    val description: String = "",
    val category: String = "Cyberpunk",
    val previewImageUri: String = "res://img_tpl_cyberpunk",
    val referenceImageUri: String? = null,
    val generationType: String = "BOTH",
    val prompt: String = "",
    val negativePrompt: String = "",
    val modelId: String = "model_studio_fast",
    val creditCost: Int = 3,
    val aspectRatio: String = "3:4",
    val resolution: String = "2K",
    val trending: Boolean = false,
    val status: String = "PUBLISHED",
    val sortOrder: Int = 100,
    val version: Int = 1,
    val usageCount: Int = 0
)

data class CategoryDto(
    val id: String,
    val name: String,
    val slug: String,
    val description: String = "",
    val sortOrder: Int = 10,
    val active: Boolean = true,
    val templateCount: Int = 0
)

data class CategoriesListResponseDto(
    val categories: List<CategoryDto> = emptyList()
)

data class AdminCategorySaveDto(
    val name: String,
    val description: String = "",
    val sortOrder: Int = 10,
    val active: Boolean = true
)

data class AdminCategorySaveResponseDto(
    val ok: Boolean = false,
    val id: String? = null,
    val category: CategoryDto? = null
)

data class TestOrderResponseDto(
    val orderId: String,
    val amountPaise: Long,
    val currency: String = "INR",
    val keyId: String,
    val mode: String = "TEST",
    val isDemo: Boolean = true,
    val credits: Int = 0,
    val bonusCredits: Int = 0
)

data class TestPaymentVerifyRequestDto(
    val packageId: String,
    val orderId: String,
    val outcome: String,
    val razorpayPaymentId: String? = null,
    val razorpaySignature: String? = null
)

data class TestPaymentVerifyResponseDto(
    val ok: Boolean = false,
    val status: String = "FAILED",
    val mode: String = "TEST",
    val paymentId: String? = null,
    val signatureVerified: Boolean = false,
    val creditsAdded: Int = 0,
    val message: String = ""
)

data class TemplatesListResponseDto(
    val templates: List<TemplateDto> = emptyList()
)

data class AdminTemplateSaveDto(
    val id: String? = null,
    val name: String,
    val description: String,
    val category: String,
    val previewImageUri: String,
    val referenceImageUri: String? = null,
    val generationType: String,
    val prompt: String,
    val negativePrompt: String,
    val modelId: String,
    val creditCost: Int,
    val aspectRatio: String,
    val resolution: String,
    val trending: Boolean,
    val status: String,
    val sortOrder: Int
)

data class AdminTemplateSaveResponseDto(
    val ok: Boolean = false,
    val id: String? = null,
    val version: Int? = null
)

interface StyleoApiService {
    @POST("api/v1/auth/session")
    suspend fun bootstrapSession(): Response<SessionResponseDto>

    @DELETE("api/v1/auth/account")
    suspend fun deleteAccount(): Response<Map<String, Any>>

    @GET("api/v1/templates")
    suspend fun getPublishedTemplates(): Response<TemplatesListResponseDto>

    @POST("api/v1/generations")
    suspend fun createGeneration(@Body request: GenerationRequestDto): Response<GenerationResponseDto>

    @POST("api/v1/payments/orders")
    suspend fun createCreditOrder(@Body request: CreateOrderRequestDto): Response<CreateOrderResponseDto>

    @POST("api/v1/payments/verify")
    suspend fun verifyPayment(@Body request: VerifyPaymentRequestDto): Response<Map<String, Any>>

    @POST("api/v1/payments/test/orders")
    suspend fun createTestCreditOrder(@Body request: CreateOrderRequestDto): Response<TestOrderResponseDto>

    @POST("api/v1/payments/test/verify")
    suspend fun verifyTestPayment(@Body request: TestPaymentVerifyRequestDto): Response<TestPaymentVerifyResponseDto>

    @GET("api/v1/categories")
    suspend fun getActiveCategories(): Response<CategoriesListResponseDto>

    @POST("api/v1/subscriptions/start-trial")
    suspend fun startTrial(@Body request: StartTrialRequestDto): Response<StartTrialResponseDto>

    @POST("api/v1/subscriptions/verify-mandate")
    suspend fun verifyMandate(@Body request: VerifyMandateRequestDto): Response<Map<String, Any>>

    @POST("api/v1/subscriptions/{id}/cancel")
    suspend fun cancelSubscription(@Path("id") subscriptionId: String): Response<Map<String, Any>>

    @GET("api/v1/admin/categories")
    suspend fun adminGetAllCategories(): Response<CategoriesListResponseDto>

    @POST("api/v1/admin/categories")
    suspend fun adminCreateCategory(@Body request: AdminCategorySaveDto): Response<AdminCategorySaveResponseDto>

    @PUT("api/v1/admin/categories/{id}")
    suspend fun adminUpdateCategory(
        @Path("id") categoryId: String,
        @Body request: AdminCategorySaveDto
    ): Response<AdminCategorySaveResponseDto>

    @DELETE("api/v1/admin/categories/{id}")
    suspend fun adminDeleteCategory(
        @Path("id") categoryId: String,
        @Query("reassignToCategoryId") reassignToCategoryId: String? = null
    ): Response<Map<String, Any>>

    @GET("api/v1/admin/templates")
    suspend fun adminGetAllTemplates(): Response<TemplatesListResponseDto>

    @POST("api/v1/admin/templates")
    suspend fun adminSaveTemplate(@Body request: AdminTemplateSaveDto): Response<AdminTemplateSaveResponseDto>

    @DELETE("api/v1/admin/templates/{id}")
    suspend fun adminDeleteTemplate(@Path("id") templateId: String): Response<Map<String, Any>>

    @GET("api/v1/admin/reports/summary")
    suspend fun adminReportsSummary(@Query("days") days: Int): Response<Map<String, Any>>

    @POST("api/v1/admin/credits/adjust")
    suspend fun adminAdjustCredits(@Body request: AdminCreditAdjustDto): Response<Map<String, Any>>

    @POST("api/v1/admin/payments/{id}/refund")
    suspend fun adminRefundPayment(
        @Path("id") paymentId: String,
        @Body request: AdminRefundRequestDto
    ): Response<Map<String, Any>>

    @POST("api/v1/admin/generations/{id}/refund")
    suspend fun adminRefundGeneration(@Path("id") jobId: String): Response<Map<String, Any>>
}

object StyleoApiClient {
    fun isConfigured(): Boolean = BuildConfig.API_BASE_URL.startsWith("https://") ||
        (!BuildConfig.IS_PRODUCTION_BUILD && BuildConfig.API_BASE_URL.startsWith("http://"))

    fun create(context: Context): StyleoApiService? {
        if (!isConfigured()) return null
        val normalizedUrl = BuildConfig.API_BASE_URL.let { if (it.endsWith("/")) it else "$it/" }

        val authInterceptor = Interceptor { chain ->
            val token = runBlocking { FirebaseBootstrap.currentIdToken(context) }
            val appCheckToken = runBlocking { FirebaseBootstrap.currentAppCheckToken(context) }
            val reqBuilder = chain.request().newBuilder()
                .header("Accept", "application/json")
            if (!token.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            if (!appCheckToken.isNullOrBlank()) {
                reqBuilder.header("X-Firebase-AppCheck", appCheckToken)
            }
            chain.proceed(reqBuilder.build())
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .apply {
                if (!BuildConfig.IS_PRODUCTION_BUILD) {
                    addInterceptor(HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                    })
                }
            }
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS) // Image generation can take 10–45s
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(StyleoApiService::class.java)
    }
}
