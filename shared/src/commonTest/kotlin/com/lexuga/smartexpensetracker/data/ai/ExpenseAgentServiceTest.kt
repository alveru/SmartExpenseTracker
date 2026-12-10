package com.lexuga.smartexpensetracker.data.ai

import com.lexuga.smartexpensetracker.di.createHttpClient
import com.lexuga.smartexpensetracker.domain.model.Expense
import com.lexuga.smartexpensetracker.domain.model.ExpenseCategory
import com.lexuga.smartexpensetracker.domain.util.startOfDayMillis
import com.lexuga.smartexpensetracker.domain.util.startOfNextDayMillis
import com.lexuga.smartexpensetracker.testing.FakeExpenseRepository
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.contentType
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class ExpenseAgentServiceTest {

    // Wednesday 2026-12-09, noon in Mexico City (UTC-6, no DST).
    private val tz = TimeZone.of("America/Mexico_City")
    private val today = LocalDate(2026, 12, 9)
    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-09T18:00:00Z")
    }

    @Test
    fun clientSerializesAJsonObjectBody() = runTest {
        var sent: String? = null
        val client = createHttpClient(MockEngine { request ->
            sent = (request.body as TextContent).text
            respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        })

        client.post("https://fake.test") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("a", 1) })
        }

        assertEquals("""{"a":1}""", sent)
    }

    @Test
    fun logsExpenseForTodayWhenNoDateIsGiven() = runTest {
        val repo = FakeExpenseRepository()
        val gemini = FakeGemini(
            ok(response(addExpenseCall("c1", amount = 35))),
            ok(response(textPart("Logged 35 USD for gas.")))
        )

        val result = service(gemini, repo).processInput(
            "I spent 35 on gas"
        )

        assertEquals(ExpenseAgentResult.TextAnswer("Logged 35 USD for gas."), result)
        val saved = repo.expenses.single()
        assertEquals("gas", saved.description)
        assertEquals(35.0, saved.amount)
        assertEquals("2026-12-09", saved.dateLabel)
        assertEquals(today.startOfDayMillis(tz), saved.dateInMillis)
    }

    @Test
    fun logExpenseOnTheDateTheModelResolved() = runTest {
        val repo = FakeExpenseRepository()
        val gemini = FakeGemini(
            ok(response(addExpenseCall("c1", amount = 20, date = "2026-12-06"))),
            ok(response(textPart("Done.")))
        )

        service(gemini, repo).processInput("20 on coffee yesterday")

        val saved = repo.expenses.single()
        assertEquals("2026-12-06", saved.dateLabel)
        assertEquals(LocalDate(2026, 12, 6).startOfDayMillis(tz), saved.dateInMillis)
    }

    @Test
    fun everyParallelCallGetsAResponseWithItsOwnId() = runTest {
        val repo = FakeExpenseRepository()
        val gemini = FakeGemini(
            ok(
                response(
                    addExpenseCall("c1", amount = 12),
                    functionCall("c2", "getExpenseSummary", buildJsonObject {  })
                )
            ),
            ok(response(textPart("All Done.")))
        )

        service(gemini, repo).processInput("log 12 on lunch and tell me my total")

        val response = gemini.requests[1].functionResponses()
        assertEquals(
            listOf("c1", "c2"),
            response.map { it["id"]!!.jsonPrimitive.content }
        )
        assertEquals(
            listOf("addExpense", "getExpenseSummary"),
            response.map { it["name"]!!.jsonPrimitive.content }
        )
    }

    @Test
    fun invalidDateIsNotSavedAndTheModelIsToldWhy() = runTest {
        val repo = FakeExpenseRepository()
        val gemini = FakeGemini(
            ok(response(addExpenseCall("c1", amount = 20, date = "yesterday"))),
            ok(response(textPart("Sorry, I could not log that.")))
        )

        service(gemini, repo).processInput("20 on coffee yesterday")

        assertTrue(repo.expenses.isEmpty(), "an expense with an unparseabledate must not be saved.")
        val status = gemini.requests[1].functionResponses().single()
            .responseBody()["status"]!!.jsonPrimitive.content
        assertTrue(
            "yesterday" in status,
            "the model should be told which date was rejected, but got: $status"
        )
    }

    @Test
    fun nonPositiveAmountIsNotSaved() = runTest {
        val repo = FakeExpenseRepository()
        val gemini = FakeGemini(
            ok(response(addExpenseCall("c1", amount = 0))),
            ok(response(textPart("That amount is not valid.")))
        )

        service(gemini, repo).processInput("I spent nothing")

        assertTrue(repo.expenses.isEmpty())
    }

    @Test
    fun summaryRangeIncludesTheWholeLastDayAndNothingAfter() = runTest {
        val dec1 = LocalDate(2026, 12, 1)
        val dec7 = LocalDate(2026, 12, 7)
        val repo = FakeExpenseRepository(
            listOf(
                expense(5.0, dec1.startOfDayMillis(tz) - 1),        // Nov 30, 23:59:59.999 -> out
                expense(10.0, dec1.startOfDayMillis(tz)),           // first instant of Dec 1 -> in
                expense(20.0, dec7.startOfNextDayMillis(tz) - 1),   // last instant of Dec 7  -> in
                expense(40.0, dec7.startOfNextDayMillis(tz)),       // first instant of Dec 8 -> out
            )
        )
        val gemini = FakeGemini(
            ok(response(summaryCall("c1", startDate = "2026-12-01", endDate = "2026-12-07"))),
            ok(response(textPart("You spent 30.")))
        )

        service(gemini, repo).processInput("how much did I spend from Dec 1 to Dec 7?")

        val summary = gemini.requests[1].functionResponses().single().responseBody()
        assertEquals(2, summary["expenseCount"]!!.jsonPrimitive.int)
        assertEquals(30.0, summary["exactGrandTotal"]!!.jsonPrimitive.double)
        assertEquals("2026-12-01 to 2026-12-07 (inclusive)", summary["range"]!!.jsonPrimitive.content)
    }

    @Test
    fun summaryWithEndBeforeStartReturnsAndError() = runTest {
        val gemini = FakeGemini(
            ok(response(summaryCall("c1",
                startDate = "2026-12-07",
                endDate = "2026-12-01"))),
            ok(response(textPart("Those dates look reversed.")))
        )

        service(gemini, FakeExpenseRepository())
            .processInput("spending from Dec 7 to Dec 1")

        val body = gemini.requests[1].functionResponses().single().responseBody()
        assertTrue("error" in body, "expected an error object but got: $body")
    }

    @Test
    fun plainTextAnswerNeedsOnlyOneRequest() = runTest {
        val gemini = FakeGemini(
            ok(response(textPart("Hello! Tell me what you spent.")))
        )

        val result = service(gemini, FakeExpenseRepository())
            .processInput("hi")

        assertEquals(ExpenseAgentResult.TextAnswer("Hello! Tell me what you spent."), result)
        assertEquals(1, gemini.requests.size)
    }

    @Test
    fun systemInstructionTellsTheModelTodaysDate() = runTest {
        val gemini = FakeGemini(
            ok(response(textPart("ok")))
        )

        service(gemini, FakeExpenseRepository()).processInput("hi")

        val instruction = gemini.requests[0]["systemInstruction"]!!.jsonObject["parts"]!!
            .jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content

        assertTrue("2026-12-09" in instruction, "missing today's date in $instruction")
        assertTrue("Wednesday" in instruction, "missing the weekday in $instruction")
    }

    @Test
    fun geminiHttpErrorSurfacesAsAnException() = runTest {
        val gemini = FakeGemini(
            HttpStatusCode.InternalServerError to """{"error":"boom"}"""
        )

        val failure = assertFailsWith<IllegalStateException> {
            service(gemini, FakeExpenseRepository())
                .processInput("hi")
        }

        assertTrue(
            "HTTP 500" in failure.message.orEmpty(),
            "unexpected message: ${failure.message}"
        )
    }

    @Test
    fun blankApiKeyNeverCallsNetwork() = runTest {
        val gemini = FakeGemini()

        val result = service(gemini, FakeExpenseRepository(), apiKey = "")
            .processInput("I spent 35 on gas")

        assertTrue(result is ExpenseAgentResult.TextAnswer && "GEMINI_API_KEY" in result.message)
        assertTrue(gemini.requests.isEmpty())
    }

    private fun service(
        gemini: FakeGemini,
        repo: FakeExpenseRepository,
        apiKey: String = "test-key"
    ) = ExpenseAgentService(
        httpClient = gemini.client,
        repository = repo,
        apiKey = apiKey,
        baseUrl = "https://fake.test/v1beta/models/",
        clock = fixedClock,
        timeZone = tz
    )

    private fun expense(amount: Double, millis: Long) = Expense(
        description = "test",
        amount = amount,
        currency = "USD",
        category = ExpenseCategory.OTHER,
        dateInMillis = millis,
        dateLabel = ""
    )

    private fun ok(body: String) = HttpStatusCode.OK to body

    private fun response(vararg parts: JsonObject): String = buildJsonObject {
        put("candidates", buildJsonArray {
            add(buildJsonObject {
                put("content", buildJsonObject {
                    put("role", "model")
                    put("parts", JsonArray(parts.toList()))
                })
            })
        })
    }.toString()

    private fun textPart(text: String) = buildJsonObject {
        put("text", text)
    }

    private fun functionCall(id: String, name: String, args: JsonObject) = buildJsonObject {
        put("functionCall", buildJsonObject {
            put("id", id)
            put("name", name)
            put("args", args)
        })
    }

    private fun addExpenseCall(
        id: String, amount: Int, date: String? = null
    ) = functionCall(id, "addExpense", buildJsonObject {
        put("description", "gas")
        put("amount", amount)
        put("currency", "USD")
        put("category", "OTHER")
        date?.let { put("date", date) }
    })

    private fun summaryCall(
        id: String,
        startDate: String? = null,
        endDate: String? = null
    ) = functionCall(
        id = id,
        "getExpenseSummary",
        buildJsonObject {
            startDate?.let { put("startDate", startDate) }
            endDate?.let { put("endDate", endDate) }
        }
    )

    private fun JsonObject.functionResponses(): List<JsonObject> =
        this["contents"]!!.jsonArray.last().jsonObject["parts"]!!.jsonArray
            .map {
                it.jsonObject["functionResponse"]!!.jsonObject
            }

    private fun JsonObject.responseBody(): JsonObject =
        this["response"]!!.jsonObject

    private class FakeGemini(
        vararg replies: Pair<HttpStatusCode, String>
    ) {
        val requests = mutableListOf<JsonObject>()
        private val script = replies.toList()
        private var next = 0

        val client = createHttpClient(MockEngine { request ->
            requests += Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            val (status, body) = script[next++]
            respond(
                content = body,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        })
    }
}