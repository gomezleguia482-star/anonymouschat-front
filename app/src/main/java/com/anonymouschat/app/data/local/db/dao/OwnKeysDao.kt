package com.anonymouschat.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.anonymouschat.app.data.local.db.entity.OwnKeysEntity

@Dao
interface OwnKeysDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(ownKeys: OwnKeysEntity)

    @Query("SELECT * FROM own_keys WHERE accountId = :accountId LIMIT 1")
    suspend fun getByAccountId(accountId: String): OwnKeysEntity?

    @Query("DELETE FROM own_keys WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: String)
}