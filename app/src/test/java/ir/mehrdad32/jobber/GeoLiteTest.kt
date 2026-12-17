package ir.mehrdad32.jobber

import ir.mehrdad32.jobber.domain.*
import org.junit.Assert.*
import org.junit.Test

class GeoLiteTest {
    private val home = GeoPlace("home", "Home", 35.77, 51.33)
    private val target = GeoPlace("ref:test", "سید خندان", 35.74, 51.44)
    private fun job(region: String, id: String = "1", city: String = "تهران", source: String = "jobvision") =
        Job(source, id, "CTO", "Company", city = city, region = region, url = "https://example.com")

    @Test fun distanceAndBands() {
        val km = straightKm(home, target)
        assertTrue(km in 10.0..11.0)
        assertEquals(0.0, straightKm(home, home), 1e-8)
        assertEquals(DistanceBand.GREEN, distanceBand(5.0, 5.0, 12.0))
        assertEquals(DistanceBand.YELLOW, distanceBand(12.0, 5.0, 12.0))
        assertEquals(DistanceBand.ORANGE, distanceBand(12.1, 5.0, 12.0))
    }
    @Test fun normalizesPersianAndSpacing() {
        val resolver = GeoResolver(GeoState(listOf(target), home))
        assertEquals(target.id, resolver.resolve(job("سيدخندان"))?.place?.id)
        assertEquals(straightKm(home, target) * 1.3, resolver.resolve(job("سید‌خندان"))!!.km!!, 1e-8)
    }
    @Test fun manualMappingReusedAcrossSources() {
        val key = geoMappingKey(job("محله A"))
        val state = GeoState(listOf(target), home, mapOf(key to GeoAlias("محله A", target.id)))
        val resolver = GeoResolver(state)
        assertTrue(resolver.resolve(job("محله A", "2", source = "irantalent"))!!.manual)
        assertEquals(target.id, resolver.resolve(job("محله A", "3", source = "jobinja"))?.place?.id)
    }
    @Test fun cityOnlyAndOtherCitiesNeverGuess() {
        val resolver = GeoResolver(GeoState(listOf(target), home))
        assertNull(resolver.resolve(job("")))
        assertNull(resolver.resolve(job("سید خندان", city = "کرج")))
        assertNotEquals(geoMappingKey(job("", "1")), geoMappingKey(job("", "2")))
    }
    @Test fun companyMappingOnlyForSameCompanyAndMissingRegion() {
        val a = job("", "sample/abcd", source = "jobinja")
        val k = geoCompanyKey(a)!!
        val resolver = GeoResolver(GeoState(listOf(target), home, mapOf(k to GeoAlias("Sample", target.id))))
        assertEquals(target.id, resolver.resolve(job("", "sample/efgh", source = "jobinja"))?.place?.id)
        assertNull(resolver.resolve(job("", "another/abcd", source = "jobinja")))
        assertNull(geoCompanyKey(job("ونک", "sample/abcd", source = "jobinja")))
    }
    @Test fun newNeighborhoodAndSquareAliases() {
        val points = listOf(
            GeoPlace("amir", "امیرآباد", 35.73336, 51.39016),
            GeoPlace("saei", "ساعی", 35.74121, 51.41616),
            GeoPlace("tavanir", "توانیر", 35.74871, 51.40981),
            GeoPlace("haft", "میدان هفت تیر", 35.71715, 51.42674)
        )
        val resolver = GeoResolver(GeoState(points))
        mapOf("امیر آباد" to "amir", "Amirabad" to "amir", "ساعی" to "saei", "Saei" to "saei",
            "میدان توانیر" to "tavanir", "Tavanir" to "tavanir", "هفت‌تیر" to "haft", "Haft Tir" to "haft")
            .forEach { (name, id) -> assertEquals(name, id, resolver.resolve(job(name))?.place?.id) }
    }
    @Test fun noHomeNoDistance() {
        val r = GeoResolver(GeoState(listOf(target))).resolve(job("سید خندان"))
        assertEquals(target.id, r?.place?.id)
        assertNull(r?.km)
    }
}
