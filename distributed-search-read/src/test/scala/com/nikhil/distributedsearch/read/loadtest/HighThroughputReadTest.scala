package com.nikhil.distributedsearch.read.loadtest

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._
import scala.util.Random

class HighThroughputTest extends Simulation {

  // Configuration
  val baseUrl = System.getProperty("baseUrl", "http://localhost:8081")
  val tenant = System.getProperty("tenant", "tenant1")
  val targetRps = Integer.getInteger("rps", 100).intValue() // Target requests per second
  val duration = Integer.getInteger("duration", 60).intValue()

  // HTTP Protocol Configuration
  val httpProtocol = http
    .baseUrl(baseUrl)
    .acceptHeader("application/json")
    .header("X-Tenant-ID", tenant)

  // Search queries
  val searchQueries = Array("gatsby", "orwell", "1984", "fiction", "kill", "dune", "herbert", "lee")
  val searchFeeder = Iterator.continually(Map("searchQuery" -> searchQueries(Random.nextInt(searchQueries.length))))

  // Simple high-throughput search scenario with NO pauses
  val searchScenario = scenario("High Throughput Search")
    .feed(searchFeeder)
    .exec(
      http("Search Books")
        .get("/v1/books/search?q=${searchQuery}")
        .check(status.is(200))
        .check(jsonPath("$.success").is("true"))
    )
    // NO PAUSE - continuous load

  // Load injection to achieve target RPS
  // Using constantUsersPerSec to maintain steady rate
  setUp(
    searchScenario.inject(
      // Ramp up to target RPS over 10 seconds
      rampUsersPerSec(1).to(targetRps).during(10.seconds),
      // Hold constant RPS for the test duration
      constantUsersPerSec(targetRps).during(duration.seconds)
    ).protocols(httpProtocol)
  ).assertions(
    global.responseTime.max.lt(5000),
    global.responseTime.mean.lt(500),
    global.successfulRequests.percent.gt(95)
  )
}
