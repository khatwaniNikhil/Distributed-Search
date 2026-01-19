package com.nikhil.distributedsearch.loadtest

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._
import scala.util.Random

class ReadServiceLoadTest extends Simulation {

  // Configuration
  val baseUrl = System.getProperty("baseUrl", "http://localhost:8081")
  val tenant = System.getProperty("tenant", "tenant1")
  val users = Integer.getInteger("users", 50)
  val duration = Integer.getInteger("duration", 60)

  // HTTP Protocol Configuration
  val httpProtocol = http
    .baseUrl(baseUrl)
    .acceptHeader("application/json")
    .header("X-Tenant-ID", tenant)

  // Search queries for different scenarios
  val searchQueries = Array("gatsby", "orwell", "1984", "fiction", "kill", "dune", "herbert", "lee")
  val fuzzySearchQueries = Array("gats", "orwel", "kil", "dun", "herb")
  val genres = Array("FICTION", "SCIFI", "MYSTERY", "ROMANCE")
  val ratings = Array("ONE", "TWO", "THREE")

  // Feeders
  val searchFeeder = Iterator.continually(Map("searchQuery" -> searchQueries(Random.nextInt(searchQueries.length))))
  val fuzzyFeeder = Iterator.continually(Map("fuzzyQuery" -> fuzzySearchQueries(Random.nextInt(fuzzySearchQueries.length))))
  val genreFeeder = Iterator.continually(Map("genre" -> genres(Random.nextInt(genres.length))))
  val ratingFeeder = Iterator.continually(Map("rating" -> ratings(Random.nextInt(ratings.length))))

  // Scenario 1: Full Text Search
  val fullTextSearchScenario = scenario("Full Text Search")
    .feed(searchFeeder)
    .exec(
      http("Search Books")
        .get("/v1/books/search?q=${searchQuery}")
        .check(status.is(200))
        .check(jsonPath("$.success").is("true"))
        .check(jsonPath("$.data.books").exists)
        .check(responseTimeInMillis.lte(2000))
    )
    .pause(1, 3)

  // Scenario 2: Fuzzy Search
  val fuzzySearchScenario = scenario("Fuzzy Search")
    .feed(fuzzyFeeder)
    .exec(
      http("Fuzzy Search Books")
        .get("/v1/books/fuzzysearch?approxTitle=${fuzzyQuery}")
        .check(status.is(200))
        .check(jsonPath("$.success").is("true"))
        .check(jsonPath("$.data.books").exists)
        .check(responseTimeInMillis.lte(2000))
    )
    .pause(1, 3)

  // Scenario 3: Get Facets
  val facetsScenario = scenario("Get Facets")
    .feed(searchFeeder)
    .exec(
      http("Get Facets")
        .get("/v1/books/facets?text=${searchQuery}")
        .check(status.is(200))
        .check(jsonPath("$.agg_genre").exists)
        .check(jsonPath("$.agg_ratings").exists)
        .check(responseTimeInMillis.lte(1500))
    )
    .pause(1, 2)

  // Scenario 4: Faceted Search with Filters
  val facetedSearchScenario = scenario("Faceted Search with Filters")
    .feed(searchFeeder)
    .feed(genreFeeder)
    .feed(ratingFeeder)
    .exec(
      http("Search with Genre Filter")
        .get("/v1/books/facets?text=${searchQuery}&genres=${genre}")
        .check(status.is(200))
        .check(responseTimeInMillis.lte(2000))
    )
    .pause(1)
    .exec(
      http("Search with Multiple Filters")
        .get("/v1/books/facets?text=${searchQuery}&genres=${genre}&ratings=${rating}")
        .check(status.is(200))
        .check(responseTimeInMillis.lte(2000))
    )
    .pause(1, 2)

  // Scenario 5: Mixed Read Operations (Realistic User Behavior)
  val mixedReadScenario = scenario("Mixed Read Operations")
    .feed(searchFeeder)
    .exec(
      http("Search Books")
        .get("/v1/books/search?q=${searchQuery}")
        .check(status.is(200))
        .check(jsonPath("$.data.books[0].id").optional.saveAs("bookId"))
    )
    .pause(1)
    .doIf(session => session.contains("bookId")) {
      exec(
        http("Get Book by ID")
          .get("/v1/books/${bookId}")
          .check(status.is(200))
          .check(jsonPath("$.data.id").exists)
      )
    }
    .pause(1)
    .exec(
      http("Get Facets")
        .get("/v1/books/facets?text=${searchQuery}")
        .check(status.is(200))
    )
    .pause(2, 4)

  // Scenario 6: High Throughput Search
  val highThroughputScenario = scenario("High Throughput Search")
    .feed(searchFeeder)
    .exec(
      http("Rapid Search")
        .get("/v1/books/search?q=${searchQuery}")
        .check(status.is(200))
    )
    .pause(100.milliseconds, 500.milliseconds)

  // Scenario 7: Cache Performance Test
  val cacheTestScenario = scenario("Cache Performance Test")
    .exec(
      http("First Request (Cache Miss)")
        .get("/v1/books/1")
        .check(status.is(200))
        .check(responseTimeInMillis.saveAs("firstRequestTime"))
    )
    .pause(500.milliseconds)
    .exec(
      http("Second Request (Cache Hit)")
        .get("/v1/books/1")
        .check(status.is(200))
        .check(responseTimeInMillis.lte(100)) // Should be much faster
    )
    .pause(2)

  // Load Profile: Different load patterns for different scenarios
  setUp(
    // Normal search load
    fullTextSearchScenario.inject(
      rampUsers(users).during(duration.seconds)
    ).protocols(httpProtocol),
    
    // Fuzzy search load (lower volume)
    fuzzySearchScenario.inject(
      rampUsers(users / 3).during(duration.seconds)
    ).protocols(httpProtocol),
    
    // Facets load
    facetsScenario.inject(
      rampUsers(users / 2).during(duration.seconds)
    ).protocols(httpProtocol),
    
    // Faceted search with filters
    facetedSearchScenario.inject(
      rampUsers(users / 4).during(duration.seconds)
    ).protocols(httpProtocol),
    
    // Mixed realistic load
    mixedReadScenario.inject(
      rampUsers(users / 2).during(duration.seconds)
    ).protocols(httpProtocol),
    
    // High throughput burst
    highThroughputScenario.inject(
      nothingFor(10.seconds),
      atOnceUsers(users / 2)
    ).protocols(httpProtocol),
    
    // Cache test
    cacheTestScenario.inject(
      rampUsers(users / 5).during(duration.seconds)
    ).protocols(httpProtocol)
  ).assertions(
    global.responseTime.max.lt(5000),
    global.responseTime.mean.lt(1000),
    global.successfulRequests.percent.gt(95)
  )
}
