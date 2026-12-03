package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.SetoranEntity
import com.example.model.MosqueRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val OFFICER_1_ID = "petugas_1"
const val OFFICER_2_ID = "petugas_2"
const val DEFAULT_OFFICER_1_NAME = "Petugas 1"
const val DEFAULT_OFFICER_2_NAME = "Petugas 2"
const val COLLECTOR_SEKRETARIS_ID = "sekretaris"
const val COLLECTOR_BENDAHARA_ID = "bendahara"
const val COLLECTOR_PENGURUS_ID = "pengurus"
const val COLLECTOR_SEKRETARIS_NAME = "Sekretaris"
const val COLLECTOR_BENDAHARA_NAME = "Bendahara"
const val COLLECTOR_PENGURUS_NAME = "Pengurus"
const val DEFAULT_SYNCED_KETUA_PIN = "5555"

enum class ManagedPinTarget(
    val label: String,
    val defaultPin: String,
    val firestoreField: String
) {
    PETUGAS("Petugas", MosqueRole.PETUGAS.defaultPin, "pinPetugas"),
    SEKRETARIS("Sekretaris", MosqueRole.SEKRETARIS.defaultPin, "pinSekretaris"),
    BENDAHARA("Bendahara", MosqueRole.BENDAHARA.defaultPin, "pinBendahara"),
    PENGURUS("Pengurus", MosqueRole.PENGURUS.defaultPin, "pinPengurus"),
    KETUA_APPROVAL("Persetujuan Ketua", DEFAULT_SYNCED_KETUA_PIN, "pinKetuaApproval")
}

private fun validPinOrDefault(raw: String, fallback: String): String {
    return if (raw.length == 4 && raw.all(Char::isDigit)) raw else fallback
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeMasjidId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MasjidWorkspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val joinCode: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val officer1Name: String = DEFAULT_OFFICER_1_NAME,
    val officer2Name: String = DEFAULT_OFFICER_2_NAME,
    val pinPetugas: String = MosqueRole.PETUGAS.defaultPin,
    val pinSekretaris: String = MosqueRole.SEKRETARIS.defaultPin,
    val pinBendahara: String = MosqueRole.BENDAHARA.defaultPin,
    val pinPengurus: String = MosqueRole.PENGURUS.defaultPin,
    val pinKetuaApproval: String = DEFAULT_SYNCED_KETUA_PIN,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolveOfficerName(officerId: String): String {
        return when (officerId) {
            OFFICER_2_ID -> officer2Name.ifBlank { DEFAULT_OFFICER_2_NAME }
            else -> officer1Name.ifBlank { DEFAULT_OFFICER_1_NAME }
        }
    }

    fun resolvePin(target: ManagedPinTarget): String {
        return when (target) {
            ManagedPinTarget.PETUGAS -> validPinOrDefault(pinPetugas, target.defaultPin)
            ManagedPinTarget.SEKRETARIS -> validPinOrDefault(pinSekretaris, target.defaultPin)
            ManagedPinTarget.BENDAHARA -> validPinOrDefault(pinBendahara, target.defaultPin)
            ManagedPinTarget.PENGURUS -> validPinOrDefault(pinPengurus, target.defaultPin)
            ManagedPinTarget.KETUA_APPROVAL -> validPinOrDefault(pinKetuaApproval, target.defaultPin)
        }
    }

    fun resolvePinForRole(role: MosqueRole): String {
        return when (role) {
            MosqueRole.PETUGAS -> resolvePin(ManagedPinTarget.PETUGAS)
            MosqueRole.SEKRETARIS -> resolvePin(ManagedPinTarget.SEKRETARIS)
            MosqueRole.BENDAHARA -> resolvePin(ManagedPinTarget.BENDAHARA)
            MosqueRole.PENGURUS -> resolvePin(ManagedPinTarget.PENGURUS)
        }
    }

    fun resolveKetuaApprovalPin(): String = resolvePin(ManagedPinTarget.KETUA_APPROVAL)
}

@Keep
@IgnoreExtraProperties
data class MasjidInvite(
    @DocumentId val id: String = "",
    val masjidId: String = "",
    val masjidName: String = "",
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class OfficerCustodySummary(
    val officerId: String,
    val officerName: String,
    val totalInfaq: Long,
    val totalDonatur: Long,
    val totalTerkumpul: Long,
    val totalDisetor: Long,
    val totalTerverifikasi: Long,
    val menungguVerifikasi: Long,
    val kasDiTangan: Long
)

data class RoleCustodySummary(
    val collectorId: String,
    val collectorName: String,
    val totalTerkumpul: Long,
    val totalDisetor: Long,
    val totalTerverifikasi: Long,
    val menungguVerifikasi: Long,
    val kasDiTangan: Long
)

enum class DonaturDepositStatus {
    DIRECT_BENDAHARA,
    VERIFIED_BY_BENDAHARA,
    PENDING_BENDAHARA_VERIFICATION,
    PARTIAL_DEPOSIT,
    UNDEPOSITED
}

fun isOfficerCollectorId(rawPetugasId: String): Boolean {
    return rawPetugasId.isBlank() ||
        rawPetugasId == OFFICER_1_ID ||
        rawPetugasId == OFFICER_2_ID
}

fun normalizeOfficerId(rawPetugasId: String): String {
    return if (rawPetugasId == OFFICER_2_ID) OFFICER_2_ID else OFFICER_1_ID
}

fun normalizeDonaturCollectorId(rawPetugasId: String): String {
    return when (rawPetugasId) {
        OFFICER_1_ID,
        OFFICER_2_ID,
        COLLECTOR_SEKRETARIS_ID,
        COLLECTOR_BENDAHARA_ID,
        COLLECTOR_PENGURUS_ID -> rawPetugasId
        else -> OFFICER_1_ID
    }
}

fun computeOfficerCustodySummaries(
    workspace: MasjidWorkspace?,
    infaqEntries: List<InfaqEntryEntity>,
    donaturEntries: List<DonaturEntity>,
    setoranHistory: List<SetoranEntity>
): List<OfficerCustodySummary> {
    val officers = listOf(
        OFFICER_1_ID to (workspace?.resolveOfficerName(OFFICER_1_ID) ?: DEFAULT_OFFICER_1_NAME),
        OFFICER_2_ID to (workspace?.resolveOfficerName(OFFICER_2_ID) ?: DEFAULT_OFFICER_2_NAME)
    )
    return officers.map { (officerId, officerName) ->
        val totalInfaq = infaqEntries
            .filter { normalizeOfficerId(it.petugasId) == officerId }
            .sumOf { it.jumlahSetor }
        val totalDonatur = donaturEntries
            .filter { isOfficerCollectorId(it.petugasId) && normalizeOfficerId(it.petugasId) == officerId }
            .sumOf { it.jumlahDonasi }
        val officerSetoran = setoranHistory
            .filter { isOfficerCollectorId(it.petugasId) && normalizeOfficerId(it.petugasId) == officerId }
        val totalDisetor = officerSetoran.sumOf { it.jumlahSetor }
        val totalTerverifikasi = officerSetoran
            .filter { it.verifiedByBendahara }
            .sumOf { it.jumlahSetor }
        val menungguVerifikasi = officerSetoran
            .filter { !it.verifiedByBendahara }
            .sumOf { it.jumlahSetor }
        val totalTerkumpul = totalInfaq + totalDonatur
        val kasDiTangan = totalTerkumpul - totalDisetor
        OfficerCustodySummary(
            officerId = officerId,
            officerName = officerName,
            totalInfaq = totalInfaq,
            totalDonatur = totalDonatur,
            totalTerkumpul = totalTerkumpul,
            totalDisetor = totalDisetor,
            totalTerverifikasi = totalTerverifikasi,
            menungguVerifikasi = menungguVerifikasi,
            kasDiTangan = kasDiTangan
        )
    }
}

fun computeRoleDepositSummary(
    collectorId: String,
    collectorName: String,
    donaturEntries: List<DonaturEntity>,
    setoranHistory: List<SetoranEntity>
): RoleCustodySummary {
    val totalTerkumpul = donaturEntries
        .filter { normalizeDonaturCollectorId(it.petugasId) == collectorId }
        .sumOf { it.jumlahDonasi }
    val roleSetoran = setoranHistory
        .filter { normalizeDonaturCollectorId(it.petugasId) == collectorId }
    val totalDisetor = roleSetoran.sumOf { it.jumlahSetor }
    val totalTerverifikasi = roleSetoran
        .filter { it.verifiedByBendahara }
        .sumOf { it.jumlahSetor }
    val menungguVerifikasi = roleSetoran
        .filter { !it.verifiedByBendahara }
        .sumOf { it.jumlahSetor }
    val kasDiTangan = (totalTerkumpul - totalDisetor).coerceAtLeast(0L)
    return RoleCustodySummary(
        collectorId = collectorId,
        collectorName = collectorName,
        totalTerkumpul = totalTerkumpul,
        totalDisetor = totalDisetor,
        totalTerverifikasi = totalTerverifikasi,
        menungguVerifikasi = menungguVerifikasi,
        kasDiTangan = kasDiTangan
    )
}

private data class ChronologicalCollectionEntry(
    val timestampMillis: Long,
    val sortKey: String,
    val amount: Long,
    val donaturId: String?
)

fun resolveDonaturDepositStatusMap(
    infaqEntries: List<InfaqEntryEntity>,
    donaturEntries: List<DonaturEntity>,
    setoranHistory: List<SetoranEntity>
): Map<String, DonaturDepositStatus> {
    if (donaturEntries.isEmpty()) return emptyMap()
    val result = mutableMapOf<String, DonaturDepositStatus>()

    fun assignFifo(
        items: List<ChronologicalCollectionEntry>,
        collectorSetoran: List<SetoranEntity>
    ) {
        val verifiedTotal = collectorSetoran.filter { it.verifiedByBendahara }.sumOf { it.jumlahSetor }
        val depositedTotal = collectorSetoran.sumOf { it.jumlahSetor }
        var cumSum = 0L
        items
            .sortedWith(compareBy<ChronologicalCollectionEntry> { it.timestampMillis }.thenBy { it.sortKey })
            .forEach { item ->
                val prevCum = cumSum
                cumSum += item.amount
                val donaturId = item.donaturId
                if (donaturId != null) {
                    val status = when {
                        cumSum <= verifiedTotal -> DonaturDepositStatus.VERIFIED_BY_BENDAHARA
                        cumSum <= depositedTotal -> DonaturDepositStatus.PENDING_BENDAHARA_VERIFICATION
                        prevCum < depositedTotal -> DonaturDepositStatus.PARTIAL_DEPOSIT
                        else -> DonaturDepositStatus.UNDEPOSITED
                    }
                    result[donaturId] = status
                }
            }
    }

    // 1. Bendahara-received Donatur is already directly in Bendahara treasury
    donaturEntries
        .filter { normalizeDonaturCollectorId(it.petugasId) == COLLECTOR_BENDAHARA_ID }
        .forEach { result[it.id] = DonaturDepositStatus.DIRECT_BENDAHARA }

    // 2. Officer 1 & Officer 2 (pooled Infaq KK + Donatur per officer)
    listOf(OFFICER_1_ID, OFFICER_2_ID).forEach { officerId ->
        val items = buildList {
            infaqEntries
                .filter { normalizeOfficerId(it.petugasId) == officerId }
                .forEach { entry ->
                    add(
                        ChronologicalCollectionEntry(
                            timestampMillis = entry.createdAtMillis,
                            sortKey = "0_${entry.id}",
                            amount = entry.jumlahSetor,
                            donaturId = null
                        )
                    )
                }
            donaturEntries
                .filter { isOfficerCollectorId(it.petugasId) && normalizeOfficerId(it.petugasId) == officerId }
                .forEach { entry ->
                    add(
                        ChronologicalCollectionEntry(
                            timestampMillis = entry.tanggalMillis,
                            sortKey = "1_${entry.id}",
                            amount = entry.jumlahDonasi,
                            donaturId = entry.id
                        )
                    )
                }
        }
        val officerSetoran = setoranHistory
            .filter { isOfficerCollectorId(it.petugasId) && normalizeOfficerId(it.petugasId) == officerId }
        assignFifo(items, officerSetoran)
    }

    // 3. Sekretaris & Pengurus (each deposits their entrusted Donatur entries to Bendahara)
    listOf(COLLECTOR_SEKRETARIS_ID, COLLECTOR_PENGURUS_ID).forEach { collectorId ->
        val items = donaturEntries
            .filter { normalizeDonaturCollectorId(it.petugasId) == collectorId }
            .map { entry ->
                ChronologicalCollectionEntry(
                    timestampMillis = entry.tanggalMillis,
                    sortKey = entry.id,
                    amount = entry.jumlahDonasi,
                    donaturId = entry.id
                )
            }
        val roleSetoran = setoranHistory
            .filter { normalizeDonaturCollectorId(it.petugasId) == collectorId }
        assignFifo(items, roleSetoran)
    }

    return result
}

sealed interface WorkspaceGateState {
    data object Loading : WorkspaceGateState
    data object SignedOut : WorkspaceGateState
    data class NeedsMasjidSetup(
        val userId: String,
        val displayName: String,
        val email: String,
        val memberMasjids: List<MasjidWorkspace>
    ) : WorkspaceGateState
    data class Ready(
        val userId: String,
        val displayName: String,
        val email: String,
        val activeMasjid: MasjidWorkspace,
        val memberMasjids: List<MasjidWorkspace>
    ) : WorkspaceGateState
    data class Error(val message: String) : WorkspaceGateState
}
