package com.sriniketh.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GetCategoryMembersInput(
    val category: String,
    val limit: Int = 50,
    val cursor: String? = null
)

@Serializable
data class CategoryMembers(
    val members: List<CategoryMember>,
    @SerialName("next_cursor")
    val nextCursor: String? = null
)

@Serializable
data class CategoryMember(
    val title: String,
    val type: String
)

@Serializable
data class CategoryMembersResult(
    @SerialName("continue")
    val continuation: CategoryMembersContinuation? = null,
    val query: CategoryMembersQuery
)

@Serializable
data class CategoryMembersContinuation(
    val cmcontinue: String
)

@Serializable
data class CategoryMembersQuery(
    @SerialName("categorymembers")
    val categoryMembers: List<CategoryMember>
)

@Serializable
data class GetPageCategoriesInput(
    @SerialName("page_title")
    val title: String
)

@Serializable
data class PageCategories(
    val title: String,
    val categories: List<String>
)
