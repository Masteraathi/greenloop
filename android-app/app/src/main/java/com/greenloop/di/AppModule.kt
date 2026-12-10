package com.greenloop.di

import android.content.Context
import androidx.room.Room
import com.greenloop.BuildConfig
import com.greenloop.data.local.GreenLoopDatabase
import com.greenloop.data.local.ProductCacheDao
import com.greenloop.data.local.TokenStore
import com.greenloop.data.remote.GreenLoopApi
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(tokenStore: TokenStore): OkHttpClient {
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                val token = runBlocking { tokenStore.getToken() }
                val req = if (token != null) {
                    chain.request().newBuilder()
                        .addHeader("Authorization", "Bearer $token")
                        .build()
                } else {
                    chain.request()
                }
                chain.proceed(req)
            }
            .addInterceptor(logger)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideGreenLoopApi(retrofit: Retrofit): GreenLoopApi =
        retrofit.create(GreenLoopApi::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GreenLoopDatabase {
        return Room.databaseBuilder(context, GreenLoopDatabase::class.java, "greenloop.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideProductCacheDao(db: GreenLoopDatabase): ProductCacheDao = db.productCacheDao()
}
