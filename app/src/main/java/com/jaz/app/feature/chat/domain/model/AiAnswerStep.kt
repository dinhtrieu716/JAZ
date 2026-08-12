package com.jaz.app.feature.chat.domain.model

data class AiAnswerStep(
    val stepNumber: Int,
    val title: String,
    val content: String
)

data class ParsedAiAnswer(
    val topic: String = "",
    val summary: String = "",
    val steps: List<AiAnswerStep> = emptyList(),
    val finalAnswer: String = ""
)

fun parseAiResponse(raw: String): ParsedAiAnswer {
    fun extractBlock(text: String, open: String, close: String): String =
        Regex("""$open(.*?)$close""", RegexOption.DOT_MATCHES_ALL)
            .find(text)?.groupValues?.get(1)?.trim() ?: ""

    val topic = extractBlock(raw, "##TOPIC##", "##END_TOPIC##")
    val summary = extractBlock(raw, "##SUMMARY##", "##END_SUMMARY##")
    val finalAnswer = extractBlock(raw, "##FINAL_ANSWER##", "##END_FINAL_ANSWER##")

    val steps = mutableListOf<AiAnswerStep>()
    Regex("""##STEP:(.*?)##(.*?)##END_STEP##""", RegexOption.DOT_MATCHES_ALL)
        .findAll(raw)
        .forEachIndexed { index, match ->
            steps.add(
                AiAnswerStep(
                    stepNumber = index + 1,
                    title = match.groupValues[1].trim(),
                    content = match.groupValues[2].trim()
                )
            )
        }

    return ParsedAiAnswer(
        topic = topic,
        summary = summary.ifBlank { raw.take(300) },
        steps = steps,
        finalAnswer = finalAnswer
    )
}
