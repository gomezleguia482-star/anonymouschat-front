package com.anonymouschat.app.data.local

import android.content.Context
import androidx.room.withTransaction
import com.anonymouschat.app.data.local.db.AppDatabase
import com.anonymouschat.app.data.remote.ws.MessageSocketManager

/**
 * Borra TODO rastro local de una cuenta -- llamado cuando el backend
 * confirma que la cuenta fue eliminada (ver AccountWipedException /
 * errorCode "ACCOUNT_WIPED"). Es irreversible por diseño, igual que
 * el borrado del lado servidor.
 *
 * db.withTransaction {} agrupa TODOS los deletes de Room en una sola
 * transacción SQL atómica -- o se borra todo, o no se borra nada (si
 * algo falla a mitad de camino, Room hace rollback automático, no
 * queda el dispositivo en un estado a medio borrar).
 *
 * IdentityStorage / SessionStorage / AnonTokenStorage NO son Room --
 * son EncryptedSharedPreferences, así que no pueden participar de la
 * misma transacción SQL. Se ejecutan justo después, en secuencia --
 * no es atómico a nivel de sistema de archivos, pero en la práctica
 * el riesgo de que el proceso muera justo entre el commit de Room y
 * estas líneas es mínimo, y el peor caso (mensajes ya borrados pero
 * la Identity todavía en el vault) es recuperable con un logout manual.
 */
suspend fun wipeAllLocalDataForAccount(context: Context, accountId: String) {
    val db = AppDatabase.getInstance(context)

    db.withTransaction {
        db.decryptedMessageDao().deleteAllForAccount(accountId)
        db.chatSessionDao().deleteAllForAccount(accountId)
        db.ownOneTimePrekeyDao().deleteAllForAccount(accountId)
        db.ownKeysDao().deleteByAccountId(accountId)
    }

    MessageSocketManager.disconnect()
    SessionStorage.clearSession(context)
    AnonTokenStorage.clear(context)
    IdentityStorage.deleteIdentity(context, accountId)
}