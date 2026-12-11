package com.example.data

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

object FirestoreErrorHandler {
    fun handleFirestoreError(error: Throwable, actionLabel: String = "synchronisation"): Exception {
        if (error is CancellationException) throw error
        if (error is FirebaseFirestoreException) {
            val friendly = when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Accès refusé lors de la $actionLabel. Vérifiez votre compte Google."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Session expirée. Reconnectez-vous avec Google."
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "Connexion cloud indisponible. Vos modifications sont conservées localement."
                FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                    "Données invalides rejetées par le serveur ($actionLabel)."
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    "Programme introuvable dans le cloud."
                else -> error.localizedMessage ?: "Erreur cloud ($actionLabel)."
            }
            return Exception(friendly, error)
        }
        return Exception(error.localizedMessage ?: "Erreur lors de la $actionLabel.", error)
    }
}
