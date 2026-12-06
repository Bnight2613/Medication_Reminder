package com.example.test

data class Medication(
    val id: String,
    val name: String,
    val dose: String,
    val time: String, // "HH:mm" 24h
    val remindersEnabled: Boolean = true,
    val lastTakenDate: String? = null // "yyyy-MM-dd"
) {
    fun isTakenToday(today: String): Boolean = lastTakenDate == today
}
