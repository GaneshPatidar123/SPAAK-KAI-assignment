package com.smarrtifai.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

data class SavedAvatar(
    val height: Float,
    val shoulderWidth: Float,
    val hipWidth: Float,
    val hairStyle: String,
    val teeColor: Int
)

data class CustomGarment(
    val id: Int,
    val name: String,
    val imagePath: String,
    val colorHex: String,
    val type: String
)

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "avatarx.db"
        private const val DATABASE_VERSION = 1

        // Avatar Table
        private const val TABLE_AVATAR = "avatar_table"
        private const val COL_AVATAR_ID = "id"
        private const val COL_HEIGHT = "height"
        private const val COL_SHOULDER_WIDTH = "shoulder_width"
        private const val COL_HIP_WIDTH = "hip_width"
        private const val COL_HAIR_STYLE = "hair_style"
        private const val COL_TEE_COLOR = "tee_color"

        // Garments Table
        private const val TABLE_GARMENTS = "garments_table"
        private const val COL_GARMENT_ID = "id"
        private const val COL_GARMENT_NAME = "name"
        private const val COL_IMAGE_PATH = "image_path"
        private const val COL_COLOR_HEX = "color_hex"
        private const val COL_TYPE = "type"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createAvatarTable = """
            CREATE TABLE $TABLE_AVATAR (
                $COL_AVATAR_ID INTEGER PRIMARY KEY,
                $COL_HEIGHT REAL,
                $COL_SHOULDER_WIDTH REAL,
                $COL_HIP_WIDTH REAL,
                $COL_HAIR_STYLE TEXT,
                $COL_TEE_COLOR INTEGER
            )
        """.trimIndent()

        val createGarmentsTable = """
            CREATE TABLE $TABLE_GARMENTS (
                $COL_GARMENT_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_GARMENT_NAME TEXT,
                $COL_IMAGE_PATH TEXT,
                $COL_COLOR_HEX TEXT,
                $COL_TYPE TEXT
            )
        """.trimIndent()

        db.execSQL(createAvatarTable)
        db.execSQL(createGarmentsTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_AVATAR")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_GARMENTS")
        onCreate(db)
    }

    // --- Avatar Methods ---

    fun saveAvatar(avatar: SavedAvatar) {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COL_AVATAR_ID, 1) // Always ID 1 for single active profile
            put(COL_HEIGHT, avatar.height)
            put(COL_SHOULDER_WIDTH, avatar.shoulderWidth)
            put(COL_HIP_WIDTH, avatar.hipWidth)
            put(COL_HAIR_STYLE, avatar.hairStyle)
            put(COL_TEE_COLOR, avatar.teeColor)
        }
        try {
            db.insertWithOnConflict(
                TABLE_AVATAR,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error saving avatar", e)
        } finally {
            db.close()
        }
    }

    fun getAvatar(): SavedAvatar? {
        val db = this.readableDatabase
        var avatar: SavedAvatar? = null
        val query = "SELECT * FROM $TABLE_AVATAR WHERE $COL_AVATAR_ID = 1"
        val cursor = db.rawQuery(query, null)
        try {
            if (cursor.moveToFirst()) {
                val height = cursor.getFloat(cursor.getColumnIndexOrThrow(COL_HEIGHT))
                val shoulderWidth = cursor.getFloat(cursor.getColumnIndexOrThrow(COL_SHOULDER_WIDTH))
                val hipWidth = cursor.getFloat(cursor.getColumnIndexOrThrow(COL_HIP_WIDTH))
                val hairStyle = cursor.getString(cursor.getColumnIndexOrThrow(COL_HAIR_STYLE))
                val teeColor = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TEE_COLOR))
                avatar = SavedAvatar(height, shoulderWidth, hipWidth, hairStyle, teeColor)
            }
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error reading avatar", e)
        } finally {
            cursor.close()
            db.close()
        }
        return avatar
    }

    // --- Garment Methods ---

    fun addCustomGarment(name: String, imagePath: String, colorHex: String, type: String): Boolean {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COL_GARMENT_NAME, name)
            put(COL_IMAGE_PATH, imagePath)
            put(COL_COLOR_HEX, colorHex)
            put(COL_TYPE, type)
        }
        var success = false
        try {
            val result = db.insert(TABLE_GARMENTS, null, values)
            success = result != -1L
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error adding custom garment", e)
        } finally {
            db.close()
        }
        return success
    }

    fun getCustomGarments(): List<CustomGarment> {
        val db = this.readableDatabase
        val garmentsList = mutableListOf<CustomGarment>()
        val query = "SELECT * FROM $TABLE_GARMENTS ORDER BY $COL_GARMENT_ID DESC"
        val cursor = db.rawQuery(query, null)
        try {
            if (cursor.moveToFirst()) {
                do {
                    val id = cursor.getInt(cursor.getColumnIndexOrThrow(COL_GARMENT_ID))
                    val name = cursor.getString(cursor.getColumnIndexOrThrow(COL_GARMENT_NAME))
                    val imagePath = cursor.getString(cursor.getColumnIndexOrThrow(COL_IMAGE_PATH))
                    val colorHex = cursor.getString(cursor.getColumnIndexOrThrow(COL_COLOR_HEX))
                    val type = cursor.getString(cursor.getColumnIndexOrThrow(COL_TYPE))
                    garmentsList.add(CustomGarment(id, name, imagePath, colorHex, type))
                } while (cursor.moveToNext())
            }
        } catch (e: Exception) {
            Log.e("DatabaseHelper", "Error fetching custom garments", e)
        } finally {
            cursor.close()
            db.close()
        }
        return garmentsList
    }
}
