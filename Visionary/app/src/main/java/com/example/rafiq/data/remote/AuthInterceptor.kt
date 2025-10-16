//// AuthInterceptor.kt
//package com.example.visionary.data.remote
//
//import com.example.visionary.data.auth.PrefsManager
//import okhttp3.Interceptor
//import okhttp3.Response
//import javax.inject.Inject
//
//class AuthInterceptor @Inject constructor(
//    private val prefsManager: PrefsManager
//) : Interceptor {
//    override fun intercept(chain: Interceptor.Chain): Response {
//        val request = chain.request().newBuilder().apply {
//            prefsManager.authToken?.let { token ->
//                addHeader("Authorization", "Bearer $token")
//            }
//        }.build()
//        return chain.proceed(request)
//    }
//}