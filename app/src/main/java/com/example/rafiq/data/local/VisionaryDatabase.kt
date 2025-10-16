package com.example.rafiq.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.rafiq.data.local.contact.Contact
import com.example.rafiq.data.local.contact.ContactDao
import com.example.rafiq.data.local.phoneNumber.PhoneNumber
import com.example.rafiq.data.local.phoneNumber.PhoneNumberDao
import com.example.rafiq.data.local.user.User
import com.example.rafiq.data.local.user.UserDao

@Database(
    entities = [User::class, Contact::class, PhoneNumber::class],
    version = 15,
    exportSchema = false
)
abstract class VisionaryDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun contactDao(): ContactDao
    abstract fun phoneNumberDao(): PhoneNumberDao

    companion object {
        @Volatile
        private var INSTANCE: VisionaryDatabase? = null

        fun getInstance(context: Context): VisionaryDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): VisionaryDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                VisionaryDatabase::class.java,
                "visionary_database"
            )
                .fallbackToDestructiveMigration()
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // You can add database seeding here if needed
                    }
                })
                .build()
        }
    }
}
