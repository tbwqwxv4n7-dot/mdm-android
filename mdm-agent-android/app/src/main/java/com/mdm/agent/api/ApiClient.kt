package com.mdm.agent.api

import com.mdm.agent.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Singleton para configuração do Retrofit e criação do ApiService.
 * O baseUrl pode ser alterado dinamicamente durante o enrollment.
 */
object ApiClient {

    private var baseUrl: String = BuildConfig.MDM_SERVER_URL
    private var retrofit: Retrofit? = null
    private var apiService: MDMApiService? = null

    private fun createOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)

        // Logging em debug
        if (BuildConfig.DEBUG) {
            val loggingInterceptor = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            builder.addInterceptor(loggingInterceptor)
        }

        return builder.build()
    }

    private fun createRetrofit(): Retrofit {
        val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(url)
            .client(createOkHttpClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    /**
     * Retorna a instância do ApiService.
     * Recria se o baseUrl mudou.
     */
    fun getService(): MDMApiService {
        if (apiService == null || retrofit == null) {
            retrofit = createRetrofit()
            apiService = retrofit!!.create(MDMApiService::class.java)
        }
        return apiService!!
    }

    /**
     * Atualiza o URL base do servidor (usado durante enrollment com servidor customizado).
     */
    fun updateBaseUrl(newUrl: String) {
        if (newUrl != baseUrl) {
            baseUrl = newUrl
            retrofit = null
            apiService = null
        }
    }

    /**
     * Retorna o URL base atual.
     */
    fun getBaseUrl(): String = baseUrl
}
