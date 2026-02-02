package com.example.oppositrack

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform