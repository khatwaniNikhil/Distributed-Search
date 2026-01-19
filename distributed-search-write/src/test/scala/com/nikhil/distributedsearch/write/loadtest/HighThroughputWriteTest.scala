package com.nikhil.distributedsearch.write.loadtest

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._
import scala.util.Random

class HighThroughputWriteTest extends Simulation {

  // Configuration
  val baseUrl = System.getProperty("baseUrl", "http://localhost:8082")
  val tenant = System.getProperty("tenant", "tenant1")
  val targetRps = Integer.getInteger("rps", 50).intValue() // Target requests per second
  val duration = Integer.getInteger("duration", 60).intValue()

  // HTTP Protocol Configuration
  val httpProtocol = http
    .baseUrl(baseUrl)
    .acceptHeader("application/json")
    .contentTypeHeader("application/json")
    .header("X-Tenant-ID", tenant)

  // Test Data Generators
  val genres = Array("FICTION", "SCIFI", "MYSTERY", "ROMANCE")
  val ratings = Array("ONE", "TWO", "THREE")
  val authors = Array("John Doe", "Jane Smith", "Robert Brown", "Emily Wilson", "Michael Johnson")
  val titlePrefixes = Array("The", "A", "An", "My", "Our", "The Great", "The Last", "Dark")
  val titleSuffixes = Array("Adventure", "Journey", "Mystery", "Story", "Tale", "Chronicles", "Legacy", "Dream")

  // Generate random book data with guaranteed unique ISBN
  def randomBook() = {
    val timestamp = System.currentTimeMillis()
    val randomSuffix = Random.nextInt(100000)
    val threadId = Thread.currentThread().getId()
    val uniqueId = s"${timestamp}${threadId}${randomSuffix}"
    // Generate ISBN with timestamp to ensure uniqueness
    val isbn = s"978-${uniqueId.takeRight(10).padTo(10, '0')}"
    val title = s"${titlePrefixes(Random.nextInt(titlePrefixes.length))} ${titleSuffixes(Random.nextInt(titleSuffixes.length))} ${Random.nextInt(100000)}"
    val author = authors(Random.nextInt(authors.length))
    val genre = genres(Random.nextInt(genres.length))
    val rating = ratings(Random.nextInt(ratings.length))
    
    s"""{
      "title": "$title",
      "authorName": "$author",
      "isbn": "$isbn",
      "genre": "$genre",
      "ratings": "$rating"
    }"""
  }

  // Feeder for dynamic book creation
  val bookFeeder = Iterator.continually(Map("bookData" -> randomBook()))

  // High-throughput create scenario with NO pauses
  val createBookScenario = scenario("High Throughput Write")
    .feed(bookFeeder)
    .exec(
      http("Create Book")
        .post("/v1/books")
        .body(StringBody("${bookData}"))
        .check(status.in(200, 201))
        .check(jsonPath("$.success").is("true"))
    )
    // NO PAUSE - continuous load

  // Load injection to achieve target RPS
  setUp(
    createBookScenario.inject(
      // Ramp up to target RPS over 10 seconds
      rampUsersPerSec(1).to(targetRps).during(10.seconds),
      // Hold constant RPS for the test duration
      constantUsersPerSec(targetRps).during(duration.seconds)
    ).protocols(httpProtocol)
  ).assertions(
    global.responseTime.max.lt(5000),
    global.responseTime.mean.lt(1000),
    global.successfulRequests.percent.gt(95)
  )
}
