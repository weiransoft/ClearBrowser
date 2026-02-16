package com.clearbrowser.data.database.dao

import androidx.room.*
import com.clearbrowser.data.database.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun getAll(): Flow<List<BookmarkEntity>>
    
    @Query("SELECT * FROM bookmarks WHERE folder = :folder ORDER BY createdAt DESC")
    fun getByFolder(folder: String): Flow<List<BookmarkEntity>>
    
    @Query("SELECT * FROM bookmarks WHERE url = :url")
    suspend fun getByUrl(url: String): BookmarkEntity?
    
    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    suspend fun isBookmarked(url: String): Boolean
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long
    
    @Update
    suspend fun update(bookmark: BookmarkEntity)
    
    @Delete
    suspend fun delete(bookmark: BookmarkEntity)
    
    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)
    
    @Query("SELECT * FROM bookmarks WHERE title LIKE :query OR url LIKE :query")
    fun search(query: String): Flow<List<BookmarkEntity>>
}
