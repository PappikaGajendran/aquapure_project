package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.seed.CatalogSeedData
import com.example.domain.model.DealerProduct
import com.example.domain.model.Product
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before reading catalog.")

    fun observeProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emit(CatalogSeedData.allProducts)
        db.collection(path)
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.toObjects(
                    Product::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (remote.isEmpty()) {
                    CatalogSeedData.allProducts
                } else {
                    val remoteById = remote.associateBy { it.id }
                    val mergedSeed = CatalogSeedData.allProducts.map { seed ->
                        remoteById[seed.id] ?: seed
                    }
                    val customAdminProducts = remote.filter { item ->
                        CatalogSeedData.allProducts.none { it.id == item.id }
                    }
                    customAdminProducts + mergedSeed
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.LIST, path)
                }
                emit(CatalogSeedData.allProducts)
            }
            .collect { emit(it) }
    }

    /**
     * Strictly gated: callers must only collect this when dealerStatus == APPROVED or user is Admin.
     * Customers must never read /dealerProducts (also enforced by Firestore security rules).
     */
    fun observeWholesalePricing(): Flow<Map<String, DealerProduct>> = flow {
        val uid = requireUserId()
        val path = "dealerProducts"
        emit(CatalogSeedData.allDealerPricing)
        db.collection(path)
            .snapshots()
            .map { snapshot ->
                val remote = snapshot.toObjects(
                    DealerProduct::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (remote.isEmpty()) {
                    CatalogSeedData.allDealerPricing
                } else {
                    CatalogSeedData.allDealerPricing + remote.associateBy { it.productId.ifBlank { it.id } }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val toLog = firestoreError ?: (error as? Exception)
                if (toLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(toLog, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun seedCatalogIfAdmin(): Result<Int> {
        return try {
            val user = auth.currentUser ?: error("Sign in required")
            if (!isAdminUser(user)) {
                return Result.failure(SecurityException("Admin privileges required to seed Firestore catalog"))
            }
            val existing = db.collection("products").limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(0)
            }
            val entries = CatalogSeedData.allEntries
            entries.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { entry ->
                    val prodRef = db.collection("products").document(entry.id)
                    batch.set(prodRef, entry.product.toCreateMap())
                    val dealerRef = db.collection("dealerProducts").document(entry.id)
                    batch.set(dealerRef, entry.dealerPricing.toWriteMap())
                }
                batch.commit().await()
            }
            Result.success(entries.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }
}
