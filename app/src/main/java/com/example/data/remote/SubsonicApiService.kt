package com.example.data.remote

import com.example.data.local.ServerProfileEntity
import com.example.data.model.SubsonicEnvelope
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.QueryMap
import java.util.concurrent.TimeUnit

interface SubsonicApiService {

    @GET("rest/ping.view")
    suspend fun ping(@QueryMap auth: Map<String, String>): SubsonicEnvelope

    @GET("rest/getAlbumList2.view")
    suspend fun getAlbumList2(
        @QueryMap auth: Map<String, String>,
        @Query("type") type: String = "alphabeticalByName",
        @Query("size") size: Int = 200,
        @Query("offset") offset: Int = 0
    ): SubsonicEnvelope

    @GET("rest/getArtists.view")
    suspend fun getArtists(@QueryMap auth: Map<String, String>): SubsonicEnvelope

    @GET("rest/getArtist.view")
    suspend fun getArtist(
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET("rest/getAlbum.view")
    suspend fun getAlbum(
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET("rest/getMusicDirectory.view")
    suspend fun getMusicDirectory(
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET("rest/getPlaylists.view")
    suspend fun getPlaylists(@QueryMap auth: Map<String, String>): SubsonicEnvelope

    @GET("rest/getPlaylist.view")
    suspend fun getPlaylist(
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET("rest/createPlaylist.view")
    suspend fun createPlaylist(
        @QueryMap auth: Map<String, String>,
        @Query("name") name: String,
        @Query("songId") songIds: List<String> = emptyList()
    ): SubsonicEnvelope

    @GET("rest/updatePlaylist.view")
    suspend fun updatePlaylist(
        @QueryMap auth: Map<String, String>,
        @Query("playlistId") playlistId: String,
        @Query("name") name: String? = null,
        @Query("songIdToAdd") songIdsToAdd: List<String> = emptyList(),
        @Query("songIndexToRemove") songIndicesToRemove: List<Int> = emptyList()
    ): SubsonicEnvelope

    @GET("rest/deletePlaylist.view")
    suspend fun deletePlaylist(
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET("rest/getStarred2.view")
    suspend fun getStarred2(@QueryMap auth: Map<String, String>): SubsonicEnvelope

    @GET("rest/star.view")
    suspend fun star(
        @QueryMap auth: Map<String, String>,
        @Query("id") songId: String? = null,
        @Query("albumId") albumId: String? = null,
        @Query("artistId") artistId: String? = null
    ): SubsonicEnvelope

    @GET("rest/unstar.view")
    suspend fun unstar(
        @QueryMap auth: Map<String, String>,
        @Query("id") songId: String? = null,
        @Query("albumId") albumId: String? = null,
        @Query("artistId") artistId: String? = null
    ): SubsonicEnvelope

    @GET("rest/search3.view")
    suspend fun search3(
        @QueryMap auth: Map<String, String>,
        @Query("query") query: String,
        @Query("artistCount") artistCount: Int = 20,
        @Query("albumCount") albumCount: Int = 30,
        @Query("songCount") songCount: Int = 50
    ): SubsonicEnvelope

    @GET("rest/getLyricsBySongId.view")
    suspend fun getLyricsBySongId(
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String
    ): SubsonicEnvelope

    @GET("rest/getLyrics.view")
    suspend fun getLyrics(
        @QueryMap auth: Map<String, String>,
        @Query("artist") artist: String?,
        @Query("title") title: String?
    ): SubsonicEnvelope

    @GET("rest/scrobble.view")
    suspend fun scrobble(
        @QueryMap auth: Map<String, String>,
        @Query("id") id: String,
        @Query("time") timeMs: Long? = null,
        @Query("submission") submission: Boolean = true
    ): SubsonicEnvelope
}

class SubsonicClientFactory {

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val cache = mutableMapOf<String, SubsonicApiService>()

    @Synchronized
    fun createFor(server: ServerProfileEntity): SubsonicApiService {
        val normalized = SubsonicAuth.normalizeBaseUrl(server.baseUrl)
            ?: throw IllegalArgumentException("无效的服务器地址")
        val baseWithSlash = "$normalized/"
        return cache.getOrPut(baseWithSlash) {
            Retrofit.Builder()
                .baseUrl(baseWithSlash)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(SubsonicApiService::class.java)
        }
    }

    @Synchronized
    fun createForBaseUrl(rawUrl: String): SubsonicApiService {
        val normalized = SubsonicAuth.normalizeBaseUrl(rawUrl)
            ?: throw IllegalArgumentException("无效的服务器地址，请以 http:// 或 https:// 开头")
        val baseWithSlash = "$normalized/"
        return cache.getOrPut(baseWithSlash) {
            Retrofit.Builder()
                .baseUrl(baseWithSlash)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(SubsonicApiService::class.java)
        }
    }
}
