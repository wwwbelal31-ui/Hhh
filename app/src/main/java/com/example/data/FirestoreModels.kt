package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserSettings(
    val userId: String = "",
    val displayName: String? = null,
    val wakeWord: String = "يا ذكي",
    val autoAnnounceCaller: Boolean = true,
    val speakResponses: Boolean = true,
    val offlineOnlyMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreCustomShortcut(
    @DocumentId val id: String = "",
    val userId: String = "",
    val triggerPhrase: String = "",
    val normalizedTrigger: String = "",
    val targetPackage: String = "",
    val targetAppName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreCommandLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userQuery: String = "",
    val assistantReply: String = "",
    val offlineLocal: Boolean = true,
    val actionCategory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
