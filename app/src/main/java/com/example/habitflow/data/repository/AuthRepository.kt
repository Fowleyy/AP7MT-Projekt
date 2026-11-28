package com.example.habitflow.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

class AuthRepository(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    fun getCurrentUser(): FirebaseUser? {
        return firebaseAuth.currentUser
    }

    fun register(
        email: String,
        password: String,
        onResult: (Result<FirebaseUser>) -> Unit
    ) {
        firebaseAuth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = firebaseAuth.currentUser

                    if (user != null) {
                        onResult(Result.success(user))
                    } else {
                        onResult(
                            Result.failure(
                                Exception("Nepodařilo se získat uživatele.")
                            )
                        )
                    }
                } else {
                    onResult(
                        Result.failure(
                            task.exception ?: Exception("Registrace selhala.")
                        )
                    )
                }
            }
    }

    fun login(
        email: String,
        password: String,
        onResult: (Result<FirebaseUser>) -> Unit
    ) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = firebaseAuth.currentUser

                    if (user != null) {
                        onResult(Result.success(user))
                    } else {
                        onResult(
                            Result.failure(
                                Exception("Nepodařilo se získat uživatele.")
                            )
                        )
                    }
                } else {
                    onResult(
                        Result.failure(
                            task.exception ?: Exception("Přihlášení selhalo.")
                        )
                    )
                }
            }
    }

    fun logout() {
        firebaseAuth.signOut()
    }
}