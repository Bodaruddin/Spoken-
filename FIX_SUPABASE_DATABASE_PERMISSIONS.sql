-- =========================================================================
-- SPEAKLY - SUPABASE DATABASE FIX & RLS PERMISSIONS
-- Copy and run this entire script in your Supabase SQL Editor:
-- Dashboard -> SQL Editor -> New Query -> Paste & Run
-- =========================================================================

-- 1. Core Accounts, Progress, Evaluations & Assignments Tables
CREATE TABLE IF NOT EXISTS students (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    batch TEXT DEFAULT 'Batch Alpha',
    security_pin TEXT NOT NULL,
    role TEXT DEFAULT 'STUDENT',
    xp_points INT DEFAULT 100,
    coins INT DEFAULT 50,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE students ADD COLUMN IF NOT EXISTS batch TEXT DEFAULT 'Batch Alpha';
ALTER TABLE students ADD COLUMN IF NOT EXISTS role TEXT DEFAULT 'STUDENT';
ALTER TABLE students ADD COLUMN IF NOT EXISTS xp_points INT DEFAULT 100;
ALTER TABLE students ADD COLUMN IF NOT EXISTS coins INT DEFAULT 50;
ALTER TABLE students ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT TRUE;
ALTER TABLE students ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ DEFAULT NOW();
ALTER TABLE students ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public students" ON students;
CREATE POLICY "Allow public students" ON students FOR ALL USING (true) WITH CHECK (true);

CREATE TABLE IF NOT EXISTS teachers (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    email TEXT NOT NULL UNIQUE,
    department TEXT DEFAULT 'Spoken English Dept',
    security_pin TEXT NOT NULL,
    role TEXT DEFAULT 'TEACHER',
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE teachers ADD COLUMN IF NOT EXISTS department TEXT DEFAULT 'Spoken English Dept';
ALTER TABLE teachers ADD COLUMN IF NOT EXISTS role TEXT DEFAULT 'TEACHER';
ALTER TABLE teachers ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT TRUE;
ALTER TABLE teachers ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ DEFAULT NOW();
ALTER TABLE teachers ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public teachers" ON teachers;
CREATE POLICY "Allow public teachers" ON teachers FOR ALL USING (true) WITH CHECK (true);

CREATE TABLE IF NOT EXISTS student_progress (
    student_id TEXT PRIMARY KEY,
    xp_points INT DEFAULT 0,
    coins INT DEFAULT 0,
    speaking_score INT DEFAULT 0,
    completed_stages INT DEFAULT 0,
    last_active TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE student_progress ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public student_progress" ON student_progress;
CREATE POLICY "Allow public student_progress" ON student_progress FOR ALL USING (true) WITH CHECK (true);

CREATE TABLE IF NOT EXISTS speaking_evaluations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id TEXT,
    spoken_text TEXT,
    target_phrase TEXT,
    pronunciation_score INT,
    fluency_score INT,
    grammar_score INT,
    vocabulary_score INT,
    overall_score INT,
    feedback TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE speaking_evaluations ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public speaking_evals" ON speaking_evaluations;
CREATE POLICY "Allow public speaking_evals" ON speaking_evaluations FOR ALL USING (true) WITH CHECK (true);

-- Fix RLS policy on assignments (previously blocked INSERT with 401 error)
CREATE TABLE IF NOT EXISTS assignments (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    teacher_name TEXT,
    batch TEXT,
    due_date TEXT,
    instructions TEXT,
    max_points INT DEFAULT 100
);
ALTER TABLE assignments ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public assignments" ON assignments;
CREATE POLICY "Allow public assignments" ON assignments FOR ALL USING (true) WITH CHECK (true);

-- 2. English & Assamese Vocabulary Words Table
CREATE TABLE IF NOT EXISTS vocabulary_words (
    id TEXT PRIMARY KEY,
    word TEXT NOT NULL,
    phonetic TEXT,
    part_of_speech TEXT DEFAULT 'noun',
    meaning TEXT,
    example_sentence TEXT,
    category TEXT DEFAULT 'General',
    is_favorite BOOLEAN DEFAULT FALSE,
    is_mastered BOOLEAN DEFAULT FALSE,
    assamese_meaning TEXT,
    assamese_transliteration TEXT,
    syllables TEXT,
    coaching_tip TEXT,
    added_by_teacher TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE vocabulary_words ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public vocabulary_words" ON vocabulary_words;
CREATE POLICY "Allow public vocabulary_words" ON vocabulary_words FOR ALL USING (true) WITH CHECK (true);

-- 3. Game Challenges Table (Sentence Builder, Word Match, Missing Letters, Listen & Choose, Grammar Challenge, Fast Vocab, Pronunciation Battle)
CREATE TABLE IF NOT EXISTS game_challenges (
    id TEXT PRIMARY KEY,
    type TEXT NOT NULL,
    title_or_word TEXT NOT NULL,
    hint_or_meaning TEXT,
    category TEXT DEFAULT 'General',
    options JSONB,
    correct_index INT DEFAULT 0,
    extra_data TEXT,
    created_by TEXT DEFAULT 'Faculty',
    created_at TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE game_challenges ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public game_challenges" ON game_challenges;
CREATE POLICY "Allow public game_challenges" ON game_challenges FOR ALL USING (true) WITH CHECK (true);

-- 4. Pronunciation Drills Table (Words & Sentences for Speaking Practice)
CREATE TABLE IF NOT EXISTS pronunciation_drills (
    id TEXT PRIMARY KEY,
    word_or_sentence TEXT NOT NULL,
    ipa_phonetic TEXT,
    audio_focus TEXT,
    difficulty TEXT DEFAULT 'Medium',
    tips TEXT,
    created_by TEXT DEFAULT 'Faculty',
    created_at TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE pronunciation_drills ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public pronunciation_drills" ON pronunciation_drills;
CREATE POLICY "Allow public pronunciation_drills" ON pronunciation_drills FOR ALL USING (true) WITH CHECK (true);

-- 5. AI Speaking Prompts Table
CREATE TABLE IF NOT EXISTS speaking_prompts (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    category TEXT DEFAULT 'General',
    question TEXT NOT NULL,
    follow_up_tip TEXT,
    keywords JSONB,
    min_seconds INT DEFAULT 20,
    emoji TEXT DEFAULT '💬',
    difficulty_level TEXT DEFAULT 'Intermediate',
    milestone_turns INT DEFAULT 0,
    week_number INT DEFAULT 1,
    created_by TEXT DEFAULT 'Faculty',
    created_at TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE speaking_prompts ADD COLUMN IF NOT EXISTS emoji TEXT DEFAULT '💬';
ALTER TABLE speaking_prompts ADD COLUMN IF NOT EXISTS difficulty_level TEXT DEFAULT 'Intermediate';
ALTER TABLE speaking_prompts ADD COLUMN IF NOT EXISTS milestone_turns INT DEFAULT 0;
ALTER TABLE speaking_prompts ADD COLUMN IF NOT EXISTS week_number INT DEFAULT 1;
ALTER TABLE speaking_prompts ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public speaking_prompts" ON speaking_prompts;
CREATE POLICY "Allow public speaking_prompts" ON speaking_prompts FOR ALL USING (true) WITH CHECK (true);

-- 6. English Adventure Progress Table
CREATE TABLE IF NOT EXISTS student_adventure_progress (
    student_id TEXT PRIMARY KEY,
    current_world TEXT,
    completed_levels INT DEFAULT 0,
    total_stars INT DEFAULT 0,
    total_coins INT DEFAULT 0,
    total_xp INT DEFAULT 0,
    last_updated TIMESTAMPTZ DEFAULT NOW()
);
ALTER TABLE student_adventure_progress ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public adventure" ON student_adventure_progress;
CREATE POLICY "Allow public adventure" ON student_adventure_progress FOR ALL USING (true) WITH CHECK (true);

-- 7. MCQ Online Exams & Tests Table
CREATE TABLE IF NOT EXISTS exams (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    description TEXT,
    teacher_name TEXT DEFAULT 'Faculty',
    target_class TEXT DEFAULT 'Class 10',
    subject_category TEXT DEFAULT 'English Grammar',
    duration_minutes INT DEFAULT 15,
    total_marks INT DEFAULT 50,
    passing_percentage INT DEFAULT 60,
    questions JSONB,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    due_date TEXT DEFAULT 'Tomorrow, 6 PM',
    is_published BOOLEAN DEFAULT TRUE,
    available_from_millis BIGINT DEFAULT 0,
    available_until_millis BIGINT DEFAULT 0,
    auto_declare_results BOOLEAN DEFAULT TRUE,
    results_declared BOOLEAN DEFAULT TRUE,
    results_declared_at_millis BIGINT DEFAULT 0
);
ALTER TABLE exams ADD COLUMN IF NOT EXISTS available_from_millis BIGINT DEFAULT 0;
ALTER TABLE exams ADD COLUMN IF NOT EXISTS available_until_millis BIGINT DEFAULT 0;
ALTER TABLE exams ADD COLUMN IF NOT EXISTS auto_declare_results BOOLEAN DEFAULT TRUE;
ALTER TABLE exams ADD COLUMN IF NOT EXISTS results_declared BOOLEAN DEFAULT TRUE;
ALTER TABLE exams ADD COLUMN IF NOT EXISTS results_declared_at_millis BIGINT DEFAULT 0;
ALTER TABLE exams ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public exams" ON exams;
CREATE POLICY "Allow public exams" ON exams FOR ALL USING (true) WITH CHECK (true);

-- 8. Exam Submissions & Student Results Table
CREATE TABLE IF NOT EXISTS exam_submissions (
    id TEXT PRIMARY KEY,
    exam_id TEXT NOT NULL,
    exam_title TEXT NOT NULL,
    student_id TEXT NOT NULL,
    student_name TEXT NOT NULL,
    student_class TEXT DEFAULT 'Class 10',
    student_avatar TEXT DEFAULT '🎓',
    selected_answers JSONB,
    written_answers JSONB,
    long_answer_scores JSONB,
    grading_status TEXT DEFAULT 'AUTO_GRADED',
    teacher_feedback TEXT DEFAULT '',
    score_obtained INT DEFAULT 0,
    total_marks INT DEFAULT 50,
    percentage INT DEFAULT 0,
    is_passed BOOLEAN DEFAULT FALSE,
    grade TEXT DEFAULT 'B',
    performance_title TEXT DEFAULT 'Academic Distinction',
    time_taken_seconds INT DEFAULT 0,
    completed_at TIMESTAMPTZ DEFAULT NOW(),
    certificate_id TEXT
);
ALTER TABLE exam_submissions ADD COLUMN IF NOT EXISTS written_answers JSONB;
ALTER TABLE exam_submissions ADD COLUMN IF NOT EXISTS long_answer_scores JSONB;
ALTER TABLE exam_submissions ADD COLUMN IF NOT EXISTS grading_status TEXT DEFAULT 'AUTO_GRADED';
ALTER TABLE exam_submissions ADD COLUMN IF NOT EXISTS teacher_feedback TEXT DEFAULT '';
ALTER TABLE exam_submissions ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "Allow public exam_submissions" ON exam_submissions;
CREATE POLICY "Allow public exam_submissions" ON exam_submissions FOR ALL USING (true) WITH CHECK (true);

-- 9. Ensure Supabase anon/authenticated roles have table privileges
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO anon, authenticated;
