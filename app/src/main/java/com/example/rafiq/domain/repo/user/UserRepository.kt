package com.example.rafiq.domain.repo.user

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.rafiq.data.local.user.User
import com.example.rafiq.data.local.user.UserDao
import com.example.rafiq.data.model.user.UserRequest
import com.example.rafiq.data.model.user.UserResponse
import com.example.rafiq.data.auth.LoginRequest
import com.example.rafiq.data.auth.PrefsManager
import com.example.rafiq.data.remote.ForgotPasswordRequest
import com.example.rafiq.data.remote.ForgotPasswordResponse
import com.example.rafiq.data.remote.VisionaryServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserRepository @Inject constructor(
    private val apiService: VisionaryServices,
    val userDao: UserDao,
    private val prefsManager: PrefsManager
) {
    suspend fun forgotPassword(forgotPasswordRequest: ForgotPasswordRequest): Response<ForgotPasswordResponse> {
        return apiService.forgotPassword(forgotPasswordRequest)
    }

    suspend fun login(phoneNumber: String, password: String): Response<UserResponse> {
        return try {
            val loginRequest = LoginRequest(phone_number = phoneNumber, password = password)
            Log.d("UserRepository", "Attempting login with phone: $phoneNumber")
            val response = apiService.loginUser(loginRequest)
            Log.d("UserRepository", "Login API response: $response")

            if (response.isSuccessful && response.body() != null) {
                val authResponse = response.body()!!
                if (authResponse.success && authResponse.data != null) {
                    val token = authResponse.data.data?.token
                    val userResponse = authResponse.data.data?.user

                    prefsManager.authToken = token
                    if (userResponse != null) {
                        prefsManager.userId = userResponse.id
                        withContext(Dispatchers.IO) {
                            val rowsUpdated = userDao.updateUser(
                                userId = userResponse.id,
                                name = userResponse.name ?: "Unknown",
                                phoneNumber = userResponse.phoneNumber,
                                age = userResponse.age,
                                mac = userResponse.mac,
                                image = userResponse.image,
                                isnavigate = userResponse.isnavigate,
                                isDanger = userResponse.is_danger
                            )
                            Log.d("UserRepository", "Login Room update rows: $rowsUpdated for userId: ${userResponse.id}")
                            if (rowsUpdated == 0) {
                                Log.w("UserRepository", "No user updated in Room, inserting new user")
                                userDao.insertUser(mapUserResponseToUser(userResponse))
                                val userInDb = userDao.getUser(userResponse.id)
                                Log.d("UserRepository", "Inserted user: $userInDb")
                            }
                            val userInDb = userDao.getUser(userResponse.id)
                            Log.d("UserRepository", "Post-login Room state: $userInDb")
                        }
                    }
                    return Response.success(userResponse)
                }
            }
            handleErrorResponse(response.code(), response.errorBody()?.string() ?: "Login failed")
        } catch (e: Exception) {
            Log.e("UserRepository", "Login exception: ${e.message}", e)
            handleExceptionResponse(e)
        }
    }

    suspend fun register(userRequest: UserRequest): Response<UserResponse> {
        return try {
            Log.d("UserRepository", "Attempting register with request: $userRequest")
            val response = apiService.registerUser(userRequest)
            Log.d("UserRepository", "Register API response: $response")

            if (response.isSuccessful && response.body() != null) {
                val authResponse = response.body()!!
                if (authResponse.success && authResponse.data != null && authResponse.data.data?.user != null) {
                    prefsManager.authToken = authResponse.data.data.token
                    val userResponse = authResponse.data.data.user
                    prefsManager.userId = userResponse.id

                    withContext(Dispatchers.IO) {
                        val rowsUpdated = userDao.updateUser(
                            userId = userResponse.id,
                            name = userResponse.name ?: "Unknown",
                            phoneNumber = userResponse.phoneNumber,
                            age = userResponse.age,
                            mac = userResponse.mac,
                            image = userResponse.image,
                            isnavigate = userResponse.isnavigate,
                            isDanger = userResponse.is_danger
                        )
                        Log.d("UserRepository", "Register Room update rows: $rowsUpdated for userId: ${userResponse.id}")
                        if (rowsUpdated == 0) {
                            Log.w("UserRepository", "No user updated in Room, inserting new user")
                            userDao.insertUser(mapUserResponseToUser(userResponse))
                            val userInDb = userDao.getUser(userResponse.id)
                            Log.d("UserRepository", "Inserted user: $userInDb")
                        }
                        val userInDb = userDao.getUser(userResponse.id)
                        Log.d("UserRepository", "Post-register Room state: $userInDb")
                    }
                    return Response.success(userResponse)
                }
            }
            handleErrorResponse(response.code(), response.errorBody()?.string() ?: "Registration failed")
        } catch (e: Exception) {
            Log.e("UserRepository", "Register exception: ${e.message}", e)
            handleExceptionResponse(e)
        }
    }

    fun getCurrentUser(): Int {
        val userId = prefsManager.userId
        if (userId == -1) {
            throw IllegalStateException("User not logged in")
        }
        return userId
    }

    fun isUserLoggedIn(): Boolean {
        return prefsManager.authToken != null && prefsManager.userId != -1
    }

    suspend fun deleteAccount(userId: Int): Boolean {
        return try {
            val token = prefsManager.authToken ?: throw IllegalStateException("Auth token is null")
            val authToken = "Bearer $token"
            val response = apiService.deleteUser(authToken, userId)
            Log.d("UserRepository", "Delete account API response: $response")

            if (response.isSuccessful) {
                prefsManager.clearAuthData()
                withContext(Dispatchers.IO) {
                    userDao.deleteAllUsers()
                    Log.d("UserRepository", "Cleared all users from Room")
                }
                return true
            } else {
                throw Exception("Failed to delete account: ${response.code()}")
            }
        } catch (e: Exception) {
            Log.e("UserRepository", "Delete account exception: ${e.message}", e)
            throw e
        }
    }

    suspend fun clearLocalUserData() {
        withContext(Dispatchers.IO) {
            userDao.deleteAllUsers()
            Log.d("UserRepository", "Cleared all users from Room")
        }
    }

    suspend fun fetchCurrentUser(): UserResponse {
        return try {
            val userId = getCurrentUser()
            val user = userDao.getUser(userId)
            Log.d("UserRepository", "Local user from Room: $user")

            val token = prefsManager.authToken ?: throw IllegalStateException("No auth token available")
            val authToken = "Bearer $token"
            var lastException: Exception? = null
            repeat(3) { attempt ->
                try {
                    val response = apiService.getCurrentUser(authToken)
                    Log.d("UserRepository", "Fetch current user API response: $response")
                    if (response.isSuccessful && response.body() != null) {
                        val apiResponse = response.body()!!
                        if (apiResponse.success && apiResponse.data != null) {
                            val userResponse = apiResponse.data

                            withContext(Dispatchers.IO) {
                                val rowsUpdated = userDao.updateUser(
                                    userId = userResponse.id,
                                    name = userResponse.name ?: "Unknown",
                                    phoneNumber = userResponse.phoneNumber,
                                    age = userResponse.age,
                                    mac = userResponse.mac,
                                    image = userResponse.image,
                                    isnavigate = userResponse.isnavigate,
                                    isDanger = userResponse.is_danger
                                )
                                Log.d("UserRepository", "Fetch Room update rows: $rowsUpdated for userId: ${userResponse.id}")
                                if (rowsUpdated == 0) {
                                    Log.w("UserRepository", "No user updated in Room, inserting new user")
                                    userDao.insertUser(mapUserResponseToUser(userResponse))
                                    val userInDb = userDao.getUser(userResponse.id)
                                    Log.d("UserRepository", "Inserted user: $userInDb")
                                }
                                val userInDb = userDao.getUser(userResponse.id)
                                Log.d("UserRepository", "Post-fetch Room state: $userInDb")
                            }
                            return userResponse
                        }
                    }
                    throw IOException("Failed to fetch user: ${response.errorBody()?.string()}")
                } catch (e: Exception) {
                    lastException = e
                    Log.w("UserRepository", "Retry attempt ${attempt + 1} failed for fetch user: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1)) // Backoff
                }
            }
            throw lastException ?: Exception("Failed to fetch user after retries")
        } catch (e: Exception) {
            Log.e("UserRepository", "Fetch current user exception: ${e.message}", e)
            val userId = try { getCurrentUser() } catch (e: Exception) { -1 }
            if (userId != -1) {
                val user = userDao.getUser(userId)
                if (user != null) {
                    Log.d("UserRepository", "Returning local user data after exception")
                    return UserResponse(
                        id = user.id,
                        name = user.name,
                        phoneNumber = user.phoneNumber ?: "",
                        age = user.age,
                        mac = user.mac,
                        image = user.image,
                        isnavigate = user.isnavigate,
                        is_danger = user.isDanger
                    )
                }
            }
            throw e
        }
    }

    suspend fun updateUser(userId: Int, userRequest: UserRequest, context: Context): Result<UserResponse> {
        return try {
            val token = prefsManager.authToken ?: throw IllegalStateException("No auth token available")
            val authToken = "Bearer $token"
            Log.d("UserRepository", "Attempting update user with userId: $userId, request: $userRequest")

            var finalImageUrl: String? = userRequest.image
            if (userRequest.image?.startsWith("content://") == true) {
                val imageUri = Uri.parse(userRequest.image)
                val imagePart = createImagePart(context, imageUri)
                val response = apiService.uploadImage(authToken, imagePart)
                if (response.isSuccessful && response.body()?.data != null) {
                    finalImageUrl = response.body()!!.data.imageUrl
                } else {
                    throw IOException("Failed to upload image: ${response.errorBody()?.string()}")
                }
            }

            // Build a map with only non-null and non-empty fields
            val updateData = mutableMapOf<String, Any?>().apply {
                userRequest.name?.takeIf { it.isNotEmpty() }?.let { put("name", it) }
                userRequest.password?.takeIf { it.isNotEmpty() }?.let { put("password", it) }
                userRequest.age?.let { put("age", it) }
                userRequest.mac?.takeIf { it.isNotEmpty() }?.let { put("mac", it) }
                userRequest.phoneNumber?.takeIf { it.isNotEmpty() }?.let { put("phone_number", it) }
                finalImageUrl?.let { put("image", it) }
                userRequest.isnavigate?.let { put("isnavigate", it) }
                userRequest.is_danger?.let { put("is_danger", it) }
            }

            if (updateData.isEmpty()) {
                return Result.failure(IllegalArgumentException("No valid fields to update"))
            }

            var lastException: Exception? = null
            var response: Response<UserResponse>? = null
            repeat(3) { attempt ->
                try {
                    response = apiService.updateUser(authToken, userId, updateData)
                    Log.d("UserRepository", "Update user API response: $response")
                    if (response!!.isSuccessful && response!!.body() != null) {
                        val updatedUser = response!!.body()!!
                        Log.d("UserRepository", "Updated user from API: $updatedUser")

                        withContext(Dispatchers.IO) {
                            val rowsUpdated = userDao.updateUser(
                                userId = userId,
                                name = updatedUser.name ?: updateData["name"] as? String,
                                phoneNumber = updatedUser.phoneNumber ?: updateData["phone_number"] as? String,
                                age = updatedUser.age ?: updateData["age"] as? Int,
                                mac = updatedUser.mac ?: updateData["mac"] as? String,
                                image = updatedUser.image,
                                isnavigate = updatedUser.isnavigate,
                                isDanger = updatedUser.is_danger
                            )
                            Log.d("UserRepository", "Update Room update rows: $rowsUpdated for userId: $userId")
                            if (rowsUpdated == 0) {
                                Log.w("UserRepository", "No user updated in Room, inserting new user")
                                userDao.insertUser(
                                    User(
                                        id = userId,
                                        name = updatedUser.name ?: updateData["name"] as? String ?: "Unknown",
                                        phoneNumber = updatedUser.phoneNumber ?: updateData["phone_number"] as? String,
                                        age = updatedUser.age ?: updateData["age"] as? Int,
                                        mac = updatedUser.mac ?: updateData["mac"] as? String,
                                        image = updatedUser.image,
                                        isnavigate = updatedUser.isnavigate,
                                        isDanger = updatedUser.is_danger
                                    )
                                )
                                val userInDb = userDao.getUser(userId)
                                Log.d("UserRepository", "Inserted user: $userInDb")
                            }
                            val userInDb = userDao.getUser(userId)
                            Log.d("UserRepository", "Post-update Room state: $userInDb")
                        }
                        return@repeat
                    } else {
                        throw IOException("Failed to update user: ${response!!.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w("UserRepository", "Retry attempt ${attempt + 1} failed for update user: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1))
                }
            }
            if (response != null && response!!.isSuccessful) {
                return Result.success(response!!.body()!!)
            }
            throw lastException ?: IOException("Failed to update user after retries")
        } catch (e: Exception) {
            Log.e("UserRepository", "Update user exception: ${e.message}", e)
            return Result.failure(e)
        }
    }

    private fun createImagePart(context: Context, uri: Uri): MultipartBody.Part {
        val inputStream = context.contentResolver.openInputStream(uri)
        val byteArray = inputStream?.use { it.readBytes() }
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        val requestBody = byteArray?.toRequestBody(mimeType.toMediaTypeOrNull())
        val extension = when (mimeType) {
            "image/png" -> ".png"
            "image/jpeg", "image/jpg" -> ".jpg"
            else -> ".jpg"
        }
        return MultipartBody.Part.createFormData("image", "image$extension", requestBody!!)
    }

    fun observeUser(userId: Int): Flow<User?> {
        Log.d("UserRepository", "Observing user with userId: $userId")
        return userDao.observeUserFlow(userId)
    }

    private fun mapUserResponseToUser(userResponse: UserResponse): User {
        return User(
            id = userResponse.id,
            name = userResponse.name ?: "Unknown",
            phoneNumber = userResponse.phoneNumber,
            age = userResponse.age,
            mac = userResponse.mac,
            image = userResponse.image,
            isnavigate = userResponse.isnavigate,
            isDanger = userResponse.is_danger
        )
    }

    private fun <T> handleErrorResponse(code: Int, message: String): Response<T> {
        Log.e("UserRepository", "Error response: code=$code, message=$message")
        return Response.error(
            code,
            ResponseBody.create(
                "application/json".toMediaTypeOrNull(),
                "{\"error\":\"$message\"}"
            )
        )
    }

    private fun <T> handleExceptionResponse(e: Exception): Response<T> {
        Log.e("UserRepository", "Exception: ${e.message}", e)
        return Response.error(
            500,
            ResponseBody.create(
                "application/json".toMediaTypeOrNull(),
                "{\"error\":\"${e.message ?: "Unknown error"}\"}"
            )
        )
    }

    suspend fun syncNavigateState(userId: Int, isNavigate: Boolean): Result<Boolean> {
        return try {
            // First update local database to ensure UI responds immediately
            val localSuccess = updateLocalUser(userId, isNavigate)
            Log.d(TAG, "Local navigation state updated: $localSuccess, isNavigate=$isNavigate")

            // Then update the API
            val token = prefsManager.authToken ?: throw IllegalStateException("No auth token available")
            val authToken = "Bearer $token"

            // Create a map with only the field we want to update
            val updateData = mapOf("isnavigate" to isNavigate)

            var success = false
            var lastException: Exception? = null

            // Retry logic for API reliability
            repeat(3) { attempt ->
                try {
                    val response = apiService.updateUser(authToken, userId, updateData)
                    if (response.isSuccessful && response.body() != null) {
                        Log.d(TAG, "API navigation state updated: isnavigate=$isNavigate")

                        // Update local cache with response from server to ensure consistency
                        val updatedUser = response.body()!!
                        withContext(Dispatchers.IO) {
                            userDao.updateUser(
                                userId = updatedUser.id,
                                name = updatedUser.name ?: "Unknown",
                                phoneNumber = updatedUser.phoneNumber,
                                age = updatedUser.age,
                                mac = updatedUser.mac,
                                image = updatedUser.image,
                                isnavigate = updatedUser.isnavigate,
                                isDanger = updatedUser.is_danger
                            )
                        }

                        success = true
                        return@repeat
                    } else {
                        throw IOException("Failed to sync navigation state: ${response.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w(TAG, "Retry attempt ${attempt + 1} failed for sync navigate: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1))
                }
            }

            if (success) {
                Result.success(true)
            } else {
                throw lastException ?: IOException("Failed to sync navigation state after retries")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Sync navigation state exception: ${e.message}", e)
            Result.failure(e)
        }
    }

    private suspend fun updateLocalUser(userId: Int, isNavigate: Boolean): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                val currentUser = userDao.getUser(userId)

                val rowsUpdated = if (currentUser != null) {
                    // Keep existing values, only update isnavigate
                    userDao.updateUser(
                        userId = userId,
                        name = currentUser.name,
                        phoneNumber = currentUser.phoneNumber,
                        age = currentUser.age,
                        mac = currentUser.mac,
                        image = currentUser.image,
                        isnavigate = isNavigate,
                        isDanger = currentUser.isDanger
                    )
                } else {
                    // Create minimal user entry if none exists
                    userDao.updateUser(
                        userId = userId,
                        name = "Unknown",
                        phoneNumber = null,
                        age = null,
                        mac = null,
                        image = null,
                        isnavigate = isNavigate,
                        isDanger = null
                    )
                }

                Log.d(TAG, "Local update for isnavigate=$isNavigate, rows updated: $rowsUpdated")
                rowsUpdated > 0
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating local user: ${e.message}", e)
            false
        }
    }

    suspend fun startIsNavigateObserver(userId: Int) {
        userDao.observeIsNavigate(userId).collect { isNavigate ->
            if (isNavigate != null) {
                val currentUser = userDao.getUser(userId)
                if (currentUser?.isnavigate != isNavigate) { // Only proceed if value changed
                    Log.d(TAG, "isnavigate changed to $isNavigate for userId: $userId")
                    val result = syncNavigateState(userId = userId, isNavigate = isNavigate)

                    result.onSuccess {
                        Log.d(TAG, "isnavigate sync completed for userId: $userId")
                    }.onFailure { error ->
                        Log.e(TAG, "Failed to sync isnavigate: ${error.message}")
                    }
                }
            }
        }
    }

    suspend fun getLocal(userId: Int): UserResponse? {
        return withContext(Dispatchers.IO) {
            try {
                val user = userDao.getUser(userId)
                Log.d(TAG, "Retrieved local user for userId: $userId, user: $user")
                if (user != null) {
                    UserResponse(
                        id = user.id,
                        name = user.name,
                        phoneNumber = user.phoneNumber ?: "",
                        age = user.age,
                        mac = user.mac,
                        image = user.image,
                        isnavigate = user.isnavigate,
                        is_danger = user.isDanger
                    )
                } else {
                    Log.w(TAG, "No local user found for userId: $userId")
                    null
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching local user: ${e.message}", e)
                null
            }
        }
    }

    suspend fun updateLocalNavigateState(userId: Int, isNavigate: Boolean) {
        // Direct update to the local database without waiting for remote sync
        try {
            val updateResult = userDao.updateIsNavigate(userId, isNavigate)
            if (updateResult > 0) {
                Log.d("UserRepository", "Local navigation state updated successfully to: $isNavigate")
            } else {
                Log.w("UserRepository", "Local navigation state update affected 0 rows, userId: $userId")
            }
        } catch (e: Exception) {
            Log.e("UserRepository", "Error updating local navigation state: ${e.message}", e)
            throw e
        }
    }

    companion object {
        private const val TAG = "UserRepository"
    }

    suspend fun syncDangerState(userId: Int, isDanger: Boolean): Result<Boolean> {
        return try {
            // Update local database immediately
            val localSuccess = updateLocalDanger(userId, isDanger)
            Log.d(TAG, "Local danger state updated: $localSuccess, isDanger=$isDanger")

            // Update the API
            val token = prefsManager.authToken ?: throw IllegalStateException("No auth token available")
            val authToken = "Bearer $token"

            val updateData = mapOf("is_danger" to isDanger)

            var success = false
            var lastException: Exception? = null

            repeat(3) { attempt ->
                try {
                    val response = apiService.updateUser(authToken, userId, updateData)
                    if (response.isSuccessful && response.body() != null) {
                        Log.d(TAG, "API danger state updated: isDanger=$isDanger")

                        val updatedUser = response.body()!!
                        withContext(Dispatchers.IO) {
                            userDao.updateUser(
                                userId = updatedUser.id,
                                name = updatedUser.name ?: "Unknown",
                                phoneNumber = updatedUser.phoneNumber,
                                age = updatedUser.age,
                                mac = updatedUser.mac,
                                image = updatedUser.image,
                                isnavigate = updatedUser.isnavigate,
                                isDanger = updatedUser.is_danger
                            )
                        }

                        success = true
                        return@repeat
                    } else {
                        throw IOException("Failed to sync danger state: ${response.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    lastException = e
                    Log.w(TAG, "Retry attempt ${attempt + 1} failed for sync danger: ${e.message}")
                    if (attempt < 2) delay(1000L * (attempt + 1))
                }
            }

            if (success) {
                Result.success(true)
            } else {
                throw lastException ?: IOException("Failed to sync danger state after retries")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Sync danger state exception: ${e.message}", e)
            Result.failure(e)
        }
    }

    private suspend fun updateLocalDanger(userId: Int, isDanger: Boolean): Boolean {
        return try {
            withContext(Dispatchers.IO) {
                val currentUser = userDao.getUser(userId)
                val rowsUpdated = if (currentUser != null) {
                    userDao.updateUser(
                        userId = userId,
                        name = currentUser.name,
                        phoneNumber = currentUser.phoneNumber,
                        age = currentUser.age,
                        mac = currentUser.mac,
                        image = currentUser.image,
                        isnavigate = currentUser.isnavigate,
                        isDanger = isDanger
                    )
                } else {
                    userDao.updateUser(
                        userId = userId,
                        name = "Unknown",
                        phoneNumber = null,
                        age = null,
                        mac = null,
                        image = null,
                        isnavigate = null,
                        isDanger = isDanger
                    )
                }
                Log.d(TAG, "Local update for isDanger=$isDanger, rows updated: $rowsUpdated")
                rowsUpdated > 0
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating local danger: ${e.message}", e)
            false
        }
    }
}