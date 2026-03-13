package com.example.quranicthreads.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "reflection_tag_cross_ref",
    primaryKeys = ["reflectionId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = ReflectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["reflectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["tagId"]),
    ],
)
data class ReflectionTagCrossRef(
    val reflectionId: Long,
    val tagId: Long,
)
