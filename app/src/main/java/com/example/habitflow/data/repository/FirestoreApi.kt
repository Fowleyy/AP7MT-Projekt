
package com.example.habitflow.data.repository

import com.example.habitflow.data.local.HabitEntity
import com.google.firebase.auth.FirebaseAuth
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import org.json.JSONArray
import java.io.IOException

class FirestoreApi {

    private val client = OkHttpClient()
    private val firebaseAuth = FirebaseAuth.getInstance()

    private val baseUrl =
        "https://firestore.googleapis.com/v1/projects/habitflow-8454c/databases/(default)/documents"

    private val jsonMediaType =
        "application/json; charset=utf-8".toMediaType()

    fun createTestDocument(onResult: (Result<String>) -> Unit) {
        val user = firebaseAuth.currentUser

        if (user == null) {
            onResult(Result.failure(Exception("Uživatel není přihlášen.")))
            return
        }

        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                val token = tokenResult.token

                if (token == null) {
                    onResult(Result.failure(Exception("Nepodařilo se získat Firebase token.")))
                    return@addOnSuccessListener
                }

                val json = JSONObject().apply {
                    put("fields", JSONObject().apply {
                        put(
                            "message",
                            JSONObject().put(
                                "stringValue",
                                "HabitFlow REST API funguje!"
                            )
                        )
                    })
                }

                val body = json.toString().toRequestBody(jsonMediaType)

                val request = Request.Builder()
                    .url("$baseUrl/users/${user.uid}/test/connection")
                    .addHeader("Authorization", "Bearer $token")
                    .patch(body)
                    .build()

                executeRequest(request, onResult)
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun saveHabit(
        habit: HabitEntity,
        onResult: (Result<String>) -> Unit
    ) {
        val user = firebaseAuth.currentUser

        if (user == null) {
            onResult(Result.failure(Exception("Uživatel není přihlášen.")))
            return
        }

        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                val token = tokenResult.token

                if (token == null) {
                    onResult(Result.failure(Exception("Nepodařilo se získat Firebase token.")))
                    return@addOnSuccessListener
                }

                val fields = JSONObject().apply {
                    put("cloudId", JSONObject().put("stringValue", habit.cloudId))
                    put("name", JSONObject().put("stringValue", habit.name))
                    put("description", JSONObject().put("stringValue", habit.description))
                    put("emoji", JSONObject().put("stringValue", habit.emoji))
                    put("repeatType", JSONObject().put("stringValue", habit.repeatType))
                    put("scheduledDays", JSONObject().put("stringValue", habit.scheduledDays))
                    put("isActive", JSONObject().put("booleanValue", habit.isActive))
                    put("isCompleted", JSONObject().put("booleanValue", habit.isCompleted))

                    put(
                        "reminderTime",
                        if (habit.reminderTime != null) {
                            JSONObject().put("stringValue", habit.reminderTime)
                        } else {
                            JSONObject().put("nullValue", JSONObject.NULL)
                        }
                    )
                }

                val json = JSONObject().put("fields", fields)
                val body = json.toString().toRequestBody(jsonMediaType)

                val request = Request.Builder()
                    .url("$baseUrl/users/${user.uid}/habits/${habit.cloudId}")
                    .addHeader("Authorization", "Bearer $token")
                    .patch(body)
                    .build()

                executeRequest(
                    request,
                    onResult,
                    "Návyk byl úspěšně uložen do Firestore."
                )
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun getHabits(onResult: (Result<List<HabitEntity>>) -> Unit) {
        val user = firebaseAuth.currentUser

        if (user == null) {
            onResult(Result.failure(Exception("Uživatel není přihlášen.")))
            return
        }

        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                val token = tokenResult.token

                if (token == null) {
                    onResult(Result.failure(Exception("Nepodařilo se získat Firebase token.")))
                    return@addOnSuccessListener
                }

                val request = Request.Builder()
                    .url("$baseUrl/users/${user.uid}/habits?pageSize=1000")
                    .addHeader("Authorization", "Bearer $token")
                    .get()
                    .build()

                client.newCall(request).enqueue(object : Callback {

                    override fun onFailure(call: Call, e: IOException) {
                        onResult(Result.failure(e))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            if (!it.isSuccessful) {
                                val error = it.body?.string()
                                    ?: "HTTP chyba: ${it.code}"

                                onResult(Result.failure(Exception(error)))
                                return
                            }

                            try {
                                val responseBody = it.body?.string()
                                    ?: throw Exception("Prázdná odpověď Firestore.")

                                val json = JSONObject(responseBody)
                                val documents = json.optJSONArray("documents")
                                    ?: JSONArray()

                                val habits = mutableListOf<HabitEntity>()

                                for (i in 0 until documents.length()) {
                                    val document = documents.getJSONObject(i)
                                    val fields = document.getJSONObject("fields")

                                    val habit = HabitEntity(
                                        cloudId = fields
                                            .optJSONObject("cloudId")
                                            ?.optString("stringValue")
                                            ?: document.getString("name").substringAfterLast("/"),

                                        name = fields
                                            .optJSONObject("name")
                                            ?.optString("stringValue")
                                            ?: "",

                                        description = fields
                                            .optJSONObject("description")
                                            ?.optString("stringValue")
                                            ?: "",

                                        emoji = fields
                                            .optJSONObject("emoji")
                                            ?.optString("stringValue")
                                            ?: "🎯",

                                        repeatType = fields
                                            .optJSONObject("repeatType")
                                            ?.optString("stringValue")
                                            ?: "DAILY",

                                        scheduledDays = fields
                                            .optJSONObject("scheduledDays")
                                            ?.optString("stringValue")
                                            ?: "",

                                        reminderTime = fields
                                            .optJSONObject("reminderTime")
                                            ?.optString("stringValue")
                                            ?.takeIf { value -> value.isNotEmpty() },

                                        isActive = fields
                                            .optJSONObject("isActive")
                                            ?.optBoolean("booleanValue")
                                            ?: true,

                                        isCompleted = fields
                                            .optJSONObject("isCompleted")
                                            ?.optBoolean("booleanValue")
                                            ?: false
                                    )

                                    habits.add(habit)
                                }

                                onResult(Result.success(habits))

                            } catch (e: Exception) {
                                onResult(Result.failure(e))
                            }
                        }
                    }
                })
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun deleteHabit(
        cloudId: String,
        onResult: (Result<String>) -> Unit
    ) {
        val user = firebaseAuth.currentUser

        if (user == null) {
            onResult(Result.failure(Exception("Uživatel není přihlášen.")))
            return
        }

        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                val token = tokenResult.token

                if (token == null) {
                    onResult(Result.failure(Exception("Nepodařilo se získat Firebase token.")))
                    return@addOnSuccessListener
                }

                val request = Request.Builder()
                    .url("$baseUrl/users/${user.uid}/habits/$cloudId")
                    .addHeader("Authorization", "Bearer $token")
                    .delete()
                    .build()

                executeRequest(
                    request,
                    onResult,
                    "Návyk byl smazán z Firestore.",
                    treatNotFoundAsSuccess = true
                )
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun saveCompletion(
        cloudId: String,
        date: String,
        onResult: (Result<String>) -> Unit
    ) {
        val user = firebaseAuth.currentUser

        if (user == null) {
            onResult(Result.failure(Exception("Uživatel není přihlášen.")))
            return
        }

        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                val token = tokenResult.token

                if (token == null) {
                    onResult(Result.failure(Exception("Nepodařilo se získat Firebase token.")))
                    return@addOnSuccessListener
                }

                val json = JSONObject().apply {
                    put("fields", JSONObject().apply {
                        put("date", JSONObject().put("stringValue", date))
                    })
                }

                val body = json.toString().toRequestBody(jsonMediaType)

                val request = Request.Builder()
                    .url("$baseUrl/users/${user.uid}/habits/$cloudId/completions/$date")
                    .addHeader("Authorization", "Bearer $token")
                    .patch(body)
                    .build()

                executeRequest(
                    request,
                    onResult,
                    "Dokončení návyku bylo uloženo do Firestore."
                )
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun deleteCompletion(
        cloudId: String,
        date: String,
        onResult: (Result<String>) -> Unit
    ) {
        val user = firebaseAuth.currentUser

        if (user == null) {
            onResult(Result.failure(Exception("Uživatel není přihlášen.")))
            return
        }

        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                val token = tokenResult.token

                if (token == null) {
                    onResult(Result.failure(Exception("Nepodařilo se získat Firebase token.")))
                    return@addOnSuccessListener
                }

                val request = Request.Builder()
                    .url("$baseUrl/users/${user.uid}/habits/$cloudId/completions/$date")
                    .addHeader("Authorization", "Bearer $token")
                    .delete()
                    .build()

                executeRequest(
                    request,
                    onResult,
                    "Dokončení návyku bylo odstraněno z Firestore.",
                    treatNotFoundAsSuccess = true
                )
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    fun getCompletions(
        cloudId: String,
        onResult: (Result<List<String>>) -> Unit
    ) {
        val user = firebaseAuth.currentUser

        if (user == null) {
            onResult(Result.failure(Exception("Uživatel není přihlášen.")))
            return
        }

        user.getIdToken(false)
            .addOnSuccessListener { tokenResult ->
                val token = tokenResult.token

                if (token == null) {
                    onResult(Result.failure(Exception("Nepodařilo se získat Firebase token.")))
                    return@addOnSuccessListener
                }

                val request = Request.Builder()
                    .url("$baseUrl/users/${user.uid}/habits/$cloudId/completions?pageSize=1000")
                    .addHeader("Authorization", "Bearer $token")
                    .get()
                    .build()

                client.newCall(request).enqueue(object : Callback {

                    override fun onFailure(call: Call, e: IOException) {
                        onResult(Result.failure(e))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use {
                            if (!it.isSuccessful) {
                                val error = it.body?.string()
                                    ?: "HTTP chyba: ${it.code}"

                                onResult(Result.failure(Exception(error)))
                                return
                            }

                            try {
                                val responseBody = it.body?.string() ?: "{}"
                                val json = JSONObject(responseBody)

                                val documents = json.optJSONArray("documents")
                                    ?: JSONArray()

                                val dates = mutableListOf<String>()

                                for (i in 0 until documents.length()) {
                                    val document = documents.getJSONObject(i)
                                    val fields = document.optJSONObject("fields")

                                    val date = fields
                                        ?.optJSONObject("date")
                                        ?.optString("stringValue")
                                        ?.takeIf { value -> value.isNotEmpty() }
                                        ?: document
                                            .optString("name")
                                            .substringAfterLast("/")

                                    if (date.isNotEmpty()) {
                                        dates.add(date)
                                    }
                                }

                                onResult(Result.success(dates))

                            } catch (e: Exception) {
                                onResult(Result.failure(e))
                            }
                        }
                    }
                })
            }
            .addOnFailureListener {
                onResult(Result.failure(it))
            }
    }

    private fun executeRequest(
        request: Request,
        onResult: (Result<String>) -> Unit,
        successMessage: String = "Spojení s Firestore funguje!",
        treatNotFoundAsSuccess: Boolean = false
    ) {
        client.newCall(request).enqueue(object : Callback {

            override fun onFailure(call: Call, e: IOException) {
                onResult(Result.failure(e))
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (it.isSuccessful || (treatNotFoundAsSuccess && it.code == 404)) {
                        onResult(Result.success(successMessage))
                    } else {
                        val error = it.body?.string()
                            ?: "HTTP chyba: ${it.code}"

                        onResult(Result.failure(Exception(error)))
                    }
                }
            }
        })
    }
}
