package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SearchStrategyTest {
    private val config = SearchConfig(terms = "Engineering Manager\nCTO", queraEnabled = true, pages = 3)
    private fun job(id: String, title: String) = Job("quera", id, title, "Example", city = "تهران", url = "https://example.com/job/$id")
    private class FakeProvider(
        override val usesServerKeywordSearch: Boolean,
        private val pages: Map<Int, JobPage>
    ) : JobProvider {
        override val source = "quera"
        override val pageSize = 15
        val calls = mutableListOf<Pair<String, Int>>()
        override suspend fun search(keyword: String, city: String, page: Int, pageSize: Int): JobPage {
            calls.add(keyword to page)
            return pages.getValue(page)
        }
    }

    @Test fun localModeFetchesOnceAndAppliesAllTerms() = runBlocking {
        val provider = FakeProvider(false, mapOf(1 to JobPage(listOf(
            job("1", "Engineering Manager"), job("2", "CTO"), job("3", "Software Engineer")
        ), 3)))
        val result = SearchEngine(provider).scan(config) { _, _, _ -> }
        assertEquals(listOf("" to 1), provider.calls)
        assertEquals(setOf("1", "2"), result.jobs.map { it.externalId }.toSet())
        val report = result.reports.single()
        assertEquals(3, report.fetched)
        assertEquals(2, report.matched)
        assertEquals(mapOf("عنوان" to 1), report.rejected)
        assertFalse(result.partial)
    }

    @Test fun localModeDoesNotCountRepeatedPageAsComplete() = runBlocking {
        val first = JobPage(listOf(job("1", "CTO")), 3)
        val provider = FakeProvider(false, mapOf(1 to first, 2 to first))
        val result = SearchEngine(provider).scan(config) { _, _, _ -> }
        assertEquals(listOf("" to 1, "" to 2), provider.calls)
        assertEquals(1, result.reports.single().fetched)
        assertTrue(result.partial)
    }

    @Test fun localModePaginatesUntilAllUniqueResultsFetched() = runBlocking {
        val provider = FakeProvider(false, mapOf(
            1 to JobPage(listOf(job("1", "CTO")), 2),
            2 to JobPage(listOf(job("2", "Engineering Manager")), 2)
        ))
        val result = SearchEngine(provider).scan(config) { _, _, _ -> }
        assertEquals(listOf("" to 1, "" to 2), provider.calls)
        assertEquals(2, result.jobs.size)
        assertFalse(result.partial)
    }

    @Test fun existingServerModeRetainsPerKeywordSearch() = runBlocking {
        val provider = FakeProvider(true, mapOf(1 to JobPage(emptyList(), 0)))
        val result = SearchEngine(provider).scan(config) { _, _, _ -> }
        assertEquals(listOf("Engineering Manager" to 1, "CTO" to 1), provider.calls)
        assertEquals(2, result.reports.size)
        assertFalse(result.partial)
    }
}
