package com.example.network

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class CloudPlayerProfile(
    val nickname: String,
    val avatarId: Int,
    val gear: HeroGear
)

class InvalidCloudPlayerProfileException(message: String) : Exception(message)

class FirestorePlayerProfileRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun load(uid: String): CloudPlayerProfile? {
        val snapshot = firestore.collection(PROFILE_COLLECTION).document(uid).get().await()
        if (!snapshot.exists()) return null

        val gear = snapshot.get("gear") as? Map<*, *>
            ?: throw InvalidCloudPlayerProfileException("Firestore profilinde ekipman verisi yok.")
        val heroLevel = gear.requiredInt("heroLevel").requireRange(
            1..99,
            "Firestore profilindeki kahraman seviyesi geçersiz."
        )
        val heroXp = gear.requiredInt("heroXp").requireRange(
            0 until heroLevel * 100,
            "Firestore profilindeki XP değeri geçersiz."
        )
        val rawAvatarId = snapshot.getLong("avatarId")
            ?: throw InvalidCloudPlayerProfileException("Firestore profilinde kahraman seçimi yok.")
        if (rawAvatarId !in 0L..AvatarStyle.ALL.lastIndex.toLong()) {
            throw InvalidCloudPlayerProfileException("Firestore profilindeki kahraman seçimi geçersiz.")
        }
        val avatarId = rawAvatarId.toInt()

        return CloudPlayerProfile(
            nickname = RoleDistributor.sanitizeNickname(
                snapshot.getString("nickname")
                    ?: throw InvalidCloudPlayerProfileException("Firestore profilinde oyuncu adı yok.")
            ),
            avatarId = avatarId,
            gear = HeroGear(
                weaponLv = gear.requiredInt("weaponLv").requireRange(1..5000, "Silah seviyesi geçersiz."),
                armorLv = gear.requiredInt("armorLv").requireRange(1..5000, "Zırh seviyesi geçersiz."),
                vitalityLv = gear.requiredInt("vitalityLv").requireRange(1..5000, "Can seviyesi geçersiz."),
                heroLevel = heroLevel,
                heroXp = heroXp
            )
        )
    }

    suspend fun save(uid: String, profile: CloudPlayerProfile) {
        val safeProfile = profile.copy(
            nickname = RoleDistributor.sanitizeNickname(profile.nickname),
            avatarId = AvatarStyle.normalizeId(profile.avatarId)
        )
        firestore.collection(PROFILE_COLLECTION).document(uid).set(
            mapOf(
                "nickname" to safeProfile.nickname,
                "avatarId" to safeProfile.avatarId,
                "gear" to mapOf(
                    "weaponLv" to safeProfile.gear.weaponLv.coerceIn(1, 5000),
                    "armorLv" to safeProfile.gear.armorLv.coerceIn(1, 5000),
                    "vitalityLv" to safeProfile.gear.vitalityLv.coerceIn(1, 5000),
                    "heroLevel" to safeProfile.gear.heroLevel.coerceIn(1, 99),
                    "heroXp" to safeProfile.gear.heroXp.coerceAtLeast(0)
                        .coerceAtMost(safeProfile.gear.heroLevel.coerceIn(1, 99) * 100 - 1)
                ),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private fun Map<*, *>.requiredInt(field: String): Int {
        val value = this[field] as? Number
            ?: throw InvalidCloudPlayerProfileException("Firestore profil alanı '$field' geçersiz.")
        if (value.toLong() !in Int.MIN_VALUE..Int.MAX_VALUE) {
            throw InvalidCloudPlayerProfileException("Firestore profil alanı '$field' sınır dışında.")
        }
        return value.toInt()
    }

    private fun Int.requireRange(range: IntRange, message: String): Int {
        if (this !in range) throw InvalidCloudPlayerProfileException(message)
        return this
    }

    private companion object {
        const val PROFILE_COLLECTION = "playerProfiles"
    }
}
