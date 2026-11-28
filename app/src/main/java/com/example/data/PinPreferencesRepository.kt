package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.normalizeOfficerId
import com.example.model.MosqueRole
import com.example.util.BkuReportProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pinDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "al_hidayah_role_pins"
)

const val DEFAULT_KETUA_APPROVAL_PIN = "5555"

class PinPreferencesRepository(private val context: Context) {

    private fun keyForRole(role: MosqueRole) = stringPreferencesKey("pin_${role.id}")

    private object ReportKeys {
        val KETUA_APPROVAL_PIN = stringPreferencesKey("pin_ketua_approval")
        val NAMA_MASJID = stringPreferencesKey("bku_nama_masjid")
        val NAMA_KEGIATAN = stringPreferencesKey("bku_nama_kegiatan")
        val KECAMATAN = stringPreferencesKey("bku_kecamatan")
        val KABUPATEN_KOTA = stringPreferencesKey("bku_kabupaten_kota")
        val PROVINSI = stringPreferencesKey("bku_provinsi")
        val NAMA_KETUA = stringPreferencesKey("bku_nama_ketua")
        val NAMA_BENDAHARA = stringPreferencesKey("bku_nama_bendahara")
        val NAMA_SEKRETARIS = stringPreferencesKey("bku_nama_sekretaris")
        val SELECTED_PETUGAS_OFFICER_ID = stringPreferencesKey("selected_petugas_officer_id")
    }

    fun observePinForRole(role: MosqueRole): Flow<String> {
        return context.pinDataStore.data.map { prefs ->
            prefs[keyForRole(role)] ?: role.defaultPin
        }
    }

    fun isUsingDefaultPin(role: MosqueRole): Flow<Boolean> {
        return context.pinDataStore.data.map { prefs ->
            prefs[keyForRole(role)] == null
        }
    }

    suspend fun verifyPin(role: MosqueRole, inputPin: String): Boolean {
        val storedPin = context.pinDataStore.data.first()[keyForRole(role)] ?: role.defaultPin
        return storedPin == inputPin
    }

    suspend fun updatePin(role: MosqueRole, newPin: String) {
        require(newPin.length == 4 && newPin.all { it.isDigit() }) {
            "PIN must be 4 digits"
        }
        context.pinDataStore.edit { prefs ->
            prefs[keyForRole(role)] = newPin
        }
    }

    fun observeKetuaApprovalPin(): Flow<String> {
        return context.pinDataStore.data.map { prefs ->
            prefs[ReportKeys.KETUA_APPROVAL_PIN] ?: DEFAULT_KETUA_APPROVAL_PIN
        }
    }

    suspend fun verifyKetuaApprovalPin(inputPin: String): Boolean {
        val storedPin = context.pinDataStore.data.first()[ReportKeys.KETUA_APPROVAL_PIN]
            ?: DEFAULT_KETUA_APPROVAL_PIN
        return storedPin == inputPin
    }

    suspend fun updateKetuaApprovalPin(newPin: String) {
        require(newPin.length == 4 && newPin.all { it.isDigit() }) {
            "PIN must be 4 digits"
        }
        context.pinDataStore.edit { prefs ->
            prefs[ReportKeys.KETUA_APPROVAL_PIN] = newPin
        }
    }

    fun observeReportProfile(): Flow<BkuReportProfile> {
        val defaults = BkuReportProfile()
        return context.pinDataStore.data.map { prefs ->
            BkuReportProfile(
                namaMasjid = prefs[ReportKeys.NAMA_MASJID]?.takeIf { it.isNotBlank() } ?: defaults.namaMasjid,
                namaKegiatan = prefs[ReportKeys.NAMA_KEGIATAN]?.takeIf { it.isNotBlank() } ?: defaults.namaKegiatan,
                kecamatan = prefs[ReportKeys.KECAMATAN] ?: defaults.kecamatan,
                kabupatenKota = prefs[ReportKeys.KABUPATEN_KOTA]?.takeIf { it.isNotBlank() } ?: defaults.kabupatenKota,
                provinsi = prefs[ReportKeys.PROVINSI]?.takeIf { it.isNotBlank() } ?: defaults.provinsi,
                namaKetuaDkm = prefs[ReportKeys.NAMA_KETUA] ?: defaults.namaKetuaDkm,
                namaBendahara = prefs[ReportKeys.NAMA_BENDAHARA] ?: defaults.namaBendahara,
                namaSekretaris = prefs[ReportKeys.NAMA_SEKRETARIS] ?: defaults.namaSekretaris
            )
        }
    }

    suspend fun updateReportProfile(profile: BkuReportProfile) {
        context.pinDataStore.edit { prefs ->
            prefs[ReportKeys.NAMA_MASJID] = profile.namaMasjid.trim().ifBlank { "Masjid Al-Hidayah Ciloa" }
            prefs[ReportKeys.NAMA_KEGIATAN] = profile.namaKegiatan.trim().ifBlank { "Pembangunan Masjid" }
            prefs[ReportKeys.KECAMATAN] = profile.kecamatan.trim().ifBlank { "-" }
            prefs[ReportKeys.KABUPATEN_KOTA] = profile.kabupatenKota.trim().ifBlank { "Bandung Barat" }
            prefs[ReportKeys.PROVINSI] = profile.provinsi.trim().ifBlank { "Jawa Barat" }
            prefs[ReportKeys.NAMA_KETUA] = profile.namaKetuaDkm.trim()
            prefs[ReportKeys.NAMA_BENDAHARA] = profile.namaBendahara.trim()
            prefs[ReportKeys.NAMA_SEKRETARIS] = profile.namaSekretaris.trim()
        }
    }

    fun observeSelectedPetugasOfficerId(): Flow<String> {
        return context.pinDataStore.data.map { prefs ->
            normalizeOfficerId(prefs[ReportKeys.SELECTED_PETUGAS_OFFICER_ID] ?: OFFICER_1_ID)
        }
    }

    suspend fun updateSelectedPetugasOfficerId(officerId: String) {
        context.pinDataStore.edit { prefs ->
            prefs[ReportKeys.SELECTED_PETUGAS_OFFICER_ID] = normalizeOfficerId(officerId)
        }
    }
}
