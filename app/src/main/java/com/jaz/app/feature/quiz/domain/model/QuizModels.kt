package com.jaz.app.feature.quiz.domain.model

import com.jaz.app.feature.chat.domain.model.Subject

/** Loại câu hỏi quiz ôn tập có thể tạo. */
enum class QuizQuestionType(val label: String, @androidx.annotation.StringRes val labelRes: Int) {
    MULTIPLE_CHOICE("Multiple choice", com.jaz.app.R.string.quiz_type_multiple_choice),
    SHORT_ANSWER("Short answer", com.jaz.app.R.string.quiz_type_short_answer),
    FILL_IN_BLANK("Fill in the blank", com.jaz.app.R.string.quiz_type_fill_in_blank)
}

/** Một câu hỏi trong bài quiz ôn tập do AI tạo ra. */
data class QuizQuestion(
    val type: QuizQuestionType,
    val questionText: String,
    val options: List<String> = emptyList(),
    val correctAnswer: String,
    val explanation: String = ""
)

/** Một bài quiz ôn tập cho 1 chủ đề. */
data class Quiz(
    val topic: String,
    val subject: Subject,
    val questions: List<QuizQuestion>
)

/** Trạng thái trả lời của học sinh cho 1 câu hỏi trong lúc làm quiz. */
data class QuizAnswerState(
    val question: QuizQuestion,
    val userAnswer: String = "",
    val isSubmitted: Boolean = false
) {
    val isCorrect: Boolean
        get() = when (question.type) {
            QuizQuestionType.MULTIPLE_CHOICE ->
                extractChoiceLetter(userAnswer) == extractChoiceLetter(question.correctAnswer)
            else ->
                normalizeAnswer(userAnswer) == normalizeAnswer(question.correctAnswer)
        }
}

/** Một câu hỏi + câu trả lời đã lưu lại trong lịch sử làm quiz, để xem lại chi tiết sau này. */
data class QuizRecapEntry(
    val questionText: String,
    val type: QuizQuestionType,
    val options: List<String> = emptyList(),
    val correctAnswer: String,
    val userAnswer: String,
    val isCorrect: Boolean,
    val explanation: String = ""
)

fun List<QuizAnswerState>.toRecapEntries(): List<QuizRecapEntry> = map { answer ->
    QuizRecapEntry(
        questionText = answer.question.questionText,
        type = answer.question.type,
        options = answer.question.options,
        correctAnswer = answer.question.correctAnswer,
        userAnswer = answer.userAnswer,
        isCorrect = answer.isCorrect,
        explanation = answer.question.explanation
    )
}

private fun normalizeAnswer(text: String): String =
    text.trim().lowercase().replace(Regex("\\s+"), " ")

private fun extractChoiceLetter(text: String): String {
    val letter = text.trim().uppercase().firstOrNull { it in 'A'..'D' }
    return letter?.toString() ?: text.trim().uppercase()
}

/**
 * Tất cả các nhãn (tag) có thể xuất hiện trong 1 khối ##QUIZ_ITEM##.
 * Dùng để giới hạn phần trích xuất của 1 field khi AI quên ghi nhãn đóng
 * (ví dụ thiếu ##END_QUIZ_ITEM## hoặc ##END_EXPLANATION##) — khi đó field
 * được cắt tới nhãn tiếp theo gần nhất thay vì bị bỏ qua toàn bộ.
 */
private val QUIZ_ITEM_TAGS = listOf(
    "##END_TYPE##", "##TYPE##",
    "##END_QUESTION##", "##QUESTION##",
    "##END_OPTIONS##", "##OPTIONS##",
    "##END_ANSWER##", "##ANSWER##",
    "##END_EXPLANATION##", "##EXPLANATION##",
    "##END_QUIZ_ITEM##", "##QUIZ_ITEM##"
)

/** Trích xuất nội dung sau [openTag] cho tới nhãn kế tiếp gần nhất (đóng hoặc mở), thay vì bắt buộc phải tìm đúng nhãn đóng tương ứng. */
private fun extractLenient(block: String, openTag: String): String {
    val openIdx = block.indexOf(openTag)
    if (openIdx == -1) return ""
    val start = openIdx + openTag.length
    val nextIdx = QUIZ_ITEM_TAGS.mapNotNull { tag ->
        if (tag == openTag) null else block.indexOf(tag, start).takeIf { it != -1 }
    }.minOrNull() ?: block.length
    return block.substring(start, nextIdx).trim()
}

/** Phân tích phản hồi dạng text có cấu trúc từ AI thành danh sách câu hỏi quiz. */
fun parseQuizResponse(raw: String, subject: Subject, topic: String): Quiz {
    val questions = mutableListOf<QuizQuestion>()

    // Tách theo nhãn mở ##QUIZ_ITEM## thay vì bắt buộc phải có ##END_QUIZ_ITEM##:
    // AI đôi khi quên ghi nhãn đóng cho khối cuối (hoặc cho cả bài), nếu bắt buộc
    // khớp cặp mở/đóng thì toàn bộ câu hỏi sẽ bị rớt và trả về quiz rỗng.
    val blocks = raw.split("##QUIZ_ITEM##").drop(1)

    blocks.forEach { block ->
        val typeText = extractLenient(block, "##TYPE##")
        val type = QuizQuestionType.entries.firstOrNull {
            typeText.contains(it.name, ignoreCase = true)
        } ?: return@forEach

        val questionText = extractLenient(block, "##QUESTION##")
        if (questionText.isBlank()) return@forEach

        val optionsText = extractLenient(block, "##OPTIONS##")
        val options = optionsText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val answer = extractLenient(block, "##ANSWER##")
        if (answer.isBlank()) return@forEach

        val explanation = extractLenient(block, "##EXPLANATION##")

        questions.add(
            QuizQuestion(
                type = type,
                questionText = questionText,
                options = if (type == QuizQuestionType.MULTIPLE_CHOICE) options else emptyList(),
                correctAnswer = answer,
                explanation = explanation
            )
        )
    }

    return Quiz(topic = topic, subject = subject, questions = questions)
}
