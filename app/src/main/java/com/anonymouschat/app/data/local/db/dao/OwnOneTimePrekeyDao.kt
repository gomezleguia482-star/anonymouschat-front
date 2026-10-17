package com.anonymouschat.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.anonymouschat.app.data.local.db.entity.OwnOneTimePrekeyEntity

@Dao
interface OwnOneTimePrekeyDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(prekeys: List<OwnOneTimePrekeyEntity>)

    @Query("""
        SELECT * FROM own_one_time_prekeys 
        WHERE accountId = :accountId AND used = 0 
        ORDER BY id ASC 
        LIMIT 1
    """)
    suspend fun getNextAvailable(accountId: String): OwnOneTimePrekeyEntity?

    /**
     * NUEVO -- lista TODOS los OPKs sin usar de esta cuenta, no solo
     * el próximo. Usado por MessageSocketManager para calcular, al
     * conectar (o reponer el pool), la lista COMPLETA de direcciones
     * temporales a escuchar -- una por cada OPK todavía "vivo" en un
     * QR que alguien podría escanear en cualquier momento.
     */
    @Query("SELECT * FROM own_one_time_prekeys WHERE accountId = :accountId AND used = 0")
    suspend fun getAllAvailable(accountId: String): List<OwnOneTimePrekeyEntity>

    @Query("SELECT COUNT(*) FROM own_one_time_prekeys WHERE accountId = :accountId AND used = 0")
    suspend fun countAvailable(accountId: String): Int

    @Query("SELECT * FROM own_one_time_prekeys WHERE accountId = :accountId AND prekeyId = :prekeyId LIMIT 1")
    suspend fun getByPrekeyId(accountId: String, prekeyId: Int): OwnOneTimePrekeyEntity?

    @Query("UPDATE own_one_time_prekeys SET used = 1, privateKey = '' WHERE accountId = :accountId AND prekeyId = :prekeyId")
    suspend fun markUsedAndWipe(accountId: String, prekeyId: Int)

    @Query("SELECT EXISTS(SELECT 1 FROM own_one_time_prekeys WHERE accountId = :accountId AND publicKey = :publicKey LIMIT 1)")
    suspend fun existsByPublicKey(accountId: String, publicKey: String): Boolean

    @Query("DELETE FROM own_one_time_prekeys WHERE accountId = :accountId")
    suspend fun deleteAllForAccount(accountId: String)
}