package com.jaz.app.core.utils

object Constants {
    // Supabase Table Names
    const val TABLE_USERS = "users"
    const val TABLE_CONVERSATIONS = "conversations"
    const val TABLE_MESSAGES = "messages"
    const val TABLE_LEARNING_CONTENT = "learning_content"
    const val TABLE_PROGRESS = "user_progress"
    const val TABLE_AI_CONVERSATIONS = "ai_conversations"
    const val TABLE_QUIZ_RESULTS = "quiz_results"
    const val TABLE_USER_GAMIFICATION = "user_gamification"

    // Supabase Storage Buckets
    const val BUCKET_QUESTION_IMAGES = "question-images"

    // Gemini Model
    const val GEMINI_MODEL_NAME = "gemini-1.5-pro"
    const val GEMINI_SYSTEM_PROMPT = """
        Bạn là trợ lý học tập JAZ. Hỗ trợ học sinh và sinh viên trong mọi môn học.
        Điều chỉnh độ khó và cách giải thích phù hợp với trình độ học vấn của người dùng.
        Trả lời bằng tiếng Việt trừ khi được yêu cầu khác.
    """

    // Format cho Ask AI có cấu trúc. Dùng [math]...[/math] inline, [block_math]...[/block_math] block.
    const val STRUCTURED_FORMAT_INSTRUCTION = """

Hãy trả lời theo đúng cấu trúc sau (không thêm bất kỳ text nào ngoài cấu trúc):

##TOPIC##
<Chủ đề cụ thể của câu hỏi, ngắn gọn 2-5 từ, ví dụ "Đạo hàm hàm hợp", "Thì hiện tại hoàn thành". Dùng để gợi ý ôn tập, không lặp lại nguyên câu hỏi>
##END_TOPIC##

##SUMMARY##
<Tóm tắt ngắn gọn>
##END_SUMMARY##

##STEP:<Tiêu đề bước>##
<Giải thích chi tiết. Công thức inline: [math]x^2[/math], công thức block: [block_math]x^2+5x-3[/block_math]>
##END_STEP##

##FINAL_ANSWER##
<Đáp án cuối cùng. Dùng [block_math]...[/block_math] nếu là công thức>
##END_FINAL_ANSWER##

Số bước tùy thuộc vào độ phức tạp của bài toán."""

    // Format cho tạo quiz ôn tập theo chủ đề. AI trả về nhiều khối ##QUIZ_ITEM##.
    const val QUIZ_FORMAT_INSTRUCTION = """

Hãy tạo đúng theo cấu trúc sau, không thêm bất kỳ text nào ngoài cấu trúc, tạo đúng số câu hỏi được yêu cầu:

##QUIZ_ITEM##
##TYPE##
<Đúng một trong: MULTIPLE_CHOICE, SHORT_ANSWER, FILL_IN_BLANK>
##END_TYPE##
##QUESTION##
<Nội dung câu hỏi. Nếu là điền vào chỗ trống, dùng ___ để đánh dấu chỗ cần điền>
##END_QUESTION##
##OPTIONS##
<Nếu là trắc nghiệm: mỗi dòng 1 lựa chọn, bắt đầu bằng "A. ", "B. ", "C. ", "D. ". Nếu không phải trắc nghiệm thì để trống>
##END_OPTIONS##
##ANSWER##
<Đáp án đúng. Nếu trắc nghiệm chỉ ghi chữ cái A/B/C/D>
##END_ANSWER##
##EXPLANATION##
<Giải thích ngắn gọn vì sao đáp án đó đúng>
##END_EXPLANATION##
##END_QUIZ_ITEM##

Lặp lại khối ##QUIZ_ITEM## cho từng câu hỏi, không thêm lời chào hay giải thích ngoài các khối trên."""

    // DataStore Keys
    const val PREF_IS_LOGGED_IN = "is_logged_in"
    const val PREF_USER_ID = "user_id"
    const val PREF_USER_EMAIL = "user_email"
    const val PREF_DISPLAY_NAME = "display_name"
    const val PREF_EDUCATION_LEVEL = "education_level"
    const val PREF_ONBOARDING_COMPLETED = "onboarding_completed"
    const val PREF_THEME_MODE = "theme_mode"
    const val PREF_LANGUAGE = "language"

    // Network
    const val NETWORK_TIMEOUT_MS = 30_000L

    // Pagination
    const val PAGE_SIZE = 20
}
