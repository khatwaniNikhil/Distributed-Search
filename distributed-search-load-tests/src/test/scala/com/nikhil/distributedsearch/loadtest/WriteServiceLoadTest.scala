package com.nikhil.distributedsearch.loadtest

import io.gatling.core.Predef._
import io.gatling.http.Predef._
import scala.concurrent.duration._
import scala.util.Random

class WriteServiceLoadTest extends Simulation {

  // Configuration
  val baseUrl = System.getProperty("baseUrl", "http://localhost:8082")
  val tenant = System.getProperty("tenant", "tenant1")
  val users = Integer.getInteger("users", 10)
  val duration = Integer.getInteger("duration", 60)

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

  // Generate random book data
  def randomBook() = {
    val id = Random.alphanumeric.take(10).mkString
    val isbn = s"978-${Random.nextInt(10)}${Random.nextInt(1000000000)}"
    val title = s"${titlePrefixes(Random.nextInt(titlePrefixes.length))} ${titleSuffixes(Random.nextInt(titleSuffixes.length))} ${Random.nextInt(1000)}"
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

  // Scenarios
  val createBookScenario = scenario("Create Books")
    .feed(bookFeeder)
    .exec(
      http("Create Book")
        .post("/v1/books")
        .body(StringBody("${bookData}"))
        .check(status.in(200, 201))
        .check(jsonPath("$.success").is("true"))
        .check(jsonPath("$.data.id").saveAs("bookId"))
    )
    .pause(1)

  val createAndDeleteScenario = scenario("Create and Delete Books")
    .feed(bookFeeder)
    .exec(
      http("Create Book")
        .post("/v1/books")
        .body(StringBody("${bookData}"))
        .check(status.in(200, 201))
        .check(jsonPath("$.data.id").saveAs("bookId"))
    )
    .pause(2)
    .exec(
      http("Delete Book")
        .delete("/v1/books/${bookId}")
        .check(status.in(200, 204))
    )

  val mixedWriteScenario = scenario("Mixed Write Operations")
    .feed(bookFeeder)
    .randomSwitch(
      70.0 -> exec(
        http("Create Book")
          .post("/v1/books")
          .body(StringBody("${bookData}"))
          .check(status.in(200, 201))
      ),
      30.0 -> exec(
        http("Create Book")
          .post("/v1/books")
          .body(StringBody("${bookData}"))
          .check(status.in(200, 201))
          .check(jsonPath("$.data.id").saveAs("bookId"))
      ).pause(1).exec(
        http("Delete Book")
          .delete("/v1/books/${bookId}")
          .check(status.in(200, 204))
      )
    )

  // Load Profile: Ramp up users over time
  setUp(
    createBookScenario.inject(
      rampUsers(users).during(duration.seconds)
    ).protocols(httpProtocol),
    
    createAndDeleteScenario.inject(
      rampUsers(users / 2).during(duration.seconds)
    ).protocols(httpProtocol),
    
    mixedWriteScenario.inject(
      rampUsers(users / 2).during(duration.seconds)
    ).protocols(httpProtocol)
  ).assertions(
    global.responseTime.max.lt(5000),
    global.successfulRequests.percent.gt(95)
  )
}
