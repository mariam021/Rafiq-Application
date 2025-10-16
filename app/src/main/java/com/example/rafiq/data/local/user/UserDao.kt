package com.example.rafiq.data.local.user

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.rafiq.data.local.relations.UserWithContactsAndPhoneNumbers
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User): Long

    @Query("""
    UPDATE users 
    SET name = COALESCE(:name, name),
        phone_number = COALESCE(:phoneNumber, phone_number),
        age = COALESCE(:age, age),
        mac = COALESCE(:mac, mac),
        image = COALESCE(:image, image),
        isnavigate = COALESCE(:isnavigate, isnavigate),
        is_danger = COALESCE(:isDanger, is_danger)
    WHERE id = :userId
""")
    suspend fun updateUser(
        userId: Int,
        name: String? = null,
        phoneNumber: String? = null,
        age: Int? = null,
        mac: String? = null,
        image: String? = null,
        isnavigate: Boolean? = null,
        isDanger: Boolean? = null
    ): Int

    @Query("SELECT * FROM users WHERE id = :userId")
    suspend fun getUser(userId: Int): User?

    @Query("UPDATE users SET is_danger = :isDanger WHERE id = :userId")
    suspend fun updateIsDanger(userId: Int, isDanger: Boolean): Int

    @Query("SELECT is_danger FROM users WHERE id = :userId")
    fun observeIsDanger(userId: Int): Flow<Boolean?>

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUser(userId: Int): Int

    @Query("SELECT * FROM users WHERE name = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): User?

    @Transaction
    @Query("SELECT * FROM users WHERE id = :userId")
    suspend fun getUserWithContactsAndPhoneNumbers(userId: Int): UserWithContactsAndPhoneNumbers?

    @Query("DELETE FROM users")
    suspend fun deleteAllUsers()

    @Query("SELECT * FROM users WHERE id = :userId")
    fun observeUser(userId: Int): LiveData<User?>

    @Query("SELECT * FROM users WHERE id = :userId")
    fun observeUserFlow(userId: Int): Flow<User?>

    @Query("SELECT isnavigate FROM users WHERE id = :userId")
    fun observeIsNavigate(userId: Int): Flow<Boolean?>

    @Query("UPDATE users SET isnavigate = :isNavigate WHERE id = :userId")
    suspend fun updateIsNavigate(userId: Int, isNavigate: Boolean): Int
}