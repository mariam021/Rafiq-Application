package com.example.rafiq.data.model

data class ApiResponse<T>(
    val success: Boolean,
    val message: String,
    val data: T,
    val pagination: PaginationInfo? = null
)

data class PaginationInfo(
    val total: Int,
    val page: Int,
    val limit: Int,
    val pages: Int
)