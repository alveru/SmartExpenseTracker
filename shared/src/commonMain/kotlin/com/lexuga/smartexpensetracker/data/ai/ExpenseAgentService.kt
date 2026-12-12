package com.lexuga.smartexpensetracker.data.ai

import androidx.compose.ui.text.toLowerCase
import com.lexuga.expensetracker.data.ai.Secrets
import com.lexuga.smartexpensetracker.Logger
import com.lexuga.smartexpensetracker.data.models.ExtractedExpenseDto
import com.lexuga.smartexpensetracker.domain.model.Expense
import com.lexuga.smartexpensetracker.domain.model.ExpenseCategory
import com.lexuga.smartexpensetracker.domain.repository.ExpenseRepository
import com.lexuga.smartexpensetracker.domain.util.parseIsoDate
import com.lexuga.smartexpensetracker.domain.util.startOfDayMillis
import com.lexuga.smartexpensetracker.domain.util.startOfNextDayMillis
import com.lexuga.smartexpensetracker.domain.util.toLocalDate
import com.lexuga.smartexpensetracker.getBaseUrl
import com.lexuga.smartexpensetracker.getCurrentDateInMillis
import com.lexuga.smartexpensetracker.utils.compressImage
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.logging.Logger
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.math.roundToLong
import kotlin.time.Clock


sealed interface ExpenseAgentResult {
    data class ExpensesLogged(val count: Int) : ExpenseAgentResult
    data class TextAnswer(val message: String) : ExpenseAgentResult

    data class ItemsDetectedFromImage(val items: List<Expense>) : ExpenseAgentResult
}

class ExpenseAgentService(
    private val httpClient: HttpClient,
    private val repository: ExpenseRepository,
    private val apiKey: String = Secrets.GEMINI_API_KEY,
    private val baseUrl: String = getBaseUrl(),
    private val clock: Clock = Clock.System,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault()
) {

    private val json = Json { ignoreUnknownKeys = true }


    private val model = "gemini-3.5-flash-lite"

    private val toolsPayload = buildJsonArray {
        add(buildJsonObject {
            put("functionDeclarations", buildJsonArray {
                add(buildJsonObject {
                    put("name", "addExpense")
                    put(
                        "description",
                        "Logs a single expense into the user's ledger. Call once per distinct expense mentioned."
                    )
                    put("parameters", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put("description", buildJsonObject { put("type", "STRING") })
                            put("amount", buildJsonObject { put("type", "NUMBER") })
                            put("currency", buildJsonObject { put("type", "STRING") })
                            put("category", buildJsonObject {
                                put("type", "STRING")
                                put("enum", buildJsonArray {
                                    ExpenseCategory.entries.forEach {
                                        add(JsonPrimitive(it.name))
                                    }
                                })
                            })
                            put("date", buildJsonObject {
                                put("type", "STRING")
                                put(
                                    "description",
                                    "Date of the expense as YYYY-MM-DD. Convert relative expressions like 'yesterday' or 'last Sunday' using today's date. Omit if the user did not mention a date."
                                )
                            })
                        })

                        put("required", buildJsonArray {
                            add(JsonPrimitive("description"))
                            add(JsonPrimitive("amount"))
                            add(JsonPrimitive("category"))
                        })
                    })
                })
                add(buildJsonObject {
                    put("name", "getExpenseSummary")
                    put(
                        "description",
                        "Retrieves absolutely logged expenses and exact calculated totals by category so the assistant can answer spending questions accurately."
                    )
                    put("parameters", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put("startDate", buildJsonObject {
                                put("type", "STRING")
                                put(
                                    "description",
                                    "Inclusive start of the range as YYYY-MM-DD. Omit for no lower bound."
                                )
                            })
                            put("endDate", buildJsonObject {
                                put("type", "STRING")
                                put(
                                    "description",
                                    "Inclusive end of the range as YYYY-MM-DD. Omit for no upper bound."
                                )
                            })
                        })
                    })
                })
            })
        })
    }

    private fun systemInstruction(today: LocalDate, tz: TimeZone): JsonObject {
        val weekDay = today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        val text = """
            You are the assistant of a personal expense tracker.
            Today is $weekDay, $today (time zone: ${tz.id}).
            Convert every relative date the user mentions ("yesterday", "last Sunday", "this month", "last week")
            into concrete YYYY-MM-DD dates based on today's date. Weeks run Monday to Sunday.
            Never calculate totals yourself: call getExpenseSummary and report exactly the numbers it returns.
            When adding an expense and the user gives no date, omit the date argument.
        """.trimIndent()
        return buildJsonObject {
            put("parts", buildJsonArray {
                add(buildJsonObject {
                    put("text", text)
                })
            })
        }

    }

    suspend fun processInput(userPrompt: String): ExpenseAgentResult {

        if (apiKey.isBlank()) {
            return ExpenseAgentResult.TextAnswer("⚠️ Configure GEMINI_API_KEY in local.properties to activate AI agent.")
        }

        val tz = timeZone
        val today = clock.todayIn(tz)
        val system = systemInstruction(today, tz)

        val url = "$baseUrl$model:generateContent"
        val userContent = buildJsonObject {
            put("role", "user")
            put("parts", buildJsonArray {
                add(buildJsonObject {
                    put("text", userPrompt)
                })
            })
        }

        val firstJson = callGemini(
            url,
            buildJsonArray { add(userContent) },
            system,
            Pair("tools", toolsPayload)
        )
        val candidateContent =
            firstJson["candidates"]?.jsonArray?.firstOrNull()?.jsonObject?.get("content")?.jsonObject
                ?: return ExpenseAgentResult.TextAnswer("No response from agent model.")

        val parts = candidateContent["parts"]?.jsonArray ?: JsonArray((emptyList()))
        val functionCalls = parts.mapNotNull { it.jsonObject["functionCall"]?.jsonObject }

        if (functionCalls.isEmpty()) {
            val text =
                parts.firstOrNull { it.jsonObject.containsKey("text") }?.jsonObject?.get("text")?.jsonPrimitive?.content
                    ?: "Ready."
            return ExpenseAgentResult.TextAnswer(text)
        }

        var loggedCount = 0
        val functionResponses = mutableListOf<JsonObject>()

        for (call in functionCalls) {
            val id = call["id"]?.jsonPrimitive?.content
            val name = call["name"]?.jsonPrimitive?.content ?: continue
            val args = call["args"]?.jsonObject ?: buildJsonObject { }

            val result = when (name) {
                "addExpense" -> {
                    val desc = args["description"]?.jsonPrimitive?.content ?: "Expense"
                    val amount = args["amount"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    val currency = args["currency"]?.jsonPrimitive?.content ?: "USD"
                    val catStr = args["category"]?.jsonPrimitive?.content ?: "OTHER"
                    val category =
                        runCatching { ExpenseCategory.valueOf(catStr) }.getOrDefault(ExpenseCategory.OTHER)

                    val rawDate = args.string("date")
                    val date = if(rawDate.isNullOrBlank()) today else parseIsoDate(rawDate)

                    when {
                        amount <= 0 -> statusJson("Not logged: amount must be greater than 0")
                        date == null -> statusJson("Not logged: '$rawDate' is not a valid 'YYYY-MM-DD' date.")
                        else -> {
                            repository.addExpense(
                                Expense(
                                    description = desc,
                                    amount = amount,
                                    currency = currency,
                                    category = category,
                                    dateInMillis = date.startOfDayMillis(tz),
                                    dateLabel = date.toString()
                                )
                            )
                            loggedCount++
                            statusJson("expense logged for $date")
                        }
                    }
                }

                "getExpenseSummary" -> {

                    val startRaw = args.string("startDate")
                    val endRaw = args.string("endDate")
                    val start = parseIsoDate(startRaw)
                    val end = parseIsoDate(endRaw)

                    when {
                        !startRaw.isNullOrBlank() && start == null ->
                            errorJson("startDate '$startRaw' is not a valid YYYY-MM-DD date.")

                        !endRaw.isNullOrBlank() && end == null ->
                            errorJson("endDate '$endRaw' is not a valid YYYY-MM-DD date.")

                        start != null && end != null && end < start ->
                            errorJson("endDate $end is before startDate $start.")

                        else -> {
                            val expenses = repository.getExpensesByRange(
                                startMillis = start?.startOfDayMillis(tz) ?: Long.MIN_VALUE,
                                endExclusiveMillis = end?.startOfNextDayMillis(tz) ?: Long.MAX_VALUE
                            )
                            summaryJson(expenses, start, end, tz)
                        }
                    }
                }
                else -> errorJson("unknown function: $name")
            }

            functionResponses.add(buildJsonObject {
                put("functionResponse", buildJsonObject {
                    if (!id.isNullOrEmpty()) put("id", id)
                    put("name", name)
                    put("response", result)
                })
            })
        }

        if (functionResponses.isNotEmpty()) {
            val conversation = buildJsonArray {
                add(userContent)
                add(candidateContent)
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", JsonArray(functionResponses))
                })
            }
            val secondJson = callGemini(
                url = url, contents = conversation,
                systemInstruction = system,
                meta = Pair("tools", toolsPayload)
            )
            val reply = secondJson["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("text")?.jsonPrimitive?.content ?: "End consultation."

            return ExpenseAgentResult.TextAnswer(reply)
        }

        return if (loggedCount > 0) {
            ExpenseAgentResult.ExpensesLogged(loggedCount)
        } else {
            ExpenseAgentResult.TextAnswer("No valid amount were detected.")
        }
    }

    suspend fun processImage(
        image: ByteArray,
        mimeType: String = "image/jpeg"
    ): ExpenseAgentResult {

        if (apiKey.isBlank()) {
            return ExpenseAgentResult.TextAnswer("⚠️ Configure GEMINI_API_KEY in local.properties to activate AI agent.")
        }

        val compressedBytes = compressImage(image, maxDimension = 1280, quality = 80)
        Logger("Compressed image from ${image.size / 1024}KB to ${compressedBytes.size / 1024}KB")

        val tz = timeZone
        val today = clock.todayIn(tz)
        val instruction = """
            You are an expert receipt scanner. Extract every purchased item as a separate expense. 
            Ignore discounts, subtotals, or items costing <= 0.
             If the receipt date is unreadable, use $today (time zone: $tz)."
        """.trimIndent()
        val systemInstruction = buildJsonObject {
            put("parts", buildJsonArray {
                add(buildJsonObject {
                    put("text", instruction)
                })
            })
        }

        val url = "$baseUrl$model:generateContent"
        val base64Image = Base64.encode(compressedBytes, startIndex = 0, endIndex = image.size)
        val content = buildJsonObject {
            put("role", "user")
            put("parts", buildJsonArray {
                add(buildJsonObject {
                    put("inlineData", buildJsonObject {
                        put("mimeType", mimeType)
                        put("data", base64Image)
                    })
                })
                add(buildJsonObject {
                    put("text", "Extract all valid expense items from this receipt.")
                })
            })
        }

        val meta = buildJsonObject {
            put("responseMimeType", "application/json")
            put("responseSchema", buildJsonObject {
                put("type", "ARRAY")
                put("items", buildJsonObject {
                    put("type", "OBJECT")
                    put("properties", buildJsonObject {
                        put("description", buildJsonObject { put("type", "STRING") })
                        put("amount", buildJsonObject { put("type", "NUMBER") })
                        put("currency", buildJsonObject { put("type", "STRING") })
                        put("category", buildJsonObject {
                            put("type", "STRING")
                            put("enum", buildJsonArray {
                                ExpenseCategory.entries.forEach {
                                    add(JsonPrimitive(it.name))
                                }
                            })
                        })
                        put("date", buildJsonObject {
                            put("type", "STRING")
                            put(
                                "description",
                                "Date of the expense as YYYY-MM-DD. Convert relative expressions like 'yesterday' or 'last Sunday' using today's date. Omit if the user did not mention a date."
                            )
                        })
                    })

                    put("required", buildJsonArray {
                        add(JsonPrimitive("description"))
                        add(JsonPrimitive("amount"))
                        add(JsonPrimitive("category"))
                    })
                })
            })
        }

        val firstJson = callGemini(
            url = url,
            contents = buildJsonArray { add(content) },
            systemInstruction = systemInstruction,
            meta = Pair("generationConfig", meta)
        )

        val list = firstJson["candidates"]?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.content?.let { stringFromJson ->
                Logger("List of Items: $stringFromJson")

                try {
                    json.decodeFromString<List<ExtractedExpenseDto>>(stringFromJson).map { dto ->
                        val resolvedDate = if (dto.date.isNullOrBlank()) {
                            today
                        } else {
                            parseIsoDate(dto.date) ?: today
                        }

                        Expense(
                            description = dto.description,
                            amount = dto.amount,
                            currency = dto.currency,
                            category = dto.category,
                            dateInMillis = resolvedDate.startOfDayMillis(tz),
                            dateLabel = resolvedDate.toString() // Non-nullable String populated safely!
                        )
                    }
                } catch (e: Exception) {
                    Logger("error parsing response: ${e.message}")
                    emptyList()
                }
            }

        if (list.isNullOrEmpty()) {
            return ExpenseAgentResult.TextAnswer("No items were detected in the image.")
        } else {
            return ExpenseAgentResult.ItemsDetectedFromImage(list)
        }
    }

    private fun summaryJson(
        expenses: List<Expense>,
        start: LocalDate?,
        end: LocalDate?,
        tz: TimeZone
    ): JsonObject {

        val byCategory = expenses.groupBy { it.category.label }
            .mapValues { (_, list) -> list.sumOf { it.amount }.round2() }
        val listed = expenses.take(MAX_LISTED_ITEMS)

        return buildJsonObject {
            put(
                "range", when {
                    start == null && end == null -> "all time"
                    start!= null && end != null -> "$start to $end (inclusive)"
                    start!= null -> "from $start (inclusive)"
                    else -> "up to $end (inclusive)"
                }
            )
            put("expenseCount", expenses.size)
            put("exactGrandTotal", expenses.sumOf { it.amount }.round2() )
            put("totalsByCategory", buildJsonObject {
                byCategory.forEach { (label, total) ->
                    put(label, total)
                }
            })
            put("itemsListed", listed.size)
            put("items", buildJsonArray {
                listed.forEach {
                    add(buildJsonObject {
                        put("description", it.description)
                        put("amount", it.amount)
                        put("currency", it.currency)
                        put("category", it.category.label)
                        put("date", it.dateInMillis.toLocalDate(tz).toString())
                    })
                }
            })
        }
    }

    private suspend fun callGemini(
        url: String,
        contents: JsonArray,
        systemInstruction: JsonObject,
        meta: Pair<String, JsonElement>
    ): JsonObject {
        val payload = buildJsonObject {
            put("systemInstruction", systemInstruction)
            put("contents", contents)
            put(meta.first, meta.second)
        }

        val response = httpClient.post(url) {
            header("x-goog-api-key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(payload)
        }

        val raw = response.bodyAsText()

        Logger("body: ${payload.sanitizeForLog()}")
        Logger("RawResponse: $raw")

        if (response.status.value !in 200..299) {
            throw IllegalStateException("HTTP ${response.status.value} : $raw")
        }
        return json.parseToJsonElement(raw).jsonObject
    }

    private fun JsonElement.sanitizeForLog(): JsonElement = when (this) {
        is JsonObject -> JsonObject(mapValues { (key, value) ->
            if (key == "data" && value is JsonPrimitive && value.isString && value.content.length > 100) {
                JsonPrimitive("<BASE64_DATA_${value.content.length}_CHARS>")
            } else {
                value.sanitizeForLog()
            }
        })

        is JsonArray -> JsonArray(map { it.sanitizeForLog() })
        else -> this
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun statusJson(message: String) = buildJsonObject { put("status", message) }

    private fun errorJson(message: String) = buildJsonObject { put("error", message) }

    private fun Double.round2(): Double = (this * 100).roundToLong() / 100.0

    private companion object {
        const val MAX_LISTED_ITEMS = 15
    }
}
