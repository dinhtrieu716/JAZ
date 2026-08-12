# JAZ — Ứng dụng học tập thông minh

JAZ là ứng dụng Android hỗ trợ học tập tích hợp **Google Gemini AI** và **Supabase**, xây dựng bằng **Kotlin + Jetpack Compose**.

## Tech Stack

| Thành phần | Công nghệ |
|---|---|
| UI | Jetpack Compose + Material 3 |
| Architecture | Feature-first + Clean Architecture |
| DI | Hilt |
| Navigation | Navigation Compose |
| AI | Google Gemini (gemini-1.5-pro) |
| Database / Auth | Supabase (PostgreSQL + Auth + Realtime) |
| Network | Ktor Client |
| Async | Kotlin Coroutines + Flow |
| Local storage | DataStore Preferences |
| Image loading | Coil |
| Serialization | Kotlinx Serialization |

---

## Cấu trúc thư mục

```
app/src/main/java/com/jaz/app/
├── JazApplication.kt
├── MainActivity.kt
├── core/
│   ├── di/              # Hilt modules (Core, Supabase, Gemini)
│   ├── navigation/      # AppNavGraph, Screen
│   ├── network/         # GeminiClient, SupabaseClientProvider
│   ├── ui/
│   │   ├── components/  # LoadingIndicator, ErrorDialog
│   │   └── theme/       # Color, Theme, Type
│   └── utils/           # Constants, Extensions, Resource
└── feature/
    ├── auth/            # Đăng nhập / Đăng ký
    │   ├── data/
    │   ├── domain/
    │   ├── presentation/
    │   └── di/
    ├── chat/            # Chat với Gemini AI (streaming)
    │   ├── data/
    │   ├── domain/
    │   ├── presentation/
    │   └── di/
    ├── learning/        # Nội dung học tập
    │   ├── data/
    │   ├── domain/
    │   ├── presentation/
    │   └── di/
    ├── home/
    │   └── presentation/
    └── profile/
        └── presentation/
```

---

## Thiết lập ban đầu

### 1. Cấu hình Supabase

1. Tạo project tại [supabase.com](https://supabase.com)
2. Lấy **Project URL** và **Anon Key** từ Project Settings → API
3. Mở [app/build.gradle.kts](app/build.gradle.kts) và điền vào:

```kotlin
buildConfigField("String", "SUPABASE_URL", "\"https://xxx.supabase.co\"")
buildConfigField("String", "SUPABASE_ANON_KEY", "\"eyJ...\"")
```

### 2. Cấu hình Gemini API

1. Lấy API key tại [Google AI Studio](https://aistudio.google.com/app/apikey)
2. Điền vào [app/build.gradle.kts](app/build.gradle.kts):

```kotlin
buildConfigField("String", "GEMINI_API_KEY", "\"AIza...\"")
```

> ⚠️ **KHÔNG commit** API key vào git. Xem `.gitignore`.

### 3. Tạo bảng Supabase

Chạy SQL sau trong Supabase SQL Editor:

```sql
-- Thông tin người dùng
CREATE TABLE users (
  id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  email TEXT NOT NULL,
  display_name TEXT DEFAULT '',
  avatar_url TEXT DEFAULT '',
  created_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000
);

-- Cuộc hội thoại
CREATE TABLE conversations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id) ON DELETE CASCADE,
  topic_id TEXT DEFAULT 'general',
  title TEXT DEFAULT 'Cuộc trò chuyện mới',
  created_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000,
  updated_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000
);

-- Tin nhắn
CREATE TABLE messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  conversation_id UUID REFERENCES conversations(id) ON DELETE CASCADE,
  role TEXT CHECK (role IN ('user', 'ai')) NOT NULL,
  content TEXT NOT NULL,
  timestamp BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000
);

-- Nội dung học tập
CREATE TABLE learning_content (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  title TEXT NOT NULL,
  description TEXT DEFAULT '',
  type TEXT DEFAULT 'LESSON',
  subject TEXT DEFAULT '',
  content TEXT DEFAULT '',
  thumbnail_url TEXT DEFAULT '',
  duration_minutes INT DEFAULT 0,
  created_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000
);

-- Tiến độ học
CREATE TABLE user_progress (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id) ON DELETE CASCADE,
  content_id UUID REFERENCES learning_content(id) ON DELETE CASCADE,
  completed_percent INT DEFAULT 0 CHECK (completed_percent BETWEEN 0 AND 100),
  is_completed BOOLEAN DEFAULT FALSE,
  last_accessed_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000,
  UNIQUE (user_id, content_id)
);

-- Lịch sử Ask AI (câu hỏi + câu trả lời có cấu trúc, bookmark, chủ đề để gợi ý ôn tập)
CREATE TABLE ai_conversations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id) ON DELETE CASCADE,
  subject TEXT NOT NULL,
  topic TEXT DEFAULT '',
  question_text TEXT NOT NULL,
  summary TEXT DEFAULT '',
  steps JSONB DEFAULT '[]',
  final_answer TEXT DEFAULT '',
  follow_ups JSONB DEFAULT '[]',
  is_bookmarked BOOLEAN DEFAULT FALSE,
  created_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000,
  updated_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000
);

-- Lịch sử làm quiz ôn tập (điểm số, loại câu hỏi, theo chủ đề, chi tiết từng câu để xem lại)
CREATE TABLE quiz_results (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id) ON DELETE CASCADE,
  subject TEXT NOT NULL,
  topic TEXT DEFAULT '',
  total_questions INT NOT NULL,
  correct_count INT NOT NULL,
  question_types JSONB DEFAULT '[]',
  details JSONB DEFAULT '[]',
  created_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000
);

-- Trò chơi hóa: XP, cấp độ, huy hiệu (tính từ số liệu) và bảng xếp hạng
CREATE TABLE user_gamification (
  user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
  total_xp INT NOT NULL DEFAULT 0,
  questions_asked INT NOT NULL DEFAULT 0,
  quizzes_completed INT NOT NULL DEFAULT 0,
  perfect_quiz_count INT NOT NULL DEFAULT 0,
  updated_at BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()) * 1000
);

-- Row Level Security
ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_progress ENABLE ROW LEVEL SECURITY;
ALTER TABLE ai_conversations ENABLE ROW LEVEL SECURITY;
ALTER TABLE quiz_results ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_gamification ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Users can manage own data" ON users FOR ALL USING (auth.uid() = id);
CREATE POLICY "Users can manage own conversations" ON conversations FOR ALL USING (auth.uid() = user_id);
CREATE POLICY "Users can manage own messages" ON messages FOR ALL USING (
  auth.uid() = (SELECT user_id FROM conversations WHERE id = conversation_id)
);
CREATE POLICY "Users can manage own progress" ON user_progress FOR ALL USING (auth.uid() = user_id);
CREATE POLICY "Everyone can read learning content" ON learning_content FOR SELECT USING (TRUE);
CREATE POLICY "Users can manage own ai conversations" ON ai_conversations FOR ALL USING (auth.uid() = user_id);
CREATE POLICY "Users can manage own quiz results" ON quiz_results FOR ALL USING (auth.uid() = user_id);

-- Cho phép mọi người dùng đã đăng nhập xem XP của người khác để hiển thị bảng xếp hạng,
-- nhưng chỉ được tự thêm/cập nhật số liệu của chính mình.
CREATE POLICY "Everyone can read gamification stats" ON user_gamification FOR SELECT USING (TRUE);
CREATE POLICY "Users can insert own gamification stats" ON user_gamification FOR INSERT WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Users can update own gamification stats" ON user_gamification FOR UPDATE USING (auth.uid() = user_id);
```

---

## Chạy ứng dụng

```bash
# Mở project trong Android Studio
# Sync Gradle
# Chạy trên emulator hoặc thiết bị thật (API 24+)
```

---

## Luồng điều hướng

```
Login / Register  →  Home (bottom nav)
                       ├── Home
                       ├── Learning  →  Chat (theo topic)
                       ├── Chat AI
                       └── Profile  →  Sign Out → Login
```

---

## Mở rộng tiếp theo

- [ ] Google Sign-In (Supabase OAuth)
- [ ] Push notifications (FCM)
- [ ] Lịch sử hội thoại (danh sách conversations)
- [ ] Chế độ offline với Room DB
- [ ] Dark mode toggle trong Settings
- [ ] Bộ đề câu hỏi / flashcard

---

## Bảo mật & An toàn (Security setup)

### 1. Thêm cột `encryption_salt` vào bảng `users`

```sql
ALTER TABLE users ADD COLUMN IF NOT EXISTS encryption_salt text;
```

### 2. Thêm cột `image_path` vào bảng `ai_conversations`

```sql
ALTER TABLE ai_conversations ADD COLUMN IF NOT EXISTS image_path text;
```

### 3. Tạo Supabase Storage bucket cho ảnh câu hỏi

Trong Supabase Dashboard → Storage → New bucket:
- Name: `question-images`
- Public: **No** (private, yêu cầu xác thực)

Thêm RLS policy để chỉ user chủ sở hữu mới được đọc/ghi:

```sql
-- Cho phép user upload ảnh vào thư mục riêng của họ
CREATE POLICY "Users can upload own images"
ON storage.objects FOR INSERT
WITH CHECK (bucket_id = 'question-images' AND auth.uid()::text = (storage.foldername(name))[1]);

-- Cho phép user đọc ảnh của chính họ
CREATE POLICY "Users can read own images"
ON storage.objects FOR SELECT
USING (bucket_id = 'question-images' AND auth.uid()::text = (storage.foldername(name))[1]);
```

### 4. Ghi chú kỹ thuật

- Mã hóa dữ liệu: **AES-256-GCM** — khóa dẫn xuất từ mật khẩu bằng **PBKDF2WithHmacSHA256** (100 000 iterations).
- Salt lưu dạng Base64 trong cột `encryption_salt`. Không cần giữ bí mật.
- Đổi mật khẩu qua email reset sẽ mất khả năng giải mã dữ liệu cũ (trade-off đã biết).
- 2FA: **TOTP** qua Supabase Auth MFA, tương thích Google Authenticator / Authy.

