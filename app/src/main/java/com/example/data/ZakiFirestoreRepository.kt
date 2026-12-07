package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ZakiFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserSettings(userId: String): Flow<FirestoreUserSettings?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            FirestoreUserSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserSettings(
        userId: String,
        displayName: String?,
        fallbackSettings: ZakiSettings
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val cleanWake = fallbackSettings.wakeWord.trim().ifBlank { "يا ذكي" }.take(40)
                val cleanDisplay = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanDisplay,
                    "wakeWord" to cleanWake,
                    "autoAnnounceCaller" to fallbackSettings.autoAnnounceCaller,
                    "speakResponses" to fallbackSettings.speakResponses,
                    "offlineOnlyMode" to fallbackSettings.offlineOnlyMode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUserSettings(
        userId: String,
        settings: ZakiSettings,
        displayName: String? = null
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanWake = settings.wakeWord.trim().ifBlank { "يا ذكي" }.take(40)
            val cleanDisplay = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "wakeWord" to cleanWake,
                    "autoAnnounceCaller" to settings.autoAnnounceCaller,
                    "speakResponses" to settings.speakResponses,
                    "offlineOnlyMode" to settings.offlineOnlyMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanDisplay != null) {
                    updates["displayName"] = cleanDisplay
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanDisplay,
                    "wakeWord" to cleanWake,
                    "autoAnnounceCaller" to settings.autoAnnounceCaller,
                    "speakResponses" to settings.speakResponses,
                    "offlineOnlyMode" to settings.offlineOnlyMode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeShortcuts(userId: String): Flow<List<FirestoreCustomShortcut>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/shortcuts"
        emitAll(
            db.collection("users").document(userId).collection("shortcuts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreCustomShortcut::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addShortcut(
        userId: String,
        triggerPhrase: String,
        normalizedTrigger: String,
        targetPackage: String,
        targetAppName: String
    ): Result<Unit> {
        var docPath = "users/$userId/shortcuts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val phrase = triggerPhrase.trim().take(80)
            val norm = normalizedTrigger.trim().take(80)
            val pkg = targetPackage.trim().take(200)
            val appName = targetAppName.trim().take(100)
            require(phrase.isNotEmpty() && norm.isNotEmpty() && pkg.isNotEmpty() && appName.isNotEmpty()) {
                "Shortcut fields must not be empty."
            }
            val docRef = db.collection("users").document(uid).collection("shortcuts").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "triggerPhrase" to phrase,
                "normalizedTrigger" to norm,
                "targetPackage" to pkg,
                "targetAppName" to appName,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteShortcut(userId: String, shortcutId: String): Result<Unit> {
        val docPath = "users/$userId/shortcuts/$shortcutId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(shortcutId.isNotBlank()) { "Shortcut ID must not be blank" }
            db.collection("users").document(uid)
                .collection("shortcuts").document(shortcutId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCommandLogs(userId: String): Flow<List<FirestoreCommandLog>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/command_logs"
        emitAll(
            db.collection("users").document(userId).collection("command_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreCommandLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCommandLogIfSignedIn(
        userQuery: String,
        assistantReply: String,
        offlineLocal: Boolean,
        actionCategory: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        var docPath = "users/$uid/command_logs"
        return try {
            val cleanQuery = userQuery.trim().ifBlank { "أمر صوتي" }.take(500)
            val cleanReply = assistantReply.trim().ifBlank { "تم" }.take(4000)
            val cleanCategory = actionCategory.trim().ifBlank { "محلي" }.take(60)
            val docRef = db.collection("users").document(uid).collection("command_logs").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "userQuery" to cleanQuery,
                "assistantReply" to cleanReply,
                "offlineLocal" to offlineLocal,
                "actionCategory" to cleanCategory,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCommandLogs(userId: String): Result<Unit> {
        val colPath = "users/$userId/command_logs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            val colRef = db.collection("users").document(uid).collection("command_logs")
            val snapshot = colRef.get().await()
            if (!snapshot.isEmpty) {
                val batch = db.batch()
                snapshot.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }
}
