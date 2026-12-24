package com.example.data.firebase

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun buildFirestoreErrorJson(
    error: Throwable,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth = FirebaseAuth.getInstance()
): String {
    val currentUser = auth.currentUser
    val json = JSONObject().apply {
        put("error", error.message ?: error::class.java.simpleName)
        put("operationType", operationType.value)
        put("path", path ?: JSONObject.NULL)
        if (BuildConfig.DEBUG) {
            val providerInfo = JSONArray().apply {
                currentUser?.providerData?.forEach { profile ->
                    put(
                        JSONObject().apply {
                            put("providerId", profile.providerId)
                            put("displayName", profile.displayName)
                            put("email", profile.email)
                            put("photoUrl", profile.photoUrl?.toString())
                        }
                    )
                }
            }
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: JSONObject.NULL)
                    put("email", currentUser?.email ?: JSONObject.NULL)
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                    put("isAnonymous", currentUser?.isAnonymous ?: false)
                    put("tenantId", currentUser?.tenantId ?: JSONObject.NULL)
                    put("providerInfo", providerInfo)
                }
            )
        } else {
            put("signedIn", currentUser != null)
        }
    }
    return json.toString()
}

fun logFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    Log.e("FirestoreError", buildFirestoreErrorJson(error, operationType, path, auth), error)
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth = FirebaseAuth.getInstance()
): Nothing {
    val json = buildFirestoreErrorJson(error, operationType, path, auth)
    Log.e("FirestoreError", json, error)
    throw RuntimeException("FirestoreError: $json", error)
}

fun Throwable.unwrapCancellationCause(): Throwable? {
    var current: Throwable? = this
    while (current is CancellationException) {
        current = current.cause
    }
    return current
}
