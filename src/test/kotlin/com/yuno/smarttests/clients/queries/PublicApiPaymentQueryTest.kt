package com.yuno.smarttests.clients.queries

import com.yuno.smarttests.domains.MatchQuality
import com.yuno.smarttests.domains.SearchCriteria
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class PublicApiPaymentQueryTest {
    private val criteria = SearchCriteria(methodType = "CARD", country = "BR", currency = "BRL", provider = "stripe")

    @Test
    fun `builds three tiers anchored to the public api payments endpoint`() {
        val tiers = PublicApiPaymentQuery.tieredQueries(criteria)

        assertThat(tiers.map { it.matchQuality })
            .containsExactly(MatchQuality.EXACT, MatchQuality.RELAXED_CURRENCY, MatchQuality.RELAXED_COUNTRY_CURRENCY)
        tiers.forEach { tier ->
            assertThat(tier.query)
                .contains("service:public-api")
                .contains("""@attributes.request.url:"/v1/payments"""")
                .contains("@attributes.request.http_method:POST")
                .contains("@attributes.response.body:*CARD*")
                .contains("@attributes.response.body:*STRIPE*")
        }
    }

    @Test
    fun `exact tier narrows by country and currency wildcards`() {
        val exact = PublicApiPaymentQuery.tieredQueries(criteria).first { it.matchQuality == MatchQuality.EXACT }

        assertThat(exact.query)
            .contains("@attributes.response.body:*BR*")
            .contains("@attributes.response.body:*BRL*")
    }

    @Test
    fun `relaxed tiers drop currency and then country`() {
        val tiers = PublicApiPaymentQuery.tieredQueries(criteria)
        val relaxedCurrency = tiers.first { it.matchQuality == MatchQuality.RELAXED_CURRENCY }
        val relaxedBoth = tiers.first { it.matchQuality == MatchQuality.RELAXED_COUNTRY_CURRENCY }

        assertThat(relaxedCurrency.query).doesNotContain("*BRL*").contains("@attributes.response.body:*BR*")
        assertThat(relaxedBoth.query).doesNotContain("*BR*").doesNotContain("*BRL*")
    }

    @Test
    fun `uppercases provider and method type wildcards`() {
        val lowercase = criteria.copy(provider = "dlocal", methodType = "card")

        val query = PublicApiPaymentQuery.tieredQueries(lowercase).first().query

        assertThat(query)
            .contains("@attributes.response.body:*DLOCAL*")
            .contains("@attributes.response.body:*CARD*")
    }

    @Test
    fun `payment code query filters the payments endpoint by response content`() {
        val query = PublicApiPaymentQuery.byPaymentCode("pay-123")

        assertThat(query)
            .contains("service:public-api")
            .contains("""@attributes.request.url:"/v1/payments"""")
            .contains("@attributes.request.http_method:POST")
            .contains("@attributes.response.body:*pay-123*")
    }
}
