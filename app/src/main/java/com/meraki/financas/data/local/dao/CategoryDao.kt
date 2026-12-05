package com.meraki.financas.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.SubcategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY displayOrder ASC, id ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Transaction
    @Query("SELECT * FROM categories ORDER BY displayOrder ASC, id ASC")
    fun observeCategoriesWithSubcategories(): Flow<List<CategoryWithSubcategories>>

    @Query("SELECT * FROM categories ORDER BY displayOrder ASC, id ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query("SELECT * FROM subcategories ORDER BY displayOrder ASC, id ASC")
    suspend fun getAllSubcategories(): List<SubcategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubcategory(subcategory: SubcategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubcategories(subcategories: List<SubcategoryEntity>)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("UPDATE categories SET percentage = :percentage WHERE id = :categoryId")
    suspend fun updateCategoryPercentage(categoryId: Long, percentage: Int)

    @Query("UPDATE categories SET displayOrder = :displayOrder WHERE id = :categoryId")
    suspend fun updateCategoryOrder(categoryId: Long, displayOrder: Int)

    @Transaction
    suspend fun updatePercentagesAtomically(percentages: Map<Long, Int>) {
        percentages.forEach { (categoryId, percentage) ->
            updateCategoryPercentage(categoryId = categoryId, percentage = percentage)
        }
    }

    @Transaction
    suspend fun updateCategoryOrdersAtomically(orders: Map<Long, Int>) {
        orders.forEach { (categoryId, order) ->
            updateCategoryOrder(categoryId = categoryId, displayOrder = order)
        }
    }

    @Query("SELECT * FROM subcategories WHERE categoryId = :categoryId ORDER BY displayOrder ASC, id ASC")
    suspend fun getSubcategoriesForCategory(categoryId: Long): List<SubcategoryEntity>

    @Query("UPDATE subcategories SET name = :name WHERE id = :subcategoryId")
    suspend fun renameSubcategory(subcategoryId: Long, name: String)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: Long)

    @Query("DELETE FROM subcategories WHERE id = :id")
    suspend fun deleteSubcategoryById(id: Long)

    @Query("DELETE FROM subcategories")
    suspend fun deleteAllSubcategories()

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()
}
