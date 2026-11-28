package com.example.data.firebase.repository

import com.example.billing.BillingProducts
import com.example.billing.SubscriptionTier
import com.example.billing.VerifiedPurchaseRecord
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.model.FirestoreBillingRecord
import com.example.data.firebase.model.FirestoreTask
import com.example.data.firebase.model.FirestoreUserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google to access Firestore.")
    }

    // Observe user profile real-time
    fun observeUserProfile(userId: String): Flow<FirestoreUserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(FirestoreUserProfile::class.java)
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.GET, "users/$userId")
                throw error
            }

    // Ensure user profile document exists upon login
    suspend fun ensureUserProfile(): FirestoreUserProfile {
        val user = auth.currentUser ?: throw IllegalStateException("No authenticated user")
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()

        if (!snap.exists()) {
            val initialPayload = mapOf(
                "userId" to uid,
                "email" to (user.email ?: ""),
                "displayName" to (user.displayName ?: "Usuário GUTFlow"),
                "photoUrl" to (user.photoUrl?.toString() ?: ""),
                "xp" to 0,
                "level" to 1,
                "currentStreak" to 0,
                "completedTasksCount" to 0,
                "evaluatedTasksCount" to 0,
                "criticalTasksSolved" to 0,
                "totalFocusMinutes" to 0,
                "calendarSyncEnabled" to false,
                "planTier" to SubscriptionTier.FREE.firestoreKey,
                "isPro" to false,
                "subscriptionStatus" to "inactive",
                "subscriptionProductId" to "",
                "streakShields" to 0,
                "customFocusMinutes" to 25,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(initialPayload).await()
            return docRef.get().await().toObject(FirestoreUserProfile::class.java) ?: FirestoreUserProfile(userId = uid)
        } else {
            return snap.toObject(FirestoreUserProfile::class.java) ?: FirestoreUserProfile(userId = uid)
        }
    }

    // Sync validated Google Play Billing entitlement to user profile + audit record
    suspend fun syncSubscriptionPurchase(record: VerifiedPurchaseRecord): String {
        val uid = requireUserId()
        ensureUserProfile()

        val userRef = db.collection("users").document(uid)
        val sanitizedOrderId = record.orderId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val recordDocRef = if (sanitizedOrderId.isNotBlank()) {
            userRef.collection("billingRecords").document(sanitizedOrderId.take(100))
        } else {
            userRef.collection("billingRecords").document()
        }

        val billingPayload = mapOf(
            "userId" to uid,
            "productId" to record.productId,
            "orderId" to record.orderId.take(128),
            "purchaseType" to record.purchaseType,
            "status" to record.status,
            "acknowledged" to record.acknowledged,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        try {
            val existingRecord = recordDocRef.get().await()
            if (existingRecord.exists()) {
                recordDocRef.update(
                    mapOf(
                        "status" to record.status,
                        "acknowledged" to record.acknowledged,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                recordDocRef.set(billingPayload).await()
            }

            userRef.update(
                mapOf(
                    "planTier" to record.tier.firestoreKey,
                    "isPro" to record.tier.isPro,
                    "subscriptionStatus" to if (record.tier.isPro) "active" else "inactive",
                    "subscriptionProductId" to record.productId,
                    "streakShields" to if (record.tier.isPro) BillingProducts.DEFAULT_STREAK_SHIELDS_PRO else 0,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            return recordDocRef.id
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, recordDocRef.path)
            throw e
        }
    }

    // Observe user's billing history records
    fun observeBillingRecords(userId: String): Flow<List<FirestoreBillingRecord>> =
        db.collection("users").document(userId).collection("billingRecords")
            .snapshots()
            .map { snapshot -> snapshot.toObjects(FirestoreBillingRecord::class.java) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, "users/$userId/billingRecords")
                throw error
            }

    // Persist custom Pomodoro focus duration for Pro users
    suspend fun updateCustomFocusMinutes(minutes: Int) {
        val uid = requireUserId()
        val safeMinutes = minutes.coerceIn(5, 90)
        val docRef = db.collection("users").document(uid)
        try {
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "customFocusMinutes" to safeMinutes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // Update profile settings like calendarSyncEnabled
    suspend fun updateCalendarSync(enabled: Boolean) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            docRef.update(
                mapOf(
                    "calendarSyncEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // Observe tasks for authenticated user
    fun observeTasks(userId: String): Flow<List<FirestoreTask>> =
        db.collection("users").document(userId).collection("tasks")
            .snapshots()
            .map { snapshot -> snapshot.toObjects(FirestoreTask::class.java) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                handleFirestoreError(firestoreError ?: error, OperationType.LIST, "users/$userId/tasks")
                throw error
            }

    // Add new task
    suspend fun addTask(
        title: String,
        description: String,
        category: String,
        gravity: Int,
        urgency: Int,
        trend: Int,
        calendarEventId: String = "",
        scheduledDate: String = ""
    ): String {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document()
        val score = gravity * urgency * trend
        val payload = mutableMapOf<String, Any>(
            "userId" to uid,
            "title" to title.trim(),
            "description" to description.trim(),
            "category" to category.ifBlank { "Geral" },
            "gravity" to gravity.coerceIn(1, 5),
            "urgency" to urgency.coerceIn(1, 5),
            "trend" to trend.coerceIn(1, 5),
            "gutScore" to score,
            "isCompleted" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (calendarEventId.isNotBlank()) {
            payload["calendarEventId"] = calendarEventId
        }
        if (scheduledDate.isNotBlank()) {
            payload["scheduledDate"] = scheduledDate
        }

        try {
            docRef.set(payload).await()
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                userRef.update(
                    mapOf(
                        "evaluatedTasksCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            return docRef.id
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    // Update GUT matrix values
    suspend fun updateTaskGUT(
        taskId: String,
        gravity: Int,
        urgency: Int,
        trend: Int
    ) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        val score = gravity * urgency * trend
        try {
            docRef.update(
                mapOf(
                    "gravity" to gravity.coerceIn(1, 5),
                    "urgency" to urgency.coerceIn(1, 5),
                    "trend" to trend.coerceIn(1, 5),
                    "gutScore" to score,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // Complete task and reward XP
    suspend fun completeTask(task: FirestoreTask): Int {
        if (task.isCompleted) return 0
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document(task.id)
        val userRef = db.collection("users").document(uid)
        val xpEarned = task.gutScore + 20

        try {
            docRef.update(
                mapOf(
                    "isCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val isCritical = task.gutScore >= 60
            val updates = mutableMapOf<String, Any>(
                "xp" to FieldValue.increment(xpEarned.toLong()),
                "completedTasksCount" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isCritical) {
                updates["criticalTasksSolved"] = FieldValue.increment(1)
            }
            userRef.update(updates).await()

            val userSnap = userRef.get().await()
            val currentXp = (userSnap.getLong("xp") ?: 0L).toInt()
            val newLevel = (currentXp / 200) + 1
            userRef.update("level", newLevel).await()

            return xpEarned
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // Delete task
    suspend fun deleteTask(taskId: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        try {
            docRef.delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // Link Google Calendar Event ID to Task
    suspend fun updateCalendarEvent(taskId: String, eventId: String, scheduledDate: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
        try {
            docRef.update(
                mapOf(
                    "calendarEventId" to eventId,
                    "scheduledDate" to scheduledDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // Reset all user activities and gamification metrics in Firestore (preserving Pro subscription)
    suspend fun resetUserProgress() {
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        val tasksCol = userRef.collection("tasks")
        try {
            val taskDocs = tasksCol.get().await()
            if (!taskDocs.isEmpty) {
                val batch = db.batch()
                for (doc in taskDocs.documents) {
                    batch.delete(doc.reference)
                }
                batch.commit().await()
            }

            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "xp" to 0,
                        "level" to 1,
                        "currentStreak" to 0,
                        "completedTasksCount" to 0,
                        "evaluatedTasksCount" to 0,
                        "criticalTasksSolved" to 0,
                        "totalFocusMinutes" to 0,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            throw e
        }
    }
}
