package com.example.quranicthreads.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ReflectionEntity::class, TagEntity::class, ReflectionTagCrossRef::class, BookmarkEntity::class],
    version = 6,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reflectionDao(): ReflectionDao
    abstract fun tagDao(): TagDao
    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private fun createTagTables(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `tags` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `normalizedName` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_normalizedName` ON `tags` (`normalizedName`)"
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `reflection_tag_cross_ref` (
                    `reflectionId` INTEGER NOT NULL,
                    `tagId` INTEGER NOT NULL,
                    PRIMARY KEY(`reflectionId`, `tagId`),
                    FOREIGN KEY(`reflectionId`) REFERENCES `reflections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_reflection_tag_cross_ref_tagId` ON `reflection_tag_cross_ref` (`tagId`)"
            )
        }

        private val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                createTagTables(db)
            }
        }

        private val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `reflection_tag_cross_ref`")
                db.execSQL("DROP TABLE IF EXISTS `tags`")
                createTagTables(db)
            }
        }

        private val migration3To4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `reflections` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val migration4To5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `surahNumber` INTEGER NOT NULL,
                        `ayahNumber` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmarks_surahNumber_ayahNumber` ON `bookmarks` (`surahNumber`, `ayahNumber`)"
                )
            }
        }

        private val migration5To6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reflections_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `surahNumber` INTEGER,
                        `ayahNumber` INTEGER,
                        `title` TEXT NOT NULL DEFAULT '',
                        `content` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `reflections_new` (`id`, `surahNumber`, `ayahNumber`, `title`, `content`, `createdAt`, `updatedAt`, `isPinned`)
                    SELECT `id`, `surahNumber`, `ayahNumber`, '', `content`, `createdAt`, `updatedAt`, `isPinned`
                    FROM `reflections`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `reflections`")
                db.execSQL("ALTER TABLE `reflections_new` RENAME TO `reflections`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_reflections_surahNumber_ayahNumber` ON `reflections` (`surahNumber`, `ayahNumber`)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "quranic_threads.db",
                ).addMigrations(migration1To2, migration2To3, migration3To4, migration4To5, migration5To6)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
