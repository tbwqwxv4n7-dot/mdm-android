package com.mdm.agent.api

import com.mdm.agent.models.*
import retrofit2.Response
import retrofit2.http.*

/**
 * Interface de comunicação com a API do painel MDM.
 * Usa endpoints REST dedicados para o agente (não tRPC).
 */
interface MDMApiService {

    /**
     * Registra/cadastra o dispositivo no servidor MDM.
     */
    @POST("api/agent/enroll")
    suspend fun enrollDevice(
        @Body request: EnrollmentRequest
    ): Response<EnrollmentResponse>

    /**
     * Envia check-in periódico com informações do dispositivo.
     * Retorna comandos pendentes e políticas atualizadas.
     */
    @POST("api/agent/checkin")
    suspend fun checkIn(
        @Header("Authorization") token: String,
        @Body request: CheckInRequest
    ): Response<CheckInResponse>

    /**
     * Envia resultado da execução de um comando.
     */
    @POST("api/agent/command-result")
    suspend fun sendCommandResult(
        @Header("Authorization") token: String,
        @Body request: CommandResultRequest
    ): Response<CommandResultResponse>

    /**
     * Atualiza a localização do dispositivo.
     */
    @POST("api/agent/location")
    suspend fun updateLocation(
        @Header("Authorization") token: String,
        @Body request: LocationUpdate
    ): Response<LocationResponse>

    /**
     * Verifica se o servidor está acessível (health check).
     */
    @GET("api/agent/ping")
    suspend fun ping(): Response<Map<String, Any>>
}
