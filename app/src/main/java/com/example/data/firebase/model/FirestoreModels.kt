package com.example.data.firebase.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val xp: Int = 0,
    val level: Int = 1,
    val currentStreak: Int = 0,
    val completedTasksCount: Int = 0,
    val evaluatedTasksCount: Int = 0,
    val criticalTasksSolved: Int = 0,
    val totalFocusMinutes: Int = 0,
    val calendarSyncEnabled: Boolean = false,
    val planTier: String = "free",
    @get:PropertyName("isPro")
    @field:PropertyName("isPro")
    val isPro: Boolean = false,
    val subscriptionStatus: String = "inactive",
    val subscriptionProductId: String = "",
    val streakShields: Int = 0,
    val customFocusMinutes: Int = 25,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FirestoreTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Geral",
    val gravity: Int = 3,
    val urgency: Int = 3,
    val trend: Int = 3,
    val gutScore: Int = 27,
    @get:PropertyName("isCompleted")
    @field:PropertyName("isCompleted")
    val isCompleted: Boolean = false,
    val calendarEventId: String = "",
    val scheduledDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class FirestoreBillingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val orderId: String = "",
    val purchaseType: String = "subs",
    val status: String = "acknowledged",
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
