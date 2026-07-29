package com.yuno.smarttests.clients.queries

import com.yuno.smarttests.domains.MatchQuality
import com.yuno.smarttests.domains.SearchCriteria

data class TieredQuery(
    val matchQuality: MatchQuality,
    val query: String,
)

object PublicApiPaymentQuery {
    private const val SERVICE = "service:public-api"
    private const val PAYMENTS_ENDPOINT = "@attributes.request.url:\"/v1/payments\""
    private const val POST_METHOD = "@attributes.request.http_method:POST"

    fun tieredQueries(criteria: SearchCriteria): List<TieredQuery> =
        listOf(
            TieredQuery(MatchQuality.EXACT, buildQuery(criteria, includeCountry = true, includeCurrency = true)),
            TieredQuery(MatchQuality.RELAXED_CURRENCY, buildQuery(criteria, includeCountry = true, includeCurrency = false)),
            TieredQuery(
                MatchQuality.RELAXED_COUNTRY_CURRENCY,
                buildQuery(criteria, includeCountry = false, includeCurrency = false),
            ),
        )

    fun byPaymentCode(paymentCode: String): String = "$SERVICE $PAYMENTS_ENDPOINT $POST_METHOD ${responseContains(paymentCode)}"

    private fun buildQuery(
        criteria: SearchCriteria,
        includeCountry: Boolean,
        includeCurrency: Boolean,
    ): String =
        buildList {
            add(SERVICE)
            add(PAYMENTS_ENDPOINT)
            add(POST_METHOD)
            add(responseContains(criteria.methodType.uppercase()))
            add(responseContains(criteria.provider.uppercase()))
            if (includeCountry) add(responseContains(criteria.country.uppercase()))
            if (includeCurrency) add(responseContains(criteria.currency.uppercase()))
        }.joinToString(" ")

    private fun responseContains(value: String): String = "@attributes.response.body:*$value*"
}
