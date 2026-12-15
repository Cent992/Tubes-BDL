package com.klinik.sehatbersama.data.remote

import android.content.Context
import com.klinik.sehatbersama.BuildConfig
import com.klinik.sehatbersama.data.local.SessionManager
import com.klinik.sehatbersama.data.repository.*
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Lightweight manual Dependency Injection container providing network & repository singletons.
 */
object NetworkModule {

    private var initialized = false
    lateinit var sessionManager: SessionManager private set
    lateinit var apiService: ApiService private set

    lateinit var authRepository: AuthRepository private set
    lateinit var adminRepository: AdminRepository private set
    lateinit var visitRepository: VisitRepository private set
    lateinit var prescriptionRepository: PrescriptionRepository private set
    lateinit var pharmacyFefoRepository: PharmacyFefoRepository private set
    lateinit var transactionRepository: TransactionRepository private set
    lateinit var reportRepository: ReportRepository private set

    fun init(context: Context) {
        if (initialized) return

        sessionManager = SessionManager(context.applicationContext)

        val logger = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(sessionManager))
            .addInterceptor(logger)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        apiService = retrofit.create(ApiService::class.java)

        authRepository = AuthRepository(apiService, sessionManager)
        adminRepository = AdminRepository(apiService)
        visitRepository = VisitRepository(apiService)
        prescriptionRepository = PrescriptionRepository(apiService)
        pharmacyFefoRepository = PharmacyFefoRepository(apiService)
        transactionRepository = TransactionRepository(apiService)
        reportRepository = ReportRepository(apiService)

        initialized = true
    }
}
