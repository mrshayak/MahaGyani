export type QuestionType = 'objective' | 'subjective';

export interface QuestionItem {
  id: string;
  type: QuestionType;
  questionText: string;
  options: string[];
  correctOption: string;
  modelAnswer: string;
  repeatCount: number;
  timestamps: string[];
  mergedSources: string[];
  orderIndex: number;
}

export interface MergeResult {
  rawCount: number;
  uniqueCount: number;
  duplicatesMergedCount: number;
  questions: QuestionItem[];
}

export type AiMode = 'server' | 'byok';
export type AiProvider = 'gemini' | 'openai' | 'anthropic';
export type LanguagePref = 'en' | 'hi' | 'both';
