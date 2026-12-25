package com.chataven.android.di

import android.content.Context
import androidx.room.Room
import com.chataven.android.data.local.ChatAvenDatabase
import com.chataven.android.data.local.ChatDao
import com.chataven.android.data.local.CloudBuildDao
import com.chataven.android.data.local.McpServerDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ChatAvenDatabase =
        Room.databaseBuilder(context, ChatAvenDatabase::class.java, "chataven.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideChatDao(db: ChatAvenDatabase): ChatDao = db.chatDao()
    @Provides fun provideCloudBuildDao(db: ChatAvenDatabase): CloudBuildDao = db.cloudBuildDao()
    @Provides fun provideMcpServerDao(db: ChatAvenDatabase): McpServerDao = db.mcpServerDao()
}
