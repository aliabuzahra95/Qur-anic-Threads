package com.example.quranicthreads.data.local

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation

data class ReflectionWithTags(
    @Embedded val reflection: ReflectionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = ReflectionTagCrossRef::class,
            parentColumn = "reflectionId",
            entityColumn = "tagId",
        ),
    )
    val tags: List<TagEntity>,
)
