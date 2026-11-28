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

fun normalizeOfficerId(rawPetugasId: String): String {
    return if (rawPetugasId == OFFICER_2_ID) OFFICER_2_ID else OFFICER_1_ID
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
            .filter { normalizeOfficerId(it.petugasId) == officerId }
            .sumOf { it.jumlahDonasi }
        val officerSetoran = setoranHistory
            .filter { normalizeOfficerId(it.petugasId) == officerId }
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
