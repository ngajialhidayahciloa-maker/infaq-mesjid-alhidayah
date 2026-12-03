package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.AnggaranPosDao
import com.example.data.local.AnggaranPosEntity
import com.example.data.local.DonaturDao
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryDao
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.InfaqInsertOutcome
import com.example.data.local.InfaqWeekSlotEntity
import com.example.data.local.KkDao
import com.example.data.local.KkEntity
import com.example.data.local.PemasukanLainDao
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranDao
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.data.local.SetoranDao
import com.example.data.local.SetoranEntity
import com.example.util.WeekPeriod
import com.example.util.computeCoveredWeeks
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreMasjidDataSource(
    private val db: FirebaseFirestore,
    private val masjidId: String,
    private val memberUidsProvider: () -> List<String>
) : KkDao,
    InfaqEntryDao,
    DonaturDao,
    SetoranDao,
    PemasukanLainDao,
    PengeluaranDao,
    AnggaranPosDao {

    constructor(
        context: Context,
        masjidId: String,
        memberUidsProvider: () -> List<String>
    ) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        masjidId = masjidId,
        memberUidsProvider = memberUidsProvider
    )

    private val auth = Firebase.auth
    private val masjidRef = db.collection("masjids").document(masjidId)

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private suspend fun resolveMemberUids(uid: String): List<String> {
        val providerUids = memberUidsProvider().filter { it.isNotBlank() }
        if (providerUids.isNotEmpty() && uid in providerUids) {
            return providerUids
        }
        val remoteMembers = try {
            val snap = try {
                kotlinx.coroutines.withTimeoutOrNull(2500L) {
                    masjidRef.get().await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            (snap?.get("memberUids") as? List<*>)?.mapNotNull { it as? String }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val candidates = remoteMembers?.takeIf { it.isNotEmpty() } ?: providerUids
        return if (uid in candidates) candidates else (candidates + uid).distinct()
    }

    private inline fun <reified T : Any> observeSubcollection(
        subcollection: String,
        crossinline sort: (List<T>) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || masjidId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "masjids/$masjidId/$subcollection"
        emitAll(
            masjidRef.collection(subcollection)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            T::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    sort(items)
                }
                .catch { error ->
                    val firestoreError = extractFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeAllKk(): Flow<List<KkEntity>> =
        observeSubcollection<KkEntity>("kk_list") { items ->
            items.sortedBy { it.namaKk.lowercase() }
        }

    override suspend fun insertKk(kk: KkEntity): Result<String> {
        val id = kk.id.ifBlank { UUID.randomUUID().toString() }
        val docRef = masjidRef.collection("kk_list").document(id)
        return try {
            val uid = requireUserId()
            val memberUids = resolveMemberUids(uid)
            val payload = mapOf(
                "masjidId" to masjidId,
                "createdByUid" to uid,
                "memberUids" to memberUids,
                "namaKk" to kk.namaKk.trim().take(100),
                "rt" to kk.rt.trim().take(20),
                "petugasId" to normalizeOfficerId(kk.petugasId),
                "petugasNama" to kk.petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateKk(
        id: String,
        namaKk: String,
        rt: String,
        petugasId: String,
        petugasNama: String
    ): Result<Unit> {
        val docRef = masjidRef.collection("kk_list").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID KK tidak valid." }
            val updates = mapOf<String, Any>(
                "namaKk" to namaKk.trim().take(100),
                "rt" to rt.trim().take(20),
                "petugasId" to normalizeOfficerId(petugasId),
                "petugasNama" to petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateKkOfficer(
        id: String,
        petugasId: String,
        petugasNama: String
    ): Result<Unit> {
        val docRef = masjidRef.collection("kk_list").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID KK tidak valid." }
            val updates = mapOf<String, Any>(
                "petugasId" to normalizeOfficerId(petugasId),
                "petugasNama" to petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deleteKkById(id: String): Result<Unit> {
        val docRef = masjidRef.collection("kk_list").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID KK tidak valid." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    override fun observeAllEntries(): Flow<List<InfaqEntryEntity>> =
        observeSubcollection<InfaqEntryEntity>("infaq_entries") { items ->
            items.sortedByDescending { it.recordedAtMillis }
        }

    override fun observeAllPaidWeekSlots(): Flow<List<InfaqWeekSlotEntity>> =
        observeSubcollection<InfaqWeekSlotEntity>("infaq_week_slots") { items ->
            items.sortedWith(
                compareBy<InfaqWeekSlotEntity> { it.tahun }
                    .thenBy { it.bulan }
                    .thenBy { it.mingguKe }
            )
        }

    override suspend fun getSlotsForKk(kkId: String): List<InfaqWeekSlotEntity> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        if (masjidId.isBlank() || kkId.isBlank()) return emptyList()
        val path = "masjids/$masjidId/infaq_week_slots"
        return try {
            val snapshot = masjidRef.collection("infaq_week_slots")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    InfaqWeekSlotEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.filter { it.kkId == kkId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(e, OperationType.LIST, path)
            }
            emptyList()
        }
    }

    override suspend fun insertEntryWithSlots(
        entry: InfaqEntryEntity,
        slots: List<InfaqWeekSlotEntity>
    ): Result<InfaqInsertOutcome> {
        val entryId = entry.id.ifBlank { UUID.randomUUID().toString() }
        val entryRef = masjidRef.collection("infaq_entries").document(entryId)
        return try {
            val uid = requireUserId()
            val slotRefs = slots.map { slot ->
                val slotDocId = "${slot.kkId}_${slot.tahun}_${slot.bulan}_${slot.mingguKe}"
                slot to masjidRef.collection("infaq_week_slots").document(slotDocId)
            }

            val outcome = db.runTransaction { transaction ->
                val masjidSnap = transaction.get(masjidRef)
                val serverMembers = (masjidSnap.get("memberUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.takeIf { uid in it }
                    ?: memberUidsProvider().let { if (uid in it) it else (it + uid).distinct() }

                val conflictingWeeks = mutableListOf<WeekPeriod>()
                for ((slot, slotRef) in slotRefs) {
                    val slotSnap = transaction.get(slotRef)
                    if (slotSnap.exists()) {
                        conflictingWeeks.add(
                            WeekPeriod(
                                tahun = slot.tahun,
                                bulan = slot.bulan,
                                mingguKe = slot.mingguKe
                            )
                        )
                    }
                }
                if (conflictingWeeks.isNotEmpty()) {
                    return@runTransaction InfaqInsertOutcome.SlotConflict(conflictingWeeks)
                }

                val recordedAt = if (entry.recordedAtMillis > 0L) {
                    entry.recordedAtMillis
                } else {
                    System.currentTimeMillis()
                }
                val entryPayload = mapOf(
                    "masjidId" to masjidId,
                    "createdByUid" to uid,
                    "memberUids" to serverMembers,
                    "kkId" to entry.kkId,
                    "namaKk" to entry.namaKk.trim().take(100),
                    "rt" to entry.rt.trim().take(20),
                    "mingguKe" to entry.mingguKe,
                    "bulan" to entry.bulan,
                    "tahun" to entry.tahun,
                    "jumlahMinggu" to entry.jumlahMinggu,
                    "keteranganPeriode" to entry.keteranganPeriode.trim().take(200),
                    "jumlahSetor" to entry.jumlahSetor,
                    "petugasId" to normalizeOfficerId(entry.petugasId),
                    "petugasNama" to entry.petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(60),
                    "recordedAtMillis" to recordedAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                transaction.set(entryRef, entryPayload)

                for ((slot, slotRef) in slotRefs) {
                    val slotPayload = mapOf(
                        "masjidId" to masjidId,
                        "createdByUid" to uid,
                        "memberUids" to serverMembers,
                        "entryId" to entryId,
                        "kkId" to slot.kkId,
                        "tahun" to slot.tahun,
                        "bulan" to slot.bulan,
                        "mingguKe" to slot.mingguKe,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    transaction.set(slotRef, slotPayload)
                }

                InfaqInsertOutcome.Inserted(entryId)
            }.await()

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, entryRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateEntryWithSlots(
        entry: InfaqEntryEntity,
        slots: List<InfaqWeekSlotEntity>
    ): Result<InfaqInsertOutcome> {
        val entryId = entry.id
        val entryRef = masjidRef.collection("infaq_entries").document(entryId)
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "ID infaq tidak valid." }

            val entrySnapPre = try {
                entryRef.get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                entryRef.get().await()
            }

            val slotsSnapPre = try {
                masjidRef.collection("infaq_week_slots")
                    .whereArrayContains("memberUids", uid)
                    .get(Source.SERVER)
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                masjidRef.collection("infaq_week_slots")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
            }

            val matchingSlotRefs = slotsSnapPre.documents
                .filter { it.getString("entryId") == entryId }
                .map { it.reference }

            val deterministicOldSlotRefs = if (entrySnapPre.exists()) {
                val oldKkId = entrySnapPre.getString("kkId").orEmpty()
                val oldTahun = (entrySnapPre.getLong("tahun") ?: 0L).toInt()
                val oldBulan = (entrySnapPre.getLong("bulan") ?: 0L).toInt()
                val oldMingguKe = (entrySnapPre.getLong("mingguKe") ?: 0L).toInt()
                val oldJumlahMinggu = (entrySnapPre.getLong("jumlahMinggu") ?: 0L).toInt()
                if (oldKkId.isNotBlank() && oldTahun >= 2020 && oldBulan in 1..12 && oldMingguKe in 1..5 && oldJumlahMinggu in 1..260) {
                    computeCoveredWeeks(
                        startYear = oldTahun,
                        startMonth = oldBulan,
                        startWeek = oldMingguKe,
                        weekCount = oldJumlahMinggu
                    ).map { period ->
                        val slotDocId = "${oldKkId}_${period.tahun}_${period.bulan}_${period.mingguKe}"
                        masjidRef.collection("infaq_week_slots").document(slotDocId)
                    }
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }
            val allOldSlotRefs = (matchingSlotRefs + deterministicOldSlotRefs).distinctBy { it.path }

            val newSlotRefs = slots.map { slot ->
                val slotDocId = "${slot.kkId}_${slot.tahun}_${slot.bulan}_${slot.mingguKe}"
                slot to masjidRef.collection("infaq_week_slots").document(slotDocId)
            }

            val outcome = db.runTransaction { transaction ->
                val masjidSnap = transaction.get(masjidRef)
                val serverMembers = (masjidSnap.get("memberUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.takeIf { uid in it }
                    ?: memberUidsProvider().let { if (uid in it) it else (it + uid).distinct() }

                val currentEntrySnap = transaction.get(entryRef)
                if (!currentEntrySnap.exists()) {
                    throw IllegalStateException("Data infaq yang akan diubah sudah tidak ditemukan.")
                }

                val slotSnaps = newSlotRefs.map { (slot, slotRef) ->
                    Triple(slot, slotRef, transaction.get(slotRef))
                }

                val conflictingWeeks = mutableListOf<WeekPeriod>()
                for ((slot, _, slotSnap) in slotSnaps) {
                    if (slotSnap.exists() && slotSnap.getString("entryId") != entryId) {
                        conflictingWeeks.add(
                            WeekPeriod(
                                tahun = slot.tahun,
                                bulan = slot.bulan,
                                mingguKe = slot.mingguKe
                            )
                        )
                    }
                }
                if (conflictingWeeks.isNotEmpty()) {
                    return@runTransaction InfaqInsertOutcome.SlotConflict(conflictingWeeks)
                }

                val newSlotPaths = newSlotRefs.map { it.second.path }.toSet()
                allOldSlotRefs
                    .filterNot { it.path in newSlotPaths }
                    .forEach { transaction.delete(it) }

                val entryUpdates = mapOf<String, Any>(
                    "kkId" to entry.kkId,
                    "namaKk" to entry.namaKk.trim().take(100),
                    "rt" to entry.rt.trim().take(20),
                    "mingguKe" to entry.mingguKe,
                    "bulan" to entry.bulan,
                    "tahun" to entry.tahun,
                    "jumlahMinggu" to entry.jumlahMinggu,
                    "keteranganPeriode" to entry.keteranganPeriode.trim().take(200),
                    "jumlahSetor" to entry.jumlahSetor,
                    "petugasId" to normalizeOfficerId(entry.petugasId),
                    "petugasNama" to entry.petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                transaction.update(entryRef, entryUpdates)

                for ((slot, slotRef, slotSnap) in slotSnaps) {
                    if (!slotSnap.exists()) {
                        val slotPayload = mapOf(
                            "masjidId" to masjidId,
                            "createdByUid" to uid,
                            "memberUids" to serverMembers,
                            "entryId" to entryId,
                            "kkId" to slot.kkId,
                            "tahun" to slot.tahun,
                            "bulan" to slot.bulan,
                            "mingguKe" to slot.mingguKe,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        transaction.set(slotRef, slotPayload)
                    }
                }

                InfaqInsertOutcome.Inserted(entryId)
            }.await()

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, entryRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deleteEntryById(id: String): Result<Unit> {
        val entryRef = masjidRef.collection("infaq_entries").document(id)
        return try {
            val uid = requireUserId()
            require(id.isNotBlank()) { "ID infaq tidak valid." }

            val entrySnap = try {
                entryRef.get(Source.SERVER).await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                entryRef.get().await()
            }

            val slotsSnap = try {
                masjidRef.collection("infaq_week_slots")
                    .whereArrayContains("memberUids", uid)
                    .get(Source.SERVER)
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                masjidRef.collection("infaq_week_slots")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
            }

            val matchingSlotRefs = slotsSnap.documents
                .filter { it.getString("entryId") == id }
                .map { it.reference }

            val deterministicSlotRefs = if (entrySnap.exists()) {
                val kkId = entrySnap.getString("kkId").orEmpty()
                val tahun = (entrySnap.getLong("tahun") ?: 0L).toInt()
                val bulan = (entrySnap.getLong("bulan") ?: 0L).toInt()
                val mingguKe = (entrySnap.getLong("mingguKe") ?: 0L).toInt()
                val jumlahMinggu = (entrySnap.getLong("jumlahMinggu") ?: 0L).toInt()
                if (kkId.isNotBlank() && tahun >= 2020 && bulan in 1..12 && mingguKe in 1..5 && jumlahMinggu in 1..260) {
                    computeCoveredWeeks(
                        startYear = tahun,
                        startMonth = bulan,
                        startWeek = mingguKe,
                        weekCount = jumlahMinggu
                    ).map { period ->
                        val slotDocId = "${kkId}_${period.tahun}_${period.bulan}_${period.mingguKe}"
                        masjidRef.collection("infaq_week_slots").document(slotDocId)
                    }
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }

            val allSlotRefs = (matchingSlotRefs + deterministicSlotRefs).distinctBy { it.path }
            val batch = db.batch()
            allSlotRefs.forEach { batch.delete(it) }
            batch.delete(entryRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, entryRef.path)
            Result.failure(e)
        }
    }

    override fun observeAllDonatur(): Flow<List<DonaturEntity>> =
        observeSubcollection<DonaturEntity>("donatur_entries") { items ->
            items.sortedWith(
                compareByDescending<DonaturEntity> { it.tanggalMillis }
                    .thenByDescending { it.createdAtMillis }
            )
        }

    override suspend fun insertDonatur(donatur: DonaturEntity): Result<String> {
        val id = donatur.id.ifBlank { UUID.randomUUID().toString() }
        val docRef = masjidRef.collection("donatur_entries").document(id)
        return try {
            val uid = requireUserId()
            val memberUids = resolveMemberUids(uid)
            val payload = mapOf(
                "masjidId" to masjidId,
                "createdByUid" to uid,
                "memberUids" to memberUids,
                "tanggalMillis" to donatur.tanggalMillis,
                "namaDonatur" to donatur.namaDonatur.trim().take(100),
                "asalAlamat" to donatur.asalAlamat.trim().take(150),
                "jumlahDonasi" to donatur.jumlahDonasi,
                "keterangan" to donatur.keterangan.trim().take(300),
                "petugasId" to normalizeDonaturCollectorId(donatur.petugasId),
                "petugasNama" to donatur.petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateDonatur(donatur: DonaturEntity): Result<Unit> {
        val docRef = masjidRef.collection("donatur_entries").document(donatur.id)
        return try {
            requireUserId()
            require(donatur.id.isNotBlank()) { "ID donatur tidak valid." }
            val updates = mapOf<String, Any>(
                "tanggalMillis" to donatur.tanggalMillis,
                "namaDonatur" to donatur.namaDonatur.trim().take(100),
                "asalAlamat" to donatur.asalAlamat.trim().take(150),
                "jumlahDonasi" to donatur.jumlahDonasi,
                "keterangan" to donatur.keterangan.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deleteDonaturById(id: String): Result<Unit> {
        val docRef = masjidRef.collection("donatur_entries").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID donatur tidak valid." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    override fun observeAllSetoran(): Flow<List<SetoranEntity>> =
        observeSubcollection<SetoranEntity>("setoran_entries") { items ->
            items.sortedWith(
                compareByDescending<SetoranEntity> { it.tanggalMillis }
                    .thenByDescending { it.createdAtMillis }
            )
        }

    override suspend fun insertSetoran(setoran: SetoranEntity): Result<String> {
        val id = setoran.id.ifBlank { UUID.randomUUID().toString() }
        val docRef = masjidRef.collection("setoran_entries").document(id)
        return try {
            val uid = requireUserId()
            val memberUids = resolveMemberUids(uid)
            val payload = mapOf(
                "masjidId" to masjidId,
                "createdByUid" to uid,
                "memberUids" to memberUids,
                "tanggalMillis" to setoran.tanggalMillis,
                "penerimaSetor" to setoran.penerimaSetor.trim().take(80),
                "jumlahSetor" to setoran.jumlahSetor,
                "petugasId" to normalizeDonaturCollectorId(setoran.petugasId),
                "petugasNama" to setoran.petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }.take(60),
                "tandaTanganPenyetor" to setoran.tandaTanganPenyetor.take(20000),
                "tandaTanganPenerima" to setoran.tandaTanganPenerima.take(20000),
                "verifiedByBendahara" to false,
                "catatanBendahara" to setoran.catatanBendahara.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateSetoran(setoran: SetoranEntity): Result<Unit> {
        val docRef = masjidRef.collection("setoran_entries").document(setoran.id)
        return try {
            requireUserId()
            require(setoran.id.isNotBlank()) { "ID setoran tidak valid." }
            val updates = mapOf<String, Any>(
                "tanggalMillis" to setoran.tanggalMillis,
                "penerimaSetor" to setoran.penerimaSetor.trim().take(80),
                "jumlahSetor" to setoran.jumlahSetor,
                "tandaTanganPenyetor" to setoran.tandaTanganPenyetor.take(20000),
                "tandaTanganPenerima" to setoran.tandaTanganPenerima.take(20000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateSetoranVerification(
        id: String,
        verified: Boolean,
        verifiedAtMillis: Long?,
        catatan: String
    ): Result<Unit> {
        val docRef = masjidRef.collection("setoran_entries").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID setoran tidak valid." }
            val updates = mapOf<String, Any>(
                "verifiedByBendahara" to verified,
                "verifiedAtMillis" to (verifiedAtMillis ?: FieldValue.delete()),
                "catatanBendahara" to catatan.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deleteSetoranById(id: String): Result<Unit> {
        val docRef = masjidRef.collection("setoran_entries").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID setoran tidak valid." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    override fun observeAllPemasukanLain(): Flow<List<PemasukanLainEntity>> =
        observeSubcollection<PemasukanLainEntity>("pemasukan_lain") { items ->
            items.sortedWith(
                compareByDescending<PemasukanLainEntity> { it.tanggalMillis }
                    .thenByDescending { it.createdAtMillis }
            )
        }

    override suspend fun insertPemasukanLain(item: PemasukanLainEntity): Result<String> {
        val id = item.id.ifBlank { UUID.randomUUID().toString() }
        val docRef = masjidRef.collection("pemasukan_lain").document(id)
        return try {
            val uid = requireUserId()
            val memberUids = resolveMemberUids(uid)
            val payload = mapOf(
                "masjidId" to masjidId,
                "createdByUid" to uid,
                "memberUids" to memberUids,
                "tanggalMillis" to item.tanggalMillis,
                "sumber" to item.sumber.trim().take(120),
                "jumlah" to item.jumlah,
                "keterangan" to item.keterangan.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updatePemasukanLain(item: PemasukanLainEntity): Result<Unit> {
        val docRef = masjidRef.collection("pemasukan_lain").document(item.id)
        return try {
            requireUserId()
            require(item.id.isNotBlank()) { "ID pemasukan tidak valid." }
            val updates = mapOf<String, Any>(
                "tanggalMillis" to item.tanggalMillis,
                "sumber" to item.sumber.trim().take(120),
                "jumlah" to item.jumlah,
                "keterangan" to item.keterangan.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deletePemasukanLainById(id: String): Result<Unit> {
        val docRef = masjidRef.collection("pemasukan_lain").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID pemasukan tidak valid." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    override fun observeAllPengeluaran(): Flow<List<PengeluaranEntity>> =
        observeSubcollection<PengeluaranEntity>("pengeluaran_entries") { items ->
            items.sortedWith(
                compareByDescending<PengeluaranEntity> { it.tanggalMillis }
                    .thenByDescending { it.createdAtMillis }
            )
        }

    override suspend fun insertPengeluaran(item: PengeluaranEntity): Result<String> {
        val id = item.id.ifBlank { UUID.randomUUID().toString() }
        val docRef = masjidRef.collection("pengeluaran_entries").document(id)
        return try {
            val uid = requireUserId()
            val memberUids = resolveMemberUids(uid)
            val payload = mapOf(
                "masjidId" to masjidId,
                "createdByUid" to uid,
                "memberUids" to memberUids,
                "tanggalMillis" to item.tanggalMillis,
                "kategori" to item.kategori.trim().take(60),
                "uraian" to item.uraian.trim().take(200),
                "penerima" to item.penerima.trim().take(100),
                "jumlah" to item.jumlah,
                "keterangan" to item.keterangan.trim().take(300),
                "statusPersetujuan" to STATUS_PENGELUARAN_MENUNGGU,
                "catatanKetua" to item.catatanKetua.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updatePengeluaran(item: PengeluaranEntity): Result<Unit> {
        val docRef = masjidRef.collection("pengeluaran_entries").document(item.id)
        return try {
            requireUserId()
            require(item.id.isNotBlank()) { "ID pengeluaran tidak valid." }
            val updates = mapOf<String, Any>(
                "tanggalMillis" to item.tanggalMillis,
                "kategori" to item.kategori.trim().take(60),
                "uraian" to item.uraian.trim().take(200),
                "penerima" to item.penerima.trim().take(100),
                "jumlah" to item.jumlah,
                "keterangan" to item.keterangan.trim().take(300),
                "statusPersetujuan" to STATUS_PENGELUARAN_MENUNGGU,
                "disetujuiAtMillis" to FieldValue.delete(),
                "catatanKetua" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateApprovalStatus(
        id: String,
        status: String,
        disetujuiAtMillis: Long?,
        catatan: String
    ): Result<Unit> {
        val docRef = masjidRef.collection("pengeluaran_entries").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID pengeluaran tidak valid." }
            val updates = mapOf<String, Any>(
                "statusPersetujuan" to status,
                "disetujuiAtMillis" to (disetujuiAtMillis ?: FieldValue.delete()),
                "catatanKetua" to catatan.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deletePengeluaranById(id: String): Result<Unit> {
        val docRef = masjidRef.collection("pengeluaran_entries").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID pengeluaran tidak valid." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    override fun observeAllAnggaranPos(): Flow<List<AnggaranPosEntity>> =
        observeSubcollection<AnggaranPosEntity>("anggaran_pos") { items ->
            items.sortedByDescending { it.createdAtMillis }
        }

    override suspend fun insertAnggaranPos(item: AnggaranPosEntity): Result<String> {
        val id = item.id.ifBlank { UUID.randomUUID().toString() }
        val docRef = masjidRef.collection("anggaran_pos").document(id)
        return try {
            val uid = requireUserId()
            val memberUids = resolveMemberUids(uid)
            val payload = mapOf(
                "masjidId" to masjidId,
                "createdByUid" to uid,
                "memberUids" to memberUids,
                "namaPos" to item.namaPos.trim().take(120),
                "kategoriTerkait" to item.kategoriTerkait.trim().take(60),
                "targetDana" to item.targetDana,
                "catatan" to item.catatan.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun updateAnggaranPos(item: AnggaranPosEntity): Result<Unit> {
        val docRef = masjidRef.collection("anggaran_pos").document(item.id)
        return try {
            requireUserId()
            require(item.id.isNotBlank()) { "ID pos anggaran tidak valid." }
            val updates = mapOf<String, Any>(
                "namaPos" to item.namaPos.trim().take(120),
                "kategoriTerkait" to item.kategoriTerkait.trim().take(60),
                "targetDana" to item.targetDana,
                "catatan" to item.catatan.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAnggaranPosById(id: String): Result<Unit> {
        val docRef = masjidRef.collection("anggaran_pos").document(id)
        return try {
            requireUserId()
            require(id.isNotBlank()) { "ID pos anggaran tidak valid." }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
