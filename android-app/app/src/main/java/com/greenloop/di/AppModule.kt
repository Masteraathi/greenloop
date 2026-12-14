package com.greenloop.di

import android.content.Context
import androidx.room.Room
import com.greenloop.BuildConfig
import com.greenloop.data.local.GreenLoopDatabase
import com.greenloop.data.local.ProductCacheDao
import com.greenloop.data.local.SessionPreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        val dispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideSessionPrefs(@ApplicationContext context: Context): SessionPreferences =
        SessionPreferences(context)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GreenLoopDatabase =
        Room.databaseBuilder(context, GreenLoopDatabase::class.java, "greenloop.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideProductDao(db: GreenLoopDatabase): ProductCacheDao = db.productDao()
}
