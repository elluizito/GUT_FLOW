package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.billing.BillingProducts
import com.example.billing.SubscriptionTier
import com.example.billing.VerifiedPurchaseRecord
import com.example.data.firebase.repository.FirestoreSyncRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.UUID

class FirestoreSyncRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun addTask_and_observeTasks_for_authenticatedUser() = runBlocking {
        val uid = signInTestUser("alice_${UUID.randomUUID()}@test.com")
        val repository = FirestoreSyncRepository(firestore)

        val taskId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addTask(
                title = "Estudar Matriz GUT",
                description = "Priorização das tarefas",
                category = "Estudo",
                gravity = 5,
                urgency = 5,
                trend = 4
            )
        }
        assertTrue(taskId.isNotBlank())

        val tasks = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.observeTasks(uid).first { list -> list.any { it.id == taskId } }
        }
        val task = tasks.first { it.id == taskId }
        assertEquals("Estudar Matriz GUT", task.title)
        assertEquals(100, task.gutScore)
        assertEquals(false, task.isCompleted)
    }

    @Test
    fun crossUser_taskAccess_isDenied() = runBlocking {
        val aliceUid = signInTestUser("alice_${UUID.randomUUID()}@test.com")
        val aliceRepo = FirestoreSyncRepository(firestore)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.addTask(
                title = "Tarefa Privada Alice",
                description = "",
                category = "Pessoal",
                gravity = 3,
                urgency = 3,
                trend = 3
            )
        }

        // Sign in as Bob
        signInTestUser("bob_${UUID.randomUUID()}@test.com")
        val bobRepo = FirestoreSyncRepository(firestore)

        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.observeTasks(aliceUid).first()
            }
            fail("Expected PERMISSION_DENIED when Bob tries to read Alice's tasks")
        } catch (e: Exception) {
            val root = e.unwrapFirestoreException()
            assertNotNull(root)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, root!!.code)
        }
    }

    @Test
    fun syncSubscriptionPurchase_updatesProfile_and_protectsBillingAudit() = runBlocking {
        val aliceUid = signInTestUser("pro_${UUID.randomUUID()}@test.com")
        val repo = FirestoreSyncRepository(firestore)

        val recordId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.syncSubscriptionPurchase(
                VerifiedPurchaseRecord(
                    tier = SubscriptionTier.PRO_ANNUAL,
                    productId = BillingProducts.SKU_PRO_ANNUAL,
                    orderId = "GPA.3311-2244-5566",
                    purchaseType = "subs",
                    status = "acknowledged",
                    acknowledged = true
                )
            )
        }
        assertTrue(recordId.isNotBlank())

        val profile = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.observeUserProfile(aliceUid).first { it?.isPro == true }
        }
        assertNotNull(profile)
        assertEquals(SubscriptionTier.PRO_ANNUAL.firestoreKey, profile!!.planTier)
        assertEquals(BillingProducts.SKU_PRO_ANNUAL, profile.subscriptionProductId)
        assertEquals("active", profile.subscriptionStatus)

        // Audit trail cannot be deleted by the client
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("users").document(aliceUid)
                    .collection("billingRecords").document(recordId)
                    .delete().await()
            }
            fail("Expected PERMISSION_DENIED when trying to delete billingRecords audit trail")
        } catch (e: Exception) {
            val root = e.unwrapFirestoreException()
            assertNotNull(root)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, root!!.code)
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 5000L
    }
}
