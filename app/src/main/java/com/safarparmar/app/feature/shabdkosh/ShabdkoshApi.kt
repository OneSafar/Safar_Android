package com.safarparmar.app.feature.shabdkosh

import androidx.annotation.Keep
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface ShabdkoshApi {
    @GET("shabdkosh/today")
    suspend fun today(): Response<ShabdkoshDay>

    @POST("shabdkosh/vote")
    suspend fun vote(@Body request: ShabdkoshVoteRequest): Response<ShabdkoshVote>
}

@Keep
data class ShabdkoshWord(val id: String, val word: String, val meaning: String, val example: String) : java.io.Serializable

@Keep
data class ShabdkoshResult(
    val words: List<ShabdkoshWord>,
    val winningVotes: Int,
    val totalVotes: Int,
    val yourPickWon: Boolean,
)

@Keep
data class ShabdkoshDay(
    val date: String,
    val closesAt: String,
    val serverTime: String,
    val words: List<ShabdkoshWord>,
    val votedWordId: String?,
    val yesterday: ShabdkoshResult?,
)

@Keep
data class ShabdkoshVoteRequest(val date: String, val wordId: String)

@Keep
data class ShabdkoshVote(val votedWordId: String)
