package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.UUID

class MasjidWorkspaceRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val random = SecureRandom()

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemberMasjids(uid: String): Flow<List<MasjidWorkspace>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "masjids"
        emitAll(
            db.collection("masjids")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            MasjidWorkspace::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            val cleanDisplayName = user.displayName
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(100)
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotEmpty() }?.take(100)
                ?: "Pengurus Masjid"
            val cleanEmail = user.email?.trim()?.take(120).orEmpty()

            if (!snapshot.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", cleanDisplayName)
                    if (cleanEmail.isNotEmpty()) put("email", cleanEmail)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val existingName = snapshot.getString("displayName").orEmpty()
                val existingEmail = snapshot.getString("email").orEmpty()
                if (existingName != cleanDisplayName || (cleanEmail.isNotEmpty() && existingEmail != cleanEmail)) {
                    val updates = buildMap<String, Any> {
                        put("displayName", cleanDisplayName)
                        if (cleanEmail.isNotEmpty()) put("email", cleanEmail)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    docRef.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setActiveMasjid(uid: String, masjidId: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(uid == requireUserId()) { "UID tidak cocok dengan akun Google aktif." }
            require(masjidId.isNotBlank()) { "ID masjid tidak valid." }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "activeMasjidId" to masjidId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createMasjid(
        name: String,
        officer1Name: String = DEFAULT_OFFICER_1_NAME,
        officer2Name: String = DEFAULT_OFFICER_2_NAME
    ): Result<MasjidWorkspace> {
        var currentPath = "masjids"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.length >= 2) { "Nama masjid minimal 2 karakter." }
            val cleanOfficer1 = officer1Name.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(50)
            val cleanOfficer2 = officer2Name.trim().ifBlank { DEFAULT_OFFICER_2_NAME }.take(50)

            val masjidId = UUID.randomUUID().toString()
            val joinCode = allocateUniqueJoinCode()

            currentPath = "masjids/$masjidId"
            val masjidPayload = mapOf(
                "name" to cleanName,
                "joinCode" to joinCode,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "officer1Name" to cleanOfficer1,
                "officer2Name" to cleanOfficer2,
                "pinPetugas" to ManagedPinTarget.PETUGAS.defaultPin,
                "pinSekretaris" to ManagedPinTarget.SEKRETARIS.defaultPin,
                "pinBendahara" to ManagedPinTarget.BENDAHARA.defaultPin,
                "pinPengurus" to ManagedPinTarget.PENGURUS.defaultPin,
                "pinKetuaApproval" to ManagedPinTarget.KETUA_APPROVAL.defaultPin,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("masjids").document(masjidId).set(masjidPayload).await()

            currentPath = "masjidInvites/$joinCode"
            val invitePayload = mapOf(
                "masjidId" to masjidId,
                "masjidName" to cleanName,
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("masjidInvites").document(joinCode).set(invitePayload).await()

            currentPath = "users/$uid"
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "activeMasjidId" to masjidId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            Result.success(
                MasjidWorkspace(
                    id = masjidId,
                    name = cleanName,
                    joinCode = joinCode,
                    ownerId = uid,
                    memberUids = listOf(uid),
                    officer1Name = cleanOfficer1,
                    officer2Name = cleanOfficer2,
                    pinPetugas = ManagedPinTarget.PETUGAS.defaultPin,
                    pinSekretaris = ManagedPinTarget.SEKRETARIS.defaultPin,
                    pinBendahara = ManagedPinTarget.BENDAHARA.defaultPin,
                    pinPengurus = ManagedPinTarget.PENGURUS.defaultPin,
                    pinKetuaApproval = ManagedPinTarget.KETUA_APPROVAL.defaultPin
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun joinMasjidByCode(rawCode: String): Result<MasjidWorkspace> {
        var currentPath = "masjidInvites"
        return try {
            val uid = requireUserId()
            val code = rawCode.trim().uppercase()
            require(code.length in 6..24 && code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Kode undangan harus 6-24 karakter huruf atau angka."
            }

            currentPath = "masjidInvites/$code"
            val inviteSnap = db.collection("masjidInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Kode undangan masjid \"$code\" tidak ditemukan."))
            }
            val masjidId = inviteSnap.getString("masjidId").orEmpty()
            require(masjidId.isNotBlank()) { "Data undangan masjid tidak valid." }

            currentPath = "masjids/$masjidId"
            val masjidRef = db.collection("masjids").document(masjidId)
            masjidRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val masjidSnap = masjidRef.get().await()
            val masjid = masjidSnap.toObject(
                MasjidWorkspace::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: throw IllegalStateException("Gagal membaca ruang kerja masjid.")

            currentPath = "users/$uid"
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "activeMasjidId" to masjidId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            Result.success(masjid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateOfficerNames(
        masjidId: String,
        officer1Name: String,
        officer2Name: String
    ): Result<Unit> {
        val path = "masjids/$masjidId"
        return try {
            requireUserId()
            val cleanOfficer1 = officer1Name.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(50)
            val cleanOfficer2 = officer2Name.trim().ifBlank { DEFAULT_OFFICER_2_NAME }.take(50)
            db.collection("masjids").document(masjidId)
                .update(
                    mapOf(
                        "officer1Name" to cleanOfficer1,
                        "officer2Name" to cleanOfficer2,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSyncedPin(
        masjidId: String,
        target: ManagedPinTarget,
        newPin: String
    ): Result<Unit> {
        val path = "masjids/$masjidId"
        return try {
            requireUserId()
            require(masjidId.isNotBlank()) { "ID masjid tidak valid." }
            require(newPin.length == 4 && newPin.all(Char::isDigit)) {
                "PIN baru harus terdiri dari 4 angka."
            }
            db.collection("masjids").document(masjidId)
                .update(
                    mapOf(
                        target.firestoreField to newPin,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsAcrossCollections(masjid: MasjidWorkspace) {
        val uid = auth.currentUser?.uid ?: return
        if (masjid.id.isBlank() || uid !in masjid.memberUids) return

        val subcollections = listOf(
            "kk_list",
            "infaq_entries",
            "infaq_week_slots",
            "donatur_entries",
            "setoran_entries",
            "pemasukan_lain",
            "pengeluaran_entries",
            "anggaran_pos"
        )

        val masjidRef = db.collection("masjids").document(masjid.id)
        val expectedMembers = masjid.memberUids
        val expectedSet = expectedMembers.toSet()

        subcollections.forEach { subcollection ->
            val path = "masjids/${masjid.id}/$subcollection"
            try {
                val snapshot = try {
                    masjidRef.collection(subcollection)
                        .whereArrayContains("memberUids", uid)
                        .get(Source.SERVER)
                        .await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    masjidRef.collection(subcollection)
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                }

                val staleDocs = snapshot.documents.filter { doc ->
                    val currentMembers = (doc.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.toSet()
                        ?: emptySet()
                    currentMembers != expectedSet
                }

                staleDocs.chunked(400).forEach { chunk ->
                    try {
                        val batch = db.batch()
                        chunk.forEach { doc ->
                            batch.update(
                                doc.reference,
                                mapOf(
                                    "memberUids" to expectedMembers,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        batch.commit().await()
                    } catch (batchErr: FirebaseFirestoreException) {
                        if (batchErr.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            chunk.forEach { doc ->
                                try {
                                    doc.reference.update(
                                        mapOf(
                                            "memberUids" to expectedMembers,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    ).await()
                                } catch (docErr: FirebaseFirestoreException) {
                                    if (docErr.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                                        throw docErr
                                    }
                                }
                            }
                        } else {
                            throw batchErr
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(e, OperationType.UPDATE, path)
                }
            }
        }
    }

    private suspend fun allocateUniqueJoinCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(8) {
            val code = buildString(8) {
                repeat(8) {
                    append(alphabet[random.nextInt(alphabet.length)])
                }
            }
            val exists = try {
                db.collection("masjidInvites").document(code).get().await().exists()
            } catch (_: FirebaseFirestoreException) {
                false
            }
            if (!exists) return code
        }
        return "ALH${UUID.randomUUID().toString().replace("-", "").take(7).uppercase()}"
    }
}
