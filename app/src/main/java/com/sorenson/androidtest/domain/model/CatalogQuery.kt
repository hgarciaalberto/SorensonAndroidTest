package com.sorenson.androidtest.domain.model

/**
 * What the catalog is currently showing.
 *
 * A sealed type rather than a nullable `String?`, so "no query" is a state the compiler understands
 * and the two endpoints cannot be confused at a call site. A blank search term is not representable
 * as a meaningful [Search]: [from] collapses it to [Popular], which is what keeps the app from ever
 * issuing the request the live API answers with `400 No query param given`.
 */
sealed interface CatalogQuery {
    data object Popular : CatalogQuery

    data class Search(
        val term: String,
    ) : CatalogQuery

    companion object {
        /** [Popular] for a blank or whitespace-only term, otherwise a trimmed [Search]. */
        fun from(rawTerm: String): CatalogQuery = rawTerm.trim().takeIf(String::isNotEmpty)?.let(::Search) ?: Popular
    }
}
