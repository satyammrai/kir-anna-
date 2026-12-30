package com.example.data.firestore

import com.example.BuildConfig
import com.example.data.model.AdminShopDetail
import com.example.data.model.Bill
import com.example.data.model.Product
import com.example.data.model.ShopProfile
import com.example.data.model.UdharCustomer
import com.example.data.model.UserAccount
import com.example.data.model.isAdminEmail
import com.example.util.todayDateKey
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.math.round

/**
 * Manages user signup directory sync (/users/{uid}) and owner-only read-only admin analytics.
 * Server-side enforcement lives in firestore.rules (isAdmin() checks verified owner email claim).
 */
class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun usersCol() = db.collection("users")

    private fun requireAdminUser() {
        val user = auth.currentUser
            ?: throw SecurityException("Please sign in with the admin Google account.")
        if (!isAdminEmail(user.email, user.isEmailVerified)) {
            throw SecurityException("Admin access is restricted to the verified app owner.")
        }
    }

    /**
     * Upserts the signed-in user's directory document at /users/{uid} so the owner-only
     * Admin Panel can count signups, active shops, and billing usage immediately.
     */
    suspend fun syncUserAccount(
        userId: String,
        shopName: String,
        billCount: Int,
        productCount: Int,
        udharCustomerCount: Int,
        totalSales: Double
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val user = auth.currentUser
                ?: throw IllegalStateException("Not signed in.")
            if (user.uid != userId) {
                throw IllegalStateException("Signed-in user mismatch.")
            }

            val email = user.email.orEmpty().trim().take(160)
            val fallbackName = email.substringBefore('@').ifBlank { "Kirana Owner" }
            val displayName = user.displayName?.trim()?.ifEmpty { null } ?: fallbackName
            val photoUrl = user.photoUrl?.toString()?.trim().orEmpty().take(500)
            val cleanShopName = shopName.trim().take(80)
            val appVersion = BuildConfig.VERSION_NAME.ifBlank { "1.1" }.take(20)
            val safeBillCount = max(0, billCount).coerceAtMost(100_000_000)
            val safeProductCount = max(0, productCount).coerceAtMost(100_000_000)
            val safeUdharCount = max(0, udharCustomerCount).coerceAtMost(100_000_000)
            val safeSales = (round(max(0.0, totalSales) * 100.0) / 100.0)
                .coerceAtMost(1_000_000_000.0)
            val dateKey = todayDateKey()

            val ref = usersCol().document(userId)
            val snap = ref.get().await()

            if (snap.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "email" to email,
                    "displayName" to displayName.take(100),
                    "appVersion" to appVersion,
                    "billCount" to safeBillCount,
                    "productCount" to safeProductCount,
                    "udharCustomerCount" to safeUdharCount,
                    "totalSales" to safeSales,
                    "lastActiveDateKey" to dateKey,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (photoUrl.isNotEmpty()) updateMap["photoUrl"] = photoUrl
                if (cleanShopName.isNotEmpty()) updateMap["shopName"] = cleanShopName
                ref.update(updateMap).await()
            } else {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to userId,
                    "email" to email,
                    "displayName" to displayName.take(100),
                    "appVersion" to appVersion,
                    "billCount" to safeBillCount,
                    "productCount" to safeProductCount,
                    "udharCustomerCount" to safeUdharCount,
                    "totalSales" to safeSales,
                    "lastActiveDateKey" to dateKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (photoUrl.isNotEmpty()) createMap["photoUrl"] = photoUrl
                if (cleanShopName.isNotEmpty()) createMap["shopName"] = cleanShopName
                ref.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Streams all registered users for the verified app owner.
     */
    fun observeAllUsers(): Flow<List<UserAccount>> = flow {
        requireAdminUser()
        val adminUid = auth.currentUser?.uid.orEmpty()
        emitAll(
            usersCol()
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending {
                        (it.lastActiveAt ?: it.createdAt ?: Timestamp(0, 0)).seconds
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == adminUid) {
                        handleFirestoreError(toLog, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    /**
     * One-shot read-only inspection of any signed-up store for the verified owner.
     */
    suspend fun fetchAdminShopDetail(user: UserAccount): Result<AdminShopDetail> {
        val targetUid = user.userId.ifBlank { user.id }
        val path = "users/$targetUid"
        return try {
            requireAdminUser()
            require(targetUid.isNotBlank()) { "Invalid user ID." }

            val userRef = usersCol().document(targetUid)
            val profileSnap = userRef.collection("shop").document("profile").get().await()
            val billsSnap = userRef.collection("bills").get().await()
            val productsSnap = userRef.collection("products").get().await()
            val customersSnap = userRef.collection("udhar_customers").get().await()

            val profile = profileSnap.toObject(
                ShopProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: ShopProfile(userId = targetUid, shopName = user.shopName.ifBlank { "Not configured yet" })

            val allBills = billsSnap.toObjects(
                Bill::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }

            val products = productsSnap.toObjects(
                Product::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            val customers = customersSnap.toObjects(
                UdharCustomer::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            val totalUdharDue = round(customers.sumOf { it.totalDue } * 100.0) / 100.0

            Result.success(
                AdminShopDetail(
                    user = user,
                    profile = profile,
                    recentBills = allBills.take(20),
                    productCount = products.size,
                    totalUdharDue = totalUdharDue,
                    udharCustomerCount = customers.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }
}
