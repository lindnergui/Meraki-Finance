package com.meraki.financas.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KeywordRuleDao {

    @Query("SELECT * FROM keyword_rules ORDER BY LENGTH(keyword) DESC, matchCount DESC, id ASC")
    fun observeAll(): Flow<List<KeywordRuleEntity>>

    @Query("SELECT * FROM keyword_rules ORDER BY LENGTH(keyword) DESC, matchCount DESC, id ASC")
    suspend fun getAll(): List<KeywordRuleEntity>

    @Query("SELECT * FROM keyword_rules WHERE keyword = :keyword LIMIT 1")
    suspend fun getByKeyword(keyword: String): KeywordRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: KeywordRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<KeywordRuleEntity>)

    @Query("UPDATE keyword_rules SET matchCount = matchCount + 1 WHERE id = :ruleId")
    suspend fun incrementMatchCount(ruleId: Long)

    @Delete
    suspend fun delete(rule: KeywordRuleEntity)

    @Query("DELETE FROM keyword_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM keyword_rules")
    suspend fun deleteAll()
}
