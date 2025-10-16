package com.example.rafiq.data.remote

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.example.rafiq.data.local.VisionaryDatabase
import com.example.rafiq.data.local.contact.ContactDao
import com.example.rafiq.data.local.phoneNumber.PhoneNumberDao
import com.example.rafiq.data.local.user.UserDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RoomModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VisionaryDatabase {
        return VisionaryDatabase.getInstance(context)
    }

    @Provides
    fun provideUserDao(database: VisionaryDatabase): UserDao = database.userDao()

    @Provides
    fun provideContactDao(database: VisionaryDatabase): ContactDao = database.contactDao()

    @Provides
    fun providePhoneNumberDao(database: VisionaryDatabase): PhoneNumberDao = database.phoneNumberDao()
}
