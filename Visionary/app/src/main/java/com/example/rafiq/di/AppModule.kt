package com.example.rafiq.di

import android.content.Context
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.data.local.user.UserDao
import com.example.rafiq.data.remote.VisionaryServices
import com.example.rafiq.domain.repo.user.UserRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun providePrefsManager(@ApplicationContext context: Context): PrefsManager {
        return PrefsManager(context)
    }

    @Provides
    @Singleton
    fun provideUserRepository(
        apiService: VisionaryServices,
        userDao: UserDao,
        prefsManager: PrefsManager
    ): UserRepository {
        return UserRepository(apiService, userDao, prefsManager)
    }
}