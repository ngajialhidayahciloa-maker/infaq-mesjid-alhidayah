package com.example.model

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class MosqueRole(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val defaultPin: String,
    val icon: ImageVector
) {
    SEKRETARIS(
        id = "sekretaris",
        titleRes = R.string.role_sekretaris,
        descriptionRes = R.string.role_sekretaris_desc,
        defaultPin = "1111",
        icon = Icons.Rounded.EditNote
    ),
    BENDAHARA(
        id = "bendahara",
        titleRes = R.string.role_bendahara,
        descriptionRes = R.string.role_bendahara_desc,
        defaultPin = "2222",
        icon = Icons.Rounded.AccountBalanceWallet
    ),
    PETUGAS(
        id = "petugas",
        titleRes = R.string.role_petugas,
        descriptionRes = R.string.role_petugas_desc,
        defaultPin = "3333",
        icon = Icons.Rounded.Badge
    ),
    PENGURUS(
        id = "pengurus",
        titleRes = R.string.role_pengurus,
        descriptionRes = R.string.role_pengurus_desc,
        defaultPin = "4444",
        icon = Icons.Rounded.Groups
    );

    companion object {
        fun fromId(id: String?): MosqueRole? = entries.firstOrNull { it.id == id }
    }
}
