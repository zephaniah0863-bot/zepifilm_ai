package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AdminRecord
import com.example.data.model.AiCharacter
import com.example.data.model.ContentReport
import com.example.data.model.CreatorProfile
import com.example.data.model.FollowingEntry
import com.example.data.model.MovieComment
import com.example.data.model.MovieProject
import com.example.data.model.PublishedMovie
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

private const val ADMIN_BOOTSTRAP_EMAIL = "zephaniah0863@gmail.com"

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(ADMIN_BOOTSTRAP_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> wrapStreamError(
        flow: Flow<T>,
        uid: String,
        operationType: OperationType,
        path: String,
    ): Flow<T> = flow.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureUserAccount(user: FirebaseUser): Result<Unit> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Authenticated UID mismatch." }
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val safeName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Filmmaker").take(80)
            val safeEmail = (user.email ?: "$uid@zepifilm.local").take(160)

            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "preferredLanguage" to "English",
                    "lowBandwidthMode" to false,
                    "autoSaveEnabled" to true,
                    "subscriptionTier" to "FREE",
                    "creditsBalance" to 100L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let {
                    payload["photoUrl"] = it.take(500)
                }
                userRef.set(payload).await()
            }

            // Ensure public creator profile exists (non-PII)
            val profileRef = db.collection("creator_profiles").document(uid)
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                profileRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "bio" to "Independent AI filmmaker on ZepiFilm Studio.",
                        "specialty" to "AI Cinema & Storyboarding",
                        "followersCount" to 0L,
                        "publishedCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        val path = "users/$userId"
        emitAll(
            wrapStreamError(
                db.collection("users").document(userId)
                    .snapshots()
                    .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) },
                userId,
                OperationType.GET,
                path,
            )
        )
    }

    suspend fun updateUserPreferences(
        userId: String,
        displayName: String,
        preferredLanguage: String,
        lowBandwidthMode: Boolean,
        autoSaveEnabled: Boolean,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user update blocked." }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to displayName.ifBlank { "Filmmaker" }.take(80),
                    "preferredLanguage" to preferredLanguage.ifBlank { "English" }.take(40),
                    "lowBandwidthMode" to lowBandwidthMode,
                    "autoSaveEnabled" to autoSaveEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            db.collection("creator_profiles").document(uid).update(
                mapOf(
                    "displayName" to displayName.ifBlank { "Filmmaker" }.take(80),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun spendCredits(userId: String, cost: Long): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user credit update blocked." }
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val current = snap.getLong("creditsBalance") ?: 0L
            val nextBalance = (current - cost.coerceAtLeast(0L)).coerceAtLeast(0L)
            userRef.update(
                mapOf(
                    "creditsBalance" to nextBalance,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<MovieProject>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            wrapStreamError(
                db.collection("users").document(userId).collection("projects")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(MovieProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    suspend fun saveProject(project: MovieProject): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val isNew = project.id.isBlank()
        val docRef = if (isNew) {
            db.collection("users").document(uid).collection("projects").document()
        } else {
            db.collection("users").document(uid).collection("projects").document(project.id)
        }
        return try {
            requireUserId()
            if (isNew) {
                docRef.set(project.toCreateMap(uid)).await()
            } else {
                docRef.update(project.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/projects/$projectId"
        return try {
            requireUserId()
            require(projectId.isNotBlank()) { "Project ID cannot be blank." }
            db.collection("users").document(uid).collection("projects").document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCharacters(userId: String): Flow<List<AiCharacter>> = flow {
        val path = "users/$userId/characters"
        emitAll(
            wrapStreamError(
                db.collection("users").document(userId).collection("characters")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(AiCharacter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    suspend fun saveCharacter(character: AiCharacter): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val isNew = character.id.isBlank()
        val docRef = if (isNew) {
            db.collection("users").document(uid).collection("characters").document()
        } else {
            db.collection("users").document(uid).collection("characters").document(character.id)
        }
        return try {
            requireUserId()
            require(character.originalLikenessConfirmed) {
                "Original fictional likeness and voice consent attestation is required."
            }
            if (isNew) {
                docRef.set(character.toCreateMap(uid)).await()
            } else {
                docRef.update(character.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCharacter(characterId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/characters/$characterId"
        return try {
            requireUserId()
            db.collection("users").document(uid).collection("characters").document(characterId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observePublishedMovies(userId: String): Flow<List<PublishedMovie>> = flow {
        val path = "published_movies"
        emitAll(
            wrapStreamError(
                // Aligned with allow list: resource.data.moderationStatus == 'APPROVED'
                db.collection(path)
                    .whereEqualTo("moderationStatus", "APPROVED")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(PublishedMovie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    fun observeAllPublishedMoviesForAdmin(userId: String): Flow<List<PublishedMovie>> = flow {
        val path = "published_movies"
        emitAll(
            wrapStreamError(
                db.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(PublishedMovie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    suspend fun publishProjectToCommunity(
        project: MovieProject,
        authorName: String,
        logline: String,
        marketplaceTemplate: Boolean,
        templatePriceUsd: Double,
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val docRef = db.collection("published_movies").document()
        return try {
            requireUserId()
            require(project.consentConfirmed) { "Copyright & likeness consent must be confirmed before publishing." }
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.ifBlank { "Creator" }.take(80),
                "sourceProjectId" to project.id.take(128),
                "title" to project.title.ifBlank { "Untitled Film" }.take(120),
                "logline" to logline.ifBlank { project.screenplaySummary.take(240) }.take(600),
                "format" to project.format.take(50),
                "genre" to project.genre.take(50),
                "language" to project.language.take(40),
                "durationMinutes" to project.targetDurationMinutes.coerceIn(1L, 90L),
                "aspectRatio" to project.aspectRatio,
                "resolution" to project.resolution,
                "licenseType" to project.licenseType,
                "marketplaceTemplate" to marketplaceTemplate,
                "templatePriceUsd" to templatePriceUsd.coerceIn(0.0, 9999.0),
                "consentConfirmed" to true,
                "moderationStatus" to "APPROVED",
                "ratingSum" to 0.0,
                "ratingCount" to 0L,
                "commentCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            db.collection("creator_profiles").document(uid).update(
                mapOf(
                    "publishedCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeComments(userId: String, movieId: String): Flow<List<MovieComment>> = flow {
        val path = "published_movies/$movieId/comments"
        emitAll(
            wrapStreamError(
                db.collection("published_movies").document(movieId).collection("comments")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(MovieComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    suspend fun addCommentAndRating(
        movieId: String,
        authorName: String,
        text: String,
        rating: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val commentRef = db.collection("published_movies").document(movieId).collection("comments").document()
        val movieRef = db.collection("published_movies").document(movieId)
        return try {
            requireUserId()
            require(text.isNotBlank()) { "Comment cannot be empty." }
            val clampedRating = rating.coerceIn(1L, 5L)
            commentRef.set(
                mapOf(
                    "movieId" to movieId,
                    "authorId" to uid,
                    "authorName" to authorName.ifBlank { "Viewer" }.take(80),
                    "text" to text.trim().take(500),
                    "rating" to clampedRating,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            movieRef.update(
                mapOf(
                    "ratingSum" to FieldValue.increment(clampedRating.toDouble()),
                    "ratingCount" to FieldValue.increment(1L),
                    "commentCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    fun observeCreatorProfiles(userId: String): Flow<List<CreatorProfile>> = flow {
        val path = "creator_profiles"
        emitAll(
            wrapStreamError(
                // Aligned with allow list: resource.data.publishedCount >= 0
                db.collection(path)
                    .whereGreaterThanOrEqualTo("publishedCount", 0L)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.followersCount }
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    fun observeFollowing(userId: String): Flow<List<FollowingEntry>> = flow {
        val path = "users/$userId/following"
        emitAll(
            wrapStreamError(
                db.collection("users").document(userId).collection("following")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(FollowingEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    suspend fun toggleFollowCreator(
        creator: CreatorProfile,
        currentlyFollowing: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val followRef = db.collection("users").document(uid).collection("following").document(creator.userId)
        val profileRef = db.collection("creator_profiles").document(creator.userId)
        return try {
            requireUserId()
            if (currentlyFollowing) {
                followRef.delete().await()
                val nextCount = (creator.followersCount - 1L).coerceAtLeast(0L)
                profileRef.update(
                    mapOf(
                        "followersCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                followRef.set(
                    mapOf(
                        "creatorId" to creator.userId,
                        "displayName" to creator.displayName.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                profileRef.update(
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, followRef.path)
            Result.failure(e)
        }
    }

    fun observeMyReports(userId: String): Flow<List<ContentReport>> = flow {
        val path = "reports"
        emitAll(
            wrapStreamError(
                db.collection(path)
                    .whereEqualTo("reporterId", userId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    fun observeAllReportsForAdmin(userId: String): Flow<List<ContentReport>> = flow {
        val path = "reports"
        emitAll(
            wrapStreamError(
                db.collection(path)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    suspend fun submitReport(
        targetId: String,
        targetType: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val docRef = db.collection("reports").document()
        return try {
            requireUserId()
            require(reason.isNotBlank()) { "Report reason is required." }
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId.take(128),
                    "targetType" to targetType,
                    "reason" to reason.take(120),
                    "details" to details.take(500),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitReportAppeal(reportId: String, appealNote: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            require(appealNote.isNotBlank()) { "Appeal explanation is required." }
            db.document(path).update(
                mapOf(
                    "status" to "APPEALED",
                    "appealNote" to appealNote.take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAdminRecords(userId: String): Flow<List<AdminRecord>> = flow {
        val path = "admin_records"
        emitAll(
            wrapStreamError(
                db.collection(path)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(AdminRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    },
                userId,
                OperationType.LIST,
                path,
            )
        )
    }

    suspend fun adminModerateMovie(movieId: String, newStatus: String): Result<Unit> {
        val path = "published_movies/$movieId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "moderationStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveReport(reportId: String, newStatus: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminCreateRecord(
        targetUserId: String,
        recordType: String,
        summary: String,
        amountUsd: Double,
        creditsDelta: Long,
        status: String,
    ): Result<Unit> {
        val docRef = db.collection("admin_records").document()
        return try {
            requireUserId()
            docRef.set(
                mapOf(
                    "targetUserId" to targetUserId.ifBlank { "studio_user" }.take(128),
                    "recordType" to recordType,
                    "summary" to summary.ifBlank { "Admin adjustment" }.take(300),
                    "amountUsd" to amountUsd.coerceIn(-100000.0, 100000.0),
                    "creditsDelta" to creditsDelta.coerceIn(-100000L, 100000L),
                    "status" to status.ifBlank { "COMPLETED" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
